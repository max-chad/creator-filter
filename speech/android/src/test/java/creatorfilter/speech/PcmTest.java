// SPDX-License-Identifier: MIT
package creatorfilter.speech;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Offline checks with deliberately uneven buffer boundaries. Run with -ea. */
public final class PcmTest {
    public static void main(String[] args) throws IOException {
        for (int rate : new int[]{8000, 16000, 44100, 48000}) {
            Pcm audio = new Pcm();
            for (int offset = 0; offset < rate; offset += 997) {
                int n = Math.min(997, rate - offset);
                ByteBuffer input = ByteBuffer.allocate(n * 4).order(ByteOrder.LITTLE_ENDIAN);
                for (int i = 0; i < n; i++) input.putShort((short) 4000).putShort((short) -1000);
                input.flip();
                audio.append(input, 2000000 + offset * 1000000L / rate, rate, 2, false);
            }
            assert audio.count == Pcm.RATE;
            assert audio.offsetMs == 2000;
            for (int i = 0; i < audio.count; i++) assert audio.samples[i] == 1500;
        }
        Pcm audio = new Pcm();
        ByteBuffer floating = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        floating.putFloat(-1).putFloat(1);
        floating.flip();
        audio.append(floating, 0, 16000, 1, true);
        assert audio.count == 2;
        assert audio.samples[0] == Short.MIN_VALUE;
        assert audio.samples[1] == Short.MAX_VALUE;
        try {
            audio.append(ByteBuffer.allocate(2), 5000000, 16000, 1, false);
            throw new AssertionError("Discontinuous track accepted");
        } catch (IOException expected) { }
        try {
            audio.append(ByteBuffer.allocate(1), 0, 16000, 1, false);
            throw new AssertionError("Half sample accepted");
        } catch (IOException expected) { }

        ByteBuffer second = ByteBuffer.allocate(Pcm.RATE * 2);
        for (int extraSamples : new int[]{1, Pcm.RATE}) {
            Pcm clip = new Pcm();
            for (int i = 0; i < 300; i++) {
                second.clear();
                clip.append(second, i * 1_000_000L, Pcm.RATE, 1, false);
            }
            assert clip.count == 300 * Pcm.RATE;
            second.clear().limit(extraSamples * 2);
            try {
                clip.append(second, 300_000_000L, Pcm.RATE, 1, false);
                throw new AssertionError("Accepted " + extraSamples + " samples beyond five minutes");
            } catch (IOException expected) {
                assert clip.count == 300 * Pcm.RATE;
            }
        }
        System.out.println("PCM checks passed");
    }
}
