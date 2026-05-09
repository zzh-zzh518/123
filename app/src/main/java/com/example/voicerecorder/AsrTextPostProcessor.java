package com.example.voicerecorder;

import com.hankcs.hanlp.HanLP;
import java.util.HashMap;
import java.util.Map;

/* JADX INFO: loaded from: classes3.dex */
final class AsrTextPostProcessor {
    private static final Map<String, String> DOMAIN_REPLACEMENTS = new HashMap<>();

    static {
        DOMAIN_REPLACEMENTS.put("原轴度", "椭圆度");
        DOMAIN_REPLACEMENTS.put("原锥度", "圆锥度");
        DOMAIN_REPLACEMENTS.put("外警", "外径");
        DOMAIN_REPLACEMENTS.put("歪警", "外径");
        DOMAIN_REPLACEMENTS.put("行度", "高度");
        DOMAIN_REPLACEMENTS.put("评行度", "平行度");
        DOMAIN_REPLACEMENTS.put("跳曲", "翘曲");
        DOMAIN_REPLACEMENTS.put("直垂差", "垂直差");
        DOMAIN_REPLACEMENTS.put("直锤差", "垂直差");
        DOMAIN_REPLACEMENTS.put("外圆头层", "外圆涂层");
        DOMAIN_REPLACEMENTS.put("端面头层", "端面涂层");
        DOMAIN_REPLACEMENTS.put("外源粗糙度", "外圆粗糙度");
        DOMAIN_REPLACEMENTS.put("外圆出糙度", "外圆粗糙度");
        DOMAIN_REPLACEMENTS.put("端面出糙度", "端面粗糙度");
        DOMAIN_REPLACEMENTS.put("觉缘性能", "绝缘性能");
        DOMAIN_REPLACEMENTS.put("绝绿性能", "绝缘性能");
        DOMAIN_REPLACEMENTS.put("绝源性能", "绝缘性能");
        DOMAIN_REPLACEMENTS.put("电溶", "电容");
    }

    private AsrTextPostProcessor() {
    }

    static String enhance(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        if (t.isEmpty()) {
            return t;
        }
        return applyDomain(normalizeWithHanlp(t));
    }

    private static String normalizeWithHanlp(String text) {
        try {
            return HanLP.convertToSimplifiedChinese(text);
        } catch (Throwable th) {
            return text;
        }
    }

    private static String applyDomain(String text) {
        String out = text;
        for (Map.Entry<String, String> e : DOMAIN_REPLACEMENTS.entrySet()) {
            if (out.contains(e.getKey())) {
                out = out.replace(e.getKey(), e.getValue());
            }
        }
        return out;
    }
}
