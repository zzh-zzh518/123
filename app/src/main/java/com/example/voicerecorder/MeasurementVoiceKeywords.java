package com.example.voicerecorder;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Measurement field keywords for splitting ASR tails and clause boundaries.
 * Terms are matched with {@link String#indexOf}; longer phrases are checked first where order matters.
 */
public final class MeasurementVoiceKeywords {

    private static final String[] RAW_MEASUREMENT_TERMS = {
            "外圆粗糙度", "端面粗糙度", "断面粗糙度",
            "外圆涂层", "端面涂层",
            "椭圆度", "圆锥度", "绝缘性能",
            "平行度", "垂直差",
            "外径", "高度", "翘曲", "电容", "外观",
            "椭圆", "圆锥",
            "外圆涂", "端面涂", "涂层",
            "外圆", "端面", "断面",
            "绝缘",
    };

    /** Longest-first copy for scanning (defensive; {@link #indexOf} still finds earliest match per term). */
    private static final String[] TERMS_LONGEST_FIRST;

    static {
        TERMS_LONGEST_FIRST = RAW_MEASUREMENT_TERMS.clone();
        Arrays.sort(TERMS_LONGEST_FIRST, Comparator.comparingInt(String::length).reversed());
    }

    /**
     * If a hallucinated-zero gate sees any of these substrings, the utterance is treated as semantic,
     * not pure noise (aligned with measurement vocabulary in {@link MainActivity}).
     */
    public static final String[] CLAUSE_BOUNDARY_TERMS = TERMS_LONGEST_FIRST;

    private MeasurementVoiceKeywords() {
    }

    /** Truncate {@code tail} before the earliest occurrence of another measurement keyword. */
    public static String cutTailBeforeNextMeasurementTerm(String tail) {
        if (tail == null || tail.isEmpty()) {
            return tail;
        }
        int cut = tail.length();
        for (String kw : TERMS_LONGEST_FIRST) {
            int p = tail.indexOf(kw);
            if (p >= 0 && p < cut) {
                cut = p;
            }
        }
        if (cut >= tail.length()) {
            return tail;
        }
        return tail.substring(0, cut);
    }

    /**
     * Index in {@code text} immediately after the last measurement keyword that ends on or before
     * {@code endExclusive} (start of the current keyword).
     */
    public static int endAfterLastClauseBoundaryBefore(String text, int endExclusive) {
        if (text == null || endExclusive <= 0) {
            return 0;
        }
        int limit = Math.min(endExclusive, text.length());
        int bestEnd = 0;
        for (String kw : TERMS_LONGEST_FIRST) {
            int from = 0;
            while (from < limit) {
                int p = text.indexOf(kw, from);
                if (p < 0) {
                    break;
                }
                int end = p + kw.length();
                if (end <= endExclusive && end > bestEnd) {
                    bestEnd = end;
                }
                from = p + 1;
            }
        }
        return bestEnd;
    }
}
