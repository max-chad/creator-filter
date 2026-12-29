// SPDX-License-Identifier: MIT
package creatorfilter.speech;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.io.IOException;
import java.nio.ByteBuffer;

/** Only the first audio track is decoded. The platform never receives a network URL. */
final class AudioDecoder {
    private AudioDecoder() {}

    static Pcm decode(Context context, Uri uri, long deadline) throws IOException {
        MediaExtractor extractor = new MediaExtractor();
        try (AssetFileDescriptor file = context.getContentResolver().openAssetFileDescriptor(uri, "r")) {
            if (file == null) throw new IOException("Cannot open media");
            extractor.setDataSource(file);
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat format = extractor.getTrackFormat(i);
                String mime = format.getString(MediaFormat.KEY_MIME);
                if (mime == null || !mime.startsWith("audio/")) continue;
                if (format.containsKey(MediaFormat.KEY_DURATION)
                        && format.getLong(MediaFormat.KEY_DURATION) > Pcm.MAX_SECONDS * 1000000L) {
                    throw new IOException("Choose a clip up to five minutes");
                }
                extractor.selectTrack(i);
                Pcm audio = new Pcm();
                if (MediaFormat.MIMETYPE_AUDIO_RAW.equals(mime)) {
                    ByteBuffer data = ByteBuffer.allocateDirect(256 * 1024);
                    while (true) {
                        CreatorSpeech.checkTime(deadline);
                        data.clear();
                        int n = extractor.readSampleData(data, 0);
                        if (n < 0) break;
                        data.position(0).limit(n);
                        append(audio, data, extractor.getSampleTime(), format);
                        extractor.advance();
                    }
                } else {
                    decodeTrack(extractor, format, mime, audio, deadline);
                }
                if (audio.count == 0) throw new IOException("Empty audio track");
                return audio;
            }
            throw new IOException("No audio track");
        } catch (IllegalStateException | IllegalArgumentException | SecurityException ex) {
            throw new IOException("Unable to decode the selected media", ex);
        } finally {
            extractor.release();
        }
    }

    private static void decodeTrack(MediaExtractor extractor, MediaFormat format, String mime,
                                    Pcm audio, long deadline) throws IOException {
        MediaCodec codec = MediaCodec.createDecoderByType(mime);
        try {
            codec.configure(format, null, null, 0);
            codec.start();
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean eof = false;
            while (true) {
                CreatorSpeech.checkTime(deadline);
                int in = eof ? -1 : codec.dequeueInputBuffer(10000);
                if (in >= 0) {
                    if ((extractor.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0
                            && extractor.getSampleTime() >= 0) {
                        throw new IOException("Encrypted media is unsupported");
                    }
                    ByteBuffer input = codec.getInputBuffer(in);
                    if (input == null) throw new IOException("Missing decoder input");
                    int size = extractor.readSampleData(input, 0);
                    eof = size < 0;
                    codec.queueInputBuffer(in, 0, Math.max(size, 0), eof ? 0 : extractor.getSampleTime(),
                            eof ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    if (!eof) extractor.advance();
                }
                int out = codec.dequeueOutputBuffer(info, 10000);
                if (out < 0) continue;
                if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    ByteBuffer data = codec.getOutputBuffer(out);
                    if (data == null) throw new IOException("Missing decoder output");
                    append(audio, data, info.presentationTimeUs, codec.getOutputFormat(out));
                }
                codec.releaseOutputBuffer(out, false);
                if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
            }
        } finally {
            codec.release();
        }
    }

    private static void append(Pcm audio, ByteBuffer bytes, long ptsUs, MediaFormat format) throws IOException {
        if (!format.containsKey(MediaFormat.KEY_SAMPLE_RATE) || !format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            throw new IOException("Incomplete audio format");
        }
        int encoding = format.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ? format.getInteger(MediaFormat.KEY_PCM_ENCODING) : AudioFormat.ENCODING_PCM_16BIT;
        if (encoding != AudioFormat.ENCODING_PCM_16BIT && encoding != AudioFormat.ENCODING_PCM_FLOAT) {
            throw new IOException("Unsupported PCM encoding");
        }
        audio.append(bytes, ptsUs, format.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT), encoding == AudioFormat.ENCODING_PCM_FLOAT);
    }
}
