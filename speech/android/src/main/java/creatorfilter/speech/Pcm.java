// SPDX-License-Identifier: MIT
package creatorfilter.speech;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Downmix and average exact fractional sample intervals into mono PCM16 at 16 kHz. */
final class Pcm {
    static final int RATE = 16000;
    static final int MAX_SECONDS = 300;
    short[] samples = new short[RATE * 4];
    int count;
    long offsetMs;
    private int rate;
    private int weight;
    private double sum;

    void append(ByteBuffer input, long ptsUs, int sourceRate, int channels, boolean floating)
            throws IOException {
        if (sourceRate < 8000 || sourceRate > 192000 || channels < 1 || channels > 2
                || input.remaining() % (channels * (floating ? 4 : 2)) != 0) {
            throw new IOException("Unsupported sample format");
        }
        if (rate == 0) {
            rate = sourceRate;
            offsetMs = Math.max(0, ptsUs / 1000);
        }
        long expectedMs = offsetMs + count * 1000L / RATE;
        if (sourceRate != rate || offsetMs > MAX_SECONDS * 1000L
                || Math.abs(ptsUs / 1000 - expectedMs) > 250) {
            throw new IOException("Discontinuous audio timestamps or rate change");
        }
        input.order(ByteOrder.LITTLE_ENDIAN);
        while (input.hasRemaining()) {
            double sample = 0;
            for (int c = 0; c < channels; c++) {
                sample += floating ? input.getFloat() * 32768.0 : input.getShort();
            }
            if (!Double.isFinite(sample)) throw new IOException("Invalid PCM sample");
            sample /= channels;
            // Each input frame has RATE units; one output frame uses sourceRate units.
            int left = RATE;
            while (left > 0) {
                int portion = Math.min(rate - weight, left);
                sum += sample * portion;
                weight += portion;
                left -= portion;
                if (weight == rate) {
                    if (count == MAX_SECONDS * RATE) throw new IOException("Choose a clip up to five minutes");
                    if (count == samples.length) {
                        samples = Arrays.copyOf(samples, Math.min(MAX_SECONDS * RATE, count * 2));
                    }
                    samples[count++] = (short) Math.round(Math.max(-32768, Math.min(32767, sum / rate)));
                    weight = 0;
                    sum = 0;
                }
            }
        }
    }
}
