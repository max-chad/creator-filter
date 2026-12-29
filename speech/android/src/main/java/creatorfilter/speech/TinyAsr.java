// SPDX-License-Identifier: MIT
package creatorfilter.speech;

import creatorfilter.CreatorFilter;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;

/** Bridge between a pinned TinyASR v10 library and the platform-independent detector. */
final class TinyAsr {
    private TinyAsr() {}

    static boolean available() {
        try {
            System.loadLibrary("creator_speech");
            return version() == 10;
        } catch (LinkageError unavailable) {
            return false;
        }
    }

    private static native int version();
    private static native void recognize(String asr, String vad, String language, short[] samples,
                                         int count, Consumer<byte[]> receiver) throws IOException;

    static List<CreatorFilter.Segment> detect(File asr, File vad, String language, Pcm audio, long deadline)
            throws IOException {
        List<byte[]> chunks = new ArrayList<>();
        try {
            recognize(asr.getPath(), vad.getPath(), language, audio.samples, audio.count, data -> {
                if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0) {
                    throw new CancellationException();
                }
                if (data != null) chunks.add(data);
            });
        } catch (CancellationException ex) {
            throw new InterruptedIOException("Speech operation cancelled or timed out");
        }
        List<CreatorFilter.Cue> cues = new ArrayList<>();
        try {
            for (byte[] chunk : chunks) {
                JSONArray words = new JSONArray(new String(chunk, StandardCharsets.UTF_8));
                StringBuilder phrase = new StringBuilder();
                long start = 0, end = 0;
                for (int i = 0; i < words.length(); i++) {
                    JSONObject word = words.getJSONObject(i);
                    String text = word.getString("text");
                    long from = audio.offsetMs + Math.round(1000 * word.getDouble("start"));
                    if (phrase.length() > 0 && from - end > 1000) {
                        cues.add(new CreatorFilter.Cue(start, end, phrase.toString()));
                        phrase.setLength(0);
                    }
                    if (phrase.length() == 0) start = from;
                    else if (!word.optBoolean("join")) phrase.append(' ');
                    phrase.append(text);
                    end = audio.offsetMs + Math.round(1000 * word.getDouble("end"));
                    if (i == words.length() - 1 || text.endsWith(".") || text.endsWith("!") || text.endsWith("?")) {
                        if (end > start) cues.add(new CreatorFilter.Cue(start, end, phrase.toString()));
                        phrase.setLength(0);
                    }
                }
            }
            return CreatorFilter.segments(cues);
        } catch (JSONException | IllegalArgumentException badOutput) {
            throw new IOException("Invalid speech timestamps");
        }
    }
}
