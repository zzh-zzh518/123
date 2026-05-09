package com.example.voicerecorder;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Decodes recorded {@code .m4a} / {@code .amr} (from {@link RecordingService}) to little-endian
 * 16-bit PCM mono at 16&nbsp;kHz for Vosk, matching the shipped APK pipeline.
 */
public final class Pcm16kAsrEnhancer {

    private Pcm16kAsrEnhancer() {
    }

    /**
     * @return PCM S16LE mono 16&nbsp;kHz (even length), or empty array if decoder produced no samples
     */
    public static byte[] decodeToPcm16kMono(String audioPath) throws IOException {
        if (audioPath == null || audioPath.isEmpty()) {
            throw new IOException("音频路径为空");
        }
        File f = new File(audioPath);
        if (!f.isFile()) {
            throw new IOException("音频文件不存在");
        }

        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(audioPath);
            int track = selectAudioTrack(extractor);
            if (track < 0) {
                throw new IOException("无音频轨");
            }
            extractor.selectTrack(track);
            MediaFormat inputFormat = extractor.getTrackFormat(track);
            String mime = inputFormat.getString(MediaFormat.KEY_MIME);
            if (mime == null) {
                throw new IOException("未知 MIME");
            }

            MediaCodec codec = MediaCodec.createDecoderByType(mime);
            codec.configure(inputFormat, null, null, 0);
            codec.start();

            try {
                return decodeAllToPcm16Mono(codec, extractor);
            } finally {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                codec.release();
            }
        } finally {
            extractor.release();
        }
    }

    private static int selectAudioTrack(MediaExtractor extractor) {
        int n = extractor.getTrackCount();
        for (int i = 0; i < n; i++) {
            MediaFormat fmt = extractor.getTrackFormat(i);
            String mime = fmt.getString(MediaFormat.KEY_MIME);
            if (mime != null && mime.startsWith("audio/")) {
                return i;
            }
        }
        return -1;
    }

    private static byte[] decodeAllToPcm16Mono(MediaCodec codec, MediaExtractor extractor)
            throws IOException {
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        ByteArrayOutputStreamLittleEndian out = new ByteArrayOutputStreamLittleEndian(1 << 18);

        int sampleRate = 16000;
        int channels = 1;
        boolean formatKnown = false;

        final long timeoutUs = 10_000L;
        boolean inputEos = false;
        boolean outputEos = false;

        while (!outputEos) {
            if (!inputEos) {
                int inIdx = codec.dequeueInputBuffer(timeoutUs);
                if (inIdx >= 0) {
                    ByteBuffer buf = codec.getInputBuffer(inIdx);
                    if (buf != null) {
                        buf.clear();
                        int sampleSize = extractor.readSampleData(buf, 0);
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputEos = true;
                        } else {
                            long pts = extractor.getSampleTime();
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0);
                            extractor.advance();
                        }
                    }
                }
            }

            int outIdx = codec.dequeueOutputBuffer(info, timeoutUs);
            if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                continue;
            }
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                MediaFormat fmt = codec.getOutputFormat();
                if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                }
                if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                }
                formatKnown = true;
                continue;
            }
            if (outIdx < 0) {
                continue;
            }

            ByteBuffer ob = codec.getOutputBuffer(outIdx);
            if (ob != null && info.size > 0) {
                ob.position(info.offset);
                ob.limit(info.offset + info.size);
                if (!formatKnown) {
                    MediaFormat fmt = codec.getOutputFormat();
                    if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    }
                    if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    }
                    formatKnown = true;
                }
                appendPcmAsMono16Le(out, ob, channels);
            }
            boolean eos = (info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0;
            codec.releaseOutputBuffer(outIdx, false);
            if (eos) {
                outputEos = true;
            }
        }

        byte[] raw = out.toByteArray();
        if (raw.length == 0) {
            return raw;
        }
        short[] samples = bytesToShorts(raw);
        samples = resampleIfNeeded(samples, sampleRate, 16000);
        return shortsToBytes(samples);
    }

    private static void appendPcmAsMono16Le(ByteArrayOutputStreamLittleEndian out, ByteBuffer buffer,
            int channelCount) {
        ByteBuffer dup = buffer.duplicate();
        dup.order(ByteOrder.LITTLE_ENDIAN);
        int bytesPerFrame = 2 * Math.max(1, channelCount);
        int remaining = dup.remaining();
        if (remaining < bytesPerFrame) {
            return;
        }
        int frames = remaining / bytesPerFrame;
        byte[] tmp = new byte[frames * 2];
        int t = 0;
        for (int i = 0; i < frames; i++) {
            long sum = 0;
            for (int ch = 0; ch < channelCount; ch++) {
                sum += dup.getShort();
            }
            short mix = (short) (sum / channelCount);
            tmp[t++] = (byte) (mix & 0xFF);
            tmp[t++] = (byte) ((mix >> 8) & 0xFF);
        }
        out.write(tmp, 0, tmp.length);
    }

    private static short[] bytesToShorts(byte[] pcm) {
        int n = pcm.length / 2;
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            s[i] = (short) ((pcm[i * 2] & 0xFF) | ((pcm[i * 2 + 1] & 0xFF) << 8));
        }
        return s;
    }

    private static byte[] shortsToBytes(short[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            out[i * 2] = (byte) (s[i] & 0xFF);
            out[i * 2 + 1] = (byte) ((s[i] >> 8) & 0xFF);
        }
        return out;
    }

    /** Linear interpolation to target rate (mono). */
    private static short[] resampleIfNeeded(short[] input, int fromHz, int toHz) {
        if (fromHz == toHz || input.length == 0) {
            return input;
        }
        double ratio = (double) toHz / (double) fromHz;
        int outLen = Math.max(1, (int) Math.round(input.length * ratio));
        short[] out = new short[outLen];
        for (int i = 0; i < outLen; i++) {
            double srcPos = i / ratio;
            int i0 = (int) Math.floor(srcPos);
            int i1 = Math.min(i0 + 1, input.length - 1);
            double frac = srcPos - i0;
            double v = input[i0] * (1d - frac) + input[i1] * frac;
            out[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v)));
        }
        return out;
    }

    /** Growable byte buffer without java.io.ByteArrayOutputStream import overlap. */
    private static final class ByteArrayOutputStreamLittleEndian {
        private byte[] buf;
        private int size;

        ByteArrayOutputStreamLittleEndian(int cap) {
            buf = new byte[cap];
        }

        void write(byte[] b, int off, int len) {
            ensure(size + len);
            System.arraycopy(b, off, buf, size, len);
            size += len;
        }

        private void ensure(int min) {
            if (min <= buf.length) {
                return;
            }
            int n = buf.length;
            while (n < min) {
                n = n < (1 << 22) ? n << 1 : min + (1 << 20);
            }
            byte[] nb = new byte[n];
            System.arraycopy(buf, 0, nb, 0, size);
            buf = nb;
        }

        byte[] toByteArray() {
            byte[] r = new byte[size];
            System.arraycopy(buf, 0, r, 0, size);
            return r;
        }
    }
}
