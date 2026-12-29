// SPDX-License-Identifier: MIT
package creatorfilter.speech;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Looper;

import creatorfilter.CreatorFilter;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Optional offline analysis of an explicit local selection. Run install and detect on a worker. */
public final class CreatorSpeech {
    private CreatorSpeech() {}

    private static final String ASR = "en-ru-uk.tzf";
    private static final String VAD = "silero_vad.onnx";
    private static final int ASR_BYTES = 38257705;
    private static final int VAD_BYTES = 2204103;

    public static boolean isAvailable() {
        return TinyAsr.available();
    }

    private static File models(Context context) {
        File parent = context.getNoBackupFilesDir();
        return parent == null ? null : new File(parent, "creator-speech-v10");
    }

    public static boolean isInstalled(Context context) {
        File dir = models(context);
        return dir != null && new File(dir, ASR).length() == ASR_BYTES
                && new File(dir, VAD).length() == VAD_BYTES;
    }

    /** Import only the published en-ru-uk.tzf.gz and silero_vad.onnx.gz files. */
    public static void install(Context context, Uri pack, Uri vad) throws IOException {
        requireWorker();
        checkSelection(pack);
        checkSelection(vad);
        File dir = models(context);
        if (dir == null) throw new IOException("Private storage unavailable");
        Files.createDirectories(dir.toPath());
        long deadline = deadline();
        unpack(context, vad, dir, VAD, VAD_BYTES, 1936861,
                "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13", deadline);
        unpack(context, pack, dir, ASR, ASR_BYTES, 33400935,
                "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53", deadline);
    }

    /** Returns suggestions only. A silent recording has no suggestions. */
    public static List<CreatorFilter.Segment> detect(Context context, Uri media, String language)
            throws IOException {
        requireWorker();
        checkSelection(media);
        if (!"en".equals(language) && !"ru".equals(language)) throw new IOException("Choose en or ru");
        if (!isAvailable() || !isInstalled(context)) throw new IOException("Speech model unavailable");
        long deadline = deadline();
        Pcm audio = AudioDecoder.decode(context, media, deadline);
        File dir = models(context);
        if (dir == null) throw new IOException("Private storage unavailable");
        checkTime(deadline);
        return TinyAsr.detect(new File(dir, ASR), new File(dir, VAD), language, audio, deadline);
    }

    private static void requireWorker() {
        if (Looper.getMainLooper() == Looper.myLooper()) throw new IllegalStateException("Use a worker thread");
    }

    private static void checkSelection(Uri uri) throws IOException {
        if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            throw new IOException("Choose a local file with the system picker");
        }
    }

    private static long deadline() {
        return System.nanoTime() + 120_000_000_000L;
    }

    static void checkTime(long deadline) throws IOException {
        if (Thread.currentThread().isInterrupted() || System.nanoTime() - deadline >= 0) {
            throw new InterruptedIOException("Speech operation cancelled or timed out");
        }
    }

    private static void unpack(Context context, Uri uri, File dir, String name, int expectedSize,
                               int compressedSize, String sha256, long deadline) throws IOException {
        File temp = File.createTempFile("import-", ".tmp", dir);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[32768];
            try (InputStream input = context.getContentResolver().openInputStream(uri);
                 OutputStream out = Files.newOutputStream(temp.toPath())) {
                if (input == null) throw new IOException("Cannot read model");
                int remaining = compressedSize;
                for (int n; (n = input.read(buffer)) != -1;) {
                    checkTime(deadline);
                    if (n > remaining) throw new IOException("Unexpected model size");
                    remaining -= n;
                    digest.update(buffer, 0, n);
                    out.write(buffer, 0, n);
                }
                if (remaining != 0) throw new IOException("Truncated model");
            }
            StringBuilder actual = new StringBuilder();
            for (byte b : digest.digest()) actual.append(Integer.toHexString((b & 255) + 256).substring(1));
            if (!sha256.contentEquals(actual)) throw new IOException("Unexpected model version");

            // Only verified bytes reach the decompressor. Preserve the previous file on failure.
            File plain = File.createTempFile("unpack-", ".tmp", dir);
            try {
                try (InputStream input = new GZIPInputStream(Files.newInputStream(temp.toPath()));
                     OutputStream out = Files.newOutputStream(plain.toPath())) {
                    for (int n; (n = input.read(buffer)) != -1;) {
                        checkTime(deadline);
                        out.write(buffer, 0, n);
                    }
                }
                if (plain.length() != expectedSize) throw new IOException("Invalid model length");
                Files.move(plain.toPath(), new File(dir, name).toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(plain.toPath());
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        } finally {
            Files.deleteIfExists(temp.toPath());
        }
    }
}
