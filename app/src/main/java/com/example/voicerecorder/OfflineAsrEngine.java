package com.example.voicerecorder;

import android.content.Context;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Offline ASR：从 assets {@code vosk-model} 解压模型，将录音解码为 16k PCM 后送入 Vosk（与 release APK 行为对齐）。
 */
public class OfflineAsrEngine {

    public static final int ERROR_MODEL_NOT_FOUND = 1;
    public static final int ERROR_INIT = 2;
    public static final int ERROR_EMPTY_RESULT = 3;
    public static final int ERROR_DECODE = 4;
    public static final int ERROR_RUNTIME = 5;

    /** 与 APK dex 中命名一致，供调参对照 */
    static final int MIN_PCM_BYTES_FOR_RECOGNIZER = 3200;
    private static final int VOSK_FEED_CHUNK_BYTES = 4096;

    private static final String ASSET_MODEL_DIR = "vosk-model";
    private static final String MODEL_CACHE_SUBDIR = "vosk-model-cache";

    private final Context appContext;
    private final AtomicReference<Model> modelRef = new AtomicReference<>();

    public OfflineAsrEngine(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public boolean isModelAvailable() {
        try {
            String[] names = appContext.getAssets().list(ASSET_MODEL_DIR);
            return names != null && names.length > 0;
        } catch (IOException e) {
            return false;
        }
    }

    public void warmUp() {
        try {
            loadModelLocked();
        } catch (Throwable ignored) {
        }
    }

    /**
     * @param useGrammarConstrainedPath 为 true 时若存在 {@code assets/vosk-grammar.json} 则启用语法约束识别
     */
    public Result recognizeFile(String audioPath, boolean useGrammarConstrainedPath) {
        if (audioPath == null || audioPath.isEmpty()) {
            return new Result(false, "", ERROR_RUNTIME, "音频路径为空");
        }
        Model model = loadModelLocked();
        if (model == null) {
            if (!isModelAvailable()) {
                return new Result(false, "", ERROR_MODEL_NOT_FOUND, "离线模型未放入 assets/vosk-model");
            }
            return new Result(false, "", ERROR_INIT, "离线模型加载失败");
        }

        byte[] pcm;
        try {
            pcm = Pcm16kAsrEnhancer.decodeToPcm16kMono(audioPath);
        } catch (Throwable e) {
            String msg = e.getMessage();
            return new Result(false, "", ERROR_DECODE, msg != null ? msg : "音频解码失败");
        }
        if (pcm.length < MIN_PCM_BYTES_FOR_RECOGNIZER) {
            return new Result(false, "", ERROR_EMPTY_RESULT, "有效音频过短");
        }

        Recognizer recognizer = null;
        try {
            recognizer = createRecognizer(model, useGrammarConstrainedPath);
            applyRecognizerDecodeOptions(recognizer);

            int offset = 0;
            while (offset < pcm.length) {
                int len = Math.min(VOSK_FEED_CHUNK_BYTES, pcm.length - offset);
                byte[] chunk = Arrays.copyOfRange(pcm, offset, offset + len);
                recognizer.acceptWaveForm(chunk, chunk.length);
                offset += len;
            }

            String json = recognizer.getFinalResult();
            String text = parseFinalText(json);
            if (text.isEmpty()) {
                return new Result(false, "", ERROR_EMPTY_RESULT, "识别结果为空");
            }
            return new Result(true, text, 0, "");
        } catch (Throwable e) {
            String msg = e.getMessage();
            return new Result(false, "", ERROR_RUNTIME, msg != null ? msg : "识别异常");
        } finally {
            if (recognizer != null) {
                try {
                    recognizer.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private Recognizer createRecognizer(Model model, boolean grammarConstrained) throws IOException {
        if (grammarConstrained) {
            String grammar = readAssetUtf8IfPresent("vosk-grammar.json");
            if (grammar != null && !grammar.trim().isEmpty()) {
                return new Recognizer(model, 16000f, grammar);
            }
        }
        return new Recognizer(model, 16000f);
    }

    private static void applyRecognizerDecodeOptions(Recognizer recognizer) {
        try {
            recognizer.setWords(false);
            recognizer.setPartialWords(false);
        } catch (Throwable ignored) {
        }
    }

    private String readAssetUtf8IfPresent(String name) {
        try (InputStream in = appContext.getAssets().open(name)) {
            byte[] buf = readAll(in);
            return new String(buf, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        byte[] buf = new byte[8192];
        int n;
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private Model loadModelLocked() {
        Model m = modelRef.get();
        if (m != null) {
            return m;
        }
        synchronized (this) {
            m = modelRef.get();
            if (m != null) {
                return m;
            }
            if (!isModelAvailable()) {
                return null;
            }
            try {
                File cache = new File(appContext.getFilesDir(), MODEL_CACHE_SUBDIR);
                if (!modelLooksValid(cache)) {
                    deleteRecursiveQuietly(cache);
                    copyAssetDir(appContext, ASSET_MODEL_DIR, cache);
                }
                File modelRoot = findConfRoot(cache);
                Model loaded = new Model(modelRoot.getAbsolutePath());
                modelRef.set(loaded);
                return loaded;
            } catch (Throwable e) {
                return null;
            }
        }
    }

    private static boolean modelLooksValid(File dir) {
        File root = findConfRoot(dir);
        return root.isDirectory() && new File(root, "conf").isDirectory();
    }

    /** 支持 assets 下直接 conf/ 或官方 zip 多一层子目录 */
    private static File findConfRoot(File start) {
        if (start == null || !start.exists()) {
            return start;
        }
        if (new File(start, "conf").isDirectory()) {
            return start;
        }
        File[] kids = start.listFiles();
        if (kids == null) {
            return start;
        }
        for (File k : kids) {
            if (k.isDirectory()) {
                File nested = findConfRoot(k);
                if (new File(nested, "conf").isDirectory()) {
                    return nested;
                }
            }
        }
        return start;
    }

    private static void deleteRecursiveQuietly(File f) {
        if (f == null || !f.exists()) {
            return;
        }
        if (f.isDirectory()) {
            File[] ch = f.listFiles();
            if (ch != null) {
                for (File c : ch) {
                    deleteRecursiveQuietly(c);
                }
            }
        }
        // noinspection ResultOfMethodCallIgnored
        f.delete();
    }

    private static void copyAssetDir(Context ctx, String assetPath, File destDir) throws IOException {
        String[] names = ctx.getAssets().list(assetPath);
        if (names == null) {
            return;
        }
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw new IOException("无法创建目录: " + destDir);
        }
        for (String name : names) {
            String childAsset = assetPath + "/" + name;
            String[] sub = ctx.getAssets().list(childAsset);
            File out = new File(destDir, name);
            if (sub != null && sub.length > 0) {
                copyAssetDir(ctx, childAsset, out);
            } else {
                try (InputStream in = ctx.getAssets().open(childAsset);
                     OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                    }
                }
            }
        }
    }

    private static String parseFinalText(String json) {
        if (json == null || json.isEmpty()) {
            return "";
        }
        try {
            JSONObject o = new JSONObject(json);
            return o.optString("text", "").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static final class Result {
        public final boolean successful;
        public final String text;
        public final int errorCode;
        public final String errorMessage;

        public Result(boolean successful, String text, int errorCode, String errorMessage) {
            this.successful = successful;
            this.text = text != null ? text : "";
            this.errorCode = errorCode;
            this.errorMessage = errorMessage != null ? errorMessage : "";
        }
    }
}
