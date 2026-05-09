package com.example.voicerecorder;

import com.baidu.aip.speech.AipSpeech;
import java.util.HashMap;
import org.json.JSONObject;

final class BaiduAipAsrClient {
    private BaiduAipAsrClient() {
    }

    static JSONObject asrWithSdk(String appId, String apiKey, String secretKey, byte[] audioData, String format, int rate, int devPid, String cuid) {
        if (audioData == null || audioData.length == 0) {
            return null;
        }
        String safeApp = appId == null ? "" : appId.trim();
        String safeKey = apiKey == null ? "" : apiKey.trim();
        String safeSecret = secretKey != null ? secretKey.trim() : "";
        if (safeApp.isEmpty() || safeKey.isEmpty() || safeSecret.isEmpty()) {
            return null;
        }
        String safeCuid = (cuid == null || cuid.trim().isEmpty()) ? "default-cuid" : cuid.trim();
        try {
            AipSpeech client = new AipSpeech(safeApp, safeKey, safeSecret);
            client.setConnectionTimeoutInMillis(6000);
            client.setSocketTimeoutInMillis(15000);
            HashMap<String, Object> options = new HashMap<>();
            options.put("dev_pid", Integer.valueOf(devPid));
            options.put("cuid", safeCuid);
            options.put("channel", 1);
            options.put("ptt", 0);
            Object res = client.asr(audioData, format, rate, options);
            return toOrgJsonObject(res);
        } catch (Throwable t) {
            t.printStackTrace();
            return null;
        }
    }

    private static JSONObject toOrgJsonObject(Object res) {
        if (res == null) {
            return null;
        }
        if (res instanceof JSONObject) {
            return (JSONObject) res;
        }
        try {
            return new JSONObject(String.valueOf(res));
        } catch (Exception e) {
            return null;
        }
    }
}
