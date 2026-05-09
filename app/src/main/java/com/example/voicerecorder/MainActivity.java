package com.example.voicerecorder;

import com.example.voicerecorder.model.AsrResult;
import com.example.voicerecorder.model.MeasurementData;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.Environment;
import android.provider.Settings;
import android.graphics.Color;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    // 实时监听模式：语音活动检测（VAD）触发片段录制与提交识别
    /**
     * 判停：上次检测到语音能量后需连续静音达此时长再 stop（直接影响「说完多久出字」）。
     * 由 {@link #currentSpeechEndSilenceMs} 动态调节：识别成功略缩短、失败略延长。
     */
    /**
     * 说完后的静音尾：过短易在连续口述时「句间换气」被误切句；略抬高换稳定断句。
     * 长句开始后 {@link #SPEECH_END_SILENCE_HANGOVER_EXTRA_MS} 再追加拖尾，减轻中途卡顿断句。
     */
    /**
     * 判停静音尾：压低可显著缩短「说完→stop→识别」体感延迟。
     * 目标：在安静环境下整条链路尽力逼近约 **1s**（判停 + AAC 解码 + Vosk + HanLP；嘈杂或长句仍更长）。
     * 换气误切风险略升：识别成功会通过 {@link #SPEECH_END_SILENCE_ADJUST_DOWN_MS} 自适应拉回。
     */
    private static final long SPEECH_END_SILENCE_BASE_MS = 115L;
    private static final long MIN_SPEECH_END_SILENCE_MS = 96L;
    private static final long MAX_SPEECH_END_SILENCE_MS = 335L;
    /** 已持续开口超过 {@link #SPEECH_LONG_UTTERANCE_MS} 后，在自适应静音上追加的拖尾（抗口语短停顿）。 */
    private static final long SPEECH_END_SILENCE_HANGOVER_EXTRA_MS = 38L;
    private static final long SPEECH_LONG_UTTERANCE_MS = 1180L;
    /** 识别成功：略缩短静音尾，加快下一轮起录。 */
    private static final long SPEECH_END_SILENCE_ADJUST_DOWN_MS = 34L;
    /** 识别失败：略延长尾音，避免连续失败仍维持极低延迟导致截词。 */
    private static final long SPEECH_END_SILENCE_ADJUST_UP_MS = 22L;
    /** VAD 采样周期：与后台 enhance 配合，略加密采样以更快判停、缩短端到端延迟。 */
    /** 判停灵敏度优先：略加密采样以更快检测到句末静音（约 ±8ms 量级粒度）。 */
    private static final long SPEECH_MONITOR_INTERVAL_MS = 8L;
    /**
     * 固定下限；实际起判阈值取 max(本值, 估计噪声底 + {@link #VAD_ABOVE_NOISE_MARGIN})。
     * CIMO 设备麦克风增益偏小时若过高会导致永远不触发「有声」，后续离线识别被跳过。
     */
    private static final int SPEECH_AMPLITUDE_THRESHOLD = 395;
    /** CIMO：再压低一档，减轻轻声起音未判「有声」→整段未送识别。 */
    private static final int SPEECH_AMPLITUDE_THRESHOLD_CIMO = 215;
    /** 连续有声帧数；1 配合 {@link #SPEECH_MONITOR_INTERVAL_MS} 可最快判「开始说话」，嘈杂现场可改 2。 */
    private static final int SPEECH_START_CONSECUTIVE_FRAMES = 1;
    /** 略提高权重，让能量爬升更快跟上弱声起音。 */
    private static final float VAD_LEVEL_EMA_ALPHA = 0.58f;
    /**
     * 仅当原始幅度低于本值时才更新噪声底，避免中等偏弱人声在起判前被当成「环境噪声」抬高门限。
     * 与 {@link RecordingService#getCurrentAmplitude()} 0~32767 量纲一致。
     */
    private static final int VAD_NOISE_SAMPLE_RAW_CAP = 600;
    /** 较慢更新噪声底，环境偶发杂音不易把门限顶高。 */
    /** 略减慢噪声底跟踪，避免轻声起音被当成「背景」抬高门限。 */
    private static final float VAD_NOISE_FLOOR_LEARN_RATE = 0.038f;
    /** 动态阈值相对噪声底的裕量；略减小以便小声越门。 */
    private static final int VAD_ABOVE_NOISE_MARGIN = 150;
    /** 预监听略延长，给用户小声起说更多时间。 */
    /** 小声起说「负…」需要更长安静等待窗口，避免未起浪就 stop。 */
    private static final long PRE_SPEECH_TIMEOUT_MS = 5000L;
    /** 单段最长录音：過短易切碎长句；过长拖慢反馈。 */
    private static final long MAX_SPEECH_SEGMENT_MS = 12000L;
    /** stop 后略延迟再开下一轮；压低换更快连贯口述（仍留极小缓冲避免竞态）。 */
    /**
     * 连续监听：stop 后多久再起录。0 表示下一帧消息队列立即启动（无固定毫秒冷却），便于连读指令。
     */
    private static final long NEXT_ROUND_DELAY_MS = 0L;
    /** VAD 未判「有声」时，若录音文件仍大于此字节则仍尝试离线识别（避免小声/机型增益导致永远不识别） */
    /** 略降：短促小声片段也可能含「负几」，仍尝试离线解码。 */
    private static final int MIN_AUDIO_BYTES_TO_RETRY_ASR_WITHOUT_VAD = 1408;
    /** 启动画面全屏遮罩停留时长（资源 bg_splash） */
    private static final long SPLASH_DISPLAY_MS = 1300L;

    private ScrollView mainFormScrollView;
    private Button exportButton;
    private Button cancelUploadButton;
    private Button continueUploadButton;
    private TextView finalConclusionTextView;
    private EditText inputOuterDiameter1;
    private EditText inputOuterDiameter2;
    private EditText inputOuterDiameter3;
    private EditText inputOuterDiameter4;
    private EditText inputEllipticity;
    private EditText inputConicity;
    private EditText inputHeight1;
    private EditText inputHeight2;
    private EditText inputParallelism;
    private EditText inputWarpage;
    private EditText inputVerticalDifference;
    private EditText inputOuterCoating;
    private EditText inputEndCoating;
    private EditText inputOuterRoughness;
    private EditText inputEndRoughness;
    private RadioGroup insulationRadioGroup;
    private RadioButton radioInsulationGt;
    private RadioButton radioInsulationEq;
    private RadioButton radioInsulationLt;
    private EditText inputCapacitance;
    private RadioGroup appearanceRadioGroup;
    private RadioButton radioAppearancePass;
    private RadioButton radioAppearanceFail;
    private TextView resultOuterDiameter;
    private TextView resultEllipticity;
    private TextView resultConicity;
    private TextView resultHeight;
    private TextView resultParallelism;
    private TextView resultWarpage;
    private TextView resultVerticalDifference;
    private TextView resultOuterCoating;
    private TextView resultEndCoating;
    private TextView resultOuterRoughness;
    private TextView resultEndRoughness;
    private TextView resultInsulation;
    private TextView resultCapacitance;
    private TextView resultAppearance;

    private ViewGroup formTableBody;
    /** 承载检验表主卡片；CIMO 下在代码中设 weight 以配合表内行高分摊 */
    private View formMainPanel;
    private View formMainCard;
    private View btnFormChunkPrev;
    private View btnFormChunkNext;
    private int cimoFormPageIndex;
    /** 语音识别与系统/无障碍对「下一页」「上一页」按钮的重复触发常在百毫秒内叠加，按方向防抖避免连跳两页。 */
    private long lastCimoFormChunkNextMs;
    private long lastCimoFormChunkPrevMs;
    private static final long CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS = 220L;
    private static final float CIMO_COL_WEIGHT_LABEL = 1.15f;
    private static final float CIMO_COL_WEIGHT_DATA = 1.55f;
    private static final float CIMO_COL_WEIGHT_RESULT = 0.75f;
    private View formAppearanceSection;
    /** 外观行（与 {@link #formTableBody} 内数据行并列，用于当前行高亮） */
    private View formAppearanceDataRow;

    /** CIMO：用户最后手指点过的表内 {@link EditText}，在焦点被系统/壳层抢走后仍作为数字输入目标。 */
    private EditText cimoLastTouchedDataField;
    private long cimoLastDataFieldTouchTimeMs;
    /**
     * CIMO：在时刻之前允许软键盘保持显示，用于「继续导出」等显式操作后的短暂窗口，避免与 {@link #cimoSuppressImeIfFocusWithoutPermission} 冲突。
     */
    private long cimoAllowVisibleSoftInputUntilMs;

    private final View.OnKeyListener cimoDataFieldKeyListener = new View.OnKeyListener() {
        @Override
        public boolean onKey(View v, int keyCode, KeyEvent event) {
            if (!BuildConfig.CIMO_DEVICE) {
                return false;
            }
            if (!(v instanceof EditText)) {
                return false;
            }
            EditText et = (EditText) v;
            if (!isMeasurementDataEditText(et)) {
                return false;
            }
            return cimoConsumeKeyEventAsDataEntry(et, event);
        }
    };

    private final View.OnTouchListener cimoDataFieldTouchListener = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent event) {
            if (!BuildConfig.CIMO_DEVICE) {
                return false;
            }
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && v instanceof EditText) {
                cimoLastTouchedDataField = (EditText) v;
                cimoLastDataFieldTouchTimeMs = System.currentTimeMillis();
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                v.performClick();
            }
            return false;
        }
    };

    /**
     * CIMO 每页固定两项（与检验表数据行顺序一致：0 外径 … 12 电容）。
     * 末页仅表格内显示电容一行，「外观」在 {@link #formAppearanceSection}。
     * 第二列为 -1 表示该页表格内仅第一项。
     */
    private static final int[][] CIMO_FORM_PAGE_ROWS = {
            {0, 1},
            {2, 3},
            {4, 5},
            {6, 7},
            {8, 9},
            {10, 11},
            {12, -1},
    };

    // 语音识别相关
    private boolean isRecording = false;
    private RecordingService recordingService;
    private boolean isServiceBound = false;
    private boolean pendingAutoStartRecording = false;
    private boolean autoStartAttempted = false;
    private boolean continuousRecognitionEnabled = false;
    private int currentInputIndex = 0;
    private long currentSpeechEndSilenceMs = SPEECH_END_SILENCE_BASE_MS;
    private long currentRecordingStartMs = 0L;
    private long lastSpeechDetectedMs = 0L;
    private int speechStartHitCount = 0;
    private boolean speechDetectedInCurrentRecording = false;
    /** MediaRecorder.getMaxAmplitude() 的指数平滑，减弱冲击噪声。 */
    private float vadLevelEma;
    /** 环境噪声幅度估计（仅在未进入语音段时更新）。 */
    private float vadNoiseFloor;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private View splashOverlay;
    private final Runnable dismissSplashRunnable = () -> {
        if (splashOverlay != null) {
            splashOverlay.setVisibility(View.GONE);
        }
    };

    private final ActivityResultLauncher<String> requestRecordAudioLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    Toast.makeText(MainActivity.this, "录音权限已授予", Toast.LENGTH_SHORT).show();
                    if (!isRecording) {
                        showVoiceStatusToast("分项录入模式");
                    }
                    // 须在权限授予后启动：onCreate 里常在对话框尚未点「允许」时就调用过 requestAutoStartRecording，
                    // 若此前错误地标记 autoStartAttempted，会导致永远不自动监听（见 requestAutoStartRecording）。
                    requestAutoStartRecording();
                } else {
                    pendingAutoStartRecording = false;
                    Toast.makeText(MainActivity.this, "录音权限被拒绝，录音功能不可用", Toast.LENGTH_LONG).show();
                    showVoiceStatusToast("请授予录音权限");
                    if (!ActivityCompat.shouldShowRequestPermissionRationale(MainActivity.this,
                            Manifest.permission.RECORD_AUDIO)) {
                        showPermissionSettingsDialog();
                    }
                }
            });
    private OfflineAsrEngine offlineAsrEngine;
    /** 已向用户提示离线模型缺失，避免 onCreate 与识别链路重复弹出相同 Toast */
    private boolean notifiedOfflineModelMissing;
    /** 专用线程名 + 略提高优先级，缩短解码与 HanLP 后处理排队延迟（仍单线程避免并发乱序）。 */
    private final ExecutorService recognitionExecutor = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "voice-asr-pipeline");
            t.setPriority(Thread.NORM_PRIORITY + 1);
            return t;
        }
    });
    private final Object recognitionLock = new Object();
    private boolean recognitionInProgress = false;
    /** 连续多段语音 FIFO；旧逻辑仅保留最新路径会导致中间句永久丢失。 */
    private final ArrayDeque<String> pendingRecognitionSegments = new ArrayDeque<>();
    private static final int MAX_PENDING_ASR_SEGMENTS = 8;
    private long recognitionSessionId = 1L;
    /** 当前录音段内首次判「有声」的时间，用于长句拖尾断句。 */
    private long vadSegmentFirstSpeechMs;
    /** 本段录音仅提示一次「识别中…」，避免 Toast 与多余 post 堆积造成卡顿。 */
    private boolean voiceListeningHintShownThisSegment;
    private final Runnable refreshTableDebouncedRunnable = new Runnable() {
        @Override
        public void run() {
            refreshTableResultViews();
        }
    };
    private static final long REFRESH_TABLE_DEBOUNCE_MS = 20L;
    private final Runnable autoStopRunnable = new Runnable() {
        @Override
        public void run() {
            if (!continuousRecognitionEnabled || !isRecording) {
                return;
            }
            if (!isServiceBound || recordingService == null) {
                mainHandler.postDelayed(this, SPEECH_MONITOR_INTERVAL_MS);
                return;
            }

            int rawAmplitude = recordingService.getCurrentAmplitude();
            long now = System.currentTimeMillis();
            vadLevelEma = VAD_LEVEL_EMA_ALPHA * rawAmplitude + (1f - VAD_LEVEL_EMA_ALPHA) * vadLevelEma;
            if (!speechDetectedInCurrentRecording && rawAmplitude < VAD_NOISE_SAMPLE_RAW_CAP) {
                vadNoiseFloor = (1f - VAD_NOISE_FLOOR_LEARN_RATE) * vadNoiseFloor
                        + VAD_NOISE_FLOOR_LEARN_RATE * rawAmplitude;
            }
            int dynamicThreshold = Math.max(
                    vadFloorFixedMinimum(),
                    (int) (vadNoiseFloor + VAD_ABOVE_NOISE_MARGIN));
            boolean voiceFrame = vadLevelEma >= dynamicThreshold;
            if (voiceFrame) {
                speechStartHitCount++;
                lastSpeechDetectedMs = now;
                if (!speechDetectedInCurrentRecording
                        && speechStartHitCount >= SPEECH_START_CONSECUTIVE_FRAMES) {
                    speechDetectedInCurrentRecording = true;
                    if (vadSegmentFirstSpeechMs == 0L) {
                        vadSegmentFirstSpeechMs = now;
                    }
                    if (!voiceListeningHintShownThisSegment) {
                        voiceListeningHintShownThisSegment = true;
                        showVoiceStatusToast("识别中…");
                    }
                }
            } else if (!speechDetectedInCurrentRecording) {
                speechStartHitCount = 0;
            }

            if (speechDetectedInCurrentRecording) {
                long endSilenceNeeded = currentSpeechEndSilenceMs;
                if (vadSegmentFirstSpeechMs > 0L && now - vadSegmentFirstSpeechMs >= SPEECH_LONG_UTTERANCE_MS) {
                    endSilenceNeeded = Math.min(MAX_SPEECH_END_SILENCE_MS,
                            currentSpeechEndSilenceMs + SPEECH_END_SILENCE_HANGOVER_EXTRA_MS);
                }
                if (now - lastSpeechDetectedMs >= endSilenceNeeded
                        || now - currentRecordingStartMs >= MAX_SPEECH_SEGMENT_MS) {
                    stopRecording();
                    return;
                }
            } else if (now - currentRecordingStartMs >= PRE_SPEECH_TIMEOUT_MS) {
                // 预监听窗口内没检测到有效说话，丢弃该片段并开始下一轮监听
                stopRecording();
                return;
            }
            mainHandler.postDelayed(this, SPEECH_MONITOR_INTERVAL_MS);
        }
    };

    // 测量数据
    private MeasurementData measurementData = new MeasurementData();
    
    // 规格要求
    /** 外径四格为偏差(µm)；合格当且仅当四格均在 [min, max] 内，不取平均。 */
    private static final double OUTER_DIAMETER_DEVIATION_MIN = -10.0;
    private static final double OUTER_DIAMETER_DEVIATION_MAX = 0.0;
    private static final double ELLIPTICITY_MAX = 3.0; // ≤3μm
    private static final double CONICITY_MAX = 3.0; // ≤3μm
    /** 高度两格为偏差(µm)；合格当且仅当两格均在 [min, max] 内，不取平均。 */
    private static final double HEIGHT_DEVIATION_MIN = -50.0;
    private static final double HEIGHT_DEVIATION_MAX = -10.0;
    private static final double PARALLELISM_MAX = 5.0; // ≤5μm
    private static final double OUTER_COATING_MIN = 0.32; // 0.32mm
    private static final double OUTER_COATING_MAX = 0.35; // 0.35mm
    private static final double END_COATING_MIN = 0.328; // 0.328mm
    private static final double END_COATING_MAX = 0.345; // 0.345mm
    private static final double ROUGHNESS_OUTER_MAX = 1.0; // ≤1.0μm
    private static final double ROUGHNESS_END_MAX = 1.0; // ≤1.0μm
    private static final double CAPACITANCE_MAX = 4.0; // <4nF
    /** 绝缘性能三档（与单选 id 一致）；仅 ＞1 合格，＝1 与 ＜1 均为不合格。 */
    private static final int INSULATION_CHOICE_LT = 0;
    private static final int INSULATION_CHOICE_EQ = 1;
    private static final int INSULATION_CHOICE_GT = 2;
    private boolean suppressWatcherCallback = false;
    private static final int MAX_PARTS_PER_DOCUMENT = 50;
    private static final String EXPORT_PREFS_NAME = "export_batch_state";
    private static final String KEY_EXPORT_DOC_INDEX = "doc_index";
    private static final String KEY_EXPORT_PART_COUNT = "part_count";
    /** 曾用于拦截重复导出，已弃用；每次成功导出后清除以免旧数据残留。 */
    private static final String LEGACY_KEY_EXPORT_DOC_SIGNATURES = "doc_signatures";
    private static final String DRAFT_PREFS_NAME = "input_draft_state";
    private static final String KEY_DRAFT_OUTER_1 = "outer_1";
    private static final String KEY_DRAFT_OUTER_2 = "outer_2";
    private static final String KEY_DRAFT_OUTER_3 = "outer_3";
    private static final String KEY_DRAFT_OUTER_4 = "outer_4";
    private static final String KEY_DRAFT_ELLIPTICITY = "ellipticity";
    private static final String KEY_DRAFT_CONICITY = "conicity";
    private static final String KEY_DRAFT_HEIGHT_1 = "height_1";
    private static final String KEY_DRAFT_HEIGHT_2 = "height_2";
    private static final String KEY_DRAFT_PARALLELISM = "parallelism";
    private static final String KEY_DRAFT_WARPAGE = "warpage";
    private static final String KEY_DRAFT_VERTICAL_DIFF = "vertical_diff";
    private static final String KEY_DRAFT_OUTER_COATING = "outer_coating";
    private static final String KEY_DRAFT_END_COATING = "end_coating";
    private static final String KEY_DRAFT_OUTER_ROUGHNESS = "outer_roughness";
    private static final String KEY_DRAFT_END_ROUGHNESS = "end_roughness";
    private static final String KEY_DRAFT_INSULATION = "insulation_pick";
    private static final String KEY_DRAFT_CAPACITANCE = "capacitance";
    private static final String KEY_DRAFT_APPEARANCE = "appearance";
    private static final String KEY_DRAFT_CURRENT_INDEX = "current_index";

    private final ServiceConnection recordingServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            RecordingService.RecordingBinder binder = (RecordingService.RecordingBinder) service;
            recordingService = binder.getService();
            isServiceBound = true;
            isRecording = recordingService.isRecording();
            if (pendingAutoStartRecording && !isRecording && hasRecordPermission()) {
                pendingAutoStartRecording = false;
                startRecording();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            isServiceBound = false;
            recordingService = null;
            isRecording = false;
            showVoiceStatusToast("录音服务已断开");
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        splashOverlay = findViewById(R.id.splashOverlay);
        if (splashOverlay != null) {
            attachCimoSplashDeviceScopeLabelIfNeeded();
            mainHandler.postDelayed(dismissSplashRunnable, SPLASH_DISPLAY_MS);
        }
        if (BuildConfig.CIMO_DEVICE) {
            // 不自动弹出软键盘；连续多轮 startRecording 也不会反复 showSoftInput（见 {@link #cimoShowSoftInputForUserResume()}）
            // API 30+ 起 SOFT_INPUT_ADJUST_RESIZE 已过时；ADJUST_PAN 仍可避免键盘挡住焦点，且无需整窗 Insets 迁移。
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN);
        }

        mainFormScrollView = findViewById(R.id.mainScrollView);
        if (mainFormScrollView instanceof LockableScrollView) {
            ((LockableScrollView) mainFormScrollView).setScrollEnabled(!BuildConfig.CIMO_DEVICE);
        }
        exportButton = findViewById(R.id.exportButton);
        cancelUploadButton = findViewById(R.id.cancelUploadButton);
        continueUploadButton = findViewById(R.id.continueUploadButton);
        finalConclusionTextView = findViewById(R.id.finalConclusionTextView);
        inputOuterDiameter1 = findViewById(R.id.inputOuterDiameter1);
        inputOuterDiameter2 = findViewById(R.id.inputOuterDiameter2);
        inputOuterDiameter3 = findViewById(R.id.inputOuterDiameter3);
        inputOuterDiameter4 = findViewById(R.id.inputOuterDiameter4);
        inputEllipticity = findViewById(R.id.inputEllipticity);
        inputConicity = findViewById(R.id.inputConicity);
        inputHeight1 = findViewById(R.id.inputHeight1);
        inputHeight2 = findViewById(R.id.inputHeight2);
        inputParallelism = findViewById(R.id.inputParallelism);
        inputWarpage = findViewById(R.id.inputWarpage);
        inputVerticalDifference = findViewById(R.id.inputVerticalDifference);
        inputOuterCoating = findViewById(R.id.inputOuterCoating);
        inputEndCoating = findViewById(R.id.inputEndCoating);
        inputOuterRoughness = findViewById(R.id.inputOuterRoughness);
        inputEndRoughness = findViewById(R.id.inputEndRoughness);
        insulationRadioGroup = findViewById(R.id.insulationRadioGroup);
        radioInsulationGt = findViewById(R.id.radioInsulationGt);
        radioInsulationEq = findViewById(R.id.radioInsulationEq);
        radioInsulationLt = findViewById(R.id.radioInsulationLt);
        inputCapacitance = findViewById(R.id.inputCapacitance);
        appearanceRadioGroup = findViewById(R.id.appearanceRadioGroup);
        radioAppearancePass = findViewById(R.id.radioAppearancePass);
        radioAppearanceFail = findViewById(R.id.radioAppearanceFail);
        resultOuterDiameter = findViewById(R.id.resultOuterDiameter);
        resultEllipticity = findViewById(R.id.resultEllipticity);
        resultConicity = findViewById(R.id.resultConicity);
        resultHeight = findViewById(R.id.resultHeight);
        resultParallelism = findViewById(R.id.resultParallelism);
        resultWarpage = findViewById(R.id.resultWarpage);
        resultVerticalDifference = findViewById(R.id.resultVerticalDifference);
        resultOuterCoating = findViewById(R.id.resultOuterCoating);
        resultEndCoating = findViewById(R.id.resultEndCoating);
        resultOuterRoughness = findViewById(R.id.resultOuterRoughness);
        resultEndRoughness = findViewById(R.id.resultEndRoughness);
        resultInsulation = findViewById(R.id.resultInsulation);
        resultCapacitance = findViewById(R.id.resultCapacitance);
        resultAppearance = findViewById(R.id.resultAppearance);
        formTableBody = findViewById(R.id.formTableBody);
        formMainPanel = findViewById(R.id.formMainPanel);
        formMainCard = findViewById(R.id.formMainCard);
        btnFormChunkPrev = findViewById(R.id.btnFormChunkPrev);
        btnFormChunkNext = findViewById(R.id.btnFormChunkNext);
        formAppearanceSection = findViewById(R.id.formAppearanceSection);
        formAppearanceDataRow = findViewById(R.id.formAppearanceDataRow);
        setupCimoFormChunkPaging();
        if (BuildConfig.CIMO_DEVICE) {
            attachCimoInsulationRadiosDeviceVoiceLabels();
        }

        bindRecordingService();

        // 初始化语音识别
        initSpeechRecognizer();

        // 检查权限
        checkPermissions();

        exportButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                exportToFile();
            }
        });

        cancelUploadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelUploadAndRecognition();
            }
        });

        continueUploadButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                continueUploadAndRecognition();
            }
        });

        applyOuterDiameterInputConstraints();
        applyHeightDeviationInputConstraints();
        bindAutoJudgeWatchers();
        restoreDraftInputsIfAny();
        refreshTableResultViews();
        focusInputByIndex(resolveInitialFocusIndex());
        requestAutoStartRecording();
    }




    private void showVoiceStatusToast(CharSequence message) {
        if (message == null) {
            return;
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    /** 语音连续录入时合并多次判定列刷新，减少主线程测量/布局抖动。 */
    private void scheduleRefreshTableResultViews() {
        mainHandler.removeCallbacks(refreshTableDebouncedRunnable);
        mainHandler.postDelayed(refreshTableDebouncedRunnable, REFRESH_TABLE_DEBOUNCE_MS);
    }

    // 初始化语音识别器
    private void initSpeechRecognizer() {
        offlineAsrEngine = new OfflineAsrEngine(getApplicationContext());
        if (!offlineAsrEngine.isModelAvailable()) {
            continuousRecognitionEnabled = false;
            pendingAutoStartRecording = false;
            notifiedOfflineModelMissing = true;
            Toast.makeText(this,
                    "未找到离线模型：请将 Vosk 模型完整解压到 app/src/main/assets/vosk-model/（含 conf、am 等），重新编译安装",
                    Toast.LENGTH_LONG).show();
            return;
        }
        recognitionExecutor.execute(() -> offlineAsrEngine.warmUp());
    }

    // 处理语音命令
    private void handleVoiceCommand(String command) {
        String n = normalizeSpeechText(command);
        if (tryClearItemByVoice(n)) {
            return;
        }
        if (containsNextItemCommand(command)) {
            moveFocusToNextInput();
        } else if (containsPreviousItemCommand(command)) {
            moveFocusToPreviousInput();
        } else if (containsCancelUploadCommand(n)) {
            cancelUploadAndRecognition();
        } else if (containsContinueUploadCommand(n)) {
            continueUploadAndRecognition();
        } else if (containsExportCommand(n)) {
            exportToFile();
        } else if (n.contains("判断") || n.contains("判定")) {
            judgeQuality();
        } else if (containsClearCommand(command)) {
            clearCurrentData();
        }
    }

    // 解析测量数据（支持在同一句中按“项目+数值”录入）
    private boolean parseMeasurementData(String text) {
        text = normalizeSpeechText(text);
        Double value;
        boolean updated = false;

        // 先于粗糙度 µm 解析：避免「大于1」被当成端面粗糙度 1；误识句式见 parseInsulationPickFromRoughnessMisheardPhrase
        Integer insulationPick = parseInsulationDiscreteFromText(text);
        if (insulationPick != null) {
            setInsulationUiSelection(insulationPick);
            measurementData.setInsulationChoice(insulationPick);
            currentInputIndex = 15;
            updated = true;
        }

        double[] outerValues = extractOuterDiameterValuesAfterKeywords(text, "外径");
        if (outerValues != null && outerValues.length > 0) {
            fillOuterDiameterInputs(outerValues);
            measurementData.setOuterDeviations(parseOuterDiameterValuesFromInputs());
            currentInputIndex = Math.min(outerValues.length - 1, 3);
            updated = true;
        }

        value = extractValueAfterKeywords(text, "椭圆度");
        if (value != null) {
            measurementData.setEllipticity(roundToIntegerDouble(value));
            currentInputIndex = 4;
            updated = true;
        }

        value = extractValueAfterKeywords(text, "圆锥度");
        if (value != null) {
            measurementData.setConicity(roundToIntegerDouble(value));
            currentInputIndex = 5;
            updated = true;
        }

        double[] heightValues = extractHeightValuesAfterKeywords(text, "高度");
        if (heightValues != null && heightValues.length > 0) {
            fillHeightInputs(heightValues);
            measurementData.setHeightDeviations(parseHeightDeviationsFromInputs());
            currentInputIndex = 6 + Math.min(heightValues.length, 2) - 1;
            updated = true;
        }

        value = extractValueAfterKeywords(text, "平行度");
        if (value != null) {
            measurementData.setParallelism(roundToIntegerDouble(value));
            currentInputIndex = 8;
            updated = true;
        }

        value = extractValueAfterKeywords(text, "翘曲");
        if (value != null) {
            measurementData.setWarpage(roundToIntegerDouble(value));
            currentInputIndex = 9;
            updated = true;
        }

        value = extractValueAfterKeywords(text, "垂直差");
        if (value != null) {
            measurementData.setVerticalDifference(roundToIntegerDouble(value));
            currentInputIndex = 10;
            updated = true;
        }

        value = filterHallucinatedZeroMeasurement(extractValueAfterKeywords(text, "外圆涂层厚度", "外圆涂厚度"), text,
                11);
        if (value != null) {
            value = coerceNonNegativeVoiceMeasurement(value, text, 11);
            measurementData.setOuterCoatingThickness(roundToTwoDecimals(value));
            currentInputIndex = 11;
            updated = true;
        }

        value = filterHallucinatedZeroMeasurement(extractValueAfterKeywords(text, "端面涂层厚度", "端面涂厚度"), text,
                12);
        if (value != null) {
            value = coerceNonNegativeVoiceMeasurement(value, text, 12);
            measurementData.setEndCoatingThickness(roundToThreeDecimals(value));
            currentInputIndex = 12;
            updated = true;
        }

        // 已录入绝缘档位时，不再从同一句里抽取粗糙度 µm（避免「绝缘大于1」误带粗糙度关键词时覆写焦点与读数）
        if (insulationPick == null) {
            value = filterHallucinatedZeroMeasurement(extractValueAfterKeywords(text, "外圆粗糙度"), text, 13);
            if (value != null) {
                value = coerceNonNegativeVoiceMeasurement(value, text, 13);
                measurementData.setOuterRoughness(roundToThreeDecimals(value));
                currentInputIndex = 13;
                updated = true;
            }

            // 须在绝缘解析之后；关键词后的片段若为绝缘档位描述，不可把「大于1」等里的数字当 µm
            value = filterHallucinatedZeroMeasurement(extractRoughnessMicrometerFromVoice(text), text, 14);
            if (value != null) {
                value = coerceNonNegativeVoiceMeasurement(value, text, 14);
                measurementData.setEndRoughness(roundToThreeDecimals(value));
                currentInputIndex = 14;
                updated = true;
            }
        }

        value = filterHallucinatedZeroMeasurement(extractValueAfterKeywords(text, "电容量", "电容"), text, 16);
        if (value != null) {
            value = coerceNonNegativeVoiceMeasurement(value, text, 16);
            measurementData.setCapacitance(roundToTwoDecimals(value));
            currentInputIndex = 16;
            updated = true;
        }

        if (text.contains("外观不合格")) {
            measurementData.setAppearance(false);
            currentInputIndex = 17;
            updated = true;
        } else if (text.contains("外观合格")) {
            measurementData.setAppearance(true);
            currentInputIndex = 17;
            updated = true;
        } else {
            // 最后一项支持直接说“合格/不合格”
            if (currentInputIndex == 17 || isAppearanceFieldFocused()) {
                if (text.contains("不合格")) {
                    measurementData.setAppearance(false);
                    currentInputIndex = 17;
                    updated = true;
                } else if (text.contains("合格")) {
                    measurementData.setAppearance(true);
                    currentInputIndex = 17;
                    updated = true;
                }
            }
        }
        // 同一句里若已解析绝缘档位，焦点必须留在绝缘行；勿被后面的粗糙度/电容等分支改成 14、16
        if (insulationPick != null) {
            currentInputIndex = 15;
        }
        return updated;
    }

    private Double extractValueAfterKeywords(String text, String... keywords) {
        for (String keyword : keywords) {
            int idx = text.indexOf(keyword);
            if (idx < 0) continue;
            String rawTail = text.substring(idx + keyword.length());
            if ("电容".equals(keyword) || "电容量".equals(keyword)) {
                rawTail = stripLeadingCapacitanceTailNoise(rawTail);
            }
            String tail = normalizeChineseNumbers(
                    normalizeSpokenMinusForNumberParse(
                            normalizeDecimalSeparators(
                                    normalizeFullwidthNumberCharsToAscii(rawTail))));
            Double picked = pickBestAsciiDecimalFromTail(tail);
            if (picked != null) {
                return picked;
            }
        }
        return null;
    }

    /**
     * 同一尾部可能匹配到多个数字（如杂质「3」与完整「3.25」）；电容等场景优先带小数且更长的匹配。
     */
    private static Double pickBestAsciiDecimalFromTail(String tail) {
        if (tail == null || tail.isEmpty()) {
            return null;
        }
        Matcher matcher = Pattern.compile("[-+]?\\d+(?:\\.\\d+)?").matcher(tail);
        ArrayList<String> groups = new ArrayList<>(6);
        while (matcher.find()) {
            groups.add(matcher.group());
        }
        if (groups.isEmpty()) {
            return null;
        }
        ArrayList<String> candidates = new ArrayList<>(groups);
        if (candidates.size() > 1) {
            candidates.removeIf(g -> g.matches("^[-+]?0(?:\\.0+)?$"));
        }
        if (candidates.isEmpty()) {
            candidates = groups;
        }
        String best = null;
        int bestRank = -1;
        for (String g : candidates) {
            int rank = g.length();
            int dot = g.indexOf('.');
            if (dot >= 0) {
                rank += 1000;
                int fracLen = g.length() - dot - 1;
                rank += fracLen * 80;
            }
            if (rank > bestRank) {
                bestRank = rank;
                best = g;
            }
        }
        if (best == null) {
            return null;
        }
        try {
            return Double.parseDouble(best);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 「电容三点五」「电容量为三点五」等：去掉紧跟在关键词后的量词/引导字，避免 normalizeChineseNumbers 无法整块匹配。
     */
    private static String stripLeadingCapacitanceTailNoise(String rawTail) {
        if (rawTail == null || rawTail.isEmpty()) {
            return rawTail;
        }
        String t = rawTail;
        while (!t.isEmpty()) {
            char c = t.charAt(0);
            if (c == '量' || c == '值' || c == '为' || c == '是' || c == '：' || c == ':' || c == '比') {
                t = t.substring(1);
                continue;
            }
            break;
        }
        return t;
    }

    /** 涂层/粗糙度/nF 电容等字段业务语义为非负；仅当口述「负/减/零下」时保留负解析结果。 */
    private static boolean isNonNegativeVoiceMeasurementLogicalIndex(int logicalIndex) {
        return (logicalIndex >= 11 && logicalIndex <= 14) || logicalIndex == 16;
    }

    private static boolean hasExplicitSpokenMinusIntent(String normalizedSpeechText) {
        if (normalizedSpeechText == null || normalizedSpeechText.isEmpty()) {
            return false;
        }
        return normalizedSpeechText.contains("负")
                || normalizedSpeechText.contains("减")
                || normalizedSpeechText.contains("零下");
    }

    private Double coerceNonNegativeVoiceMeasurement(Double value, String fullNormalizedSpeech, int logicalIndex) {
        if (value == null || value >= 0.0) {
            return value;
        }
        if (!isNonNegativeVoiceMeasurementLogicalIndex(logicalIndex)) {
            return value;
        }
        if (hasExplicitSpokenMinusIntent(fullNormalizedSpeech)) {
            return value;
        }
        return Math.abs(value);
    }

    /**
     * ASR 噪声常解码为单独「0/零」且无其它数位；若仍写入会覆盖正确读数。有「点」、非零阿拉伯/中文数位、或完整测量项关键词时不丢弃。
     *
     * @param logicalFieldHint 当前项索引；若已知为涂层/粗糙度/电容等（{@link #isVoiceDecimalMergeLogicalIndex}），则不看
     *                         {@link MeasurementVoiceKeywords#CLAUSE_BOUNDARY_TERMS} 的「放行」，避免「电容零」类仅含项目词无实质读数仍写入 0。
     */
    private boolean shouldDiscardHallucinatedZeroVoice(String normalizedSpeech, String asciiNumericToken,
            int logicalFieldHint) {
        if (normalizedSpeech == null || asciiNumericToken == null) {
            return false;
        }
        String tok = asciiNumericToken.trim();
        if (!tok.matches("^-?0(?:\\.0+)?$")) {
            return false;
        }
        String s = normalizedSpeech.trim();
        if (isVoiceDecimalMergeLogicalIndex(logicalFieldHint)) {
            if (s.contains("点")) {
                return false;
            }
            if (Pattern.compile("[1-9１-９]").matcher(s).find()) {
                return false;
            }
            if (containsChineseNonZeroNumeralChar(s)) {
                return false;
            }
            return true;
        }
        // 整句仅有空白与「零」类符号，无小数点、无项目词 → 多为解码噪声，勿写入 0
        if (!s.contains("点")) {
            if (s.matches("^[零〇0０\\s]+$")) {
                return true;
            }
            if (s.length() <= 8 && s.matches("^[零〇0０\\s,.…，。、]+$")) {
                return true;
            }
        }
        if (s.contains("点")) {
            return false;
        }
        if (Pattern.compile("[1-9１-９]").matcher(s).find()) {
            return false;
        }
        if (containsChineseNonZeroNumeralChar(s)) {
            return false;
        }
        for (String kw : MeasurementVoiceKeywords.CLAUSE_BOUNDARY_TERMS) {
            if (s.contains(kw)) {
                return false;
            }
        }
        return true;
    }

    private boolean shouldDiscardHallucinatedZeroVoice(String normalizedSpeech, String asciiNumericToken) {
        return shouldDiscardHallucinatedZeroVoice(normalizedSpeech, asciiNumericToken, -1);
    }

    private static boolean containsChineseNonZeroNumeralChar(String s) {
        final String cn = "一二三四五六七八九十百千两幺";
        for (int i = 0; i < s.length(); i++) {
            if (cn.indexOf(s.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** 解析结果为 0 且整句像幻觉时放弃本次数值，避免录入框被刷成 0。 */
    private Double filterHallucinatedZeroMeasurement(Double value, String fullNormalizedSpeech, int logicalFieldHint) {
        if (value == null || Math.abs(value) > 1e-12) {
            return value;
        }
        if (fullNormalizedSpeech != null) {
            String fs = fullNormalizedSpeech.trim();
            if (!fs.contains("点") && fs.matches("^[零〇0０\\s]+$")) {
                return null;
            }
        }
        if (shouldDiscardHallucinatedZeroVoice(fullNormalizedSpeech, "0", logicalFieldHint)) {
            return null;
        }
        return value;
    }

    private Double filterHallucinatedZeroMeasurement(Double value, String fullNormalizedSpeech) {
        return filterHallucinatedZeroMeasurement(value, fullNormalizedSpeech, -1);
    }

    /**
     * 格式化后界面将显示纯 0（如 0 / 0.00），且口述不含可信数位时拒绝写入（堵住 parse 已放行但文本仍像幻觉的路径）。
     */
    private boolean shouldRejectVoiceZeroFormattedDisplay(String formattedDisplay, String normalizedSpeechForGate,
            int logicalFieldHint) {
        if (formattedDisplay == null || normalizedSpeechForGate == null) {
            return false;
        }
        String f = formattedDisplay.trim();
        if (!f.matches("^[-+]?0(?:\\.0+)?$")) {
            return false;
        }
        return shouldDiscardHallucinatedZeroVoice(normalizedSpeechForGate, "0", logicalFieldHint);
    }

    private boolean shouldRejectVoiceZeroFormattedDisplay(String formattedDisplay, String normalizedSpeechForGate) {
        return shouldRejectVoiceZeroFormattedDisplay(formattedDisplay, normalizedSpeechForGate, -1);
    }

    /**
     * 纯数字口令写入 EditText 前：去掉非负字段上 ASR 幻觉 ASCII 负号（无口述「负/减/零下」时）。
     */
    private static String sanitizeUnsignedNumericTokenForVoice(String numericToken, String normalizedSpeech,
            int logicalIndex) {
        if (numericToken == null || numericToken.isEmpty()) {
            return numericToken;
        }
        if (!isNonNegativeVoiceMeasurementLogicalIndex(logicalIndex)) {
            return numericToken;
        }
        if (hasExplicitSpokenMinusIntent(normalizedSpeech)) {
            return numericToken;
        }
        if (numericToken.startsWith("-")) {
            return numericToken.substring(1);
        }
        return numericToken;
    }

    /**
     * 端面/断面粗糙度 µm；若紧跟在关键词后的内容含绝缘性能用语，勿把比较符后的 1 当成粗糙度读数
     * （例如「端面粗糙度绝缘性能大于1」）。
     */
    private Double extractRoughnessMicrometerFromVoice(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        if (parseInsulationPickFromRoughnessMisheardPhrase(text) != null) {
            return null;
        }
        for (String kw : new String[]{"端面粗糙度", "断面粗糙度"}) {
            int idx = text.indexOf(kw);
            if (idx < 0) {
                continue;
            }
            String tail = text.substring(idx + kw.length());
            if (containsInsulationPerformanceKeyword(tail)) {
                continue;
            }
            Double v = extractValueAfterKeywords(text, kw);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    private double[] extractOuterDiameterValuesAfterKeywords(String text, String... keywords) {
        for (String keyword : keywords) {
            int idx = text.indexOf(keyword);
            if (idx < 0) {
                continue;
            }
            int clauseStart = endIndexAfterLastMeasurementKeywordBefore(text, idx);
            String clauseBefore = text.substring(clauseStart, idx);

            String rawTail = text.substring(idx + keyword.length());
            String tail = normalizeSegmentForNumericParse(rawTail);
            tail = MeasurementVoiceKeywords.cutTailBeforeNextMeasurementTerm(tail);

            List<Double> fromTail = new ArrayList<>(4);
            Matcher matcher = Pattern.compile("[-+]?\\d+(?:\\.\\d+)?").matcher(tail);
            while (matcher.find() && fromTail.size() < 4) {
                try {
                    fromTail.add(Double.parseDouble(matcher.group()));
                } catch (NumberFormatException ignored) {
                }
            }

            Double prefixNeg = extractExplicitTrailingNegativeBeforeKeyword(clauseBefore);
            if (!fromTail.isEmpty()) {
                if (prefixNeg != null) {
                    List<Double> merged = new ArrayList<>(4);
                    merged.add(prefixNeg);
                    for (double d : fromTail) {
                        if (merged.size() >= 4) {
                            break;
                        }
                        merged.add(d);
                    }
                    return applyOuterDiameterDeviationSignConvention(doublesFromList(merged));
                }
                return applyOuterDiameterDeviationSignConvention(doublesFromList(fromTail));
            }

            Double only = extractSingleClauseNumberForEmptyKeywordTail(clauseBefore);
            if (only != null) {
                return applyOuterDiameterDeviationSignConvention(new double[]{only});
            }
        }
        return null;
    }

    /**
     * 外径四格合格区间为各格 [-10, 0] µm。口语常漏「负」，ASR 得到 +5、+10 等正数；
     * 按偏差语义收回为负值（已是负数或 0 不改；大于 10 的正数保留以免掩盖异常读数）。
     */
    private static double[] applyOuterDiameterDeviationSignConvention(double[] values) {
        if (values == null || values.length == 0) {
            return values;
        }
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            double v = values[i];
            if (Double.isNaN(v) || Double.isInfinite(v)) {
                out[i] = v;
                continue;
            }
            if (v > 0d) {
                long rv = Math.round(v);
                // 合格带 [-10,0]：口语/浮点下的 +10、+9.8 等收成整数负偏差；已是 -10 的不进入此分支。
                if (rv >= 1L && rv <= 10L) {
                    out[i] = -rv;
                    continue;
                }
            }
            out[i] = v;
        }
        return out;
    }

    private void fillOuterDiameterInputs(double[] values) {
        EditText[] fields = getOuterDiameterInputFields();
        suppressWatcherCallback = true;
        for (int i = 0; i < fields.length; i++) {
            if (i < values.length) {
                fields[i].setText(String.valueOf(Math.round(values[i])));
            } else {
                fields[i].setText("");
            }
        }
        suppressWatcherCallback = false;
    }

    private double[] extractHeightValuesAfterKeywords(String text, String... keywords) {
        for (String keyword : keywords) {
            int idx = text.indexOf(keyword);
            if (idx < 0) {
                continue;
            }
            int clauseStart = endIndexAfterLastMeasurementKeywordBefore(text, idx);
            String clauseBefore = text.substring(clauseStart, idx);

            String rawTail = text.substring(idx + keyword.length());
            String tail = normalizeSegmentForNumericParse(rawTail);
            tail = MeasurementVoiceKeywords.cutTailBeforeNextMeasurementTerm(tail);

            List<Double> fromTail = new ArrayList<>(2);
            Matcher matcher = Pattern.compile("[-+]?\\d+(?:\\.\\d+)?").matcher(tail);
            while (matcher.find() && fromTail.size() < 2) {
                try {
                    fromTail.add(Double.parseDouble(matcher.group()));
                } catch (NumberFormatException ignored) {
                }
            }

            Double prefixNeg = extractExplicitTrailingNegativeBeforeKeyword(clauseBefore);
            if (!fromTail.isEmpty()) {
                if (prefixNeg != null) {
                    List<Double> merged = new ArrayList<>(2);
                    merged.add(prefixNeg);
                    for (double d : fromTail) {
                        if (merged.size() >= 2) {
                            break;
                        }
                        merged.add(d);
                    }
                    return doublesFromList(merged);
                }
                return doublesFromList(fromTail);
            }

            Double only = extractSingleClauseNumberForEmptyKeywordTail(clauseBefore);
            if (only != null) {
                return new double[]{only};
            }
        }
        return null;
    }

    /**
     * 将「负 / 减 / 零下 / Unicode 减号 + 数字」先规范化再解析，支持关键词出现在数字之后（如「负五外径」「-3高度」）。
     */
    private String normalizeSegmentForNumericParse(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        // ASR 常在「零点三五」的数字块间插入空格，导致拆成多个短 token、小数解析失败或误抽成孤立 0
        String collapsed = raw.replaceAll(
                "(?<=[零〇一二两三四五六七八九十百千万点])\\s+(?=[零〇一二两三四五六七八九十百千万点,.])",
                "");
        return normalizeChineseNumbers(
                normalizeSpokenMinusForNumberParse(
                        normalizeDecimalSeparators(
                                normalizeFullwidthNumberCharsToAscii(collapsed))));
    }

    /**
     * 取当前关键词与上一测量项关键词之间的片段起点，避免「椭圆度三外径」把「三」误当成外径前导数。
     */
    private int endIndexAfterLastMeasurementKeywordBefore(String text, int endExclusive) {
        return MeasurementVoiceKeywords.endAfterLastClauseBoundaryBefore(text, endExclusive);
    }

    /**
     * 关键词前紧邻子句在规范化后以 ASCII 负号结尾的数字（由「负、减、零下」等转化而来）。
     */
    private Double extractExplicitTrailingNegativeBeforeKeyword(String clauseBeforeRaw) {
        if (clauseBeforeRaw == null || clauseBeforeRaw.trim().isEmpty()) {
            return null;
        }
        String n = normalizeSegmentForNumericParse(clauseBeforeRaw.trim());
        Matcher m = Pattern.compile("(-\\d+(?:\\.\\d+)?)\\s*$").matcher(n);
        if (!m.find()) {
            return null;
        }
        try {
            return Double.parseDouble(m.group(1));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 关键词后无数字时，若前面短句仅为一条读数（含「负五」「零下10」「-3」规范化结果），则作为该测项读数。
     */
    private Double extractSingleClauseNumberForEmptyKeywordTail(String clauseBeforeRaw) {
        if (clauseBeforeRaw == null || clauseBeforeRaw.trim().isEmpty()) {
            return null;
        }
        String t = clauseBeforeRaw.trim();
        String n = normalizeSegmentForNumericParse(t);
        if (n.isEmpty()) {
            return null;
        }
        try {
            if (n.matches("-\\d+(?:\\.\\d+)?")) {
                return Double.parseDouble(n);
            }
            if (t.length() <= 14 && n.matches("[+]?\\d+(?:\\.\\d+)?")) {
                return Double.parseDouble(n);
            }
            return null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static double[] doublesFromList(List<Double> list) {
        double[] out = new double[list.size()];
        for (int i = 0; i < list.size(); i++) {
            out[i] = list.get(i);
        }
        return out;
    }

    private void fillHeightInputs(double[] values) {
        suppressWatcherCallback = true;
        if (values == null || values.length == 0) {
            inputHeight1.setText("");
            inputHeight2.setText("");
        } else if (values.length == 1) {
            String s = String.valueOf(Math.round(values[0]));
            inputHeight1.setText(s);
            inputHeight2.setText(s);
        } else {
            inputHeight1.setText(String.valueOf(Math.round(values[0])));
            inputHeight2.setText(String.valueOf(Math.round(values[1])));
        }
        suppressWatcherCallback = false;
    }

    private Integer readInsulationFromUi() {
        if (insulationRadioGroup == null) {
            return null;
        }
        int id = insulationRadioGroup.getCheckedRadioButtonId();
        if (id == R.id.radioInsulationGt) {
            return INSULATION_CHOICE_GT;
        }
        if (id == R.id.radioInsulationEq) {
            return INSULATION_CHOICE_EQ;
        }
        if (id == R.id.radioInsulationLt) {
            return INSULATION_CHOICE_LT;
        }
        return null;
    }

    private Boolean readAppearanceFromUi() {
        if (appearanceRadioGroup == null) {
            return null;
        }
        int id = appearanceRadioGroup.getCheckedRadioButtonId();
        if (id == R.id.radioAppearancePass) {
            return true;
        }
        if (id == R.id.radioAppearanceFail) {
            return false;
        }
        return null;
    }

    private void setInsulationUiSelection(Integer choice) {
        if (insulationRadioGroup == null) {
            return;
        }
        if (choice == null) {
            clearInsulationUiSelection();
            return;
        }
        boolean outerSuppress = suppressWatcherCallback;
        suppressWatcherCallback = true;
        try {
            switch (choice) {
                case INSULATION_CHOICE_GT:
                    radioInsulationGt.setChecked(true);
                    break;
                case INSULATION_CHOICE_EQ:
                    radioInsulationEq.setChecked(true);
                    break;
                case INSULATION_CHOICE_LT:
                    radioInsulationLt.setChecked(true);
                    break;
                default:
                    insulationRadioGroup.clearCheck();
                    break;
            }
        } finally {
            suppressWatcherCallback = outerSuppress;
        }
    }

    private void clearInsulationUiSelection() {
        if (insulationRadioGroup == null) {
            return;
        }
        boolean outerSuppress = suppressWatcherCallback;
        suppressWatcherCallback = true;
        try {
            insulationRadioGroup.clearCheck();
        } finally {
            suppressWatcherCallback = outerSuppress;
        }
    }

    private void setAppearanceUiSelection(Boolean appearance) {
        if (appearanceRadioGroup == null) {
            return;
        }
        boolean outerSuppress = suppressWatcherCallback;
        suppressWatcherCallback = true;
        try {
            if (appearance == null) {
                appearanceRadioGroup.clearCheck();
            } else if (Boolean.TRUE.equals(appearance)) {
                radioAppearancePass.setChecked(true);
            } else {
                radioAppearanceFail.setChecked(true);
            }
        } finally {
            suppressWatcherCallback = outerSuppress;
        }
    }

    private void clearAppearanceUiSelection() {
        if (appearanceRadioGroup == null) {
            return;
        }
        boolean outerSuppress = suppressWatcherCallback;
        suppressWatcherCallback = true;
        try {
            appearanceRadioGroup.clearCheck();
        } finally {
            suppressWatcherCallback = outerSuppress;
        }
    }

    private boolean isInsulationInputFocusedOrSelected() {
        View c = getCurrentFocus();
        if (c == null) {
            return false;
        }
        if (c == radioInsulationGt || c == radioInsulationEq || c == radioInsulationLt) {
            return true;
        }
        return c.getParent() == insulationRadioGroup;
    }

    private boolean isAppearanceInputFocusedOrSelected() {
        View c = getCurrentFocus();
        if (c == null) {
            return false;
        }
        if (c == radioAppearancePass || c == radioAppearanceFail) {
            return true;
        }
        return c.getParent() == appearanceRadioGroup;
    }

    /**
     * 语音是否指向「绝缘性能」条目（含 ASR 漏掉「绝」字时的「缘性能」，以及完整「绝缘性能」子串）。
     */
    private static boolean containsInsulationPerformanceKeyword(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        return text.contains("绝缘") || text.contains("缘性能");
    }

    /**
     * 当前语音应写入绝缘单选行（逻辑项 15 或焦点在绝缘 RadioGroup），而非残留焦点的某个 EditText。
     */
    private boolean isVoiceRoutingTargetInsulationRow() {
        return currentInputIndex == 15 || isInsulationInputFocusedOrSelected();
    }

    /**
     * 文本是否匹配绝缘三档之一（用于绝缘行守门，避免数字落入其它输入框）。
     */
    private boolean matchesInsulationDiscreteTierPhrase(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        String t = normalizeInsulationCompareOneAsr(text);
        return insulationTextMeansLessThanOne(t)
                || insulationTextMeansEqualOne(t)
                || insulationTextMeansGreaterThanOne(t);
    }

    /**
     * 识别绝缘为 ＞1、＝1、＜1 三档。text 为 {@link #normalizeSpeechText} 之后的内容。
     */
    private Integer parseInsulationDiscreteFromText(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        text = normalizeInsulationCompareOneAsr(text);
        Integer misheardRoughInsulation = parseInsulationPickFromRoughnessMisheardPhrase(text);
        if (misheardRoughInsulation != null) {
            return misheardRoughInsulation;
        }
        // CIMO：短句三档在无异项测量关键词时直接映射（应用内离线识别；不靠眼镜全局语音命中绝缘控件）。
        if (BuildConfig.CIMO_DEVICE
                && matchesInsulationDiscreteTierPhrase(text)
                && !containsConflictingMeasurementKeywordForInsulationVoice(text)) {
            if (insulationTextMeansLessThanOne(text)) {
                return INSULATION_CHOICE_LT;
            }
            if (insulationTextMeansEqualOne(text)) {
                return INSULATION_CHOICE_EQ;
            }
            if (insulationTextMeansGreaterThanOne(text)) {
                return INSULATION_CHOICE_GT;
            }
        }
        // 用户已选中绝缘行时：口令只解析为三档单选，不因 IME 焦点仍停在端面粗糙度格而拒绝解析
        if (isVoiceRoutingTargetInsulationRow()) {
            if (insulationTextMeansLessThanOne(text)) {
                return INSULATION_CHOICE_LT;
            }
            if (insulationTextMeansEqualOne(text)) {
                return INSULATION_CHOICE_EQ;
            }
            if (insulationTextMeansGreaterThanOne(text)) {
                return INSULATION_CHOICE_GT;
            }
            return null;
        }
        // 端面/断面粗糙度格录入数字时，勿误触发绝缘；但仅说「＞1/＝1/＜1」等三档简写时仍按绝缘解析（现场输入习惯）
        if (!containsInsulationPerformanceKeyword(text) && !isUnambiguousStandaloneInsulationUtterance(text)) {
            EditText f = getStrictlyFocusedMeasurementEditText();
            if (f != null) {
                int li = editTextToLogicalIndex(f);
                if (li == 13 || li == 14) {
                    return null;
                }
            }
            if (BuildConfig.CIMO_DEVICE && cimoLastTouchedDataField != null) {
                long age = System.currentTimeMillis() - cimoLastDataFieldTouchTimeMs;
                if (age >= 0L && age < 800L) {
                    int li = editTextToLogicalIndex(cimoLastTouchedDataField);
                    if (li == 13 || li == 14) {
                        return null;
                    }
                }
            }
        }
        if (!containsInsulationPerformanceKeyword(text) && currentInputIndex != 15
                && !isInsulationInputFocusedOrSelected()) {
            if (containsConflictingMeasurementKeywordForInsulationVoice(text)) {
                return null;
            }
            if (!isUnambiguousStandaloneInsulationUtterance(text)) {
                return null;
            }
        }
        if (insulationTextMeansLessThanOne(text)) {
            return INSULATION_CHOICE_LT;
        }
        if (insulationTextMeansEqualOne(text)) {
            return INSULATION_CHOICE_EQ;
        }
        if (insulationTextMeansGreaterThanOne(text)) {
            return INSULATION_CHOICE_GT;
        }
        return null;
    }

    /**
     * ASR 常把「绝缘性能大于1 / ＞1」误识成「端面粗糙度大于1」「粗糙度大于1」等；若关键词后的尾部仅为绝缘三档比较用语
     * （且未带 µm 单位），按绝缘档位解析，避免再走粗糙度数值提取写成 1。
     */
    private Integer parseInsulationPickFromRoughnessMisheardPhrase(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        for (String kw : new String[]{"端面粗糙度", "断面粗糙度", "外圆粗糙度", "粗糙度"}) {
            int idx = text.indexOf(kw);
            if (idx < 0) {
                continue;
            }
            String tail = text.substring(idx + kw.length()).trim();
            if (tail.contains("微米") || tail.contains("μm")) {
                continue;
            }
            if (tail.length() > 28) {
                continue;
            }
            if (insulationTextMeansGreaterThanOne(tail)) {
                return INSULATION_CHOICE_GT;
            }
            if (insulationTextMeansEqualOne(tail)) {
                return INSULATION_CHOICE_EQ;
            }
            if (insulationTextMeansLessThanOne(tail)) {
                return INSULATION_CHOICE_LT;
            }
        }
        return null;
    }

    /**
     * ASR 常把绝缘比较里的「一」识成衣/医/依、把「大于」识成袋于/带于，拉齐后再走三档判定。
     */
    private static String normalizeInsulationCompareOneAsr(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String s = text;
        s = s.replace("袋于一", "大于一").replace("带于一", "大于一").replace("待于一", "大于一");
        s = s.replace("打于一", "大于一").replace("代于一", "大于一");
        s = Pattern.compile("大于([衣医依伊])").matcher(s).replaceAll("大于一");
        s = Pattern.compile("高过([衣医依伊])").matcher(s).replaceAll("高过一");
        s = Pattern.compile("好过([衣医依伊])").matcher(s).replaceAll("好过一");
        s = Pattern.compile("超过([衣医依伊])").matcher(s).replaceAll("超过一");
        s = Pattern.compile("高于([衣医依伊])").matcher(s).replaceAll("高于一");
        s = Pattern.compile("等于([衣医依伊])").matcher(s).replaceAll("等于一");
        s = Pattern.compile("等於([衣医依伊])").matcher(s).replaceAll("等於一");
        s = s.replace("等同于一", "等于一").replace("等同于1", "等于1");
        s = s.replace("等同一", "等于一").replace("等同1", "等于1");
        return s;
    }

    private boolean insulationTextMeansLessThanOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("不小于")
                || text.contains("不低于") || text.contains("等于")) {
            return false;
        }
        if (text.contains("＜1") || text.contains("<1") || text.contains("＜一") || text.contains("小於一")
                || text.contains("小於1")) {
            return true;
        }
        if (text.contains("小于一") || text.contains("低于一") || text.contains("小于1") || text.contains("低于1")
                || text.contains("不到一") || text.contains("不到1") || text.contains("低过一") || text.contains("低过1")) {
            return true;
        }
        boolean hasOne = text.contains("1") || text.contains("一") || text.contains("幺");
        return (text.contains("小于") && hasOne) || (text.contains("低于") && hasOne);
    }

    private boolean insulationTextMeansEqualOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("不小于1") || text.contains("不低于1")
                || text.contains("不小于一") || text.contains("不低于一")) {
            return true;
        }
        if (text.contains("≥1") || text.contains("≥一") || text.contains(">=1") || text.contains(">= 1")) {
            return true;
        }
        if (text.contains(">=") && (text.contains("1") || text.contains("一"))) {
            return true;
        }
        if (text.contains("等于1") || text.contains("等于一") || text.contains("等于 1") || text.contains("=1")
                || text.contains("＝1") || text.contains("= 1") || text.contains("等於一") || text.contains("等於1")) {
            return true;
        }
        if (text.contains("等于壹") || text.contains("等於壹") || text.contains("等于幺") || text.contains("等於幺")) {
            return true;
        }
        if (text.contains("是一") || text.contains("为一") || text.contains("正好一") || text.contains("刚好一")) {
            return true;
        }
        return false;
    }

    private boolean insulationTextMeansGreaterThanOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("等于")
                || text.contains("小于") || text.contains("低于")) {
            return false;
        }
        // 「大于一点五」等是 µm 读数，勿当成绝缘「大于一」；substring「大于一」会误命中「大于一点…」。
        if (Pattern.compile("大于一[点儿.]").matcher(text).find()
                || text.contains("大于壹点") || text.contains("大于一些")) {
            return false;
        }
        if (text.contains("＞1") || text.contains(">1") || text.contains("＞ 1") || text.contains("> 1")
                || text.contains("＞一") || text.contains(">一") || text.contains("大於1") || text.contains("大於一")) {
            return true;
        }
        if (text.contains("大于壹") || text.contains("大于幺") || text.contains("大於壹") || text.contains("高过壹")
                || text.contains("好过幺")) {
            return true;
        }
        if (text.contains("大于一") || text.contains("大过1") || text.contains("大过一") || text.contains("高过1")
                || text.contains("高于1") || text.contains("高于一") || text.contains("超过一")
                || text.contains("超过1") || text.contains("好过一") || text.contains("好过1")) {
            return true;
        }
        if (text.contains("大于") && (text.contains("1") || text.contains("一") || text.contains("幺"))
                && !text.contains("等于")) {
            return true;
        }
        return false;
    }

    /**
     * 句子里若出现其它测量项目关键词，则不应把「大于一」等短语当成绝缘三选一（避免与椭圆度等描述冲突）。
     */
    private static boolean containsConflictingMeasurementKeywordForInsulationVoice(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        return text.contains("外径") || text.contains("椭圆度") || text.contains("椭圆")
                || text.contains("圆锥度") || text.contains("圆锥")
                || text.contains("高度") || text.contains("平行度") || text.contains("翘曲")
                || text.contains("垂直差") || text.contains("涂层")
                || text.contains("外圆粗糙度") || text.contains("端面粗糙度") || text.contains("断面粗糙度")
                || text.contains("外圆涂层") || text.contains("端面涂层")
                || text.contains("外圆") || text.contains("端面") || text.contains("断面")
                || text.contains("电容") || text.contains("外观");
    }

    /**
     * 短句且仅表达绝缘三档之一（无其它项目词），允许不说「绝缘」也能收录。
     */
    private boolean isUnambiguousStandaloneInsulationUtterance(String text) {
        if (text == null) {
            return false;
        }
        String t = normalizeInsulationCompareOneAsr(text.trim());
        int maxLen = BuildConfig.CIMO_DEVICE ? 40 : 32;
        if (t.length() > maxLen) {
            return false;
        }
        boolean lt = insulationTextMeansLessThanOne(t);
        boolean eq = insulationTextMeansEqualOne(t);
        boolean gt = insulationTextMeansGreaterThanOne(t);
        int n = (lt ? 1 : 0) + (eq ? 1 : 0) + (gt ? 1 : 0);
        return n == 1;
    }

    // 判断合格性
    private void judgeQuality() {
        if (!measurementData.isComplete()) {
            Toast.makeText(this, "数据不完整，无法判断", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean allQualified = true;
        StringBuilder result = new StringBuilder();

        result.append("终检检验结果\n");
        result.append("日期: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())).append("\n");
        result.append("----------------------------------------\n");

        // 外径：四格偏差(µm)，各格 -10~0 为合格，不取平均
        boolean outerDiameterQualified = measurementData.isOuterDeviationsQualified();
        appendInspectionLine(result, "外径偏差/µm（四格）", formatOuterDeviationsList(measurementData.getOuterDeviations()), "各格 -10 ~ 0", outerDiameterQualified);
        if (!outerDiameterQualified) allQualified = false;

        // 椭圆度判断
        boolean ellipticityQualified = measurementData.getEllipticity() <= ELLIPTICITY_MAX;
        appendInspectionLine(result, "椭圆度/μm", formatInteger(measurementData.getEllipticity()), "≤ 3.0", ellipticityQualified);
        if (!ellipticityQualified) allQualified = false;

        // 圆锥度判断
        boolean conicityQualified = measurementData.getConicity() <= CONICITY_MAX;
        appendInspectionLine(result, "圆锥度/μm", formatInteger(measurementData.getConicity()), "≤ 3.0", conicityQualified);
        if (!conicityQualified) allQualified = false;

        // 高度：两格偏差(µm)，各格 -50 ~ -10 为合格，不取平均
        boolean heightQualified = measurementData.isHeightDeviationsQualified();
        appendInspectionLine(result, "高度偏差/µm（两格）", formatHeightDeviationsList(measurementData.getHeightDeviations()), "各格 -50 ~ -10", heightQualified);
        if (!heightQualified) allQualified = false;

        // 平行度判断
        boolean parallelismQualified = measurementData.getParallelism() <= PARALLELISM_MAX;
        appendInspectionLine(result, "平行度/μm", formatInteger(measurementData.getParallelism()), "≤ 5.0", parallelismQualified);
        if (!parallelismQualified) allQualified = false;

        // 外圆涂层厚度判断
        boolean outerCoatingQualified = measurementData.getOuterCoatingThickness() >= OUTER_COATING_MIN
                && measurementData.getOuterCoatingThickness() <= OUTER_COATING_MAX;
        appendInspectionLine(result, "外圆涂层厚度/mm", formatTwoDecimals(measurementData.getOuterCoatingThickness()), "0.32 ~ 0.35", outerCoatingQualified);
        if (!outerCoatingQualified) allQualified = false;

        // 端面涂层厚度判断
        boolean endCoatingQualified = measurementData.getEndCoatingThickness() >= END_COATING_MIN
                && measurementData.getEndCoatingThickness() <= END_COATING_MAX;
        appendInspectionLine(result, "端面涂层厚度/mm", formatDouble(measurementData.getEndCoatingThickness()), "0.328 ~ 0.345", endCoatingQualified);
        if (!endCoatingQualified) allQualified = false;

        // 外圆粗糙度判断
        boolean outerRoughnessQualified = measurementData.getOuterRoughness() <= ROUGHNESS_OUTER_MAX;
        appendInspectionLine(result, "外圆粗糙度/μm", formatThreeDecimals(measurementData.getOuterRoughness()), "≤ 1.0", outerRoughnessQualified);
        if (!outerRoughnessQualified) allQualified = false;

        // 断面粗糙度判断
        boolean endRoughnessQualified = measurementData.getEndRoughness() <= ROUGHNESS_END_MAX;
        appendInspectionLine(result, "端面粗糙度/μm", formatThreeDecimals(measurementData.getEndRoughness()), "≤ 1.0", endRoughnessQualified);
        if (!endRoughnessQualified) allQualified = false;

        // 绝缘性能：仅 ＞1 合格；＝1、＜1 不合格（三选一）
        boolean insulationQualified = measurementData.isInsulationChoicePassing();
        String insulationDisp = formatInsulationConclusionValue(measurementData.getInsulationChoice());
        appendInspectionLine(result, "绝缘性能/GΩ", insulationDisp, "＞1", insulationQualified);
        if (!insulationQualified) allQualified = false;

        // 电容判断
        boolean capacitanceQualified = measurementData.getCapacitance() < CAPACITANCE_MAX;
        appendInspectionLine(result, "电容/nF", formatTwoDecimals(measurementData.getCapacitance()), "< 4", capacitanceQualified);
        if (!capacitanceQualified) allQualified = false;

        // 外观判断（单列结论，避免「合格|要求合格|判定合格」重复）
        boolean appearanceOk = Boolean.TRUE.equals(measurementData.isAppearance());
        result.append("外观: ").append(appearanceOk ? "合格" : "不合格").append("\n");
        if (!appearanceOk) {
            allQualified = false;
        }

        result.append("----------------------------------------\n");
        result.append("总体结论: ").append(allQualified ? "合格" : "不合格").append("\n");
        refreshTableResultViews();
        showInspectionReportDialog(result.toString());
    }

    /** 语音/菜单「判定」生成的明细与界面结论一致，并可供复制留痕（回应质检审计）。 */
    private void showInspectionReportDialog(String reportText) {
        int pad = (int) (16 * getResources().getDisplayMetrics().density + 0.5f);
        ScrollView scrollView = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(reportText);
        body.setTextIsSelectable(true);
        body.setPadding(pad, pad, pad, pad);
        body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
        scrollView.addView(body);
        new AlertDialog.Builder(this)
                .setTitle(R.string.inspection_report_dialog_title)
                .setView(scrollView)
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.copy_report, (d, which) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("inspection", reportText));
                        Toast.makeText(this, R.string.report_copied, Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    // 清空数据
    private void clearData() {
        for (EditText editText : getAllInputFields()) {
            editText.setText("");
        }
        clearInsulationUiSelection();
        clearAppearanceUiSelection();
        measurementData = new MeasurementData();
        currentInputIndex = 0;
        clearDraftInputs();
        refreshTableResultViews();
        scrollMainFormToTop();
        focusInputByIndex(0);
        Toast.makeText(this, "数据已清空", Toast.LENGTH_SHORT).show();
    }

    /**
     * 导出成功后开启新一轮录入，不影响导出计数状态。
     */
    private void startNewInputRoundAfterExport() {
        for (EditText editText : getAllInputFields()) {
            editText.setText("");
        }
        clearInsulationUiSelection();
        clearAppearanceUiSelection();
        measurementData = new MeasurementData();
        currentInputIndex = 0;
        clearDraftInputs();
        refreshTableResultViews();
        scrollMainFormToTop();
        focusInputByIndex(0);
    }

    private void clearCurrentData() {
        if (isInsulationInputFocusedOrSelected()) {
            clearInsulationUiSelection();
            refreshFromInputsAndJudge();
            Toast.makeText(this, "已清空当前项", Toast.LENGTH_SHORT).show();
            return;
        }
        if (isAppearanceInputFocusedOrSelected()) {
            clearAppearanceUiSelection();
            refreshFromInputsAndJudge();
            Toast.makeText(this, "已清空当前项", Toast.LENGTH_SHORT).show();
            return;
        }
        EditText focused = getFocusedDataInput();
        if (focused == null) {
            return;
        }
        focused.setText("");
        focused.requestFocus();
        Toast.makeText(this, "已清空当前项", Toast.LENGTH_SHORT).show();
    }

    private void restoreDraftInputsIfAny() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, MODE_PRIVATE);
        boolean hasAnyDraft = prefs.contains(KEY_DRAFT_OUTER_1)
                || prefs.contains(KEY_DRAFT_OUTER_2)
                || prefs.contains(KEY_DRAFT_OUTER_3)
                || prefs.contains(KEY_DRAFT_OUTER_4)
                || prefs.contains(KEY_DRAFT_ELLIPTICITY)
                || prefs.contains(KEY_DRAFT_CONICITY)
                || prefs.contains(KEY_DRAFT_HEIGHT_1)
                || prefs.contains(KEY_DRAFT_HEIGHT_2)
                || prefs.contains(KEY_DRAFT_PARALLELISM)
                || prefs.contains(KEY_DRAFT_WARPAGE)
                || prefs.contains(KEY_DRAFT_VERTICAL_DIFF)
                || prefs.contains(KEY_DRAFT_OUTER_COATING)
                || prefs.contains(KEY_DRAFT_END_COATING)
                || prefs.contains(KEY_DRAFT_OUTER_ROUGHNESS)
                || prefs.contains(KEY_DRAFT_END_ROUGHNESS)
                || prefs.contains(KEY_DRAFT_INSULATION)
                || prefs.contains(KEY_DRAFT_CAPACITANCE)
                || prefs.contains(KEY_DRAFT_APPEARANCE);
        if (!hasAnyDraft) {
            currentInputIndex = 0;
            return;
        }

        suppressWatcherCallback = true;
        inputOuterDiameter1.setText(prefs.getString(KEY_DRAFT_OUTER_1, ""));
        inputOuterDiameter2.setText(prefs.getString(KEY_DRAFT_OUTER_2, ""));
        inputOuterDiameter3.setText(prefs.getString(KEY_DRAFT_OUTER_3, ""));
        inputOuterDiameter4.setText(prefs.getString(KEY_DRAFT_OUTER_4, ""));
        inputEllipticity.setText(prefs.getString(KEY_DRAFT_ELLIPTICITY, ""));
        inputConicity.setText(prefs.getString(KEY_DRAFT_CONICITY, ""));
        inputHeight1.setText(prefs.getString(KEY_DRAFT_HEIGHT_1, ""));
        inputHeight2.setText(prefs.getString(KEY_DRAFT_HEIGHT_2, ""));
        inputParallelism.setText(prefs.getString(KEY_DRAFT_PARALLELISM, ""));
        inputWarpage.setText(prefs.getString(KEY_DRAFT_WARPAGE, ""));
        inputVerticalDifference.setText(prefs.getString(KEY_DRAFT_VERTICAL_DIFF, ""));
        inputOuterCoating.setText(prefs.getString(KEY_DRAFT_OUTER_COATING, ""));
        inputEndCoating.setText(prefs.getString(KEY_DRAFT_END_COATING, ""));
        inputOuterRoughness.setText(prefs.getString(KEY_DRAFT_OUTER_ROUGHNESS, ""));
        inputEndRoughness.setText(prefs.getString(KEY_DRAFT_END_ROUGHNESS, ""));
        inputCapacitance.setText(prefs.getString(KEY_DRAFT_CAPACITANCE, ""));
        String apDraft = prefs.getString(KEY_DRAFT_APPEARANCE, "");
        if ("ok".equals(apDraft)) {
            radioAppearancePass.setChecked(true);
        } else if ("not".equals(apDraft)) {
            radioAppearanceFail.setChecked(true);
        } else if (!apDraft.isEmpty()) {
            Boolean legacy = parseAppearance(apDraft);
            if (legacy == null) {
                appearanceRadioGroup.clearCheck();
            } else if (legacy) {
                radioAppearancePass.setChecked(true);
            } else {
                radioAppearanceFail.setChecked(true);
            }
        } else {
            appearanceRadioGroup.clearCheck();
        }
        String insulation = prefs.getString(KEY_DRAFT_INSULATION, "");
        if ("gt".equals(insulation) || "geq".equals(insulation)) {
            radioInsulationGt.setChecked(true);
        } else if ("eq".equals(insulation)) {
            radioInsulationEq.setChecked(true);
        } else if ("lt".equals(insulation)) {
            radioInsulationLt.setChecked(true);
        } else {
            clearInsulationUiSelection();
        }
        suppressWatcherCallback = false;

        refreshFromInputsAndJudge();
        currentInputIndex = Math.max(0, Math.min(
                prefs.getInt(KEY_DRAFT_CURRENT_INDEX, 0),
                LOGICAL_FIELD_COUNT - 1
        ));
    }

    private void saveDraftInputs() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_DRAFT_OUTER_1, inputOuterDiameter1.getText().toString());
        editor.putString(KEY_DRAFT_OUTER_2, inputOuterDiameter2.getText().toString());
        editor.putString(KEY_DRAFT_OUTER_3, inputOuterDiameter3.getText().toString());
        editor.putString(KEY_DRAFT_OUTER_4, inputOuterDiameter4.getText().toString());
        editor.putString(KEY_DRAFT_ELLIPTICITY, inputEllipticity.getText().toString());
        editor.putString(KEY_DRAFT_CONICITY, inputConicity.getText().toString());
        editor.putString(KEY_DRAFT_HEIGHT_1, inputHeight1.getText().toString());
        editor.putString(KEY_DRAFT_HEIGHT_2, inputHeight2.getText().toString());
        editor.putString(KEY_DRAFT_PARALLELISM, inputParallelism.getText().toString());
        editor.putString(KEY_DRAFT_WARPAGE, inputWarpage.getText().toString());
        editor.putString(KEY_DRAFT_VERTICAL_DIFF, inputVerticalDifference.getText().toString());
        editor.putString(KEY_DRAFT_OUTER_COATING, inputOuterCoating.getText().toString());
        editor.putString(KEY_DRAFT_END_COATING, inputEndCoating.getText().toString());
        editor.putString(KEY_DRAFT_OUTER_ROUGHNESS, inputOuterRoughness.getText().toString());
        editor.putString(KEY_DRAFT_END_ROUGHNESS, inputEndRoughness.getText().toString());
        editor.putString(KEY_DRAFT_CAPACITANCE, inputCapacitance.getText().toString());
        Boolean ap = readAppearanceFromUi();
        editor.putString(KEY_DRAFT_APPEARANCE, ap == null ? "" : (ap ? "ok" : "not"));
        Integer ins = readInsulationFromUi();
        if (ins == null) {
            editor.putString(KEY_DRAFT_INSULATION, "");
        } else if (ins == INSULATION_CHOICE_GT) {
            editor.putString(KEY_DRAFT_INSULATION, "gt");
        } else if (ins == INSULATION_CHOICE_EQ) {
            editor.putString(KEY_DRAFT_INSULATION, "eq");
        } else {
            editor.putString(KEY_DRAFT_INSULATION, "lt");
        }
        editor.putInt(KEY_DRAFT_CURRENT_INDEX, currentInputIndex);
        editor.apply();
    }

    private void clearDraftInputs() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, MODE_PRIVATE);
        prefs.edit().clear().apply();
    }

    /**
     * 外径/高度偏差格：有符号整数；{@link DigitsKeyListener} 保证可录 -10、-50 等多位负整数。
     */
    @SuppressWarnings("deprecation")
    private void applySignedIntegerDeviationKeyboard(EditText[] fields) {
        if (fields == null) {
            return;
        }
        final DigitsKeyListener listener = DigitsKeyListener.getInstance(Locale.getDefault(), true, false);
        int raw = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED;
        for (EditText et : fields) {
            if (et == null) {
                continue;
            }
            et.setKeyListener(listener);
            et.setRawInputType(raw);
        }
    }

    private void applyOuterDiameterInputConstraints() {
        applySignedIntegerDeviationKeyboard(new EditText[]{
                inputOuterDiameter1, inputOuterDiameter2, inputOuterDiameter3, inputOuterDiameter4
        });
    }

    private void applyHeightDeviationInputConstraints() {
        applySignedIntegerDeviationKeyboard(new EditText[]{inputHeight1, inputHeight2});
    }

    private void bindAutoJudgeWatchers() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (suppressWatcherCallback) {
                    return;
                }
                refreshFromInputsAndJudge();
            }
        };
        EditText[] fields = getAllInputFields();
        for (int i = 0; i < fields.length; i++) {
            final int arrayIndex = i;
            EditText editText = fields[arrayIndex];
            if (BuildConfig.CIMO_DEVICE) {
                editText.setShowSoftInputOnFocus(false);
                attachCimoHideDigitsFromAccessibilityTree(editText, arrayIndex);
                editText.setOnKeyListener(cimoDataFieldKeyListener);
                editText.setOnTouchListener(cimoDataFieldTouchListener);
            }
            editText.addTextChangedListener(watcher);
            editText.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        currentInputIndex = mapArrayIndexToLogicalIndex(arrayIndex);
                        updateCurrentInputRowHighlight();
                    }
                    if (BuildConfig.CIMO_DEVICE && hasFocus) {
                        v.post(new Runnable() {
                            @Override
                            public void run() {
                                cimoSuppressImeIfFocusWithoutPermission();
                            }
                        });
                    }
                }
            });
        }
        if (insulationRadioGroup != null) {
            insulationRadioGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup group, int checkedId) {
                    currentInputIndex = 15;
                    updateCurrentInputRowHighlight();
                    if (suppressWatcherCallback) {
                        return;
                    }
                    refreshFromInputsAndJudge();
                }
            });
        }
        if (appearanceRadioGroup != null) {
            appearanceRadioGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup group, int checkedId) {
                    currentInputIndex = 17;
                    updateCurrentInputRowHighlight();
                    if (suppressWatcherCallback) {
                        return;
                    }
                    refreshFromInputsAndJudge();
                }
            });
        }
    }

    private EditText[] getAllInputFields() {
        return new EditText[]{
                inputOuterDiameter1, inputOuterDiameter2, inputOuterDiameter3, inputOuterDiameter4,
                inputEllipticity, inputConicity, inputHeight1, inputHeight2, inputParallelism,
                inputWarpage, inputVerticalDifference, inputOuterCoating, inputEndCoating,
                inputOuterRoughness, inputEndRoughness, inputCapacitance
        };
    }

    private static final int LOGICAL_FIELD_COUNT = 18;

    private int mapArrayIndexToLogicalIndex(int arrayIndex) {
        if (arrayIndex < 15) {
            return arrayIndex;
        }
        return arrayIndex + 1;
    }

    private int mapLogicalToArrayIndex(int logicalIndex) {
        if (logicalIndex < 0 || logicalIndex > 17) {
            return -1;
        }
        if (logicalIndex == 15) {
            return -1;
        }
        if (logicalIndex == 17) {
            return -1;
        }
        if (logicalIndex <= 14) {
            return logicalIndex;
        }
        return logicalIndex - 1;
    }

    private int editTextToLogicalIndex(EditText et) {
        if (et == null) {
            return -1;
        }
        EditText[] fields = getAllInputFields();
        for (int i = 0; i < fields.length; i++) {
            if (fields[i] == et) {
                return mapArrayIndexToLogicalIndex(i);
            }
        }
        return -1;
    }

    /**
     * 纯数字语音写入目标逻辑项：优先真实焦点，其次 CIMO 近期触摸格，最后 {@link #currentInputIndex}。
     * 绝缘单选会把逻辑项固化为 15；录入粗糙度等时用焦点/触摸格避免误写。
     */
    private int resolveLogicalIndexForVoiceNumeric() {
        // 逻辑项已在绝缘/外观单选行时，禁止按残留 EditText 焦点把数字写到粗糙度等格
        if (currentInputIndex == 15 || currentInputIndex == 17) {
            return currentInputIndex;
        }
        EditText focused = getStrictlyFocusedMeasurementEditText();
        if (focused != null) {
            int li = editTextToLogicalIndex(focused);
            if (li >= 0) {
                return li;
            }
        }
        if (cimoLastTouchedDataField != null) {
            long age = System.currentTimeMillis() - cimoLastDataFieldTouchTimeMs;
            if (age >= 0L && age < 800L) {
                int li = editTextToLogicalIndex(cimoLastTouchedDataField);
                if (li >= 0) {
                    return li;
                }
            }
        }
        return currentInputIndex;
    }

    private EditText[] getOuterDiameterInputFields() {
        return new EditText[]{inputOuterDiameter1, inputOuterDiameter2, inputOuterDiameter3, inputOuterDiameter4};
    }

    private EditText[] getHeightInputFields() {
        return new EditText[]{inputHeight1, inputHeight2};
    }

    private void refreshFromInputsAndJudge() {
        measurementData = new MeasurementData();
        measurementData.setOuterDeviations(parseOuterDiameterValuesFromInputs());
        measurementData.setEllipticity(roundToIntegerDouble(parseDoubleOrNull(inputEllipticity.getText().toString())));
        measurementData.setConicity(roundToIntegerDouble(parseDoubleOrNull(inputConicity.getText().toString())));
        measurementData.setHeightDeviations(parseHeightDeviationsFromInputs());
        measurementData.setParallelism(roundToIntegerDouble(parseDoubleOrNull(inputParallelism.getText().toString())));
        measurementData.setWarpage(roundToIntegerDouble(parseDoubleOrNull(inputWarpage.getText().toString())));
        measurementData.setVerticalDifference(roundToIntegerDouble(parseDoubleOrNull(inputVerticalDifference.getText().toString())));
        measurementData.setOuterCoatingThickness(roundToTwoDecimals(parseDoubleOrNull(inputOuterCoating.getText().toString())));
        measurementData.setEndCoatingThickness(roundToThreeDecimals(parseDoubleOrNull(inputEndCoating.getText().toString())));
        measurementData.setOuterRoughness(roundToThreeDecimals(parseDoubleOrNull(inputOuterRoughness.getText().toString())));
        measurementData.setEndRoughness(roundToThreeDecimals(parseDoubleOrNull(inputEndRoughness.getText().toString())));
        measurementData.setInsulationChoice(readInsulationFromUi());
        measurementData.setCapacitance(roundToTwoDecimals(parseDoubleOrNull(inputCapacitance.getText().toString())));
        measurementData.setAppearance(readAppearanceFromUi());
        scheduleRefreshTableResultViews();
        saveDraftInputs();
    }

    /** 四格均有有效数时返回长度 4 数组，否则 null。 */
    private double[] parseOuterDiameterValuesFromInputs() {
        EditText[] fields = getOuterDiameterInputFields();
        double[] out = new double[4];
        for (int i = 0; i < fields.length; i++) {
            String raw = fields[i].getText() == null ? "" : fields[i].getText().toString();
            Double v = parseDoubleOrNull(raw);
            if (v == null) {
                return null;
            }
            out[i] = (double) Math.round(v);
        }
        return out;
    }

    /** 两格均有有效数时返回长度 2 数组(整µm)，否则 null。 */
    private double[] parseHeightDeviationsFromInputs() {
        EditText[] fields = getHeightInputFields();
        double[] out = new double[2];
        for (int i = 0; i < fields.length; i++) {
            String raw = fields[i].getText() == null ? "" : fields[i].getText().toString();
            Double v = parseDoubleOrNull(raw);
            if (v == null) {
                return null;
            }
            out[i] = (double) Math.round(v);
        }
        return out;
    }

    private Double parseDoubleOrNull(String input) {
        String value = input == null ? "" : input.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Boolean parseAppearance(String input) {
        String value = input == null ? "" : normalizeSpeechText(input);
        if (value.isEmpty()) {
            return null;
        }
        if (value.contains("不合格")) {
            return false;
        }
        if (value.contains("合格")) {
            return true;
        }
        return null;
    }

    private void refreshTableResultViews() {
        setResultText(resultOuterDiameter, evaluateOuterDeviations(measurementData.getOuterDeviations()));
        setResultText(resultEllipticity, evaluateMax(measurementData.getEllipticity(), ELLIPTICITY_MAX));
        setResultText(resultConicity, evaluateMax(measurementData.getConicity(), CONICITY_MAX));
        setResultText(resultHeight, evaluateHeightDeviations(measurementData.getHeightDeviations()));
        setResultText(resultParallelism, evaluateMax(measurementData.getParallelism(), PARALLELISM_MAX));
        setResultText(resultWarpage, evaluateNoRule(measurementData.getWarpage()));
        setResultText(resultVerticalDifference, evaluateNoRule(measurementData.getVerticalDifference()));
        setResultText(resultOuterCoating, evaluateRange(measurementData.getOuterCoatingThickness(), OUTER_COATING_MIN, OUTER_COATING_MAX));
        setResultText(resultEndCoating, evaluateRange(measurementData.getEndCoatingThickness(), END_COATING_MIN, END_COATING_MAX));
        setResultText(resultOuterRoughness, evaluateMax(measurementData.getOuterRoughness(), ROUGHNESS_OUTER_MAX));
        setResultText(resultEndRoughness, evaluateMax(measurementData.getEndRoughness(), ROUGHNESS_END_MAX));
        setResultText(resultInsulation, evaluateInsulationResultChoice(measurementData.getInsulationChoice()));
        setResultText(resultCapacitance, evaluateLess(measurementData.getCapacitance(), CAPACITANCE_MAX));
        setResultText(resultAppearance, evaluateAppearance(measurementData.isAppearance()));

        if (measurementData.isComplete()) {
            boolean allQualified = "合格".contentEquals(resultOuterDiameter.getText())
                    && "合格".contentEquals(resultEllipticity.getText())
                    && "合格".contentEquals(resultConicity.getText())
                    && "合格".contentEquals(resultHeight.getText())
                    && "合格".contentEquals(resultParallelism.getText())
                    && "合格".contentEquals(resultOuterCoating.getText())
                    && "合格".contentEquals(resultEndCoating.getText())
                    && "合格".contentEquals(resultOuterRoughness.getText())
                    && "合格".contentEquals(resultEndRoughness.getText())
                    && "合格".contentEquals(resultInsulation.getText())
                    && "合格".contentEquals(resultCapacitance.getText())
                    && "合格".contentEquals(resultAppearance.getText());
            setFinalConclusionText("结论：" + (allQualified ? "合格" : "不合格"));
        } else {
            setFinalConclusionText("结论：待判定（数据未录全）");
        }
    }

    private void setFinalConclusionText(CharSequence text) {
        if (finalConclusionTextView == null) {
            return;
        }
        finalConclusionTextView.setText(text);
        applyFinalConclusionAppearance(text);
    }

    /** 结论文案着色：先判「不合格」再判「合格」，避免「不合格」含「合格」子串误判。 */
    private void applyFinalConclusionAppearance(CharSequence text) {
        if (finalConclusionTextView == null) {
            return;
        }
        if (text == null) {
            finalConclusionTextView.setTextColor(ContextCompat.getColor(this, R.color.result_muted));
            return;
        }
        String s = text.toString();
        int colorRes;
        if (s.contains("不合格")) {
            colorRes = R.color.result_fail;
        } else if (s.contains("合格")) {
            colorRes = R.color.result_pass;
        } else {
            colorRes = R.color.result_muted;
        }
        finalConclusionTextView.setTextColor(ContextCompat.getColor(this, colorRes));
    }

    private void setResultText(TextView view, String value) {
        if (view == null) {
            return;
        }
        view.setText(value);
        if ("不合格".equals(value)) {
            view.setTextColor(ContextCompat.getColor(this, R.color.result_fail));
        } else if ("合格".equals(value)) {
            view.setTextColor(ContextCompat.getColor(this, R.color.result_pass));
        } else {
            view.setTextColor(ContextCompat.getColor(this, R.color.result_muted));
        }
    }

    private String evaluateOuterDeviations(double[] values) {
        if (values == null || values.length != 4) {
            return "--";
        }
        for (double v : values) {
            if (v < OUTER_DIAMETER_DEVIATION_MIN || v > OUTER_DIAMETER_DEVIATION_MAX) {
                return "不合格";
            }
        }
        return "合格";
    }

    private String formatOuterDeviationsList(double[] v) {
        if (v == null || v.length != 4) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%d, %d, %d, %d",
                Math.round(v[0]), Math.round(v[1]), Math.round(v[2]), Math.round(v[3]));
    }

    private String evaluateHeightDeviations(double[] values) {
        if (values == null || values.length != 2) {
            return "--";
        }
        for (double v : values) {
            if (v < HEIGHT_DEVIATION_MIN || v > HEIGHT_DEVIATION_MAX) {
                return "不合格";
            }
        }
        return "合格";
    }

    private String formatHeightDeviationsList(double[] v) {
        if (v == null || v.length != 2) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%d, %d", Math.round(v[0]), Math.round(v[1]));
    }

    private String evaluateRange(Double value, double min, double max) {
        if (value == null) return "--";
        return value >= min && value <= max ? "合格" : "不合格";
    }

    private String evaluateMax(Double value, double max) {
        if (value == null) return "--";
        return value <= max ? "合格" : "不合格";
    }

    private String evaluateLess(Double value, double max) {
        if (value == null) return "--";
        return value < max ? "合格" : "不合格";
    }

    private String evaluateInsulationResultChoice(Integer choice) {
        if (choice == null) {
            return "--";
        }
        return (choice == INSULATION_CHOICE_GT) ? "合格" : "不合格";
    }

    private String formatInsulationConclusionValue(Integer choice) {
        if (choice == null) {
            return "--";
        }
        if (choice == INSULATION_CHOICE_GT) {
            return "＞1";
        }
        if (choice == INSULATION_CHOICE_EQ) {
            return "＝1";
        }
        return "＜1";
    }

    private String evaluateAppearance(Boolean value) {
        if (value == null) return "--";
        return value ? "合格" : "不合格";
    }

    /** 翘曲、垂直差等无阈值项：有值则「是否合格」列显示「实测」。 */
    private String evaluateNoRule(Double value) {
        if (value == null) return "--";
        return "实测";
    }

    private void processVoiceForCurrentItem(String voiceText) {
        if (voiceText == null || voiceText.trim().isEmpty()) {
            return;
        }

        String normalized = normalizeSpeechText(voiceText);

        if (tryClearItemByVoice(normalized)) {
            return;
        }
        if (containsClearCommand(normalized)) {
            clearCurrentData();
            return;
        }
        if (containsCancelUploadCommand(normalized)) {
            cancelUploadAndRecognition();
            return;
        }
        if (containsContinueUploadCommand(normalized)) {
            continueUploadAndRecognition();
            return;
        }
        if (containsExportCommand(normalized)) {
            exportToFile();
            return;
        }
        if (containsOpenKeyboardCommand(normalized)) {
            openSoftInputByVoiceCommand();
            return;
        }

        if (BuildConfig.CIMO_DEVICE
                && btnFormChunkPrev != null
                && btnFormChunkPrev.getVisibility() == View.VISIBLE) {
            if (cimoVoiceRequestsFormPageNext(normalized)) {
                cimoAdvanceFormChunkPage(1);
                return;
            }
            if (cimoVoiceRequestsFormPagePrev(normalized)) {
                cimoAdvanceFormChunkPage(-1);
                return;
            }
        }

        String cleanedText = removeControlCommands(normalized);
        if (applyInsulationDiscretePickIfParsed(normalized)) {
            return;
        }
        if (applyInsulationDiscretePickIfParsed(cleanedText)) {
            return;
        }

        if (tryVoiceNumericDataFirst(normalized)) {
            return;
        }

        int targetIndex = resolveFieldIndexByVoice(normalized);
        if (targetIndex >= 0 && !containsAnyNumericToken(normalized)) {
            focusInputByIndex(targetIndex);
            showVoiceStatusToast("已跳转到" + getFieldLabelByIndex(targetIndex));
            return;
        }

        if (!cleanedText.isEmpty()) {
            // 数据优先：当语音文本与设备指令冲突时，先尝试写入数据
            if (applyAppearanceVoiceShortcut(cleanedText)) {
                return;
            }
            boolean applied = parseMeasurementData(cleanedText);
            if (!applied && isVoiceRoutingTargetInsulationRow()) {
                if (applyInsulationDiscretePickIfParsed(cleanedText)) {
                    syncInputsFromMeasurementData();
                    focusInputByIndex(15);
                    showVoiceStatusToast("语音已录入绝缘项");
                    return;
                }
                if (matchesInsulationDiscreteTierPhrase(cleanedText)) {
                    showVoiceStatusToast("请说明：大于1、等于1或小于1");
                    return;
                }
            }
            if (!applied) {
                int logicalForNumeric = BuildConfig.CIMO_DEVICE
                        ? resolveLogicalIndexForVoiceNumeric()
                        : currentInputIndex;
                String numeric = extractFirstNumberToken(cleanedText, logicalForNumeric);
                numeric = sanitizeUnsignedNumericTokenForVoice(numeric, cleanedText, logicalForNumeric);
                EditText numericTarget = BuildConfig.CIMO_DEVICE
                        ? getMeasurementEditTextForLogicalIndex(resolveLogicalIndexForVoiceNumeric())
                        : getFocusedDataInput();
                if (shouldBlockNumericFallbackForNextCommand(normalized, numeric)) {
                    moveFocusToNextInput();
                    return;
                }
                if (numeric != null && shouldDiscardHallucinatedZeroVoice(cleanedText, numeric, logicalForNumeric)) {
                    showVoiceStatusToast("未识别到稳定读数，请重试");
                    return;
                }
                if (numeric != null && numericTarget != null) {
                    String display = formatByFieldIndex(numeric, logicalForNumeric);
                    if (shouldRejectVoiceZeroFormattedDisplay(display, cleanedText, logicalForNumeric)) {
                        showVoiceStatusToast("未识别到稳定读数，请重试");
                        return;
                    }
                    numericTarget.setText(display);
                    if (BuildConfig.CIMO_DEVICE) {
                        focusInputByIndex(logicalForNumeric);
                    } else {
                        numericTarget.requestFocus();
                    }
                    showVoiceStatusToast("语音已写入当前项");
                    return;
                }
            } else {
                syncInputsFromMeasurementData();
                if (BuildConfig.CIMO_DEVICE) {
                    focusInputByIndex(currentInputIndex);
                }
                showVoiceStatusToast("语音已录入当前项");
                return;
            }
        }

        // 数据无法写入时，再处理设备/导航类指令
        if (isLikelyNextCommandIntent(normalized)) {
            moveFocusToNextInput();
            return;
        }
        if (isLikelyPreviousCommandIntent(normalized)) {
            moveFocusToPreviousInput();
            return;
        }

        showVoiceStatusToast("未识别到可写入数据，请先选中输入框或带项目名");
    }

    private boolean applyAppearanceVoiceShortcut(String normalizedText) {
        Boolean appearance = parseAppearanceFromVoice(normalizedText);
        if (appearance == null) {
            return false;
        }
        boolean likelyAppearanceCommand = normalizedText.contains("外观")
                || currentInputIndex == 17
                || isAppearanceFieldFocused()
                || isPureAppearanceCommand(normalizedText);
        if (!likelyAppearanceCommand) {
            return false;
        }
        writeAppearanceByVoiceResult(appearance);
        currentInputIndex = 17;
        focusInputByIndex(17);
        showVoiceStatusToast("语音已录入外观项");
        return true;
    }

    private void writeAppearanceByVoiceResult(boolean appearance) {
        measurementData.setAppearance(appearance);
        setAppearanceUiSelection(appearance);
        saveDraftInputs();
    }

    private Boolean parseAppearanceFromVoice(String normalizedText) {
        if (normalizedText == null || normalizedText.isEmpty()) {
            return null;
        }
        if (normalizedText.matches(".*不(合|和|河)(格|隔).*")) {
            return false;
        }
        if (normalizedText.matches(".*(合|和|河)(格|隔).*")) {
            return true;
        }
        return null;
    }

    private boolean isPureAppearanceCommand(String normalizedText) {
        if (normalizedText == null) {
            return false;
        }
        return normalizedText.matches("^(外观)?不?(合|和|河)(格|隔)$");
    }

    private String removeControlCommands(String text) {
        String normalized = normalizeSpeechText(text);
        normalized = normalized
                .replace("下一项", "")
                .replace("下一向", "")
                .replace("下一像", "")
                .replace("下一项目", "")
                .replace("下一个", "")
                .replace("下个", "")
                .replace("下项", "")
                .replace("下一步", "")
                .replace("下一页", "")
                .replace("下1项", "")
                .replace("下1步", "")
                .replace("上一项", "")
                .replace("上一步", "")
                .replace("上一个", "")
                .replace("上1项", "")
                .replace("清空", "")
                .replace("清除", "")
                .replace("重置", "")
                .replace("全部清空", "")
                .replace("全部清除", "");
        // 兜底去除“下一X”误识别形态，避免进入数值写入流程
        normalized = normalized.replaceAll("下[一1]([项向像步页个]|项目)", "");
        normalized = normalized.replaceAll("上[一1]([项向像步页个]|项目)", "");
        return normalized.trim();
    }

    private void moveFocusToNextInput() {
        if (getAllInputFields().length == 0) {
            return;
        }
        int nextIndex = (currentInputIndex + 1) % LOGICAL_FIELD_COUNT;
        focusInputByIndex(nextIndex);
        showVoiceStatusToast("已切换到下一项");
    }

    private void moveFocusToPreviousInput() {
        if (getAllInputFields().length == 0) {
            return;
        }
        int previousIndex = (currentInputIndex - 1 + LOGICAL_FIELD_COUNT) % LOGICAL_FIELD_COUNT;
        focusInputByIndex(previousIndex);
        showVoiceStatusToast("已切换到上一项");
    }

    private String extractFirstNumberToken(String text) {
        return extractFirstNumberToken(text, -1);
    }

    /**
     * @param logicalFieldHint 逻辑项索引；未知或非测量项时用 -1。外圆/端面涂层、粗糙度、电容等小数项可合并 ASR 拆开的片段。
     */
    private String extractFirstNumberToken(String text, int logicalFieldHint) {
        if (text == null || text.trim().isEmpty()) {
            return null;
        }
        String normalized = normalizeSegmentForNumericParse(text);
        Matcher matcher = Pattern.compile("[-+]?\\d+(?:\\.\\d+)?").matcher(normalized);
        ArrayList<String> matches = new ArrayList<>(4);
        while (matcher.find()) {
            matches.add(matcher.group());
        }
        if (matches.isEmpty()) {
            return null;
        }
        if (isVoiceDecimalMergeLogicalIndex(logicalFieldHint) && matches.size() >= 2) {
            String merged = tryMergeSplitDecimalDigitGroups(matches, logicalFieldHint);
            if (merged != null) {
                return merged;
            }
            String best = pickPreferredAsciiTokenWhenDigitsSplit(matches);
            if (best != null) {
                return best;
            }
        }
        if (matches.size() == 1) {
            return matches.get(0);
        }
        // 口语前多余「零/〇」常被识别成与后面小数割裂的两段，避免把首段 0 当成最终读数
        String first = matches.get(0);
        if ("0".equals(first) || "-0".equals(first)) {
            for (int i = 1; i < matches.size(); i++) {
                String g = matches.get(i);
                if (g.indexOf('.') >= 0) {
                    return g;
                }
            }
        }
        return first;
    }

    /** 语音纯数字落入 coating / roughness / capacitance 时使用合并与择优逻辑（逻辑项 11～14、16）。 */
    private static boolean isVoiceDecimalMergeLogicalIndex(int logicalFieldHint) {
        return (logicalFieldHint >= 11 && logicalFieldHint <= 14) || logicalFieldHint == 16;
    }

    /**
     * 合并失败后仍有多段阿拉伯数字时：优先含小数点的片段；否则取更长的一段（减轻只落到首整数的问题）。
     */
    private static String pickPreferredAsciiTokenWhenDigitsSplit(ArrayList<String> matches) {
        ArrayList<String> candidates = new ArrayList<>(matches);
        if (candidates.size() > 1) {
            candidates.removeIf(g -> g.matches("^[-+]?0(?:\\.0+)?$"));
        }
        if (candidates.isEmpty()) {
            candidates = matches;
        }
        String best = null;
        int bestRank = -1;
        for (String g : candidates) {
            int rank = g.length();
            int dot = g.indexOf('.');
            if (dot >= 0) {
                rank += 10000;
                rank += (g.length() - dot - 1) * 120;
            }
            if (rank > bestRank) {
                bestRank = rank;
                best = g;
            }
        }
        return best;
    }

    /**
     * ASR 易把「三点五」拆成「3」「5」、「零点三二八」拆成「0」「328」；用于涂层/粗糙度/电容小数项。
     */
    private static String tryMergeSplitDecimalDigitGroups(ArrayList<String> matches, int logicalFieldHint) {
        if (!isVoiceDecimalMergeLogicalIndex(logicalFieldHint)) {
            return null;
        }
        if (matches.size() == 2) {
            String a = matches.get(0);
            String b = matches.get(1);
            if (a.contains(".") || b.contains(".")) {
                return null;
            }
            // 三位小数项：零 + 三位尾数 → 0.328（端面涂层/粗糙度；外圆涂层两位小数但 ASR 亦常拆成 0+328）
            if ("0".equals(a) && b.matches("\\d{3}") && isVoiceDecimalMergeLogicalIndex(logicalFieldHint)) {
                return "0." + b;
            }
            // 12 + 345 → 12.345（尾段三位常被拆成独立整数）
            if (a.matches("-?\\d{1,3}") && b.matches("\\d{3}")) {
                try {
                    boolean neg = a.startsWith("-");
                    String core = neg ? a.substring(1) : a;
                    int ip = Integer.parseInt(core);
                    if (ip >= 0 && ip <= 999) {
                        return (neg ? "-" : "") + core + "." + b;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (a.matches("-?\\d{1,2}") && b.matches("\\d{2}")) {
                return a + "." + b;
            }
            // 一段小数：3 + 5 → 3.5（此前无法合并，界面常被格式成 3.00）
            if (a.matches("-?\\d{1,2}") && b.matches("\\d")) {
                try {
                    int ip = Integer.parseInt(a.startsWith("-") ? a.substring(1) : a);
                    int fd = Integer.parseInt(b);
                    if (fd >= 0 && fd <= 9 && ip >= 0 && ip <= 99) {
                        return a + "." + b;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (matches.size() == 3) {
            String a = matches.get(0);
            String b = matches.get(1);
            String c = matches.get(2);
            if (a.contains(".") || b.contains(".") || c.contains(".")) {
                return null;
            }
            // 0 + 32 + 8 → 0.328（末位单独被拆出）
            if ("0".equals(a) && b.matches("\\d{2}") && c.matches("\\d")) {
                return "0." + b + c;
            }
            // 12 + 34 + 5 → 12.345
            if (a.matches("-?\\d{1,3}") && b.matches("\\d{2}") && c.matches("\\d")) {
                try {
                    boolean neg = a.startsWith("-");
                    String core = neg ? a.substring(1) : a;
                    int ip = Integer.parseInt(core);
                    if (ip >= 0 && ip <= 999) {
                        return (neg ? "-" : "") + core + "." + b + c;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (a.matches("-?\\d{1,2}") && b.matches("\\d") && c.matches("\\d")) {
                return a + "." + b + c;
            }
        }
        return null;
    }

    private String normalizeChineseNumbers(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        // 「拾」未在下列正则集合中时「负拾」无法转成 -10。
        text = text.replace('拾', '十');
        Matcher matcher = Pattern.compile("[零〇一二两三四五六七八九十百千万点]+").matcher(text);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String token = matcher.group();
            String converted = convertChineseNumberToken(token);
            matcher.appendReplacement(sb, Matcher.quoteReplacement(converted == null ? token : converted));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    private String convertChineseNumberToken(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        if (token.contains("点")) {
            String[] parts = token.split("点", -1);
            if (parts.length != 2) {
                return null;
            }
            Long intPart = parseChineseInteger(parts[0].isEmpty() ? "零" : parts[0]);
            String fracPart = parseChineseFraction(parts[1]);
            if (intPart == null || fracPart == null) {
                return null;
            }
            return intPart + "." + fracPart;
        }
        Long value = parseChineseInteger(token);
        return value == null ? null : String.valueOf(value);
    }

    private String parseChineseFraction(String token) {
        if (token == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < token.length(); i++) {
            int digit = chineseDigitValue(token.charAt(i));
            if (digit < 0) {
                return null;
            }
            sb.append(digit);
        }
        return sb.length() == 0 ? "0" : sb.toString();
    }

    private Long parseChineseInteger(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        long total = 0L;
        long section = 0L;
        long number = 0L;
        boolean hasUnit = false;
        boolean hasDigit = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            int digit = chineseDigitValue(c);
            if (digit >= 0) {
                number = digit;
                hasDigit = true;
                continue;
            }
            int unit = chineseUnitValue(c);
            if (unit > 0) {
                hasUnit = true;
                if (unit == 10000) {
                    section += number;
                    total += section * unit;
                    section = 0;
                } else {
                    if (number == 0) {
                        number = 1;
                    }
                    section += number * unit;
                }
                number = 0;
                continue;
            }
            return null;
        }
        if (!hasDigit && !hasUnit) {
            return null;
        }
        if (!hasUnit) {
            StringBuilder direct = new StringBuilder();
            for (int i = 0; i < token.length(); i++) {
                int d = chineseDigitValue(token.charAt(i));
                if (d < 0) {
                    return null;
                }
                direct.append(d);
            }
            try {
                return Long.parseLong(direct.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return total + section + number;
    }

    private int chineseDigitValue(char c) {
        switch (c) {
            case '零':
            case '〇':
                return 0;
            case '一':
            case '幺':
                return 1;
            case '二':
            case '两':
                return 2;
            case '三':
                return 3;
            case '四':
                return 4;
            case '五':
                return 5;
            case '六':
                return 6;
            case '七':
                return 7;
            case '八':
                return 8;
            case '九':
                return 9;
            default:
                return -1;
        }
    }

    private int chineseUnitValue(char c) {
        switch (c) {
            case '十':
                return 10;
            case '百':
                return 100;
            case '千':
                return 1000;
            case '万':
                return 10000;
            default:
                return -1;
        }
    }

    private void setupCimoFormChunkPaging() {
        if (!BuildConfig.CIMO_DEVICE) {
            setCimoChunkButtonsVisible(false);
            updateCimoFormScrollEdgePadding();
            return;
        }
        setCimoChunkButtonsVisible(true);
        if (btnFormChunkPrev != null) {
            btnFormChunkPrev.setOnClickListener(v -> cimoAdvanceFormChunkPage(-1));
        }
        if (exportButton != null) {
            exportButton.setVisibility(View.GONE);
        }
        cimoFormPageIndex = 0;
        updateCimoFormScrollEdgePadding();
        if (mainFormScrollView != null) {
            mainFormScrollView.post(() -> {
                cimoApplyFormTableStretchLayout();
                applyCimoFormPageVisibility();
            });
        } else {
            applyCimoFormPageVisibility();
        }
    }

    /**
     * CIMO：可滚动区 fillViewport 下让主表卡片占满视口，表体按行权重复用空白，使当前页可见行拉高不留底。
     */
    private void cimoApplyFormTableStretchLayout() {
        if (!BuildConfig.CIMO_DEVICE || formMainCard == null || formTableBody == null) {
            return;
        }
        View sc = findViewById(R.id.mainScrollFormContent);
        setMatchParentHeight(sc);
        setMatchParentHeight(formMainPanel);
        setLinearHeightWeight(formMainCard, 0, 1f);
        ViewGroup cardInner = (ViewGroup) formTableBody.getParent();
        setMatchParentHeight(cardInner);
        setLinearHeightWeight(formTableBody, 0, 1f);
    }

    private void cimoApplyStretchToVisibleDataRows() {
        if (!BuildConfig.CIMO_DEVICE || formTableBody == null) {
            return;
        }
        int n = countFormDataRows();
        for (int r = 0; r < n; r++) {
            View row = formDataRowView(r);
            boolean vis = row.getVisibility() == View.VISIBLE;
            ViewGroup.LayoutParams rlp0 = row.getLayoutParams();
            if (!(rlp0 instanceof LinearLayout.LayoutParams)) {
                continue;
            }
            LinearLayout.LayoutParams rlp = (LinearLayout.LayoutParams) rlp0;
            if (vis) {
                rlp.height = 0;
                rlp.weight = 1f;
                if (row instanceof LinearLayout) {
                    // CIMO 分页仅显示少量行时，扩大中间数据列占比，减少空白观感。
                    LinearLayout rowLayout = (LinearLayout) row;
                    if (rowLayout.getChildCount() >= 3) {
                        View label = rowLayout.getChildAt(0);
                        View data = rowLayout.getChildAt(1);
                        View result = rowLayout.getChildAt(2);
                        applyCimoColumnWeight(label, CIMO_COL_WEIGHT_LABEL);
                        applyCimoColumnWeight(data, CIMO_COL_WEIGHT_DATA);
                        applyCimoColumnWeight(result, CIMO_COL_WEIGHT_RESULT);
                        // 让输入区控件在行高内尽量铺开，避免下半区出现大片“空行感”。
                        cimoFillRowContentHeight(data);
                        cimoFillRowContentHeight(result);
                    }
                }
            } else {
                rlp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                rlp.weight = 0f;
            }
            row.setLayoutParams(rlp);
        }
    }

    private static void applyCimoColumnWeight(View child, float weight) {
        if (child == null) {
            return;
        }
        ViewGroup.LayoutParams lp0 = child.getLayoutParams();
        if (!(lp0 instanceof LinearLayout.LayoutParams)) {
            return;
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
        lp.width = 0;
        lp.weight = weight;
        child.setLayoutParams(lp);
    }

    private static void setMatchParentHeight(View target) {
        if (target == null) {
            return;
        }
        ViewGroup.LayoutParams lp = target.getLayoutParams();
        if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
            return;
        }
        lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
        target.setLayoutParams(lp);
    }

    private static void setLinearHeightWeight(View target, int height, float weight) {
        if (target == null) {
            return;
        }
        ViewGroup.LayoutParams lp0 = target.getLayoutParams();
        if (!(lp0 instanceof LinearLayout.LayoutParams)) {
            return;
        }
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
        if (lp.height == height && lp.weight == weight) {
            return;
        }
        lp.height = height;
        lp.weight = weight;
        target.setLayoutParams(lp);
    }

    /**
     * CIMO 表行纵向拉伸时，仅「多格数字」行（外径四格、高度两格）内多个 {@link EditText} 共高；
     * 椭圆度等单行 {@link EditText} 若也 {@code MATCH_PARENT} 会占满半屏，形成多余的大块输入区。
     * 项目/结果列 {@link TextView} 保持 {@code WRAP_CONTENT}，避免是否合格列被拉成空带。
     */
    private static void cimoFillRowContentHeight(View container) {
        if (container == null) {
            return;
        }
        if (container instanceof EditText) {
            ViewGroup.LayoutParams lp0 = container.getLayoutParams();
            if (!(lp0 instanceof LinearLayout.LayoutParams)) {
                return;
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
            int h = ViewGroup.LayoutParams.WRAP_CONTENT;
            ViewParent vp = container.getParent();
            if (vp instanceof LinearLayout) {
                LinearLayout rowOrGrid = (LinearLayout) vp;
                if (rowOrGrid.getOrientation() == LinearLayout.HORIZONTAL) {
                    int editChildren = 0;
                    for (int i = 0; i < rowOrGrid.getChildCount(); i++) {
                        if (rowOrGrid.getChildAt(i) instanceof EditText) {
                            editChildren++;
                        }
                    }
                    if (editChildren >= 2) {
                        h = ViewGroup.LayoutParams.MATCH_PARENT;
                    }
                }
            }
            lp.height = h;
            container.setLayoutParams(lp);
            return;
        }
        if (container instanceof RadioGroup) {
            ViewGroup.LayoutParams lp0 = container.getLayoutParams();
            if (!(lp0 instanceof LinearLayout.LayoutParams)) {
                return;
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            container.setLayoutParams(lp);
            return;
        }
        if (container instanceof TextView) {
            ViewGroup.LayoutParams lp0 = container.getLayoutParams();
            if (!(lp0 instanceof LinearLayout.LayoutParams)) {
                return;
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            container.setLayoutParams(lp);
            return;
        }
        if (container instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) container;
            int count = vg.getChildCount();
            for (int i = 0; i < count; i++) {
                cimoFillRowContentHeight(vg.getChildAt(i));
            }
        }
    }

    /** 与左右贴边分页条同宽，避免表格内容滚到按钮下方；非 CIMO 时水平内边距为 0。 */
    private void updateCimoFormScrollEdgePadding() {
        if (mainFormScrollView == null) {
            return;
        }
        int side = 0;
        if (BuildConfig.CIMO_DEVICE && btnFormChunkPrev != null
                && btnFormChunkPrev.getVisibility() == View.VISIBLE) {
            side = (int) getResources().getDimension(R.dimen.form_side_nav_width);
        }
        mainFormScrollView.setPaddingRelative(side, mainFormScrollView.getPaddingTop(), side,
                mainFormScrollView.getPaddingBottom());
    }

    /**
     * CIMO 右侧竖条：非末页为「下一页」；末页（电容+外观同页）改为「导出数据」，与底部大按钮同逻辑。
     */
    private void applyCimoFormSideNextButtonState(int maxPage) {
        if (btnFormChunkNext == null) {
            return;
        }
        boolean onLastPage = cimoFormPageIndex >= maxPage;
        if (btnFormChunkNext instanceof TextView) {
            ((TextView) btnFormChunkNext).setText(onLastPage
                    ? getString(R.string.form_chunk_export_vertical)
                    : getString(R.string.form_chunk_next_vertical));
        }
        btnFormChunkNext.setEnabled(true);
        btnFormChunkNext.setOnClickListener(
                onLastPage ? v -> exportToFile() : v -> cimoAdvanceFormChunkPage(1));
    }

    /** 表体第 N 个数据行对应的第一个逻辑字段下标（与 {@link #formTableRowIndexForLogicalField} 一致）。 */
    private static int cimoFirstLogicalIndexForDataRow(int dataRowIndex) {
        switch (dataRowIndex) {
            case 0:
                return 0;
            case 1:
                return 4;
            case 2:
                return 5;
            case 3:
                return 6;
            case 4:
                return 8;
            case 5:
                return 9;
            case 6:
                return 10;
            case 7:
                return 11;
            case 8:
                return 12;
            case 9:
                return 13;
            case 10:
                return 14;
            case 11:
                return 15;
            case 12:
                return 16;
            default:
                return 0;
        }
    }

    /**
     * 翻到上一/下一页后，将 {@link #currentInputIndex} 同步到当前页首项并聚焦，
     * 否则 {@link #focusInputByIndex(int)} 会按旧逻辑项把 {@link #cimoFormPageIndex} 拽回上一页（闪屏）。
     */
    private void cimoFocusFirstFieldOnCurrentPage() {
        if (!BuildConfig.CIMO_DEVICE || formTableBody == null) {
            return;
        }
        if (cimoFormPageIndex < 0 || cimoFormPageIndex >= CIMO_FORM_PAGE_ROWS.length) {
            return;
        }
        int firstDataRow = CIMO_FORM_PAGE_ROWS[cimoFormPageIndex][0];
        int logical = cimoFirstLogicalIndexForDataRow(firstDataRow);
        focusInputByIndex(logical);
    }

    private boolean cimoVoiceRequestsFormPageNext(String normalized) {
        return "下页".equals(normalized) || normalized.contains("下一页") || normalized.contains("后一页")
                || normalized.contains("下一组") || normalized.contains("后一组");
    }

    private boolean cimoVoiceRequestsFormPagePrev(String normalized) {
        return "上页".equals(normalized) || normalized.contains("上一页") || normalized.contains("前一页")
                || normalized.contains("上一组") || normalized.contains("前一组");
    }

    private void cimoAdvanceFormChunkPage(int delta) {
        if (!BuildConfig.CIMO_DEVICE) {
            return;
        }
        int maxPage = cimoFormLastPageIndex();
        long now = System.currentTimeMillis();
        if (delta > 0) {
            if (cimoFormPageIndex >= maxPage) {
                return;
            }
            if (now - lastCimoFormChunkNextMs < CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS) {
                return;
            }
            cimoFormPageIndex++;
            lastCimoFormChunkNextMs = now;
        } else if (delta < 0) {
            if (cimoFormPageIndex <= 0) {
                return;
            }
            if (now - lastCimoFormChunkPrevMs < CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS) {
                return;
            }
            cimoFormPageIndex--;
            lastCimoFormChunkPrevMs = now;
        } else {
            return;
        }
        applyCimoFormPageVisibility();
        cimoFocusFirstFieldOnCurrentPage();
    }

    /**
     * 与 {@code activity_main.xml} 中 {@code formTableBody} 子节点顺序一致：
     * 0 = 表头（{@code include_form_table_header} 整块），之后为 (数据行, 行下分隔) 成对重复。
     */
    private int countFormDataRows() {
        if (formTableBody == null) {
            return 0;
        }
        int c = formTableBody.getChildCount();
        if (c < 3) {
            return 0;
        }
        return (c - 1) / 2;
    }

    private View formDataRowView(int rowIndex) {
        return formTableBody.getChildAt(1 + rowIndex * 2);
    }

    private View dividerAfterFormRow(int rowIndex) {
        return formTableBody.getChildAt(2 + rowIndex * 2);
    }

    private static int cimoFormLastPageIndex() {
        return CIMO_FORM_PAGE_ROWS.length - 1;
    }

    /** 数据行下标（0..）落在哪一页；无匹配返回 0。 */
    private static int cimoFormPageForDataRow(int dataRowIndex) {
        for (int p = 0; p < CIMO_FORM_PAGE_ROWS.length; p++) {
            int a = CIMO_FORM_PAGE_ROWS[p][0];
            int b = CIMO_FORM_PAGE_ROWS[p][1];
            if (dataRowIndex == a || (b >= 0 && dataRowIndex == b)) {
                return p;
            }
        }
        return 0;
    }

    private boolean isFormTableRowVisibleOnCurrentPage(int rowIndex) {
        int n = countFormDataRows();
        if (n <= 0 || rowIndex < 0 || rowIndex >= n) {
            return false;
        }
        if (cimoFormPageIndex < 0 || cimoFormPageIndex >= CIMO_FORM_PAGE_ROWS.length) {
            return false;
        }
        int a = CIMO_FORM_PAGE_ROWS[cimoFormPageIndex][0];
        int b = CIMO_FORM_PAGE_ROWS[cimoFormPageIndex][1];
        return rowIndex == a || (b >= 0 && b < n && rowIndex == b);
    }

    private void setAllFormRowsVisible(int rowCount) {
        for (int r = 0; r < rowCount; r++) {
            formDataRowView(r).setVisibility(View.VISIBLE);
            dividerAfterFormRow(r).setVisibility(View.VISIBLE);
        }
    }

    private void setCimoChunkButtonsVisible(boolean visible) {
        int v = visible ? View.VISIBLE : View.GONE;
        if (btnFormChunkPrev != null) {
            btnFormChunkPrev.setVisibility(v);
        }
        if (btnFormChunkNext != null) {
            btnFormChunkNext.setVisibility(v);
        }
    }

    private void applyCimoFormPageVisibility() {
        if (formTableBody == null) {
            return;
        }
        int n = countFormDataRows();
        if (n <= 0) {
            return;
        }
        if (!BuildConfig.CIMO_DEVICE) {
            setAllFormRowsVisible(n);
            if (formAppearanceSection != null) {
                formAppearanceSection.setVisibility(View.VISIBLE);
            }
            updateCurrentInputRowHighlight();
            return;
        }
        if (cimoFormPageIndex < 0) {
            cimoFormPageIndex = 0;
        }
        if (cimoFormPageIndex >= CIMO_FORM_PAGE_ROWS.length) {
            cimoFormPageIndex = cimoFormLastPageIndex();
        }
        for (int r = 0; r < n; r++) {
            boolean rowVis = isFormTableRowVisibleOnCurrentPage(r);
            formDataRowView(r).setVisibility(rowVis ? View.VISIBLE : View.GONE);
            boolean divVis;
            if (r < n - 1) {
                divVis = isFormTableRowVisibleOnCurrentPage(r) || isFormTableRowVisibleOnCurrentPage(r + 1);
            } else {
                divVis = isFormTableRowVisibleOnCurrentPage(r);
            }
            dividerAfterFormRow(r).setVisibility(divVis ? View.VISIBLE : View.GONE);
        }
        int maxPage = cimoFormLastPageIndex();
        if (btnFormChunkPrev != null) {
            btnFormChunkPrev.setEnabled(cimoFormPageIndex > 0);
        }
        applyCimoFormSideNextButtonState(maxPage);
        if (formAppearanceSection != null) {
            boolean showAppearance = cimoFormPageIndex >= maxPage;
            if (!showAppearance && isAppearanceInputFocusedOrSelected() && radioAppearancePass != null) {
                radioAppearancePass.clearFocus();
            }
            formAppearanceSection.setVisibility(showAppearance ? View.VISIBLE : View.GONE);
        }
        cimoApplyStretchToVisibleDataRows();
        updateCurrentInputRowHighlight();
    }

    /** 表内数据行与外观行：当前逻辑项对应行浅蓝底，不改变布局尺寸。 */
    private void clearAllFormRowHighlights() {
        if (formTableBody == null) {
            return;
        }
        int n = countFormDataRows();
        for (int r = 0; r < n; r++) {
            formDataRowView(r).setBackgroundColor(Color.TRANSPARENT);
        }
        if (formAppearanceDataRow != null) {
            formAppearanceDataRow.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    private void updateCurrentInputRowHighlight() {
        if (formTableBody == null) {
            return;
        }
        clearAllFormRowHighlights();
        int highlightColor = ContextCompat.getColor(this, R.color.form_row_highlight);
        if (currentInputIndex == 17) {
            if (formAppearanceDataRow != null
                    && formAppearanceDataRow.getVisibility() == View.VISIBLE) {
                formAppearanceDataRow.setBackgroundColor(highlightColor);
            }
            return;
        }
        int row = formTableRowIndexForLogicalField(currentInputIndex);
        int n = countFormDataRows();
        if (row < 0 || row >= n) {
            return;
        }
        View rowView = formDataRowView(row);
        if (rowView.getVisibility() == View.VISIBLE) {
            rowView.setBackgroundColor(highlightColor);
        }
    }

    private static int formTableRowIndexForLogicalField(int logicalIndex) {
        if (logicalIndex <= 3) {
            return 0;
        }
        if (logicalIndex == 4) {
            return 1;
        }
        if (logicalIndex == 5) {
            return 2;
        }
        if (logicalIndex <= 7) {
            return 3;
        }
        if (logicalIndex == 8) {
            return 4;
        }
        if (logicalIndex == 9) {
            return 5;
        }
        if (logicalIndex == 10) {
            return 6;
        }
        if (logicalIndex == 11) {
            return 7;
        }
        if (logicalIndex == 12) {
            return 8;
        }
        if (logicalIndex == 13) {
            return 9;
        }
        if (logicalIndex == 14) {
            return 10;
        }
        if (logicalIndex == 15) {
            return 11;
        }
        if (logicalIndex == 16) {
            return 12;
        }
        // 外观行已移出 formTableBody，分页上视为与「电容」同页（末页）
        return 12;
    }

    private void ensureCimoFormPageShowsLogicalField(int logicalIndex) {
        if (!BuildConfig.CIMO_DEVICE || formTableBody == null) {
            return;
        }
        int row = formTableRowIndexForLogicalField(logicalIndex);
        cimoFormPageIndex = Math.min(cimoFormPageForDataRow(row), cimoFormLastPageIndex());
        applyCimoFormPageVisibility();
    }

    private EditText getFocusedDataInput() {
        // 当前录入项为绝缘/外观单选时，禁止数字语音写入任意测量 EditText（避免串扰）
        if (currentInputIndex == 15 || currentInputIndex == 17) {
            return null;
        }
        View current = getCurrentFocus();
        if (isInsulationInputFocusedOrSelected()) {
            return null;
        }
        if (isAppearanceInputFocusedOrSelected()) {
            return null;
        }
        if (current instanceof EditText) {
            EditText focused = (EditText) current;
            for (EditText input : getAllInputFields()) {
                if (input == focused) {
                    return focused;
                }
            }
        }
        EditText[] fields = getAllInputFields();
        if (fields.length == 0) {
            return null;
        }
        int arrayIndex = mapLogicalToArrayIndex(currentInputIndex);
        if (arrayIndex < 0) {
            return null;
        }
        return fields[arrayIndex];
    }

    /**
     * 仅当焦点真实落在表内 {@link EditText} 上时返回，用于 CIMO 等场景下「数字 = 数据」的判定，
     * 避免与设备按序号的弱焦点/跳转行为混淆。
     */
    private EditText getStrictlyFocusedMeasurementEditText() {
        View current = getCurrentFocus();
        if (isInsulationInputFocusedOrSelected()) {
            return null;
        }
        if (isAppearanceInputFocusedOrSelected()) {
            return null;
        }
        if (current instanceof EditText) {
            EditText focused = (EditText) current;
            for (EditText input : getAllInputFields()) {
                if (input == focused) {
                    return focused;
                }
            }
        }
        return null;
    }

    /**
     * 按「当前逻辑项」{@link #currentInputIndex} 取对应 {@link EditText}，避免分页/隐藏格上焦点仍停在外径旧格时，
     * 语音纯数字误写入已填外径的问题。逻辑 15（绝缘）无 {@link EditText}，返回 null。
     */
    private EditText getMeasurementEditTextForLogicalIndex(int logicalIndex) {
        if (logicalIndex == 15) {
            return null;
        }
        if (logicalIndex == 17) {
            return null;
        }
        int arrayIndex = mapLogicalToArrayIndex(logicalIndex);
        if (arrayIndex < 0) {
            return null;
        }
        EditText[] fields = getAllInputFields();
        if (arrayIndex >= fields.length) {
            return null;
        }
        return fields[arrayIndex];
    }

    /**
     * CIMO / RealWear 等「看见即说」会按无障碍树里 {@link EditText} 的文本注册数字语音命令，
     * 导致说「5」时跳到已显示 5 的外径格。将节点文本与描述与格内数值脱钩，保留界面显示不变。
     */
    private void attachCimoHideDigitsFromAccessibilityTree(final EditText field, final int arrayIndex) {
        field.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                CharSequence hint = ((EditText) host).getHint();
                info.setText(hint != null ? hint : "");
                info.setContentDescription(cimoFieldAccessibilityNameByArrayIndex(arrayIndex));
            }
        });
    }

    /**
     * CIMO 眼镜「看见即说」依赖无障碍节点的可读名称；与界面上的 {@code &gt;1}{@code =1}{@code &lt;1} 并存，
     * 便于设备语音按钮与应用内离线绝缘解析可同时使用。
     */
    private void attachCimoInsulationRadiosDeviceVoiceLabels() {
        if (radioInsulationGt != null) {
            radioInsulationGt.setContentDescription("绝缘性能大于一");
        }
        if (radioInsulationEq != null) {
            radioInsulationEq.setContentDescription("绝缘性能等于一");
        }
        if (radioInsulationLt != null) {
            radioInsulationLt.setContentDescription("绝缘性能小于一");
        }
    }

    private static String cimoFieldAccessibilityNameByArrayIndex(int arrayIndex) {
        switch (arrayIndex) {
            case 0:
                return "外径测点一";
            case 1:
                return "外径测点二";
            case 2:
                return "外径测点三";
            case 3:
                return "外径测点四";
            case 4:
                return "椭圆度";
            case 5:
                return "圆锥度";
            case 6:
                return "高度一";
            case 7:
                return "高度二";
            case 8:
                return "平行度";
            case 9:
                return "翘曲";
            case 10:
                return "垂直差";
            case 11:
                return "外圆涂层厚度";
            case 12:
                return "端面涂层厚度";
            case 13:
                return "外圆粗糙度";
            case 14:
                return "端面粗糙度";
            case 15:
                return "电容";
            default:
                return "测量输入";
        }
    }

    private boolean isMeasurementDataEditText(EditText candidate) {
        if (candidate == null) {
            return false;
        }
        for (EditText f : getAllInputFields()) {
            if (f == candidate) {
                return true;
            }
        }
        return false;
    }

    /**
     * CIMO：在系统/设备全局数字快捷键之前，将可识别为测量数据的字符优先写入表内输入框（数据优先于行号/备注跳转）。
     * 结合 {@link #cimoDataFieldKeyListener}、最后触摸框与 {@link KeyEvent#getNumber()} / {@link KeyEvent#getDisplayLabel()}，覆盖非标准键码。
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (BuildConfig.CIMO_DEVICE && tryCimoPreemptNumericKeyForFocusedField(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean tryCimoPreemptNumericKeyForFocusedField(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }
        EditText et = cimoTargetEditTextForDataKey();
        if (et == null) {
            return false;
        }
        String preview = cimoExtractDataEntryStringFromKeyEvent(event);
        if (preview == null || preview.isEmpty()) {
            return false;
        }
        if (getStrictlyFocusedMeasurementEditText() == null && cimoLastTouchedDataField == et) {
            et.requestFocus();
        }
        return cimoConsumeKeyEventAsDataEntry(et, event);
    }

    /**
     * 数字/小数点等用于测量录入的按键由本方法消费，避免再向上交给设备「第 N 项」一类全局处理。
     */
    private boolean cimoConsumeKeyEventAsDataEntry(EditText et, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }
        String s = cimoExtractDataEntryStringFromKeyEvent(event);
        if (s != null && !s.isEmpty()) {
            insertTextAtEditTextSelection(et, s);
            return true;
        }
        return false;
    }

    private EditText cimoTargetEditTextForDataKey() {
        EditText strict = getStrictlyFocusedMeasurementEditText();
        if (strict != null) {
            return strict;
        }
        if (cimoLastTouchedDataField != null) {
            long age = System.currentTimeMillis() - cimoLastDataFieldTouchTimeMs;
            if (age >= 0L && age < 800L) {
                return cimoLastTouchedDataField;
            }
        }
        return null;
    }

    private String cimoExtractDataEntryStringFromKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return null;
        }
        int meta = event.getMetaState();
        int u = event.getUnicodeChar(meta);
        if (u == 0) {
            u = event.getUnicodeChar(0);
        }
        if (u > 0) {
            char c = (char) u;
            if (isReasonableDataEntryChar(c)) {
                return c == ',' ? "." : String.valueOf(c);
            }
        }
        int code = event.getKeyCode();
        if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) {
            return String.valueOf(code - KeyEvent.KEYCODE_0);
        }
        if (code >= KeyEvent.KEYCODE_NUMPAD_0 && code <= KeyEvent.KEYCODE_NUMPAD_9) {
            return String.valueOf(code - KeyEvent.KEYCODE_NUMPAD_0);
        }
        if (code == KeyEvent.KEYCODE_PERIOD || code == KeyEvent.KEYCODE_NUMPAD_DOT) {
            return ".";
        }
        if (code == KeyEvent.KEYCODE_MINUS || code == KeyEvent.KEYCODE_NUMPAD_SUBTRACT) {
            return "-";
        }
        char kn = event.getNumber();
        if (kn != 0 && isReasonableDataEntryChar(kn)) {
            return kn == ',' ? "." : String.valueOf(kn);
        }
        char kd = event.getDisplayLabel();
        if (kd != 0 && isReasonableDataEntryChar(kd)) {
            return kd == ',' ? "." : String.valueOf(kd);
        }
        return null;
    }

    private static boolean isReasonableDataEntryChar(char ch) {
        return (ch >= '0' && ch <= '9') || ch == '.' || ch == ',' || ch == '-';
    }

    private static void insertTextAtEditTextSelection(EditText et, String s) {
        if (s == null || s.isEmpty() || et == null) {
            return;
        }
        Editable ed = et.getText();
        if (ed == null) {
            return;
        }
        int n = ed.length();
        int st = et.getSelectionStart();
        int en = et.getSelectionEnd();
        if (st < 0) st = 0;
        if (en < 0) en = 0;
        st = Math.min(st, n);
        en = Math.min(en, n);
        int a = Math.min(st, en);
        int b = Math.max(st, en);
        ed.replace(a, b, s);
    }

    /**
     * 仅含读数、无测量项目关键词时抢先写入（含负数口语）；用于「直接说负五 / -10」不写项目名也能落到当前项。
     * CIMO 上亦避免分页后焦点滞留在旧格导致误写。
     */
    private boolean tryVoiceNumericDataFirst(String normalized) {
        if (normalized == null) {
            return false;
        }
        if (isExplicitCimoLineJumpIntent(normalized)) {
            return false;
        }
        String cleaned = removeControlCommands(normalized);
        if (cleaned == null || cleaned.isEmpty()) {
            return false;
        }
        // 绝缘行优先走三档映射，勿把「大于1」解析成纯数字 1 写入残留焦点的粗糙度格
        if (currentInputIndex == 15 || isInsulationInputFocusedOrSelected()) {
            if (applyInsulationDiscretePickIfParsed(cleaned)) {
                return true;
            }
            if (matchesInsulationDiscreteTierPhrase(cleaned)) {
                showVoiceStatusToast("请说明：大于1、等于1或小于1");
                return true;
            }
            return false;
        }
        if (containsMeasurementFieldKeywordForCimoPriority(normalized)) {
            return false;
        }
        if (applyInsulationDiscretePickIfParsed(cleaned)) {
            return true;
        }
        int logical = resolveLogicalIndexForVoiceNumeric();
        String numeric = extractFirstNumberToken(cleaned, logical);
        numeric = sanitizeUnsignedNumericTokenForVoice(numeric, cleaned, logical);
        if (numeric == null) {
            return false;
        }
        if (shouldBlockNumericFallbackForNextCommand(normalized, numeric)) {
            return false;
        }
        if (shouldDiscardHallucinatedZeroVoice(cleaned, numeric, logical)) {
            return false;
        }
        EditText target = getMeasurementEditTextForLogicalIndex(logical);
        if (target == null) {
            return false;
        }
        String display = formatByFieldIndex(numeric, logical);
        if (shouldRejectVoiceZeroFormattedDisplay(display, cleaned, logical)) {
            return false;
        }
        target.setText(display);
        focusInputByIndex(logical);
        showVoiceStatusToast("语音已写入当前项");
        return true;
    }

    private boolean isExplicitCimoLineJumpIntent(String text) {
        String t = normalizeSpeechText(text);
        if (t.isEmpty()) {
            return false;
        }
        if (t.contains("跳到") || t.contains("跳转") || t.contains("切到") || t.contains("切换")) {
            return true;
        }
        if (t.contains("备注") && extractDigitLikePattern(t) != null) {
            return true;
        }
        if (t.matches(".*第[0-9零一二两三四五六七八九十]+[项行个条].*")) {
            return true;
        }
        if (t.matches(".*[行项][0-9零一二两三四五六七八九十]+.*")) {
            return true;
        }
        return false;
    }

    private String extractDigitLikePattern(String t) {
        if (t == null) {
            return null;
        }
        Matcher m = Pattern.compile("[0-9零一二两三四五六七八九十]+").matcher(t);
        if (m.find()) {
            return m.group();
        }
        return null;
    }

    private boolean containsMeasurementFieldKeywordForCimoPriority(String text) {
        String t = normalizeSpeechText(text);
        // 「绝缘＋大于一」等整句应交绝缘三档解析，勿因含「绝缘」阻断 tryVoiceNumericDataFirst 内的绝缘分支
        if (containsInsulationPerformanceKeyword(t) && matchesInsulationDiscreteTierPhrase(t)) {
            return false;
        }
        return t.contains("外径") || t.contains("椭圆度") || t.contains("圆锥度")
                || t.contains("高度") || t.contains("平行度") || t.contains("翘曲")
                || t.contains("垂直差") || t.contains("外圆涂") || t.contains("端面涂")
                || t.contains("外圆粗糙度") || t.contains("端面粗糙度") || t.contains("断面粗糙度")
                || containsInsulationPerformanceKeyword(t) || t.contains("电容")
                || t.contains("外观");
    }

    /**
     * 若文本可解析为绝缘 ＞1/＝1/＜1 三档之一，则勾选单选、刷新判定并聚焦绝缘行。
     *
     * @return 是否已成功应用绝缘档位
     */
    private boolean applyInsulationDiscretePickIfParsed(String text) {
        if (text == null || text.trim().isEmpty()) {
            return false;
        }
        Integer pick = parseInsulationDiscreteFromText(text);
        if (pick == null) {
            return false;
        }
        setInsulationUiSelection(pick);
        currentInputIndex = 15;
        refreshFromInputsAndJudge();
        focusInputByIndex(15);
        showVoiceStatusToast("语音已录入绝缘项");
        return true;
    }

    /**
     * 优先处理绝缘三档语音，避免 CIMO 下「大于一」等被当成纯数字写入其它输入框。
     */
    private boolean applyInsulationVoiceShortcut(String normalized) {
        return applyInsulationDiscretePickIfParsed(normalized);
    }

    private void focusInputByIndex(int logicalIndex) {
        currentInputIndex = Math.max(0, Math.min(logicalIndex, LOGICAL_FIELD_COUNT - 1));
        ensureCimoFormPageShowsLogicalField(currentInputIndex);
        try {
            if (currentInputIndex == 15) {
                if (radioInsulationGt == null) {
                    return;
                }
                radioInsulationGt.requestFocus();
                requestViewOnScreen(radioInsulationGt);
                return;
            }
            if (currentInputIndex == 17) {
                if (radioAppearancePass == null) {
                    return;
                }
                radioAppearancePass.requestFocus();
                requestViewOnScreen(radioAppearancePass);
                return;
            }
            int arrayIndex = mapLogicalToArrayIndex(currentInputIndex);
            if (arrayIndex < 0) {
                return;
            }
            EditText[] fields = getAllInputFields();
            if (arrayIndex >= fields.length) {
                return;
            }
            final EditText target = fields[arrayIndex];
            target.requestFocus();
            target.setSelection(target.getText() == null ? 0 : target.getText().length());
            requestViewOnScreen(target);
        } finally {
            updateCurrentInputRowHighlight();
        }
    }

    private void requestViewOnScreen(final View view) {
        if (view == null) {
            return;
        }
        view.post(() -> {
            view.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, view.getWidth(), view.getHeight()), true);
            scrollMainFormToShowChild(view);
        });
    }

    /** 导出或清空后回到表头区域，避免仍停在屏幕外的滚动位置。 */
    private void scrollMainFormToTop() {
        if (BuildConfig.CIMO_DEVICE) {
            return;
        }
        if (mainFormScrollView == null) {
            return;
        }
        mainFormScrollView.post(() -> mainFormScrollView.smoothScrollTo(0, 0));
    }

    /**
     * 主界面根为 ScrollView 时，仅靠 requestRectangleOnScreen 有时滚不到位，补一层显式滚动。
     */
    private void scrollMainFormToShowChild(View child) {
        if (BuildConfig.CIMO_DEVICE) {
            return;
        }
        if (mainFormScrollView == null || child == null) {
            return;
        }
        View content = mainFormScrollView.getChildAt(0);
        if (content == null) {
            return;
        }
        mainFormScrollView.post(() -> {
            int topInContent = distanceFromAncestorTop(child, content);
            int childH = Math.max(child.getHeight(), child.getMeasuredHeight());
            if (childH <= 0) {
                childH = (int) (48f * getResources().getDisplayMetrics().density + 0.5f);
            }
            int scrollY = mainFormScrollView.getScrollY();
            int paddingTop = mainFormScrollView.getPaddingTop();
            int paddingBottom = mainFormScrollView.getPaddingBottom();
            int viewport = mainFormScrollView.getHeight() - paddingTop - paddingBottom;
            int margin = (int) (72f * getResources().getDisplayMetrics().density + 0.5f);
            int childTopVisible = topInContent - scrollY;
            if (childTopVisible < margin) {
                mainFormScrollView.smoothScrollTo(0, Math.max(0, topInContent - margin));
            } else if (childTopVisible + childH > viewport - margin) {
                int overflow = childTopVisible + childH - (viewport - margin);
                mainFormScrollView.smoothScrollBy(0, overflow);
            }
        });
    }

    private static int distanceFromAncestorTop(View child, View ancestor) {
        int y = 0;
        View v = child;
        while (v != null && v != ancestor) {
            y += v.getTop();
            ViewParent p = v.getParent();
            v = p instanceof View ? (View) p : null;
        }
        return y;
    }

    private void showExportSuccessSnackbar(String summary, File exportedFile) {
        View anchor = exportButton;
        if (anchor == null || anchor.getVisibility() != View.VISIBLE) {
            anchor = mainFormScrollView;
        }
        String pathLine = exportedFile != null ? exportedFile.getAbsolutePath() : "";
        if (anchor == null) {
            Toast.makeText(this, summary + "\n" + pathLine, Toast.LENGTH_LONG).show();
            return;
        }
        if (!pathLine.isEmpty()) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("xlsx", pathLine));
            }
        }
        String msg = pathLine.isEmpty() ? summary : (summary + "\n" + pathLine);
        Snackbar sb = Snackbar.make(anchor, msg, Snackbar.LENGTH_LONG);
        if (exportedFile != null && exportedFile.isFile()) {
            sb.setAction(R.string.snackbar_open_sheet, v -> openExportedSpreadsheet(exportedFile));
        }
        sb.show();
        if (!pathLine.isEmpty()) {
            Toast.makeText(this, R.string.report_copied, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 用 FileProvider 打开本应用写入的 xlsx，避免经浏览器/临时目录中转后被系统清理（Windows 下 IE 缓存找不到文件）。
     */
    private void openExportedSpreadsheet(File file) {
        if (file == null || !file.isFile()) {
            return;
        }
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.snackbar_open_sheet_title)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.export_open_no_app, Toast.LENGTH_LONG).show();
        }
    }

    private boolean containsNextItemCommand(String text) {
        String normalized = normalizeSpeechText(text);
        // CIMO 下「下一页/下一组」为整表分页；通用设备上「下一页」仍作「下一格」
        if (BuildConfig.CIMO_DEVICE
                && (normalized.contains("下一组") || normalized.contains("后一组")
                || normalized.contains("下一页") || normalized.contains("后一页"))) {
            return false;
        }
        if (!BuildConfig.CIMO_DEVICE
                && (normalized.contains("下一组") || normalized.contains("后一组"))) {
            return false;
        }
        return normalized.contains("下一项")
                || normalized.contains("下一向")
                || normalized.contains("下一像")
                || normalized.contains("下一项目")
                || normalized.contains("下一个")
                || normalized.contains("下一步")
                || normalized.contains("下一页")
                || normalized.contains("下1项")
                || normalized.contains("下1步")
                || normalized.contains("下个")
                || normalized.contains("下项")
                || normalized.matches(".*下[一1]([项向像步页个]|项目).*");
    }

    private boolean containsPreviousItemCommand(String text) {
        String normalized = normalizeSpeechText(text);
        if (BuildConfig.CIMO_DEVICE
                && (normalized.contains("上一组") || normalized.contains("前一组")
                || normalized.contains("上一页") || normalized.contains("前一页"))) {
            return false;
        }
        if (!BuildConfig.CIMO_DEVICE
                && (normalized.contains("上一组") || normalized.contains("前一组"))) {
            return false;
        }
        return normalized.contains("上一项")
                || normalized.contains("上一向")
                || normalized.contains("上一像")
                || normalized.contains("上一项目")
                || normalized.contains("上一个")
                || normalized.contains("上一步")
                || normalized.contains("上一页")
                || normalized.contains("上1项")
                || normalized.contains("上1步")
                || normalized.contains("上个")
                || normalized.contains("上项")
                || normalized.matches(".*上[一1]([项向像步页个]|项目).*");
    }

    private boolean isLikelyNextCommandIntent(String normalizedText) {
        if (containsNextItemCommand(normalizedText)) {
            return true;
        }
        String normalized = normalizeSpeechText(normalizedText);
        if (BuildConfig.CIMO_DEVICE && "下页".equals(normalized)) {
            return false;
        }
        if (BuildConfig.CIMO_DEVICE
                && (normalized.contains("下一组") || normalized.contains("后一组")
                || normalized.contains("下一页") || normalized.contains("后一页"))) {
            return false;
        }
        if (!BuildConfig.CIMO_DEVICE
                && (normalized.contains("下一组") || normalized.contains("后一组"))) {
            return false;
        }
        // 常见误识别：把“下一个”识别成“一个/1个”
        return normalized.matches("^(下)?[一1]个$")
                || normalized.matches("^(下)?[一1]项$")
                || normalized.matches("^下个$")
                || normalized.matches("^下项$")
                || normalized.matches("^下步$")
                || normalized.matches("^下页$");
    }

    private boolean isLikelyPreviousCommandIntent(String normalizedText) {
        if (containsPreviousItemCommand(normalizedText)) {
            return true;
        }
        String normalized = normalizeSpeechText(normalizedText);
        if (BuildConfig.CIMO_DEVICE
                && ("上页".equals(normalized) || normalized.contains("上一组") || normalized.contains("前一组")
                || normalized.contains("上一页") || normalized.contains("前一页"))) {
            return false;
        }
        if (!BuildConfig.CIMO_DEVICE
                && (normalized.contains("上一组") || normalized.contains("前一组"))) {
            return false;
        }
        return normalized.matches("^(上)?[一1]个$")
                || normalized.matches("^(上)?[一1]项$")
                || normalized.matches("^上个$")
                || normalized.matches("^上项$")
                || normalized.matches("^上步$")
                || normalized.matches("^上页$");
    }

    private int resolveFieldIndexByVoice(String normalizedText) {
        String text = normalizeSpeechText(normalizedText);
        if (text.isEmpty()) {
            return -1;
        }
        if (text.contains("外径")) return 0;
        if (text.contains("椭圆度")) return 4;
        if (text.contains("圆锥度")) return 5;
        if (text.contains("高度")) return 6;
        if (text.contains("平行度")) return 8;
        if (text.contains("翘曲")) return 9;
        if (text.contains("垂直差")) return 10;
        if (text.contains("外圆涂层厚度") || text.contains("外圆涂厚度")) return 11;
        if (text.contains("端面涂层厚度") || text.contains("端面涂厚度")) return 12;
        if (text.contains("电容")) return 16;
        // 须在「粗糙度」之前：否则一句里同时误带「端面粗糙度」与「绝缘」时会跳到 14 而非绝缘行
        if (text.contains("绝缘性能") || text.contains("缘性能") || text.contains("绝缘")) return 15;
        if (text.contains("外圆粗糙度")) return 13;
        if (text.contains("端面粗糙度") || text.contains("断面粗糙度")) return 14;
        if (text.contains("外观")) return 17;
        return -1;
    }

    private boolean containsAnyNumericToken(String text) {
        return extractFirstNumberToken(text) != null;
    }

    private String getFieldLabelByIndex(int index) {
        switch (index) {
            case 0: return "外径";
            case 1:
            case 2:
            case 3:
                return "外径";
            case 4: return "椭圆度";
            case 5: return "圆锥度";
            case 6:
            case 7:
                return "高度";
            case 8: return "平行度";
            case 9: return "翘曲";
            case 10: return "垂直差";
            case 11: return "外圆涂层厚度";
            case 12: return "端面涂层厚度";
            case 13: return "外圆粗糙度";
            case 14: return "端面粗糙度";
            case 15: return "绝缘性能";
            case 16: return "电容";
            case 17: return "外观";
            default: return "当前项";
        }
    }

    private boolean shouldBlockNumericFallbackForNextCommand(String normalizedText, String numeric) {
        if (numeric == null) {
            return false;
        }
        // “下一个”被误识别时常落成 1，命令语境下阻断写入数字 1
        if (!"1".equals(numeric) && !"1.0".equals(numeric) && !"01".equals(numeric)) {
            return false;
        }
        String normalized = normalizeSpeechText(normalizedText);
        return normalized.contains("下")
                || normalized.contains("个")
                || normalized.contains("项")
                || normalized.contains("步")
                || normalized.contains("页");
    }

    private boolean containsClearCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("清空")
                || normalized.contains("清除")
                || normalized.contains("重置");
    }

    /**
     * 语音：「清空/清除 + 项目名」清空该检验项下全部格；「清空当前项」等清空当前项对应一组数据。
     * 「清空全部/全部清空」已废弃，会提示用分项清空。
     */
    private boolean tryClearItemByVoice(String normalized) {
        if (!normalized.contains("清空") && !normalized.contains("清除")) {
            return false;
        }
        if (normalized.contains("全部清空")
                || normalized.contains("全部清除")
                || normalized.contains("清空全部")
                || normalized.contains("清除全部")) {
            showVoiceStatusToast("请用「清空」加项目名，如：清空外径、清空高度、清空当前项");
            return true;
        }
        if (normalized.contains("当前项")
                || normalized.contains("这一个")
                || normalized.contains("这一项")
                || normalized.contains("本项")) {
            int item = mapLogicalToClearItemKey(currentInputIndex);
            clearEntireLogicalItem(item);
            showVoiceStatusToast("已清空「" + getFieldLabelByIndex(item) + "」");
            return true;
        }
        int item = resolveClearItemKeyword(normalized);
        if (item >= 0) {
            clearEntireLogicalItem(item);
            showVoiceStatusToast("已清空「" + getFieldLabelByIndex(item) + "」");
            return true;
        }
        return false;
    }

    /** 多格同项（外径/高度）时统一映射到该「项目」代表下标。 */
    private int mapLogicalToClearItemKey(int logicalIndex) {
        if (logicalIndex >= 0 && logicalIndex <= 3) {
            return 0;
        }
        if (logicalIndex == 6 || logicalIndex == 7) {
            return 6;
        }
        return Math.max(0, Math.min(logicalIndex, LOGICAL_FIELD_COUNT - 1));
    }

    private int resolveClearItemKeyword(String n) {
        if (n.contains("外圆粗糙度") || n.contains("外圆粗")) {
            return 13;
        }
        if (n.contains("端面粗糙度") || n.contains("断面粗糙度") || n.contains("断面粗")) {
            return 14;
        }
        if (n.contains("外圆涂层") || n.contains("外圆涂厚") || n.contains("外圆涂")) {
            return 11;
        }
        if (n.contains("端面涂层") || n.contains("端面涂厚") || n.contains("端面涂")) {
            return 12;
        }
        if (n.contains("外径")) {
            return 0;
        }
        if (n.contains("椭圆度")) {
            return 4;
        }
        if (n.contains("圆锥度")) {
            return 5;
        }
        if (n.contains("高度")) {
            return 6;
        }
        if (n.contains("平行度")) {
            return 8;
        }
        if (n.contains("翘曲")) {
            return 9;
        }
        if (n.contains("垂直差") || n.contains("垂直度")) {
            return 10;
        }
        if (containsInsulationPerformanceKeyword(n)) {
            return 15;
        }
        if (n.contains("电容")) {
            return 16;
        }
        if (n.contains("外观")) {
            return 17;
        }
        return -1;
    }

    private void clearEntireLogicalItem(int itemKey) {
        itemKey = mapLogicalToClearItemKey(itemKey);
        suppressWatcherCallback = true;
        try {
            if (itemKey >= 0 && itemKey <= 3) {
                inputOuterDiameter1.setText("");
                inputOuterDiameter2.setText("");
                inputOuterDiameter3.setText("");
                inputOuterDiameter4.setText("");
            } else if (itemKey == 4) {
                inputEllipticity.setText("");
            } else if (itemKey == 5) {
                inputConicity.setText("");
            } else if (itemKey == 6) {
                inputHeight1.setText("");
                inputHeight2.setText("");
            } else if (itemKey == 8) {
                inputParallelism.setText("");
            } else if (itemKey == 9) {
                inputWarpage.setText("");
            } else if (itemKey == 10) {
                inputVerticalDifference.setText("");
            } else if (itemKey == 11) {
                inputOuterCoating.setText("");
            } else if (itemKey == 12) {
                inputEndCoating.setText("");
            } else if (itemKey == 13) {
                inputOuterRoughness.setText("");
            } else if (itemKey == 14) {
                inputEndRoughness.setText("");
            } else if (itemKey == 15) {
                clearInsulationUiSelection();
            } else if (itemKey == 16) {
                inputCapacitance.setText("");
            } else if (itemKey == 17) {
                clearAppearanceUiSelection();
            }
        } finally {
            suppressWatcherCallback = false;
        }
        refreshFromInputsAndJudge();
        focusInputByIndex(itemKey == 6 ? 6 : itemKey);
        saveDraftInputs();
    }

    private boolean containsExportCommand(String text) {
        String normalized = normalizeSpeechText(text);
        if (containsContinueUploadCommand(normalized) || containsCancelUploadCommand(normalized)) {
            return false;
        }
        return normalized.contains("导出数据")
                || normalized.contains("导出")
                || normalized.contains("开始导出")
                || normalized.contains("去导出")
                || normalized.contains("提交导出")
                || normalized.contains("保存导出");
    }

    private boolean containsCancelUploadCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("取消导出")
                || normalized.contains("停止导出")
                || normalized.contains("暂停导出")
                || normalized.contains("取消上传")
                || normalized.contains("停止上传")
                || normalized.contains("暂停上传")
                || normalized.contains("取消识别")
                || normalized.contains("停止识别");
    }

    private boolean containsContinueUploadCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("继续导出")
                || normalized.contains("恢复导出")
                || normalized.contains("继续上传")
                || normalized.contains("恢复上传")
                || normalized.contains("继续识别")
                || normalized.contains("恢复识别")
                || normalized.contains("继续录入");
    }

    /**
     * 语音唤起软键盘（与「继续导出」按钮相同效果；CIMO 下会进入允许显示时间窗，避免立即被焦点逻辑收起）。
     */
    private boolean containsOpenKeyboardCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("打开键盘")
                || normalized.contains("开启键盘")
                || normalized.contains("显示键盘")
                || normalized.contains("调出键盘")
                || normalized.contains("弹出键盘")
                || normalized.contains("打开软键盘")
                || normalized.contains("显示软键盘")
                || normalized.contains("软键盘打开")
                || normalized.contains("把键盘打开")
                || normalized.contains("唤出键盘")
                || normalized.contains("出来键盘");
    }

    private void openSoftInputByVoiceCommand() {
        if (BuildConfig.CIMO_DEVICE) {
            cimoShowSoftInputForUserResume();
        } else {
            View target = getFocusedDataInput();
            if (target == null) {
                return;
            }
            postRequestShowSoftInput(target);
        }
        showVoiceStatusToast("已打开键盘");
    }

    private void syncInputsFromMeasurementData() {
        suppressWatcherCallback = true;
        try {
            if (measurementData.getEllipticity() != null) {
                inputEllipticity.setText(formatInteger(measurementData.getEllipticity()));
            }
            if (measurementData.getConicity() != null) {
                inputConicity.setText(formatInteger(measurementData.getConicity()));
            }
            if (measurementData.getHeightDeviations() != null && measurementData.getHeightDeviations().length == 2) {
                double[] hd = measurementData.getHeightDeviations();
                inputHeight1.setText(String.valueOf(Math.round(hd[0])));
                inputHeight2.setText(String.valueOf(Math.round(hd[1])));
            }
            if (measurementData.getParallelism() != null) {
                inputParallelism.setText(formatInteger(measurementData.getParallelism()));
            }
            if (measurementData.getWarpage() != null) {
                inputWarpage.setText(formatInteger(measurementData.getWarpage()));
            }
            if (measurementData.getVerticalDifference() != null) {
                inputVerticalDifference.setText(formatInteger(measurementData.getVerticalDifference()));
            }
            if (measurementData.getOuterCoatingThickness() != null) {
                inputOuterCoating.setText(formatTwoDecimals(measurementData.getOuterCoatingThickness()));
            }
            if (measurementData.getEndCoatingThickness() != null) {
                inputEndCoating.setText(formatDouble(measurementData.getEndCoatingThickness()));
            }
            if (measurementData.getOuterRoughness() != null) {
                inputOuterRoughness.setText(formatThreeDecimals(measurementData.getOuterRoughness()));
            }
            if (measurementData.getEndRoughness() != null) {
                inputEndRoughness.setText(formatThreeDecimals(measurementData.getEndRoughness()));
            }
            if (measurementData.getInsulationChoice() == null) {
                clearInsulationUiSelection();
            } else {
                setInsulationUiSelection(measurementData.getInsulationChoice());
            }
            if (measurementData.getCapacitance() != null) {
                inputCapacitance.setText(formatTwoDecimals(measurementData.getCapacitance()));
            }
            setAppearanceUiSelection(measurementData.isAppearance());
        } finally {
            suppressWatcherCallback = false;
        }
        refreshFromInputsAndJudge();
    }

    private void cancelUploadAndRecognition() {
        cimoAllowVisibleSoftInputUntilMs = 0L;
        cimoHideSoftInput();
        bumpRecognitionSession();
        continuousRecognitionEnabled = false;
        pendingAutoStartRecording = false;
        currentSpeechEndSilenceMs = SPEECH_END_SILENCE_BASE_MS;
        speechDetectedInCurrentRecording = false;
        speechStartHitCount = 0;
        resetVadNoiseTracking();
        cancelAutoStopRecording();
        clearPendingRecognition();
        if (isRecording) {
            forceStopRecordingSilently();
        }
        Toast.makeText(this, R.string.export_flow_cancelled_toast, Toast.LENGTH_SHORT).show();
    }

    private void continueUploadAndRecognition() {
        if (!hasRecordPermission()) {
            Toast.makeText(this, "请先授予录音权限", Toast.LENGTH_SHORT).show();
            requestRecordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }
        if (continuousRecognitionEnabled && isRecording) {
            Toast.makeText(this, R.string.export_flow_busy_toast, Toast.LENGTH_SHORT).show();
            return;
        }

        continuousRecognitionEnabled = true;
        pendingAutoStartRecording = true;
        currentSpeechEndSilenceMs = SPEECH_END_SILENCE_BASE_MS;
        speechDetectedInCurrentRecording = false;
        speechStartHitCount = 0;
        resetVadNoiseTracking();

        if (isServiceBound && recordingService != null) {
            pendingAutoStartRecording = false;
            if (!isRecording) {
                startRecording();
            }
        } else {
            bindRecordingService();
        }
        if (BuildConfig.CIMO_DEVICE) {
            cimoShowSoftInputForUserResume();
        }
        Toast.makeText(this, R.string.export_flow_resumed_toast, Toast.LENGTH_SHORT).show();
    }

    private void checkPermissions() {
        // 检查录音权限
        if (!hasRecordPermission()) {
            requestRecordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
        // INTERNET 是普通权限，不需要运行时申请
    }

    private String audioFilePath;

    private void startRecording() {
        // 检查录音权限
        if (!hasRecordPermission()) {
            Toast.makeText(this, "请先授予录音权限", Toast.LENGTH_SHORT).show();
            requestRecordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }

        if (isRecording) {
            Toast.makeText(this, "录音已在进行中", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!isServiceBound || recordingService == null) {
            pendingAutoStartRecording = true;
            Toast.makeText(this, "正在连接录音服务，请稍候", Toast.LENGTH_SHORT).show();
            bindRecordingService();
            return;
        }

        RecordingService.RecordingResult startResult = recordingService.startRecording();
        if (startResult.successful) {
            pendingAutoStartRecording = false;
            continuousRecognitionEnabled = true;
            audioFilePath = startResult.audioFilePath;
            isRecording = true;
            currentRecordingStartMs = System.currentTimeMillis();
            lastSpeechDetectedMs = currentRecordingStartMs;
            speechStartHitCount = 0;
            speechDetectedInCurrentRecording = false;
            vadSegmentFirstSpeechMs = 0L;
            voiceListeningHintShownThisSegment = false;
            resetVadNoiseTracking();
            scheduleAutoStopRecording();
        } else {
            pendingAutoStartRecording = false;
            isRecording = false;
            Toast.makeText(this, "启动录音失败: " + startResult.errorMessage, Toast.LENGTH_LONG).show();
        }
    }

    private void cimoMarkUserAllowSoftInputForWindow() {
        cimoAllowVisibleSoftInputUntilMs = System.currentTimeMillis() + 3000L;
    }

    /**
     * 仅在用户主动操作（「继续导出」或语音「打开键盘」等）时弹出软键盘；不会随自动/连续 {@link #startRecording()} 被调用。
     */
    private void cimoShowSoftInputForUserResume() {
        if (!BuildConfig.CIMO_DEVICE) {
            return;
        }
        cimoMarkUserAllowSoftInputForWindow();
        View target = getStrictlyFocusedMeasurementEditText();
        if (target == null) {
            int arr = mapLogicalToArrayIndex(currentInputIndex);
            if (arr >= 0) {
                EditText[] list = getAllInputFields();
                if (arr < list.length) {
                    target = list[arr];
                }
            }
        }
        if (target == null) {
            return;
        }
        postRequestShowSoftInput(target);
    }

    private void postRequestShowSoftInput(View showTarget) {
        if (showTarget == null) {
            return;
        }
        showTarget.post(() -> {
            showTarget.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(showTarget, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    /**
     * 若焦点落到输入框且并非用户刚允许显示软键盘，则主动收起，抑制定制 ROM 强制弹出。
     */
    private void cimoSuppressImeIfFocusWithoutPermission() {
        if (!BuildConfig.CIMO_DEVICE) {
            return;
        }
        if (System.currentTimeMillis() <= cimoAllowVisibleSoftInputUntilMs) {
            return;
        }
        cimoHideSoftInput();
    }

    private void cimoHideSoftInput() {
        if (!BuildConfig.CIMO_DEVICE) {
            return;
        }
        View t = getCurrentFocus();
        if (t == null) {
            t = getWindow().getDecorView();
        }
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(t.getWindowToken(), 0);
        }
    }

    private void stopRecording() {
        cancelAutoStopRecording();
        if (isRecording) {
            if (!isServiceBound || recordingService == null) {
                isRecording = false;
                Toast.makeText(this, "录音服务未连接", Toast.LENGTH_SHORT).show();
                return;
            }

            RecordingService.RecordingResult stopResult;
            try {
                stopResult = recordingService.stopRecording();
            } catch (Throwable t) {
                isRecording = false;
                Toast.makeText(this, "录音停止异常: " + t.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
                return;
            }
            isRecording = false;
            audioFilePath = stopResult.audioFilePath;

            if (!stopResult.successful) {
                Toast.makeText(this, "录音停止失败: " + stopResult.errorMessage, Toast.LENGTH_SHORT).show();
                return;
            }

            final String currentAudioPath = audioFilePath;
            final boolean hasSpeech = speechDetectedInCurrentRecording;
            speechDetectedInCurrentRecording = false;

            // 先进入下一轮采集，再在后台处理当前音频识别，缩短体感延迟
            if (continuousRecognitionEnabled) {
                scheduleNextRecognitionRound();
            }
            java.io.File segmentFile = currentAudioPath != null ? new java.io.File(currentAudioPath) : null;
            boolean worthOfflineDecode = hasSpeech
                    || (segmentFile != null && segmentFile.exists()
                    && segmentFile.length() >= MIN_AUDIO_BYTES_TO_RETRY_ASR_WITHOUT_VAD);
            if (!worthOfflineDecode) {
                return;
            }
            enqueueRecognition(currentAudioPath);
        } else {
            Toast.makeText(this, "未在录音", Toast.LENGTH_SHORT).show();
        }
    }

    private void enqueueRecognition(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) {
            return;
        }
        final long sessionId = getRecognitionSessionId();
        boolean shouldStartNow;
        synchronized (recognitionLock) {
            if (recognitionInProgress) {
                while (pendingRecognitionSegments.size() >= MAX_PENDING_ASR_SEGMENTS) {
                    pendingRecognitionSegments.removeFirst();
                }
                pendingRecognitionSegments.addLast(audioPath);
                return;
            }
            recognitionInProgress = true;
            shouldStartNow = true;
        }
        if (shouldStartNow) {
            submitRecognitionTask(audioPath, sessionId);
        }
    }

    private void submitRecognitionTask(final String audioPath, final long sessionId) {
        recognitionExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                    processRecognition(audioPath, sessionId);
                } finally {
                    drainPendingRecognition(sessionId);
                }
            }
        });
    }

    private void processRecognition(final String audioPath, final long sessionId) {
        try {
            if (!isRecognitionSessionValid(sessionId)) {
                            return;
                        }
            java.io.File audioFile = new java.io.File(audioPath);
            if (!audioFile.exists() || audioFile.length() == 0) {
                return;
            }
            final AsrResult asrResult = recognizeWithOfflineEngine(audioPath);
            final String enhancedVoiceText = asrResult.successful
                    ? AsrTextPostProcessor.enhance(asrResult.text)
                    : null;

            if (!isRecognitionSessionValid(sessionId)) {
                return;
            }
            runOnUiThreadSafe(new Runnable() {
                            @Override
                            public void run() {
                    if (!isRecognitionSessionValid(sessionId)) {
                        return;
                    }
                    if (!asrResult.successful) {
                        if (isFatalAsrError(asrResult.errorCode)) {
                            continuousRecognitionEnabled = false;
                            pendingAutoStartRecording = false;
                            cancelAutoStopRecording();
                            clearPendingRecognition();
                            if (isRecording) {
                                forceStopRecordingSilently();
                            }
                            boolean skipDuplicateModelToast = asrResult.errorCode
                                    == OfflineAsrEngine.ERROR_MODEL_NOT_FOUND
                                    && notifiedOfflineModelMissing;
                            if (asrResult.errorCode == OfflineAsrEngine.ERROR_MODEL_NOT_FOUND) {
                                notifiedOfflineModelMissing = true;
                            }
                            if (!skipDuplicateModelToast) {
                                Toast.makeText(MainActivity.this, asrResult.errorMessage, Toast.LENGTH_LONG).show();
                            }
                        } else if (isTransientAsrError(asrResult.errorCode)) {
                            adaptRecordingWindow(false);
                        } else {
                            adaptRecordingWindow(false);
                            showVoiceStatusToast("识别服务波动，自动重试中…");
                        }
                        return;
                    }
                    adaptRecordingWindow(true);
                    processVoiceForCurrentItem(enhancedVoiceText);
                }
            });
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    private void drainPendingRecognition(long sessionId) {
        String nextAudioPath;
        synchronized (recognitionLock) {
            if (!isRecognitionSessionValid(sessionId)) {
                recognitionInProgress = false;
                pendingRecognitionSegments.clear();
                return;
            }
            nextAudioPath = pendingRecognitionSegments.pollFirst();
            if (nextAudioPath == null || !continuousRecognitionEnabled) {
                recognitionInProgress = false;
                return;
            }
        }
        submitRecognitionTask(nextAudioPath, sessionId);
    }

    private void clearPendingRecognition() {
        synchronized (recognitionLock) {
            pendingRecognitionSegments.clear();
            recognitionInProgress = false;
        }
    }

    private synchronized long getRecognitionSessionId() {
        return recognitionSessionId;
    }

    private synchronized long bumpRecognitionSession() {
        recognitionSessionId++;
        return recognitionSessionId;
    }

    private synchronized boolean isRecognitionSessionValid(long sessionId) {
        return recognitionSessionId == sessionId;
    }

    private AsrResult recognizeWithOfflineEngine(String audioPath) {
        if (offlineAsrEngine == null) {
            return new AsrResult(false, "", OfflineAsrEngine.ERROR_INIT, "离线识别未初始化");
        }
        boolean useGrammarConstrainedPath = !isVoiceDecimalMergeLogicalIndex(currentInputIndex);
        OfflineAsrEngine.Result result = offlineAsrEngine.recognizeFile(audioPath, useGrammarConstrainedPath);
        return new AsrResult(result.successful, result.text, result.errorCode, result.errorMessage);
    }

    private boolean isFatalAsrError(int errorCode) {
        return errorCode == OfflineAsrEngine.ERROR_MODEL_NOT_FOUND
                || errorCode == OfflineAsrEngine.ERROR_INIT;
    }

    private boolean isTransientAsrError(int errorCode) {
        return errorCode == OfflineAsrEngine.ERROR_EMPTY_RESULT
                || errorCode == OfflineAsrEngine.ERROR_DECODE
                || errorCode == OfflineAsrEngine.ERROR_RUNTIME;
    }

    private void adaptRecordingWindow(boolean recognitionSuccess) {
        if (recognitionSuccess) {
            currentSpeechEndSilenceMs = Math.max(MIN_SPEECH_END_SILENCE_MS,
                    currentSpeechEndSilenceMs - SPEECH_END_SILENCE_ADJUST_DOWN_MS);
        } else {
            currentSpeechEndSilenceMs = Math.min(MAX_SPEECH_END_SILENCE_MS,
                    currentSpeechEndSilenceMs + SPEECH_END_SILENCE_ADJUST_UP_MS);
        }
    }


    private static boolean isTextFieldTextEmpty(EditText et) {
        if (et == null) {
            return true;
        }
        CharSequence t = et.getText();
        return t == null || t.toString().trim().isEmpty();
    }

    private static boolean isValidHeightNumber(EditText et) {
        if (et == null || et.getText() == null) {
            return false;
        }
        String s = et.getText().toString().trim();
        // 高度两格为偏差整µm（可负）
        return s.matches("[-+]?\\d+");
    }

    /**
     * 启动时优先跳到最上方未填项；若已全部填写，则保持当前索引。
     */
    private int resolveInitialFocusIndex() {
        int firstMissing = findFirstMissingInputLogicalIndexForExport();
        if (firstMissing >= 0) {
            currentInputIndex = firstMissing;
            return firstMissing;
        }
        currentInputIndex = Math.max(0, Math.min(currentInputIndex, LOGICAL_FIELD_COUNT - 1));
        return currentInputIndex;
    }

    /**
     * 自表头向下扫描，返回第一个未填项的逻辑下标；均可导出时返回 -1。
     * 外径/高度 各格均需数字；绝缘需三选其一；外观需可解析为合格或不合格。
     */
    private int findFirstMissingInputLogicalIndexForExport() {
        EditText[] od = getOuterDiameterInputFields();
        for (int i = 0; i < od.length; i++) {
            if (isTextFieldTextEmpty(od[i])) {
                return i;
            }
        }
        if (isTextFieldTextEmpty(inputEllipticity)) {
            return 4;
        }
        if (isTextFieldTextEmpty(inputConicity)) {
            return 5;
        }
        EditText[] heights = getHeightInputFields();
        for (int i = 0; i < heights.length; i++) {
            if (isTextFieldTextEmpty(heights[i]) || !isValidHeightNumber(heights[i])) {
                return 6 + i;
            }
        }
        if (isTextFieldTextEmpty(inputParallelism)) {
            return 8;
        }
        if (isTextFieldTextEmpty(inputWarpage)) {
            return 9;
        }
        if (isTextFieldTextEmpty(inputVerticalDifference)) {
            return 10;
        }
        if (isTextFieldTextEmpty(inputOuterCoating)) {
            return 11;
        }
        if (isTextFieldTextEmpty(inputEndCoating)) {
            return 12;
        }
        if (isTextFieldTextEmpty(inputOuterRoughness)) {
            return 13;
        }
        if (isTextFieldTextEmpty(inputEndRoughness)) {
            return 14;
        }
        if (readInsulationFromUi() == null) {
            return 15;
        }
        if (isTextFieldTextEmpty(inputCapacitance)) {
            return 16;
        }
        if (readAppearanceFromUi() == null) {
            return 17;
        }
        return -1;
    }

    private void exportToFile() {
        // 优先导出到系统公共“文档”目录（文件管理器可直接查看）
        // 恢复原有导出方式：优先应用专属外部目录，失败再落应用内部目录
        File directory = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (directory == null) {
            directory = new File(getFilesDir(), "VoiceRecorder");
        }
        if (!directory.exists() && !directory.mkdirs()) {
            Toast.makeText(this, "无法创建目录", Toast.LENGTH_LONG).show();
            return;
        }

        int firstMissing = findFirstMissingInputLogicalIndexForExport();
        if (firstMissing >= 0) {
            focusInputByIndex(firstMissing);
            String label = getFieldLabelByIndex(firstMissing);
            Toast.makeText(this, getString(R.string.export_toast_after_fill, label), Toast.LENGTH_LONG).show();
            return;
        }

        SharedPreferences prefs = getSharedPreferences(EXPORT_PREFS_NAME, MODE_PRIVATE);
        int docIndex = prefs.getInt(KEY_EXPORT_DOC_INDEX, 1);
        int partCount = prefs.getInt(KEY_EXPORT_PART_COUNT, 0);
        if (partCount >= MAX_PARTS_PER_DOCUMENT) {
            docIndex++;
            partCount = 0;
        }

        String fileName = String.format(Locale.getDefault(), "终检检验表_%03d.xlsx", docIndex);
        File file = new File(directory, fileName);
        boolean isNewDocument = partCount == 0 || !file.exists();
        int currentPartNo = partCount + 1;

        try {
            refreshFromInputsAndJudge();
            FinalInspectionXlsxExport.RowData rowData = buildInspectionExportRow(currentPartNo);
            if (isNewDocument) {
                FinalInspectionXlsxExport.createWorkbookWithFirstDataRow(file, docIndex, rowData);
            } else {
                FinalInspectionXlsxExport.appendDataRow(file, rowData);
            }

            partCount++;
            boolean switchedToNextDocument = false;
            if (partCount >= MAX_PARTS_PER_DOCUMENT) {
                partCount = 0;
                docIndex++;
                switchedToNextDocument = true;
                ensureNextDocumentPrepared(directory, docIndex);
            }

            prefs.edit()
                    .putInt(KEY_EXPORT_DOC_INDEX, docIndex)
                    .putInt(KEY_EXPORT_PART_COUNT, partCount)
                    .remove(LEGACY_KEY_EXPORT_DOC_SIGNATURES)
                    .apply();

            String message = switchedToNextDocument
                    ? getString(R.string.export_success_doc_switched)
                    : getString(
                            R.string.export_success_part, currentPartNo, MAX_PARTS_PER_DOCUMENT);
            showExportSuccessSnackbar(message, file);
            startNewInputRoundAfterExport();
        } catch (Throwable e) {
            e.printStackTrace();
            String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            Toast.makeText(this, getString(R.string.export_failed_detail, detail), Toast.LENGTH_LONG).show();
        }
    }

    private FinalInspectionXlsxExport.RowData buildInspectionExportRow(int partNo) {
        FinalInspectionXlsxExport.RowData r = new FinalInspectionXlsxExport.RowData();
        r.partNo = String.valueOf(partNo);
        r.outer1 = textOf(inputOuterDiameter1);
        r.outer2 = textOf(inputOuterDiameter2);
        r.outer3 = textOf(inputOuterDiameter3);
        r.outer4 = textOf(inputOuterDiameter4);
        r.ellipticity = textOf(inputEllipticity);
        r.conicity = textOf(inputConicity);
        r.height1 = textOf(inputHeight1);
        r.height2 = textOf(inputHeight2);
        r.parallelism = textOf(inputParallelism);
        r.warpage = textOf(inputWarpage);
        r.verticalDiff = textOf(inputVerticalDifference);
        r.outerCoat = textOf(inputOuterCoating);
        r.endCoat = textOf(inputEndCoating);
        r.outerRough = textOf(inputOuterRoughness);
        r.endRough = textOf(inputEndRoughness);
        r.insulation = formatInsulationConclusionValue(measurementData.getInsulationChoice());
        r.capacitance = textOf(inputCapacitance);
        r.appearance = appearanceValueForExport();
        r.conclusion = (finalConclusionTextView == null || finalConclusionTextView.getText() == null)
                ? "" : finalConclusionTextView.getText().toString().trim();
        r.remarks = "";
        return r;
    }

    private String textOf(TextView view) {
        return view == null || view.getText() == null ? "" : view.getText().toString().trim();
    }

    /** 与导出列「外观」内容一致：合格 / 不合格，未选为空。 */
    private String appearanceValueForExport() {
        Boolean a = readAppearanceFromUi();
        if (a == null) {
            return "";
        }
        return a ? "合格" : "不合格";
    }

    private void ensureNextDocumentPrepared(File directory, int nextDocIndex) {
        File nextFile = new File(directory, String.format(Locale.getDefault(), "终检检验表_%03d.xlsx", nextDocIndex));
        if (nextFile.exists()) {
            return;
        }
        try {
            FinalInspectionXlsxExport.createEmptyTemplate(nextFile, nextDocIndex);
        } catch (IOException ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(dismissSplashRunnable);
        mainHandler.removeCallbacks(refreshTableDebouncedRunnable);
        super.onDestroy();
        bumpRecognitionSession();
        clearPendingRecognition();
        forceStopRecordingSilently();
        recognitionExecutor.shutdownNow();
        unbindRecordingService();
    }

    @Override
    protected void onPause() {
        super.onPause();
        // 保持后台监听，不在 onPause 主动打断采集流程
        saveDraftInputs();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isServiceBound) {
            bindRecordingService();
        }
        if (recordingService != null) {
            isRecording = recordingService.isRecording();
        }
        boolean hasAudioPermission =
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        if (hasAudioPermission && !isRecording) {
            requestAutoStartRecording();
        }

        refreshTableResultViews();
    }

    private void showPermissionSettingsDialog() {
        new AlertDialog.Builder(this)
                .setTitle("需要录音权限")
                .setMessage("当前录音权限被永久拒绝，请到系统设置中手动开启麦克风权限。")
                .setPositiveButton("去设置", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void appendInspectionLine(StringBuilder sb, String item, String value, String limit, boolean qualified) {
        sb.append(item)
                .append(": ")
                .append(value)
                .append(" | 要求: ")
                .append(limit)
                .append(" | 判定: ")
                .append(qualified ? "合格" : "不合格")
                .append("\n");
    }

    private String formatByFieldIndex(String rawNumber, int fieldIndex) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) {
            return rawNumber;
        }
        try {
            BigDecimal decimal = new BigDecimal(rawNumber.trim());
            if (isIntegerField(fieldIndex)) {
                return decimal.setScale(0, RoundingMode.HALF_UP).toPlainString();
            }
            if (fieldIndex == 11 || fieldIndex == 16) {
                return decimal.setScale(2, RoundingMode.HALF_UP).toPlainString();
            }
            if (fieldIndex == 12 || fieldIndex == 13 || fieldIndex == 14) {
                return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
            }
            return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException ignored) {
            return rawNumber;
        }
    }

    private boolean isIntegerField(int fieldIndex) {
        // 外径(0~3)与高度(6,7)为偏差整µm；4~5、8~10 为其它整数 μm/mm
        return fieldIndex >= 0 && fieldIndex <= 10;
    }

    private String formatDouble(Double value) {
        if (value == null) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%.3f", value);
    }

    private String formatInteger(Double value) {
        if (value == null) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%.0f", value);
    }

    private String formatTwoDecimals(Double value) {
        if (value == null) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%.2f", value);
    }

    private String formatThreeDecimals(Double value) {
        if (value == null) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%.3f", value);
    }

    private void bindRecordingService() {
        Intent intent = new Intent(this, RecordingService.class);
        bindService(intent, recordingServiceConnection, Context.BIND_AUTO_CREATE);
    }

    private void unbindRecordingService() {
        if (isServiceBound) {
            unbindService(recordingServiceConnection);
            isServiceBound = false;
            recordingService = null;
        }
    }

    private void forceStopRecordingSilently() {
        bumpRecognitionSession();
        continuousRecognitionEnabled = false;
        speechDetectedInCurrentRecording = false;
        speechStartHitCount = 0;
        resetVadNoiseTracking();
        cancelAutoStopRecording();
        clearPendingRecognition();
        if (recordingService != null && recordingService.isRecording()) {
            recordingService.forceStopRecordingSilently();
        }
        isRecording = false;
    }

    private boolean hasRecordPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestAutoStartRecording() {
        if (!hasRecordPermission()) {
            return;
        }
        if (autoStartAttempted) {
            return;
        }
        autoStartAttempted = true;
        currentSpeechEndSilenceMs = SPEECH_END_SILENCE_BASE_MS;
        speechDetectedInCurrentRecording = false;
        speechStartHitCount = 0;
        resetVadNoiseTracking();
        continuousRecognitionEnabled = true;
        pendingAutoStartRecording = true;
        if (isServiceBound && recordingService != null) {
            pendingAutoStartRecording = false;
            startRecording();
        } else {
            bindRecordingService();
        }
    }

    private void scheduleAutoStopRecording() {
        cancelAutoStopRecording();
        mainHandler.postDelayed(autoStopRunnable, SPEECH_MONITOR_INTERVAL_MS);
    }

    private void cancelAutoStopRecording() {
        mainHandler.removeCallbacks(autoStopRunnable);
    }

    /** CIMO AR 眼镜风味：启动画面临时底部提示「适用于 …」（文案由 cimo/res 覆盖）。 */
    private void attachCimoSplashDeviceScopeLabelIfNeeded() {
        if (!BuildConfig.CIMO_DEVICE || splashOverlay == null || !(splashOverlay instanceof FrameLayout)) {
            return;
        }
        String scope = getString(R.string.cimo_device_scope).replace("\u200b", "").trim();
        if (scope.isEmpty()) {
            return;
        }
        TextView tv = new TextView(this);
        tv.setText(scope);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tv.setTextColor(0xE6FFFFFF);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        lp.bottomMargin = Math.round(24f * getResources().getDisplayMetrics().density);
        tv.setLayoutParams(lp);
        ((FrameLayout) splashOverlay).addView(tv);
    }

    /** VAD 固定下限：CIMO 设备略降，减轻小声不触发「有声」导致整条识别被丢弃。 */
    private static int vadFloorFixedMinimum() {
        return BuildConfig.CIMO_DEVICE ? SPEECH_AMPLITUDE_THRESHOLD_CIMO : SPEECH_AMPLITUDE_THRESHOLD;
    }

    private void resetVadNoiseTracking() {
        vadLevelEma = 0f;
        vadNoiseFloor = 0f;
    }

    private void runOnUiThreadSafe(Runnable action) {
        if (action == null) {
            return;
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    return;
                }
                if (isDestroyed()) {
                    return;
                }
                action.run();
            }
        });
    }

    private String normalizeSpeechText(String text) {
        if (text == null) {
            return "";
        }
        /*
         * 禁止全局「点」→「.」：会破坏「零点八」「二点零一」等中文小数，
         * normalizeChineseNumbers 无法整块匹配，端面粗糙度/电容等会变成 0 或错数。
         * 小数点仅在 {@link #normalizeChineseNumbers} / 数值链中处理。
         */
        String normalized = text.toLowerCase(Locale.ROOT);
        normalized = normalized
                .replace("逗号", ",")
                .replace("豆号", ",")
                .replace("顿号", ",");
        normalized = normalizeDecimalSeparators(normalized);
        normalized = normalizeFullwidthNumberCharsToAscii(normalized);
        return normalized
                .replace("！", "")
                .replace("!", "")
                .replace("？", "")
                .replace("?", "")
                .replace(" ", "")
                .replace("　", "")
                .trim();
    }

    private String normalizeDecimalSeparators(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String normalized = text
                .replace('，', ',')
                .replace('．', '.');
        // 保留逗号作为分隔符；句号统一为小数点
        normalized = normalized.replace('。', '.');
        return normalized;
    }

    /**
     * 将全角数字、全角加减号转为 ASCII，否则 {@code \\d} 无法匹配，如「－１０」「负１０」无法解析为 -10。
     */
    private String normalizeFullwidthNumberCharsToAscii(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '０' && c <= '９') {
                sb.append((char) (c - '０' + '0'));
            } else if (c == '＋') {
                sb.append('+');
            } else if (c == '－' || c == '\uFE63' || c == '\u2212'
                    || c == '\u2013' || c == '\u2014' || c == '\u2015') {
                // en dash / em dash / horizontal bar → ASCII 负号，利于 [-+]?\d 解析
                sb.append('-');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 语音识别里「负」「减」「零下」等作负号；须在 {@link #normalizeChineseNumbers} 前调用，
     * 使「负三」「零下十」先变为「-三」「-十」再参与中文数字解析。
     */
    private String normalizeSpokenMinusForNumberParse(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String s = text
                .replace('\uFF0D', '-')
                .replace('\uFE63', '-')
                .replace('\u2212', '-')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2015', '-');
        // 口语常说「零下十」「零下10」表示 -10（外径/高度偏差场景）； lookahead 含「拾」以免「负拾」无法先行变成「-拾」。
        s = Pattern.compile("零下\\s*(?=[0-9零〇一二两三四五六七八九十拾.])")
                .matcher(s)
                .replaceAll("-");
        // 负/减 + 可选「的」（负的十）；须含「拾」，否则「负拾」整串残留中文「负」，[-+]?\d+ 匹配不到 -10。
        s = Pattern.compile("(?:负|减)的?\\s*(?=[0-9零〇一二两三四五六七八九十拾.])")
                .matcher(s)
                .replaceAll("-");
        // 口语「杠十」「横杠五」等（ASR 常见），等价于 ASCII 负号
        s = Pattern.compile("(杠|横杠|横线)\\s*(?=[0-9零〇一二两三四五六七八九十拾.])")
                .matcher(s)
                .replaceAll("-");
        // 合并多余负号，避免 ASR 输出「--10」
        s = s.replaceAll("-{2,}", "-");
        return s;
    }

    private String formatThreeDecimalString(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) {
            return rawNumber;
        }
        try {
            BigDecimal decimal = new BigDecimal(rawNumber.trim());
            return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException ignored) {
            return rawNumber;
        }
    }

    private Double roundToIntegerDouble(Double value) {
        if (value == null) {
            return null;
        }
        return new BigDecimal(value.toString())
                .setScale(0, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private Double roundToTwoDecimals(Double value) {
        if (value == null) {
            return null;
        }
        return new BigDecimal(value.toString())
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private Double roundToThreeDecimals(Double value) {
        if (value == null) {
            return null;
        }
        return new BigDecimal(value.toString())
                .setScale(3, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private boolean isAppearanceFieldFocused() {
        return isAppearanceInputFocusedOrSelected();
    }

    private void scheduleNextRecognitionRound() {
        if (!continuousRecognitionEnabled) {
            return;
        }
        Runnable r = new Runnable() {
            @Override
            public void run() {
                if (continuousRecognitionEnabled && !isRecording) {
                    startRecording();
                }
            }
        };
        if (NEXT_ROUND_DELAY_MS <= 0L) {
            mainHandler.post(r);
        } else {
            mainHandler.postDelayed(r, NEXT_ROUND_DELAY_MS);
        }
    }

}