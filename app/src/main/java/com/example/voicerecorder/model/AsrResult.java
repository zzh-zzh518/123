package com.example.voicerecorder.model;

/** Result of offline speech recognition for {@link com.example.voicerecorder.MainActivity}. */
public final class AsrResult {

    public final boolean successful;
    public final String text;
    public final int errorCode;
    public final String errorMessage;

    public AsrResult(boolean successful, String text, int errorCode, String errorMessage) {
        this.successful = successful;
        this.text = text != null ? text : "";
        this.errorCode = errorCode;
        this.errorMessage = errorMessage != null ? errorMessage : "";
    }
}
