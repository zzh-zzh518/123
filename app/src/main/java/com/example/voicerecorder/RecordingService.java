package com.example.voicerecorder;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.MediaRecorder;
import android.os.Binder;
import android.os.Build;
import android.os.Environment;
import android.os.IBinder;
import java.io.File;

/* JADX INFO: loaded from: classes3.dex */
public class RecordingService extends Service {
    private String audioFilePath;
    private final RecordingBinder binder = new RecordingBinder();
    private boolean isRecording;
    private MediaRecorder mediaRecorder;

    public class RecordingBinder extends Binder {
        public RecordingBinder() {
        }

        public RecordingService getService() {
            return RecordingService.this;
        }
    }

    public static final class RecordingResult {
        public final String audioFilePath;
        public final String errorMessage;
        public final boolean successful;

        RecordingResult(boolean successful, String audioFilePath, String errorMessage) {
            this.successful = successful;
            this.audioFilePath = audioFilePath;
            this.errorMessage = errorMessage;
        }
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return this.binder;
    }

    @Override // android.app.Service
    public void onDestroy() {
        super.onDestroy();
        forceStopRecordingSilently();
    }

    public boolean isRecording() {
        return this.isRecording;
    }

    public int getCurrentAmplitude() {
        if (!this.isRecording || this.mediaRecorder == null) {
            return 0;
        }
        try {
            return this.mediaRecorder.getMaxAmplitude();
        } catch (Exception e) {
            return 0;
        }
    }

    public RecordingResult startRecording() {
        if (this.isRecording) {
            return new RecordingResult(false, this.audioFilePath, "录音已在进行中");
        }
        try {
            releaseMediaRecorderSafely();
            File directory = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
            if (directory == null) {
                directory = new File(getFilesDir(), "VoiceRecorder");
            }
            if (!directory.exists() && !directory.mkdirs()) {
                return new RecordingResult(false, null, "无法创建录音目录");
            }
            String baseName = String.valueOf(System.currentTimeMillis());
            String highQualityPath = directory.getAbsolutePath() + "/" + baseName + ".m4a";
            String compatibilityPath = directory.getAbsolutePath() + "/" + baseName + ".amr";
            boolean started = tryStartHighQualityRecording(highQualityPath);
            if (!started) {
                started = tryStartCompatibilityRecording(compatibilityPath);
            }
            if (!started) {
                return new RecordingResult(false, null, "录音初始化失败");
            }
            this.isRecording = true;
            return new RecordingResult(true, this.audioFilePath, null);
        } catch (Exception e) {
            this.isRecording = false;
            releaseMediaRecorderSafely();
            String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return new RecordingResult(false, null, reason);
        }
    }

    public RecordingResult stopRecording() {
        if (!this.isRecording) {
            return new RecordingResult(false, this.audioFilePath, "未在录音");
        }
        boolean stopSuccessful = true;
        String reason = null;
        try {
            try {
                if (this.mediaRecorder != null) {
                    this.mediaRecorder.stop();
                }
            } catch (Exception e) {
                stopSuccessful = false;
                reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            if (!stopSuccessful) {
                return new RecordingResult(false, this.audioFilePath, reason);
            }
            return new RecordingResult(true, this.audioFilePath, null);
        } finally {
            releaseMediaRecorderSafely();
            this.isRecording = false;
        }
    }

    public void forceStopRecordingSilently() {
        if (this.mediaRecorder != null) {
            try {
                this.mediaRecorder.stop();
            } catch (RuntimeException e) {
                // stop() can throw if recorder never reached valid started state
            } finally {
                releaseMediaRecorderSafely();
            }
        }
        this.isRecording = false;
    }

    private void releaseMediaRecorderSafely() {
        if (this.mediaRecorder != null) {
            try {
                this.mediaRecorder.release();
            } catch (Exception e) {
            }
            this.mediaRecorder = null;
        }
    }

    private int[] audioSourcesForDevice() {
        if (Build.VERSION.SDK_INT >= 29) {
            return new int[]{6, 10, 7, 1};
        }
        return new int[]{6, 7, 1};
    }

    private boolean tryStartHighQualityRecording(String path) {
        for (int source : audioSourcesForDevice()) {
            if (tryHighQualityWithSource(path, source)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryHighQualityWithSource(String path, int audioSource) {
        try {
            releaseMediaRecorderSafely();
            this.mediaRecorder = createMediaRecorder();
            this.mediaRecorder.setAudioSource(audioSource);
            this.mediaRecorder.setOutputFormat(2);
            this.mediaRecorder.setAudioEncoder(3);
            this.mediaRecorder.setAudioSamplingRate(16000);
            this.mediaRecorder.setAudioEncodingBitRate(160000);
            this.mediaRecorder.setAudioChannels(1);
            this.mediaRecorder.setOutputFile(path);
            this.mediaRecorder.prepare();
            this.mediaRecorder.start();
            this.audioFilePath = path;
            return true;
        } catch (Exception e) {
            releaseMediaRecorderSafely();
            return false;
        }
    }

    private boolean tryStartCompatibilityRecording(String path) {
        for (int source : audioSourcesForDevice()) {
            if (tryCompatibilityWithSource(path, source)) {
                return true;
            }
        }
        return false;
    }

    private boolean tryCompatibilityWithSource(String path, int audioSource) {
        try {
            releaseMediaRecorderSafely();
            this.mediaRecorder = createMediaRecorder();
            this.mediaRecorder.setAudioSource(audioSource);
            this.mediaRecorder.setOutputFormat(3);
            this.mediaRecorder.setAudioEncoder(1);
            this.mediaRecorder.setOutputFile(path);
            this.mediaRecorder.prepare();
            this.mediaRecorder.start();
            this.audioFilePath = path;
            return true;
        } catch (Exception e) {
            releaseMediaRecorderSafely();
            return false;
        }
    }

    private MediaRecorder createMediaRecorder() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                return (MediaRecorder) MediaRecorder.class.getConstructor(Context.class).newInstance(this);
            }
            return (MediaRecorder) MediaRecorder.class.getConstructor(new Class[0]).newInstance(new Object[0]);
        } catch (Exception e) {
            throw new IllegalStateException("无法创建MediaRecorder实例", e);
        }
    }
}
