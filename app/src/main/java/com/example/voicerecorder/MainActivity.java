package com.example.voicerecorder;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.util.Base64;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.InputDeviceCompat;
import com.example.voicerecorder.FinalInspectionXlsxExport;
import com.example.voicerecorder.RecordingService;
import com.google.android.material.snackbar.Snackbar;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes3.dex */
public class MainActivity extends AppCompatActivity {
    private static final String API_KEY = "ScXbpuQOSBEEs4Vqj0B2YY2p";
    private static final String APP_ID = "122986858";
    private static final long AUTO_STOP_ADJUST_STEP_MS = 200;
    private static final long BASE_AUTO_STOP_RECORDING_MS = 1800;
    private static final double CAPACITANCE_MAX = 4.0d;
    private static final float CIMO_COL_WEIGHT_DATA = 1.55f;
    private static final float CIMO_COL_WEIGHT_LABEL = 1.15f;
    private static final float CIMO_COL_WEIGHT_RESULT = 0.75f;
    private static final long CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS = 220;
    private static final int[][] CIMO_FORM_PAGE_ROWS = {new int[]{0, 1}, new int[]{2, 3}, new int[]{4, 5}, new int[]{6, 7}, new int[]{8, 9}, new int[]{10, 11}, new int[]{12, -1}};
    /** 语音写入数字时，最近一次触摸的录入框在多长时间内仍可作为目标（避免仅靠焦点不可靠）。 */
    private static final long CIMO_VOICE_TOUCH_TARGET_MS = 120000L;
    private static final int CIMO_FORM_DATA_ROW_COUNT = 13;
    private static final int[] CIMO_FORM_ROW_LAYOUTS = {R.layout.form_row_data_00, R.layout.form_row_data_01, R.layout.form_row_data_02, R.layout.form_row_data_03, R.layout.form_row_data_04, R.layout.form_row_data_05, R.layout.form_row_data_06, R.layout.form_row_data_07, R.layout.form_row_data_08, R.layout.form_row_data_09, R.layout.form_row_data_10, R.layout.form_row_data_11, R.layout.form_row_data_12};
    private static final String CIMO_DIVIDER_TAG = "cimoRowDivider";
    private static final double CONICITY_MAX = 3.0d;
    private static final String DEFAULT_AUDIO_FORMAT = "amr";
    private static final int DEFAULT_AUDIO_SAMPLE_RATE = 8000;
    private static final int DEV_PID_CHINESE_16K = 1537;
    private static final int DEV_PID_CHINESE_8K = 1536;
    private static final String DRAFT_PREFS_NAME = "input_draft_state";
    private static final double ELLIPTICITY_MAX = 3.0d;
    private static final double END_COATING_MAX = 0.345d;
    private static final double END_COATING_MIN = 0.328d;
    private static final String EXPORT_PREFS_NAME = "export_batch_state";
    private static final double HEIGHT_DEVIATION_MAX = -10.0d;
    private static final double HEIGHT_DEVIATION_MIN = -50.0d;
    private static final int INSULATION_CHOICE_EQ = 1;
    private static final int INSULATION_CHOICE_GT = 2;
    private static final int INSULATION_CHOICE_LT = 0;
    private static final String KEY_DRAFT_APPEARANCE = "appearance";
    private static final String KEY_DRAFT_CAPACITANCE = "capacitance";
    private static final String KEY_DRAFT_CONICITY = "conicity";
    private static final String KEY_DRAFT_CURRENT_INDEX = "current_index";
    private static final String KEY_DRAFT_ELLIPTICITY = "ellipticity";
    private static final String KEY_DRAFT_END_COATING = "end_coating";
    private static final String KEY_DRAFT_END_ROUGHNESS = "end_roughness";
    private static final String KEY_DRAFT_HEIGHT_1 = "height_1";
    private static final String KEY_DRAFT_HEIGHT_2 = "height_2";
    private static final String KEY_DRAFT_INSULATION = "insulation_pick";
    private static final String KEY_DRAFT_OUTER_1 = "outer_1";
    private static final String KEY_DRAFT_OUTER_2 = "outer_2";
    private static final String KEY_DRAFT_OUTER_3 = "outer_3";
    private static final String KEY_DRAFT_OUTER_4 = "outer_4";
    private static final String KEY_DRAFT_OUTER_COATING = "outer_coating";
    private static final String KEY_DRAFT_OUTER_ROUGHNESS = "outer_roughness";
    private static final String KEY_DRAFT_PARALLELISM = "parallelism";
    private static final String KEY_DRAFT_VERTICAL_DIFF = "vertical_diff";
    private static final String KEY_DRAFT_WARPAGE = "warpage";
    private static final String KEY_EXPORT_DOC_INDEX = "doc_index";
    private static final String KEY_EXPORT_PART_COUNT = "part_count";
    private static final String LEGACY_KEY_EXPORT_DOC_SIGNATURES = "doc_signatures";
    private static final int LOGICAL_FIELD_COUNT = 18;
    private static final long MAX_AUTO_STOP_RECORDING_MS = 2800;
    private static final int MAX_PARTS_PER_DOCUMENT = 50;
    private static final long MAX_SPEECH_SEGMENT_MS = 7000;
    private static final long MIN_AUTO_STOP_RECORDING_MS = 1200;
    private static final long NEXT_ROUND_DELAY_MS = 0;
    private static final double OUTER_COATING_MAX = 0.35d;
    private static final double OUTER_COATING_MIN = 0.32d;
    private static final double OUTER_DIAMETER_DEVIATION_MAX = 0.0d;
    private static final double OUTER_DIAMETER_DEVIATION_MIN = -10.0d;
    private static final double PARALLELISM_MAX = 5.0d;
    private static final long PRE_SPEECH_TIMEOUT_MS = 3000;
    private static final double ROUGHNESS_END_MAX = 1.0d;
    private static final double ROUGHNESS_OUTER_MAX = 1.0d;
    private static final String SECRET_KEY = "aqkxhHthakmb4WYtepwz9WWWwkBjKeMe";
    private static final int SPEECH_AMPLITUDE_THRESHOLD = 560;
    private static final long SPEECH_END_SILENCE_MS = 380;
    private static final long SPEECH_MONITOR_INTERVAL_MS = 40;
    private static final int SPEECH_START_CONSECUTIVE_FRAMES = 1;
    private static final long SPLASH_DISPLAY_MS = 1300;
    private static final int VAD_ABOVE_NOISE_MARGIN = 300;
    private static final float VAD_LEVEL_EMA_ALPHA = 0.34f;
    private static final float VAD_NOISE_FLOOR_LEARN_RATE = 0.045f;
    private static final int VAD_NOISE_SAMPLE_RAW_CAP = 520;
    private RadioGroup appearanceRadioGroup;
    private String audioFilePath;
    private String baiduAccessToken;
    private long baiduTokenExpireAtMs;
    private View btnFormChunkNext;
    private View btnFormChunkPrev;
    private Button cancelUploadButton;
    private long cimoAllowVisibleSoftInputUntilMs;
    private int cimoFormPageIndex;
    private long cimoLastDataFieldTouchTimeMs;
    private EditText cimoLastTouchedDataField;
    private Button continueUploadButton;
    private TextView finalConclusionTextView;
    private View formAppearanceDataRow;
    private View formAppearanceSection;
    private View formMainCard;
    private View formMainPanel;
    private ViewGroup formTableBody;
    private ViewGroup cimoFormPagedRowsHost;
    private EditText inputCapacitance;
    private EditText inputConicity;
    private EditText inputEllipticity;
    private EditText inputEndCoating;
    private EditText inputEndRoughness;
    private EditText inputHeight1;
    private EditText inputHeight2;
    private EditText inputOuterCoating;
    private EditText inputOuterDiameter1;
    private EditText inputOuterDiameter2;
    private EditText inputOuterDiameter3;
    private EditText inputOuterDiameter4;
    private EditText inputOuterRoughness;
    private EditText inputParallelism;
    private EditText inputVerticalDifference;
    private EditText inputWarpage;
    private RadioGroup insulationRadioGroup;
    private long lastCimoFormChunkNextMs;
    private long lastCimoFormChunkPrevMs;
    private ScrollView mainFormScrollView;
    private String pendingRecognitionAudioPath;
    private RadioButton radioAppearanceFail;
    private RadioButton radioAppearancePass;
    private RadioButton radioInsulationEq;
    private RadioButton radioInsulationGt;
    private RadioButton radioInsulationLt;
    private RecordingService recordingService;
    private TextView resultAppearance;
    private TextView resultCapacitance;
    private TextView resultConicity;
    private TextView resultEllipticity;
    private TextView resultEndCoating;
    private TextView resultEndRoughness;
    private TextView resultHeight;
    private TextView resultInsulation;
    private TextView resultOuterCoating;
    private TextView resultOuterDiameter;
    private TextView resultOuterRoughness;
    private TextView resultParallelism;
    private TextView resultVerticalDifference;
    private TextView resultWarpage;
    private View splashOverlay;
    private float vadLevelEma;
    private float vadNoiseFloor;
    private final View.OnKeyListener cimoDataFieldKeyListener = new View.OnKeyListener() { // from class: com.example.voicerecorder.MainActivity.1
        @Override // android.view.View.OnKeyListener
        public boolean onKey(View v, int keyCode, KeyEvent event) {
            if (!(v instanceof EditText)) {
                return false;
            }
            EditText et = (EditText) v;
            if (MainActivity.this.isMeasurementDataEditText(et)) {
                return MainActivity.this.cimoConsumeKeyEventAsDataEntry(et, event);
            }
            return false;
        }
    };
    private final View.OnTouchListener cimoDataFieldTouchListener = new View.OnTouchListener() { // from class: com.example.voicerecorder.MainActivity.2
        @Override // android.view.View.OnTouchListener
        public boolean onTouch(View v, MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && (v instanceof EditText)) {
                EditText et = (EditText) v;
                MainActivity.this.cimoLastTouchedDataField = et;
                MainActivity.this.cimoLastDataFieldTouchTimeMs = System.currentTimeMillis();
                int li = MainActivity.this.editTextToLogicalIndex(et);
                if (li >= 0) {
                    MainActivity.this.currentInputIndex = li;
                    MainActivity.this.updateCurrentInputRowHighlight();
                }
                return false;
            }
            return false;
        }
    };
    private boolean isRecording = false;
    private boolean isServiceBound = false;
    private boolean pendingAutoStartRecording = false;
    private boolean autoStartAttempted = false;
    private boolean continuousRecognitionEnabled = false;
    private int currentInputIndex = 0;
    private long currentAutoStopRecordingMs = BASE_AUTO_STOP_RECORDING_MS;
    private long currentRecordingStartMs = 0;
    private long lastSpeechDetectedMs = 0;
    private int speechStartHitCount = 0;
    private boolean speechDetectedInCurrentRecording = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable dismissSplashRunnable = new Runnable() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda7
        @Override // java.lang.Runnable
        public final void run() {
            MainActivity.this.lambda$new$0();
        }
    };
    private final ActivityResultLauncher<String> requestRecordAudioLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), new ActivityResultCallback() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda8
        @Override // androidx.activity.result.ActivityResultCallback
        public final void onActivityResult(Object obj) {
            MainActivity.this.lambda$new$1((Boolean) obj);
        }
    });
    private final OkHttpClient httpClient = new OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).writeTimeout(12, TimeUnit.SECONDS).retryOnConnectionFailure(true).build();
    private final ExecutorService recognitionExecutor = Executors.newSingleThreadExecutor();
    private final Object recognitionLock = new Object();
    private boolean recognitionInProgress = false;
    private long recognitionSessionId = 1;
    private final Runnable autoStopRunnable = new Runnable() { // from class: com.example.voicerecorder.MainActivity.3
        @Override // java.lang.Runnable
        public void run() {
            if (!MainActivity.this.continuousRecognitionEnabled || !MainActivity.this.isRecording) {
                return;
            }
            if (!MainActivity.this.isServiceBound || MainActivity.this.recordingService == null) {
                MainActivity.this.mainHandler.postDelayed(this, MainActivity.SPEECH_MONITOR_INTERVAL_MS);
                return;
            }
            int rawAmplitude = MainActivity.this.recordingService.getCurrentAmplitude();
            long now = System.currentTimeMillis();
            MainActivity.this.vadLevelEma = (rawAmplitude * MainActivity.VAD_LEVEL_EMA_ALPHA) + (MainActivity.this.vadLevelEma * 0.65999997f);
            if (!MainActivity.this.speechDetectedInCurrentRecording && rawAmplitude < MainActivity.VAD_NOISE_SAMPLE_RAW_CAP) {
                MainActivity.this.vadNoiseFloor = (MainActivity.this.vadNoiseFloor * 0.955f) + (rawAmplitude * MainActivity.VAD_NOISE_FLOOR_LEARN_RATE);
            }
            int dynamicThreshold = Math.max(MainActivity.SPEECH_AMPLITUDE_THRESHOLD, (int) (MainActivity.this.vadNoiseFloor + 300.0f));
            boolean voiceFrame = MainActivity.this.vadLevelEma >= ((float) dynamicThreshold);
            if (voiceFrame) {
                MainActivity.this.speechStartHitCount++;
                MainActivity.this.lastSpeechDetectedMs = now;
                if (!MainActivity.this.speechDetectedInCurrentRecording && MainActivity.this.speechStartHitCount >= 1) {
                    MainActivity.this.speechDetectedInCurrentRecording = true;
                }
            } else if (!MainActivity.this.speechDetectedInCurrentRecording) {
                MainActivity.this.speechStartHitCount = 0;
            }
            if (MainActivity.this.speechDetectedInCurrentRecording) {
                if (now - MainActivity.this.lastSpeechDetectedMs >= MainActivity.SPEECH_END_SILENCE_MS || now - MainActivity.this.currentRecordingStartMs >= MainActivity.MAX_SPEECH_SEGMENT_MS) {
                    MainActivity.this.stopRecording();
                    return;
                }
            } else if (now - MainActivity.this.currentRecordingStartMs >= MainActivity.PRE_SPEECH_TIMEOUT_MS) {
                MainActivity.this.stopRecording();
                return;
            }
            MainActivity.this.mainHandler.postDelayed(this, MainActivity.SPEECH_MONITOR_INTERVAL_MS);
        }
    };
    private MeasurementData measurementData = new MeasurementData();
    private boolean suppressWatcherCallback = false;
    private final ServiceConnection recordingServiceConnection = new ServiceConnection() { // from class: com.example.voicerecorder.MainActivity.4
        @Override // android.content.ServiceConnection
        public void onServiceConnected(ComponentName name, IBinder service) {
            RecordingService.RecordingBinder binder = (RecordingService.RecordingBinder) service;
            MainActivity.this.recordingService = binder.getService();
            MainActivity.this.isServiceBound = true;
            MainActivity.this.isRecording = MainActivity.this.recordingService.isRecording();
            if (MainActivity.this.pendingAutoStartRecording && !MainActivity.this.isRecording && MainActivity.this.hasRecordPermission()) {
                MainActivity.this.pendingAutoStartRecording = false;
                MainActivity.this.startRecording();
            }
        }

        @Override // android.content.ServiceConnection
        public void onServiceDisconnected(ComponentName name) {
            MainActivity.this.isServiceBound = false;
            MainActivity.this.recordingService = null;
            MainActivity.this.isRecording = false;
            MainActivity.this.showVoiceStatusToast("录音服务已断开");
        }
    };

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$new$0() {
        if (this.splashOverlay != null) {
            this.splashOverlay.setVisibility(8);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$new$1(Boolean granted) {
        if (granted.booleanValue()) {
            Toast.makeText(this, "录音权限已授予", 0).show();
            if (!this.isRecording) {
                showVoiceStatusToast("分项录入模式");
                return;
            }
            return;
        }
        this.pendingAutoStartRecording = false;
        Toast.makeText(this, "录音权限被拒绝，录音功能不可用", 1).show();
        showVoiceStatusToast("请授予录音权限");
        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, "android.permission.RECORD_AUDIO")) {
            showPermissionSettingsDialog();
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        this.splashOverlay = findViewById(R.id.splashOverlay);
        if (this.splashOverlay != null) {
            this.mainHandler.postDelayed(this.dismissSplashRunnable, SPLASH_DISPLAY_MS);
        }
        getWindow().setSoftInputMode(35);
        this.mainFormScrollView = (ScrollView) findViewById(R.id.mainScrollView);
        if (this.mainFormScrollView instanceof LockableScrollView) {
            ((LockableScrollView) this.mainFormScrollView).setScrollEnabled(false);
        }
        this.cancelUploadButton = (Button) findViewById(R.id.cancelUploadButton);
        this.continueUploadButton = (Button) findViewById(R.id.continueUploadButton);
        this.finalConclusionTextView = (TextView) findViewById(R.id.finalConclusionTextView);
        this.appearanceRadioGroup = (RadioGroup) findViewById(R.id.appearanceRadioGroup);
        this.radioAppearancePass = (RadioButton) findViewById(R.id.radioAppearancePass);
        this.radioAppearanceFail = (RadioButton) findViewById(R.id.radioAppearanceFail);
        this.resultAppearance = (TextView) findViewById(R.id.resultAppearance);
        this.formTableBody = (ViewGroup) findViewById(R.id.formTableBody);
        this.cimoFormPagedRowsHost = (ViewGroup) findViewById(R.id.cimoFormPagedRowsHost);
        this.formMainPanel = findViewById(R.id.formMainPanel);
        this.formMainCard = findViewById(R.id.formMainCard);
        this.btnFormChunkPrev = findViewById(R.id.btnFormChunkPrev);
        this.btnFormChunkNext = findViewById(R.id.btnFormChunkNext);
        this.formAppearanceSection = findViewById(R.id.formAppearanceSection);
        this.formAppearanceDataRow = findViewById(R.id.formAppearanceDataRow);
        TextView versionSummaryText = (TextView) findViewById(R.id.versionSummaryText);
        if (versionSummaryText != null) {
            versionSummaryText.setText(getString(R.string.version_summary_format,
                    BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE));
            versionSummaryText.setOnClickListener(v -> showVersionAboutDialog());
        }
        syncMeasurementDataFromDraftPrefs();
        rebuildCimoFormPagedSurface();
        setupCimoFormChunkPaging();
        bindRecordingService();
        initSpeechRecognizer();
        checkPermissions();
        this.cancelUploadButton.setOnClickListener(new View.OnClickListener() { // from class: com.example.voicerecorder.MainActivity.6
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.cancelUploadAndRecognition();
            }
        });
        this.continueUploadButton.setOnClickListener(new View.OnClickListener() { // from class: com.example.voicerecorder.MainActivity.7
            @Override // android.view.View.OnClickListener
            public void onClick(View v) {
                MainActivity.this.continueUploadAndRecognition();
            }
        });
        applyOuterDiameterInputConstraints();
        applyHeightDeviationInputConstraints();
        bindAutoJudgeWatchers();
        restoreDraftCurrentIndexFromPrefsIfAny();
        refreshTableResultViews();
        focusInputByIndex(resolveInitialFocusIndex());
        requestAutoStartRecording();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showVoiceStatusToast(CharSequence message) {
        Toast.makeText(this, message, 0).show();
    }

    private void showVersionAboutDialog() {
        String nl = "\n";
        StringBuilder sb = new StringBuilder();
        sb.append("版本名称：").append(BuildConfig.VERSION_NAME).append(nl);
        sb.append("版本号：").append(BuildConfig.VERSION_CODE).append(nl);
        sb.append("构建类型：").append(BuildConfig.BUILD_TYPE).append(nl);
        sb.append("产品风味：").append(BuildConfig.FLAVOR).append(nl);
        sb.append("CIMO 头戴：").append(BuildConfig.CIMO_DEVICE ? "是" : "否").append(nl);
        sb.append("编译时间：").append(BuildConfig.BUILD_TIME).append(nl);
        sb.append("ApplicationId：").append(BuildConfig.APPLICATION_ID);
        String body = sb.toString();
        ScrollView scrollView = new ScrollView(this);
        TextView tv = new TextView(this);
        int pad = (int) (16 * getResources().getDisplayMetrics().density + 0.5f);
        tv.setPadding(pad, pad, pad, pad);
        tv.setTextIsSelectable(true);
        tv.setText(body);
        scrollView.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(R.string.version_about_title)
                .setView(scrollView)
                .setPositiveButton(R.string.version_about_close, null)
                .setNeutralButton(R.string.version_about_copy, (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("version", body));
                        Toast.makeText(this, R.string.version_about_copied, 0).show();
                    }
                })
                .show();
    }

    private void initSpeechRecognizer() {
        if (APP_ID.trim().isEmpty() || API_KEY.trim().isEmpty() || SECRET_KEY.trim().isEmpty()) {
            Toast.makeText(this, "百度语音配置不完整", 1).show();
        }
    }

    private void handleVoiceCommand(String command) {
        String n = normalizeSpeechText(command);
        if (tryClearItemByVoice(n)) {
            return;
        }
        if (containsNextItemCommand(command)) {
            moveFocusToNextInput();
            return;
        }
        if (containsPreviousItemCommand(command)) {
            moveFocusToPreviousInput();
            return;
        }
        if (containsCancelUploadCommand(n)) {
            cancelUploadAndRecognition();
            return;
        }
        if (containsContinueUploadCommand(n)) {
            continueUploadAndRecognition();
            return;
        }
        if (containsExportCommand(n)) {
            exportToFile();
            return;
        }
        if (n.contains("判断") || n.contains("判定")) {
            judgeQuality();
        } else if (containsClearCommand(command)) {
            clearCurrentData();
        }
    }

    private boolean parseMeasurementData(String text) {
        String text2 = normalizeSpeechText(text);
        boolean updated = false;
        double[] outerValues = extractOuterDiameterValuesAfterKeywords(text2, "外径");
        if (outerValues != null && outerValues.length > 0) {
            fillOuterDiameterInputs(outerValues);
            this.measurementData.setOuterDeviations(parseOuterDiameterValuesFromInputs());
            this.currentInputIndex = Math.min(outerValues.length - 1, 3);
            updated = true;
        }
        Double value = extractValueAfterKeywords(text2, "椭圆度");
        if (value != null) {
            this.measurementData.setEllipticity(roundToIntegerDouble(value));
            this.currentInputIndex = 4;
            updated = true;
        }
        Double value2 = extractValueAfterKeywords(text2, "圆锥度");
        if (value2 != null) {
            this.measurementData.setConicity(roundToIntegerDouble(value2));
            this.currentInputIndex = 5;
            updated = true;
        }
        double[] heightValues = extractHeightValuesAfterKeywords(text2, "高度");
        if (heightValues != null && heightValues.length > 0) {
            fillHeightInputs(heightValues);
            this.measurementData.setHeightDeviations(parseHeightDeviationsFromInputs());
            this.currentInputIndex = (Math.min(heightValues.length, 2) + 6) - 1;
            updated = true;
        }
        Double value3 = extractValueAfterKeywords(text2, "平行度");
        if (value3 != null) {
            this.measurementData.setParallelism(roundToIntegerDouble(value3));
            this.currentInputIndex = 8;
            updated = true;
        }
        Double value4 = extractValueAfterKeywords(text2, "翘曲");
        if (value4 != null) {
            this.measurementData.setWarpage(roundToIntegerDouble(value4));
            this.currentInputIndex = 9;
            updated = true;
        }
        Double value5 = extractValueAfterKeywords(text2, "垂直差");
        if (value5 != null) {
            this.measurementData.setVerticalDifference(roundToIntegerDouble(value5));
            this.currentInputIndex = 10;
            updated = true;
        }
        Double value6 = extractValueAfterKeywords(text2, "外圆涂层厚度", "外圆涂厚度");
        if (value6 != null) {
            this.measurementData.setOuterCoatingThickness(roundToTwoDecimals(value6));
            this.currentInputIndex = 11;
            updated = true;
        }
        Double value7 = extractValueAfterKeywords(text2, "端面涂层厚度", "端面涂厚度");
        if (value7 != null) {
            this.measurementData.setEndCoatingThickness(roundToThreeDecimals(value7));
            this.currentInputIndex = 12;
            updated = true;
        }
        Double value8 = extractValueAfterKeywords(text2, "外圆粗糙度");
        if (value8 != null) {
            this.measurementData.setOuterRoughness(roundToThreeDecimals(value8));
            this.currentInputIndex = 13;
            updated = true;
        }
        Integer insulationPick = parseInsulationDiscreteFromText(text2);
        if (insulationPick != null) {
            setInsulationUiSelection(insulationPick);
            this.measurementData.setInsulationChoice(insulationPick);
            this.currentInputIndex = 15;
            updated = true;
        }
        Double value9 = extractRoughnessMicrometerFromVoice(text2);
        if (value9 != null) {
            this.measurementData.setEndRoughness(roundToThreeDecimals(value9));
            this.currentInputIndex = 14;
            updated = true;
        }
        Double value10 = extractValueAfterKeywords(text2, "电容");
        if (value10 != null) {
            this.measurementData.setCapacitance(roundToTwoDecimals(value10));
            this.currentInputIndex = 16;
            updated = true;
        }
        if (text2.contains("外观不合格")) {
            this.measurementData.setAppearance(false);
            this.currentInputIndex = 17;
            return true;
        }
        if (text2.contains("外观合格")) {
            this.measurementData.setAppearance(true);
            this.currentInputIndex = 17;
            return true;
        }
        if (this.currentInputIndex == 17 || isAppearanceFieldFocused()) {
            if (text2.contains("不合格")) {
                this.measurementData.setAppearance(false);
                this.currentInputIndex = 17;
                return true;
            }
            if (text2.contains("合格")) {
                this.measurementData.setAppearance(true);
                this.currentInputIndex = 17;
                return true;
            }
            return updated;
        }
        return updated;
    }

    private Double extractValueAfterKeywords(String text, String... keywords) {
        int length = keywords.length;
        for (int i = 0; i < length; i++) {
            String keyword = keywords[i];
            int idx = text.indexOf(keyword);
            if (idx >= 0) {
                String tail = normalizeChineseNumbers(normalizeSpokenMinusForNumberParse(normalizeDecimalSeparators(normalizeFullwidthNumberCharsToAscii(text.substring(keyword.length() + idx)))));
                Matcher matcher = Pattern.compile("[-+]?\\d*\\.?\\d+").matcher(tail);
                if (matcher.find()) {
                    try {
                        return Double.valueOf(Double.parseDouble(matcher.group()));
                    } catch (NumberFormatException e) {
                    }
                } else {
                    continue;
                }
            }
        }
        return null;
    }

    private Double extractRoughnessMicrometerFromVoice(String text) {
        Double v;
        if (text == null || text.isEmpty()) {
            return null;
        }
        String[] strArr = {"端面粗糙度", "断面粗糙度"};
        for (int i = 0; i < 2; i++) {
            String kw = strArr[i];
            int idx = text.indexOf(kw);
            if (idx >= 0) {
                String tail = text.substring(kw.length() + idx);
                if (!containsInsulationPerformanceKeyword(tail) && (v = extractValueAfterKeywords(text, kw)) != null) {
                    return v;
                }
            }
        }
        return null;
    }

    private double[] extractOuterDiameterValuesAfterKeywords(String text, String... keywords) {
        for (String keyword : keywords) {
            int idx = text.indexOf(keyword);
            if (idx >= 0) {
                String tail = normalizeChineseNumbers(normalizeSpokenMinusForNumberParse(normalizeDecimalSeparators(normalizeFullwidthNumberCharsToAscii(text.substring(keyword.length() + idx)))));
                Matcher matcher = Pattern.compile("[-+]?\\d*\\.?\\d+").matcher(cutByNextMeasurementKeyword(tail));
                int count = 0;
                double[] values = new double[4];
                while (matcher.find() && count < 4) {
                    try {
                        values[count] = Double.parseDouble(matcher.group());
                        count++;
                    } catch (NumberFormatException e) {
                    }
                }
                if (count > 0) {
                    double[] result = new double[count];
                    System.arraycopy(values, 0, result, 0, count);
                    return result;
                }
            }
        }
        return null;
    }

    private void fillOuterDiameterInputs(double[] values) {
        EditText[] fields = getOuterDiameterInputFields();
        this.suppressWatcherCallback = true;
        for (int i = 0; i < fields.length; i++) {
            if (fields[i] == null) {
                continue;
            }
            if (values != null && i < values.length) {
                fields[i].setText(String.valueOf(Math.round(values[i])));
            } else {
                fields[i].setText("");
            }
        }
        this.suppressWatcherCallback = false;
    }

    private double[] extractHeightValuesAfterKeywords(String text, String... keywords) {
        for (String keyword : keywords) {
            int idx = text.indexOf(keyword);
            if (idx >= 0) {
                String tail = normalizeChineseNumbers(normalizeSpokenMinusForNumberParse(normalizeDecimalSeparators(normalizeFullwidthNumberCharsToAscii(text.substring(keyword.length() + idx)))));
                Matcher matcher = Pattern.compile("[-+]?\\d*\\.?\\d+").matcher(cutByNextMeasurementKeyword(tail));
                int count = 0;
                double[] values = new double[2];
                while (matcher.find() && count < 2) {
                    try {
                        values[count] = Double.parseDouble(matcher.group());
                        count++;
                    } catch (NumberFormatException e) {
                    }
                }
                if (count > 0) {
                    double[] result = new double[count];
                    System.arraycopy(values, 0, result, 0, count);
                    return result;
                }
            }
        }
        return null;
    }

    private void fillHeightInputs(double[] values) {
        if (this.inputHeight1 == null || this.inputHeight2 == null) {
            return;
        }
        this.suppressWatcherCallback = true;
        if (values != null && values.length != 0) {
            if (values.length != 1) {
                this.inputHeight1.setText(String.valueOf(Math.round(values[0])));
                this.inputHeight2.setText(String.valueOf(Math.round(values[1])));
            } else {
                String s = String.valueOf(Math.round(values[0]));
                this.inputHeight1.setText(s);
                this.inputHeight2.setText(s);
            }
        } else {
            this.inputHeight1.setText("");
            this.inputHeight2.setText("");
        }
        this.suppressWatcherCallback = false;
    }

    private Integer readInsulationFromUi() {
        if (this.insulationRadioGroup != null) {
            int id = this.insulationRadioGroup.getCheckedRadioButtonId();
            if (id == R.id.radioInsulationGt) {
                return 2;
            }
            if (id == R.id.radioInsulationEq) {
                return 1;
            }
            return id == R.id.radioInsulationLt ? 0 : null;
        }
        return this.measurementData != null ? this.measurementData.getInsulationChoice() : null;
    }

    private Boolean readAppearanceFromUi() {
        if (this.appearanceRadioGroup == null) {
            return null;
        }
        int id = this.appearanceRadioGroup.getCheckedRadioButtonId();
        if (id == R.id.radioAppearancePass) {
            return true;
        }
        return id == R.id.radioAppearanceFail ? false : null;
    }

    private void setInsulationUiSelection(Integer choice) {
        if (this.insulationRadioGroup == null) {
            return;
        }
        if (choice == null) {
            clearInsulationUiSelection();
            return;
        }
        this.suppressWatcherCallback = true;
        switch (choice.intValue()) {
            case 0:
                this.radioInsulationLt.setChecked(true);
                break;
            case 1:
                this.radioInsulationEq.setChecked(true);
                break;
            case 2:
                this.radioInsulationGt.setChecked(true);
                break;
            default:
                this.insulationRadioGroup.clearCheck();
                break;
        }
        this.suppressWatcherCallback = false;
    }

    private void clearInsulationUiSelection() {
        if (this.insulationRadioGroup == null) {
            return;
        }
        this.suppressWatcherCallback = true;
        this.insulationRadioGroup.clearCheck();
        this.suppressWatcherCallback = false;
    }

    private void setAppearanceUiSelection(Boolean appearance) {
        if (this.appearanceRadioGroup == null) {
            return;
        }
        this.suppressWatcherCallback = true;
        if (appearance == null) {
            this.appearanceRadioGroup.clearCheck();
        } else if (Boolean.TRUE.equals(appearance)) {
            this.radioAppearancePass.setChecked(true);
        } else {
            this.radioAppearanceFail.setChecked(true);
        }
        this.suppressWatcherCallback = false;
    }

    private void clearAppearanceUiSelection() {
        if (this.appearanceRadioGroup == null) {
            return;
        }
        this.suppressWatcherCallback = true;
        this.appearanceRadioGroup.clearCheck();
        this.suppressWatcherCallback = false;
    }

    private boolean isInsulationInputFocusedOrSelected() {
        if (this.insulationRadioGroup == null) {
            return false;
        }
        View c = getCurrentFocus();
        if (c == null) {
            return false;
        }
        return c == this.radioInsulationGt || c == this.radioInsulationEq || c == this.radioInsulationLt || c.getParent() == this.insulationRadioGroup;
    }

    private boolean isAppearanceInputFocusedOrSelected() {
        View c = getCurrentFocus();
        if (c == null) {
            return false;
        }
        return c == this.radioAppearancePass || c == this.radioAppearanceFail || c.getParent() == this.appearanceRadioGroup;
    }

    private static boolean containsInsulationPerformanceKeyword(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        return text.contains("绝缘") || text.contains("缘性能");
    }

    private Integer parseInsulationDiscreteFromText(String text) {
        int li;
        int li2;
        if (text == null || text.isEmpty()) {
            return null;
        }
        if (!containsInsulationPerformanceKeyword(text) && !isUnambiguousStandaloneInsulationUtterance(text)) {
            EditText f = getStrictlyFocusedMeasurementEditText();
            if (f != null && ((li2 = editTextToLogicalIndex(f)) == 13 || li2 == 14)) {
                return null;
            }
            if (this.cimoLastTouchedDataField != null) {
                long age = System.currentTimeMillis() - this.cimoLastDataFieldTouchTimeMs;
                if (age >= 0 && age < 800 && ((li = editTextToLogicalIndex(this.cimoLastTouchedDataField)) == 13 || li == 14)) {
                    return null;
                }
            }
        }
        if (!containsInsulationPerformanceKeyword(text) && this.currentInputIndex != 15 && !isInsulationInputFocusedOrSelected() && (containsConflictingMeasurementKeywordForInsulationVoice(text) || !isUnambiguousStandaloneInsulationUtterance(text))) {
            return null;
        }
        if (insulationTextMeansLessThanOne(text)) {
            return 0;
        }
        if (insulationTextMeansEqualOne(text)) {
            return 1;
        }
        if (!insulationTextMeansGreaterThanOne(text)) {
            return null;
        }
        return 2;
    }

    private boolean insulationTextMeansLessThanOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("不小于") || text.contains("不低于") || text.contains("等于")) {
            return false;
        }
        if (text.contains("＜1") || text.contains("<1") || text.contains("＜一") || text.contains("小于一") || text.contains("低于一") || text.contains("小于1") || text.contains("低于1") || text.contains("不到一") || text.contains("不到1")) {
            return true;
        }
        boolean hasOne = text.contains("1") || text.contains("一") || text.contains("幺");
        return (text.contains("小于") && hasOne) || (text.contains("低于") && hasOne);
    }

    private boolean insulationTextMeansEqualOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("不小于1") || text.contains("不低于1") || text.contains("不小于一") || text.contains("不低于一") || text.contains("≥1") || text.contains("≥一") || text.contains(">=1") || text.contains(">= 1")) {
            return true;
        }
        return (text.contains(">=") && (text.contains("1") || text.contains("一"))) || text.contains("等于1") || text.contains("等于一") || text.contains("等于 1") || text.contains("=1") || text.contains("＝1") || text.contains("= 1") || text.contains("是一") || text.contains("为一") || text.contains("正好一") || text.contains("刚好一");
    }

    private boolean insulationTextMeansGreaterThanOne(String text) {
        if (text.contains("大于等于") || text.contains("大等于") || text.contains("等于") || text.contains("小于") || text.contains("低于")) {
            return false;
        }
        if (text.contains("＞1") || text.contains(">1") || text.contains("＞ 1") || text.contains("> 1") || text.contains("大于一") || text.contains("大过1") || text.contains("大过一") || text.contains("高过1") || text.contains("高于1") || text.contains("高于一") || text.contains("超过一") || text.contains("超过1")) {
            return true;
        }
        return text.contains("大于") && (text.contains("1") || text.contains("一") || text.contains("幺")) && !text.contains("等于");
    }

    private static boolean containsConflictingMeasurementKeywordForInsulationVoice(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        return text.contains("外径") || text.contains("椭圆度") || text.contains("椭圆") || text.contains("圆锥度") || text.contains("圆锥") || text.contains("高度") || text.contains("平行度") || text.contains("翘曲") || text.contains("垂直差") || text.contains("涂层") || text.contains("粗糙度") || text.contains("外圆") || text.contains("端面") || text.contains("断面") || text.contains("电容") || text.contains("外观");
    }

    private boolean isUnambiguousStandaloneInsulationUtterance(String str) {
        if (str == null) {
            return false;
        }
        String strTrim = str.trim();
        if (strTrim.length() > 24) {
            return false;
        }
        if ((insulationTextMeansLessThanOne(strTrim) ? 1 : 0) + (insulationTextMeansEqualOne(strTrim) ? 1 : 0) + (insulationTextMeansGreaterThanOne(strTrim) ? 1 : 0) != 1) {
            return false;
        }
        return true;
    }

    private String cutByNextMeasurementKeyword(String text) {
        String[] keywords = {"椭圆度", "圆锥度", "高度", "平行度", "翘曲", "垂直差", "外圆涂层厚度", "外圆涂厚度", "端面涂层厚度", "端面涂厚度", "外圆粗糙度", "端面粗糙度", "断面粗糙度", "绝缘性能", "电容", "外观"};
        int end = text.length();
        for (String keyword : keywords) {
            int i = text.indexOf(keyword);
            if (i >= 0 && i < end) {
                end = i;
            }
        }
        return text.substring(0, end);
    }

    private void judgeQuality() {
        if (!this.measurementData.isComplete()) {
            Toast.makeText(this, "数据不完整，无法判断", 0).show();
            return;
        }
        StringBuilder result = new StringBuilder();
        result.append("终检检验结果\n");
        result.append("日期: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())).append("\n");
        result.append("----------------------------------------\n");
        boolean outerDiameterQualified = this.measurementData.isOuterDeviationsQualified();
        appendInspectionLine(result, "外径偏差/µm（四格）", formatOuterDeviationsList(this.measurementData.getOuterDeviations()), "各格 -10 ~ 0", outerDiameterQualified);
        boolean allQualified = outerDiameterQualified;
        boolean ellipticityQualified = this.measurementData.getEllipticity().doubleValue() <= 3.0d;
        appendInspectionLine(result, "椭圆度/μm", formatInteger(this.measurementData.getEllipticity()), "≤ 3.0", ellipticityQualified);
        if (!ellipticityQualified) {
            allQualified = false;
        }
        boolean conicityQualified = this.measurementData.getConicity().doubleValue() <= 3.0d;
        appendInspectionLine(result, "圆锥度/μm", formatInteger(this.measurementData.getConicity()), "≤ 3.0", conicityQualified);
        if (!conicityQualified) {
            allQualified = false;
        }
        boolean heightQualified = this.measurementData.isHeightDeviationsQualified();
        appendInspectionLine(result, "高度偏差/µm（两格）", formatHeightDeviationsList(this.measurementData.getHeightDeviations()), "各格 -50 ~ -10", heightQualified);
        if (!heightQualified) {
            allQualified = false;
        }
        boolean parallelismQualified = this.measurementData.getParallelism().doubleValue() <= PARALLELISM_MAX;
        appendInspectionLine(result, "平行度/μm", formatInteger(this.measurementData.getParallelism()), "≤ 5.0", parallelismQualified);
        if (!parallelismQualified) {
            allQualified = false;
        }
        boolean outerCoatingQualified = this.measurementData.getOuterCoatingThickness().doubleValue() >= OUTER_COATING_MIN && this.measurementData.getOuterCoatingThickness().doubleValue() <= OUTER_COATING_MAX;
        appendInspectionLine(result, "外圆涂层厚度/mm", formatTwoDecimals(this.measurementData.getOuterCoatingThickness()), "0.32 ~ 0.35", outerCoatingQualified);
        if (!outerCoatingQualified) {
            allQualified = false;
        }
        boolean endCoatingQualified = this.measurementData.getEndCoatingThickness().doubleValue() >= END_COATING_MIN && this.measurementData.getEndCoatingThickness().doubleValue() <= END_COATING_MAX;
        appendInspectionLine(result, "端面涂层厚度/mm", formatDouble(this.measurementData.getEndCoatingThickness()), "0.328 ~ 0.345", endCoatingQualified);
        if (!endCoatingQualified) {
            allQualified = false;
        }
        boolean outerRoughnessQualified = this.measurementData.getOuterRoughness().doubleValue() <= 1.0d;
        appendInspectionLine(result, "外圆粗糙度/μm", formatThreeDecimals(this.measurementData.getOuterRoughness()), "≤ 1.0", outerRoughnessQualified);
        if (!outerRoughnessQualified) {
            allQualified = false;
        }
        boolean endRoughnessQualified = this.measurementData.getEndRoughness().doubleValue() <= 1.0d;
        appendInspectionLine(result, "端面粗糙度/μm", formatThreeDecimals(this.measurementData.getEndRoughness()), "≤ 1.0", endRoughnessQualified);
        if (!endRoughnessQualified) {
            allQualified = false;
        }
        boolean insulationQualified = this.measurementData.isInsulationChoicePassing();
        String insulationDisp = formatInsulationConclusionValue(this.measurementData.getInsulationChoice());
        appendInspectionLine(result, "绝缘性能/GΩ", insulationDisp, "＞1", insulationQualified);
        if (!insulationQualified) {
            allQualified = false;
        }
        boolean capacitanceQualified = this.measurementData.getCapacitance().doubleValue() < CAPACITANCE_MAX;
        appendInspectionLine(result, "电容/nF", formatTwoDecimals(this.measurementData.getCapacitance()), "< 4", capacitanceQualified);
        if (!capacitanceQualified) {
            allQualified = false;
        }
        boolean appearanceOk = Boolean.TRUE.equals(this.measurementData.isAppearance());
        result.append("外观: ").append(appearanceOk ? "合格" : "不合格").append("\n");
        if (!appearanceOk) {
            allQualified = false;
        }
        result.append("----------------------------------------\n");
        result.append("总体结论: ").append(allQualified ? "合格" : "不合格").append("\n");
        refreshTableResultViews();
        showInspectionReportDialog(result.toString());
    }

    private void showInspectionReportDialog(final String reportText) {
        int pad = (int) ((getResources().getDisplayMetrics().density * 16.0f) + 0.5f);
        ScrollView scrollView = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(reportText);
        body.setTextIsSelectable(true);
        body.setPadding(pad, pad, pad, pad);
        body.setTextSize(2, 15.0f);
        scrollView.addView(body);
        new AlertDialog.Builder(this).setTitle(R.string.inspection_report_dialog_title).setView(scrollView).setPositiveButton(android.R.string.ok, (DialogInterface.OnClickListener) null).setNeutralButton(R.string.copy_report, new DialogInterface.OnClickListener() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda2
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.lambda$showInspectionReportDialog$2(reportText, dialogInterface, i);
            }
        }).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showInspectionReportDialog$2(String reportText, DialogInterface d, int which) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("inspection", reportText));
            Toast.makeText(this, R.string.report_copied, 0).show();
        }
    }

    private void clearData() {
        clearInsulationUiSelection();
        clearAppearanceUiSelection();
        this.measurementData = new MeasurementData();
        this.currentInputIndex = 0;
        this.cimoFormPageIndex = 0;
        clearDraftInputs();
        rebuildCimoFormPagedSurface();
        applyCimoFormPagingChrome();
        refreshTableResultViews();
        scrollMainFormToTop();
        focusInputByIndex(0);
        Toast.makeText(this, "数据已清空", 0).show();
    }

    private void startNewInputRoundAfterExport() {
        clearInsulationUiSelection();
        clearAppearanceUiSelection();
        this.measurementData = new MeasurementData();
        this.currentInputIndex = 0;
        this.cimoFormPageIndex = 0;
        clearDraftInputs();
        rebuildCimoFormPagedSurface();
        applyCimoFormPagingChrome();
        refreshTableResultViews();
        scrollMainFormToTop();
        focusInputByIndex(0);
    }

    private void clearCurrentData() {
        if (isInsulationInputFocusedOrSelected()) {
            clearInsulationUiSelection();
            refreshFromInputsAndJudge();
            Toast.makeText(this, "已清空当前项", 0).show();
        } else if (isAppearanceInputFocusedOrSelected()) {
            clearAppearanceUiSelection();
            refreshFromInputsAndJudge();
            Toast.makeText(this, "已清空当前项", 0).show();
        } else {
            EditText focused = getFocusedDataInput();
            if (focused == null) {
                return;
            }
            focused.setText("");
            focused.requestFocus();
            Toast.makeText(this, "已清空当前项", 0).show();
        }
    }

    private void restoreDraftInputsIfAny() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, 0);
        Map<String, ?> all = prefs.getAll();
        if (all == null || all.isEmpty()) {
            return;
        }
        this.suppressWatcherCallback = true;
        try {
            if (this.inputOuterDiameter1 != null) {
                this.inputOuterDiameter1.setText(prefs.getString(KEY_DRAFT_OUTER_1, ""));
            }
            if (this.inputOuterDiameter2 != null) {
                this.inputOuterDiameter2.setText(prefs.getString(KEY_DRAFT_OUTER_2, ""));
            }
            if (this.inputOuterDiameter3 != null) {
                this.inputOuterDiameter3.setText(prefs.getString(KEY_DRAFT_OUTER_3, ""));
            }
            if (this.inputOuterDiameter4 != null) {
                this.inputOuterDiameter4.setText(prefs.getString(KEY_DRAFT_OUTER_4, ""));
            }
            if (this.inputEllipticity != null) {
                this.inputEllipticity.setText(prefs.getString(KEY_DRAFT_ELLIPTICITY, ""));
            }
            if (this.inputConicity != null) {
                this.inputConicity.setText(prefs.getString(KEY_DRAFT_CONICITY, ""));
            }
            if (this.inputHeight1 != null) {
                this.inputHeight1.setText(prefs.getString(KEY_DRAFT_HEIGHT_1, ""));
            }
            if (this.inputHeight2 != null) {
                this.inputHeight2.setText(prefs.getString(KEY_DRAFT_HEIGHT_2, ""));
            }
            if (this.inputParallelism != null) {
                this.inputParallelism.setText(prefs.getString(KEY_DRAFT_PARALLELISM, ""));
            }
            if (this.inputWarpage != null) {
                this.inputWarpage.setText(prefs.getString(KEY_DRAFT_WARPAGE, ""));
            }
            if (this.inputVerticalDifference != null) {
                this.inputVerticalDifference.setText(prefs.getString(KEY_DRAFT_VERTICAL_DIFF, ""));
            }
            if (this.inputOuterCoating != null) {
                this.inputOuterCoating.setText(prefs.getString(KEY_DRAFT_OUTER_COATING, ""));
            }
            if (this.inputEndCoating != null) {
                this.inputEndCoating.setText(prefs.getString(KEY_DRAFT_END_COATING, ""));
            }
            if (this.inputOuterRoughness != null) {
                this.inputOuterRoughness.setText(prefs.getString(KEY_DRAFT_OUTER_ROUGHNESS, ""));
            }
            if (this.inputEndRoughness != null) {
                this.inputEndRoughness.setText(prefs.getString(KEY_DRAFT_END_ROUGHNESS, ""));
            }
            if (this.inputCapacitance != null) {
                this.inputCapacitance.setText(prefs.getString(KEY_DRAFT_CAPACITANCE, ""));
            }
            String insPick = prefs.getString(KEY_DRAFT_INSULATION, "");
            if ("gt".equals(insPick)) {
                setInsulationUiSelection(2);
            } else if ("eq".equals(insPick)) {
                setInsulationUiSelection(1);
            } else if ("lt".equals(insPick)) {
                setInsulationUiSelection(0);
            } else {
                clearInsulationUiSelection();
            }
            String app = prefs.getString(KEY_DRAFT_APPEARANCE, "");
            if ("ok".equals(app)) {
                setAppearanceUiSelection(Boolean.TRUE);
            } else if ("not".equals(app)) {
                setAppearanceUiSelection(Boolean.FALSE);
            } else {
                clearAppearanceUiSelection();
            }
            if (prefs.contains(KEY_DRAFT_CURRENT_INDEX)) {
                this.currentInputIndex = prefs.getInt(KEY_DRAFT_CURRENT_INDEX, 0);
            }
        } finally {
            this.suppressWatcherCallback = false;
        }
    }

    private void saveDraftInputs() {
        mergeMeasurementDataFromCurrentViews();
        MeasurementData md = this.measurementData;
        if (md == null) {
            md = new MeasurementData();
        }
        SharedPreferences.Editor editor = getSharedPreferences(DRAFT_PREFS_NAME, 0).edit();
        double[] od = md.getOuterDeviations();
        editor.putString(KEY_DRAFT_OUTER_1, od != null && od.length > 0 ? formatSignedDeviationSlotForUi(od[0]) : "");
        editor.putString(KEY_DRAFT_OUTER_2, od != null && od.length > 1 ? formatSignedDeviationSlotForUi(od[1]) : "");
        editor.putString(KEY_DRAFT_OUTER_3, od != null && od.length > 2 ? formatSignedDeviationSlotForUi(od[2]) : "");
        editor.putString(KEY_DRAFT_OUTER_4, od != null && od.length > 3 ? formatSignedDeviationSlotForUi(od[3]) : "");
        editor.putString(KEY_DRAFT_ELLIPTICITY, md.getEllipticity() == null ? "" : formatInteger(md.getEllipticity()));
        editor.putString(KEY_DRAFT_CONICITY, md.getConicity() == null ? "" : formatInteger(md.getConicity()));
        double[] hd = md.getHeightDeviations();
        editor.putString(KEY_DRAFT_HEIGHT_1, hd != null && hd.length > 0 ? formatSignedDeviationSlotForUi(hd[0]) : "");
        editor.putString(KEY_DRAFT_HEIGHT_2, hd != null && hd.length > 1 ? formatSignedDeviationSlotForUi(hd[1]) : "");
        editor.putString(KEY_DRAFT_PARALLELISM, md.getParallelism() == null ? "" : formatInteger(md.getParallelism()));
        editor.putString(KEY_DRAFT_WARPAGE, md.getWarpage() == null ? "" : formatInteger(md.getWarpage()));
        editor.putString(KEY_DRAFT_VERTICAL_DIFF, md.getVerticalDifference() == null ? "" : formatInteger(md.getVerticalDifference()));
        editor.putString(KEY_DRAFT_OUTER_COATING, md.getOuterCoatingThickness() == null ? "" : formatTwoDecimals(md.getOuterCoatingThickness()));
        editor.putString(KEY_DRAFT_END_COATING, md.getEndCoatingThickness() == null ? "" : formatDouble(md.getEndCoatingThickness()));
        editor.putString(KEY_DRAFT_OUTER_ROUGHNESS, md.getOuterRoughness() == null ? "" : formatThreeDecimals(md.getOuterRoughness()));
        editor.putString(KEY_DRAFT_END_ROUGHNESS, md.getEndRoughness() == null ? "" : formatThreeDecimals(md.getEndRoughness()));
        editor.putString(KEY_DRAFT_CAPACITANCE, md.getCapacitance() == null ? "" : formatTwoDecimals(md.getCapacitance()));
        Boolean ap = readAppearanceFromUi();
        editor.putString(KEY_DRAFT_APPEARANCE, ap == null ? "" : ap.booleanValue() ? "ok" : "not");
        Integer ins = readInsulationFromUi();
        if (ins == null) {
            editor.putString(KEY_DRAFT_INSULATION, "");
        } else if (ins.intValue() == 2) {
            editor.putString(KEY_DRAFT_INSULATION, "gt");
        } else if (ins.intValue() == 1) {
            editor.putString(KEY_DRAFT_INSULATION, "eq");
        } else {
            editor.putString(KEY_DRAFT_INSULATION, "lt");
        }
        editor.putInt(KEY_DRAFT_CURRENT_INDEX, this.currentInputIndex);
        editor.apply();
    }

    private void clearDraftInputs() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, 0);
        prefs.edit().clear().apply();
    }

    private void applySignedIntegerDeviationKeyboard(EditText[] fields) {
        if (fields == null) {
            return;
        }
        /* getInstance(locale, decimal, signed)：原先 signed=false 会禁止「-」，外径/高度偏差无法键入 -10；整数偏差不需小数点 */
        DigitsKeyListener listener = DigitsKeyListener.getInstance(Locale.getDefault(), false, true);
        for (EditText et : fields) {
            if (et != null) {
                et.setKeyListener(listener);
                et.setRawInputType(InputDeviceCompat.SOURCE_TOUCHSCREEN);
            }
        }
    }

    private void applyOuterDiameterInputConstraints() {
        applySignedIntegerDeviationKeyboard(new EditText[]{this.inputOuterDiameter1, this.inputOuterDiameter2, this.inputOuterDiameter3, this.inputOuterDiameter4});
    }

    private void applyHeightDeviationInputConstraints() {
        applySignedIntegerDeviationKeyboard(new EditText[]{this.inputHeight1, this.inputHeight2});
    }

    private static String editTextString(EditText et) {
        return et == null || et.getText() == null ? "" : et.getText().toString();
    }

    private void clearTableMeasurementViewRefs() {
        this.inputOuterDiameter1 = null;
        this.inputOuterDiameter2 = null;
        this.inputOuterDiameter3 = null;
        this.inputOuterDiameter4 = null;
        this.inputEllipticity = null;
        this.inputConicity = null;
        this.inputHeight1 = null;
        this.inputHeight2 = null;
        this.inputParallelism = null;
        this.inputWarpage = null;
        this.inputVerticalDifference = null;
        this.inputOuterCoating = null;
        this.inputEndCoating = null;
        this.inputOuterRoughness = null;
        this.inputEndRoughness = null;
        this.insulationRadioGroup = null;
        this.radioInsulationGt = null;
        this.radioInsulationEq = null;
        this.radioInsulationLt = null;
        this.inputCapacitance = null;
        this.resultOuterDiameter = null;
        this.resultEllipticity = null;
        this.resultConicity = null;
        this.resultHeight = null;
        this.resultParallelism = null;
        this.resultWarpage = null;
        this.resultVerticalDifference = null;
        this.resultOuterCoating = null;
        this.resultEndCoating = null;
        this.resultOuterRoughness = null;
        this.resultEndRoughness = null;
        this.resultInsulation = null;
        this.resultCapacitance = null;
    }

    private void wireMeasurementRefsForDataRow(int dataRowIndex, View rowRoot) {
        switch (dataRowIndex) {
            case 0:
                this.inputOuterDiameter1 = (EditText) rowRoot.findViewById(R.id.inputOuterDiameter1);
                this.inputOuterDiameter2 = (EditText) rowRoot.findViewById(R.id.inputOuterDiameter2);
                this.inputOuterDiameter3 = (EditText) rowRoot.findViewById(R.id.inputOuterDiameter3);
                this.inputOuterDiameter4 = (EditText) rowRoot.findViewById(R.id.inputOuterDiameter4);
                this.resultOuterDiameter = (TextView) rowRoot.findViewById(R.id.resultOuterDiameter);
                return;
            case 1:
                this.inputEllipticity = (EditText) rowRoot.findViewById(R.id.inputEllipticity);
                this.resultEllipticity = (TextView) rowRoot.findViewById(R.id.resultEllipticity);
                return;
            case 2:
                this.inputConicity = (EditText) rowRoot.findViewById(R.id.inputConicity);
                this.resultConicity = (TextView) rowRoot.findViewById(R.id.resultConicity);
                return;
            case 3:
                this.inputHeight1 = (EditText) rowRoot.findViewById(R.id.inputHeight1);
                this.inputHeight2 = (EditText) rowRoot.findViewById(R.id.inputHeight2);
                this.resultHeight = (TextView) rowRoot.findViewById(R.id.resultHeight);
                return;
            case 4:
                this.inputParallelism = (EditText) rowRoot.findViewById(R.id.inputParallelism);
                this.resultParallelism = (TextView) rowRoot.findViewById(R.id.resultParallelism);
                return;
            case 5:
                this.inputWarpage = (EditText) rowRoot.findViewById(R.id.inputWarpage);
                this.resultWarpage = (TextView) rowRoot.findViewById(R.id.resultWarpage);
                return;
            case 6:
                this.inputVerticalDifference = (EditText) rowRoot.findViewById(R.id.inputVerticalDifference);
                this.resultVerticalDifference = (TextView) rowRoot.findViewById(R.id.resultVerticalDifference);
                return;
            case 7:
                this.inputOuterCoating = (EditText) rowRoot.findViewById(R.id.inputOuterCoating);
                this.resultOuterCoating = (TextView) rowRoot.findViewById(R.id.resultOuterCoating);
                return;
            case 8:
                this.inputEndCoating = (EditText) rowRoot.findViewById(R.id.inputEndCoating);
                this.resultEndCoating = (TextView) rowRoot.findViewById(R.id.resultEndCoating);
                return;
            case 9:
                this.inputOuterRoughness = (EditText) rowRoot.findViewById(R.id.inputOuterRoughness);
                this.resultOuterRoughness = (TextView) rowRoot.findViewById(R.id.resultOuterRoughness);
                return;
            case 10:
                this.inputEndRoughness = (EditText) rowRoot.findViewById(R.id.inputEndRoughness);
                this.resultEndRoughness = (TextView) rowRoot.findViewById(R.id.resultEndRoughness);
                return;
            case 11:
                this.insulationRadioGroup = (RadioGroup) rowRoot.findViewById(R.id.insulationRadioGroup);
                this.radioInsulationGt = (RadioButton) rowRoot.findViewById(R.id.radioInsulationGt);
                this.radioInsulationEq = (RadioButton) rowRoot.findViewById(R.id.radioInsulationEq);
                this.radioInsulationLt = (RadioButton) rowRoot.findViewById(R.id.radioInsulationLt);
                this.resultInsulation = (TextView) rowRoot.findViewById(R.id.resultInsulation);
                return;
            case 12:
                this.inputCapacitance = (EditText) rowRoot.findViewById(R.id.inputCapacitance);
                this.resultCapacitance = (TextView) rowRoot.findViewById(R.id.resultCapacitance);
                return;
            default:
        }
    }

    private void populateVisibleFieldsFromMeasurementModel() {
        MeasurementData md = this.measurementData;
        if (md == null) {
            return;
        }
        this.suppressWatcherCallback = true;
        try {
            double[] od = md.getOuterDeviations();
            if (this.inputOuterDiameter1 != null && od != null && od.length == 4) {
                this.inputOuterDiameter1.setText(formatSignedDeviationSlotForUi(od[0]));
                this.inputOuterDiameter2.setText(formatSignedDeviationSlotForUi(od[1]));
                this.inputOuterDiameter3.setText(formatSignedDeviationSlotForUi(od[2]));
                this.inputOuterDiameter4.setText(formatSignedDeviationSlotForUi(od[3]));
            }
            if (this.inputEllipticity != null) {
                this.inputEllipticity.setText(md.getEllipticity() == null ? "" : formatInteger(md.getEllipticity()));
            }
            if (this.inputConicity != null) {
                this.inputConicity.setText(md.getConicity() == null ? "" : formatInteger(md.getConicity()));
            }
            double[] hd = md.getHeightDeviations();
            if (this.inputHeight1 != null && hd != null && hd.length == 2) {
                this.inputHeight1.setText(formatSignedDeviationSlotForUi(hd[0]));
                this.inputHeight2.setText(formatSignedDeviationSlotForUi(hd[1]));
            }
            if (this.inputParallelism != null) {
                this.inputParallelism.setText(md.getParallelism() == null ? "" : formatInteger(md.getParallelism()));
            }
            if (this.inputWarpage != null) {
                this.inputWarpage.setText(md.getWarpage() == null ? "" : formatInteger(md.getWarpage()));
            }
            if (this.inputVerticalDifference != null) {
                this.inputVerticalDifference.setText(md.getVerticalDifference() == null ? "" : formatInteger(md.getVerticalDifference()));
            }
            if (this.inputOuterCoating != null) {
                this.inputOuterCoating.setText(md.getOuterCoatingThickness() == null ? "" : formatTwoDecimals(md.getOuterCoatingThickness()));
            }
            if (this.inputEndCoating != null) {
                this.inputEndCoating.setText(md.getEndCoatingThickness() == null ? "" : formatDouble(md.getEndCoatingThickness()));
            }
            if (this.inputOuterRoughness != null) {
                this.inputOuterRoughness.setText(md.getOuterRoughness() == null ? "" : formatThreeDecimals(md.getOuterRoughness()));
            }
            if (this.inputEndRoughness != null) {
                this.inputEndRoughness.setText(md.getEndRoughness() == null ? "" : formatThreeDecimals(md.getEndRoughness()));
            }
            if (this.insulationRadioGroup != null) {
                setInsulationUiSelection(md.getInsulationChoice());
            }
            if (this.inputCapacitance != null) {
                this.inputCapacitance.setText(md.getCapacitance() == null ? "" : formatTwoDecimals(md.getCapacitance()));
            }
        } finally {
            this.suppressWatcherCallback = false;
        }
    }

    private void inflateAndAttachDataRow(LayoutInflater inflater, int dataRowIndex) {
        if (this.cimoFormPagedRowsHost == null || dataRowIndex < 0 || dataRowIndex >= CIMO_FORM_DATA_ROW_COUNT) {
            return;
        }
        View row = inflater.inflate(CIMO_FORM_ROW_LAYOUTS[dataRowIndex], this.cimoFormPagedRowsHost, false);
        row.setTag(Integer.valueOf(dataRowIndex));
        wireMeasurementRefsForDataRow(dataRowIndex, row);
        this.cimoFormPagedRowsHost.addView(row);
    }

    private void rebuildCimoFormPagedSurface() {
        if (this.cimoFormPagedRowsHost == null) {
            return;
        }
        mergeMeasurementDataFromCurrentViews();
        this.cimoFormPagedRowsHost.removeAllViews();
        clearTableMeasurementViewRefs();
        LayoutInflater inflater = LayoutInflater.from(this);
        int maxPage = cimoEffectiveLastPageIndex();
        if (this.cimoFormPageIndex < 0) {
            this.cimoFormPageIndex = 0;
        }
        if (this.cimoFormPageIndex > maxPage) {
            this.cimoFormPageIndex = maxPage;
        }
        int[] pair = CIMO_FORM_PAGE_ROWS[this.cimoFormPageIndex];
        int a = pair[0];
        int b = pair[1];
        inflateAndAttachDataRow(inflater, a);
        if (b >= 0 && b < CIMO_FORM_DATA_ROW_COUNT) {
            View div = inflater.inflate(R.layout.form_row_divider, this.cimoFormPagedRowsHost, false);
            div.setTag(CIMO_DIVIDER_TAG);
            this.cimoFormPagedRowsHost.addView(div);
            inflateAndAttachDataRow(inflater, b);
        }
        populateVisibleFieldsFromMeasurementModel();
        applyOuterDiameterInputConstraints();
        applyHeightDeviationInputConstraints();
        attachCimoPagedMeasurementWatchers();
        refreshTableResultViews();
    }

    private void attachCimoPagedMeasurementWatchers() {
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (MainActivity.this.suppressWatcherCallback) {
                    return;
                }
                MainActivity.this.refreshFromInputsAndJudge();
            }
        };
        EditText[] fields = getAllInputFields();
        for (int i = 0; i < fields.length; i++) {
            final int arrayIndex = i;
            EditText editText = fields[i];
            if (editText == null) {
                continue;
            }
            editText.setShowSoftInputOnFocus(false);
            attachCimoHideDigitsFromAccessibilityTree(editText, arrayIndex);
            editText.setOnKeyListener(this.cimoDataFieldKeyListener);
            editText.setOnTouchListener(this.cimoDataFieldTouchListener);
            editText.addTextChangedListener(watcher);
            editText.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View v, boolean hasFocus) {
                    if (hasFocus) {
                        MainActivity.this.currentInputIndex = MainActivity.this.mapArrayIndexToLogicalIndex(arrayIndex);
                        MainActivity.this.updateCurrentInputRowHighlight();
                    }
                    if (hasFocus) {
                        v.post(new Runnable() {
                            @Override
                            public void run() {
                                MainActivity.this.cimoSuppressImeIfFocusWithoutPermission();
                            }
                        });
                    }
                }
            });
        }
        if (this.insulationRadioGroup != null) {
            this.insulationRadioGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup group, int checkedId) {
                    MainActivity.this.currentInputIndex = 15;
                    MainActivity.this.updateCurrentInputRowHighlight();
                    if (MainActivity.this.suppressWatcherCallback) {
                        return;
                    }
                    MainActivity.this.refreshFromInputsAndJudge();
                }
            });
        }
    }

    private void syncMeasurementDataFromDraftPrefs() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, 0);
        Map<String, ?> all = prefs.getAll();
        if (all == null || all.isEmpty()) {
            return;
        }
        if (this.measurementData == null) {
            this.measurementData = new MeasurementData();
        }
        try {
            double[] outer = new double[4];
            boolean outerOk = true;
            for (int i = 0; i < 4; i++) {
                String key = i == 0 ? KEY_DRAFT_OUTER_1 : i == 1 ? KEY_DRAFT_OUTER_2 : i == 2 ? KEY_DRAFT_OUTER_3 : KEY_DRAFT_OUTER_4;
                Double v = parseDoubleOrNull(prefs.getString(key, ""));
                if (v == null) {
                    outerOk = false;
                    break;
                }
                outer[i] = Math.round(v.doubleValue());
            }
            if (outerOk) {
                this.measurementData.setOuterDeviations(outer);
            }
            this.measurementData.setEllipticity(roundToIntegerDouble(parseDoubleOrNull(prefs.getString(KEY_DRAFT_ELLIPTICITY, ""))));
            this.measurementData.setConicity(roundToIntegerDouble(parseDoubleOrNull(prefs.getString(KEY_DRAFT_CONICITY, ""))));
            double[] h = new double[2];
            Double h1 = parseDoubleOrNull(prefs.getString(KEY_DRAFT_HEIGHT_1, ""));
            Double h2 = parseDoubleOrNull(prefs.getString(KEY_DRAFT_HEIGHT_2, ""));
            if (h1 != null && h2 != null) {
                h[0] = Math.round(h1.doubleValue());
                h[1] = Math.round(h2.doubleValue());
                this.measurementData.setHeightDeviations(h);
            }
            this.measurementData.setParallelism(roundToIntegerDouble(parseDoubleOrNull(prefs.getString(KEY_DRAFT_PARALLELISM, ""))));
            this.measurementData.setWarpage(roundToIntegerDouble(parseDoubleOrNull(prefs.getString(KEY_DRAFT_WARPAGE, ""))));
            this.measurementData.setVerticalDifference(roundToIntegerDouble(parseDoubleOrNull(prefs.getString(KEY_DRAFT_VERTICAL_DIFF, ""))));
            this.measurementData.setOuterCoatingThickness(roundToTwoDecimals(parseDoubleOrNull(prefs.getString(KEY_DRAFT_OUTER_COATING, ""))));
            this.measurementData.setEndCoatingThickness(roundToThreeDecimals(parseDoubleOrNull(prefs.getString(KEY_DRAFT_END_COATING, ""))));
            this.measurementData.setOuterRoughness(roundToThreeDecimals(parseDoubleOrNull(prefs.getString(KEY_DRAFT_OUTER_ROUGHNESS, ""))));
            this.measurementData.setEndRoughness(roundToThreeDecimals(parseDoubleOrNull(prefs.getString(KEY_DRAFT_END_ROUGHNESS, ""))));
            this.measurementData.setCapacitance(roundToTwoDecimals(parseDoubleOrNull(prefs.getString(KEY_DRAFT_CAPACITANCE, ""))));
            String insPick = prefs.getString(KEY_DRAFT_INSULATION, "");
            if ("gt".equals(insPick)) {
                this.measurementData.setInsulationChoice(2);
            } else if ("eq".equals(insPick)) {
                this.measurementData.setInsulationChoice(1);
            } else if ("lt".equals(insPick)) {
                this.measurementData.setInsulationChoice(0);
            }
            String app = prefs.getString(KEY_DRAFT_APPEARANCE, "");
            if ("ok".equals(app)) {
                this.measurementData.setAppearance(Boolean.TRUE);
            } else if ("not".equals(app)) {
                this.measurementData.setAppearance(Boolean.FALSE);
            }
        } catch (Throwable ignored) {
        }
    }

    private void restoreDraftCurrentIndexFromPrefsIfAny() {
        SharedPreferences prefs = getSharedPreferences(DRAFT_PREFS_NAME, 0);
        if (prefs.contains(KEY_DRAFT_CURRENT_INDEX)) {
            this.currentInputIndex = prefs.getInt(KEY_DRAFT_CURRENT_INDEX, 0);
        }
    }

    private void mergeMeasurementDataFromCurrentViews() {
        if (this.measurementData == null) {
            this.measurementData = new MeasurementData();
        }
        MeasurementData md = this.measurementData;
        double[] mergedOuter = mergeOuterDiameterValuesFromInputs();
        if (mergedOuter != null) {
            md.setOuterDeviations(mergedOuter);
        }
        if (this.inputEllipticity != null) {
            md.setEllipticity(roundToIntegerDouble(parseDoubleOrNull(editTextString(this.inputEllipticity))));
        }
        if (this.inputConicity != null) {
            md.setConicity(roundToIntegerDouble(parseDoubleOrNull(editTextString(this.inputConicity))));
        }
        double[] mergedHeight = mergeHeightDeviationsFromInputs();
        if (mergedHeight != null) {
            md.setHeightDeviations(mergedHeight);
        }
        if (this.inputParallelism != null) {
            md.setParallelism(roundToIntegerDouble(parseDoubleOrNull(editTextString(this.inputParallelism))));
        }
        if (this.inputWarpage != null) {
            md.setWarpage(roundToIntegerDouble(parseDoubleOrNull(editTextString(this.inputWarpage))));
        }
        if (this.inputVerticalDifference != null) {
            md.setVerticalDifference(roundToIntegerDouble(parseDoubleOrNull(editTextString(this.inputVerticalDifference))));
        }
        if (this.inputOuterCoating != null) {
            md.setOuterCoatingThickness(roundToTwoDecimals(parseDoubleOrNull(editTextString(this.inputOuterCoating))));
        }
        if (this.inputEndCoating != null) {
            md.setEndCoatingThickness(roundToThreeDecimals(parseDoubleOrNull(editTextString(this.inputEndCoating))));
        }
        if (this.inputOuterRoughness != null) {
            md.setOuterRoughness(roundToThreeDecimals(parseDoubleOrNull(editTextString(this.inputOuterRoughness))));
        }
        if (this.inputEndRoughness != null) {
            md.setEndRoughness(roundToThreeDecimals(parseDoubleOrNull(editTextString(this.inputEndRoughness))));
        }
        if (this.insulationRadioGroup != null) {
            md.setInsulationChoice(readInsulationFromUi());
        }
        if (this.inputCapacitance != null) {
            md.setCapacitance(roundToTwoDecimals(parseDoubleOrNull(editTextString(this.inputCapacitance))));
        }
        md.setAppearance(readAppearanceFromUi());
    }

    private double[] mergeOuterDiameterValuesFromInputs() {
        EditText[] fields = getOuterDiameterInputFields();
        double[] prev = this.measurementData != null ? this.measurementData.getOuterDeviations() : null;
        boolean anyVisible = false;
        for (EditText f : fields) {
            if (f != null) {
                anyVisible = true;
                break;
            }
        }
        if (!anyVisible) {
            return prev;
        }
        double[] out = new double[4];
        for (int i = 0; i < 4; i++) {
            if (fields[i] != null) {
                String s = editTextString(fields[i]);
                if (s != null && !s.trim().isEmpty()) {
                    Double v = parseDoubleOrNull(s);
                    out[i] = v != null ? Math.round(v.doubleValue()) : Double.NaN;
                } else {
                    out[i] = (prev != null && prev.length == 4) ? prev[i] : Double.NaN;
                }
            } else if (prev != null && prev.length == 4) {
                out[i] = prev[i];
            } else {
                out[i] = Double.NaN;
            }
        }
        return coalesceAllNaNSlotArrayToNull(out);
    }

    private double[] mergeHeightDeviationsFromInputs() {
        EditText[] fields = getHeightInputFields();
        double[] prev = this.measurementData != null ? this.measurementData.getHeightDeviations() : null;
        boolean anyVisible = false;
        for (EditText f : fields) {
            if (f != null) {
                anyVisible = true;
                break;
            }
        }
        if (!anyVisible) {
            return prev;
        }
        double[] out = new double[2];
        for (int i = 0; i < 2; i++) {
            if (fields[i] != null) {
                String s = editTextString(fields[i]);
                if (s != null && !s.trim().isEmpty()) {
                    Double v = parseDoubleOrNull(s);
                    out[i] = v != null ? Math.round(v.doubleValue()) : Double.NaN;
                } else {
                    out[i] = (prev != null && prev.length == 2) ? prev[i] : Double.NaN;
                }
            } else if (prev != null && prev.length == 2) {
                out[i] = prev[i];
            } else {
                out[i] = Double.NaN;
            }
        }
        return coalesceAllNaNSlotArrayToNull(out);
    }

    /** 若数组全为 NaN（无任何有效槽位），返回 null，避免把模型写成「全空数组」。 */
    private static double[] coalesceAllNaNSlotArrayToNull(double[] slots) {
        if (slots == null) {
            return null;
        }
        for (double v : slots) {
            if (!Double.isNaN(v)) {
                return slots;
            }
        }
        return null;
    }

    private static String formatSignedDeviationSlotForUi(double v) {
        return Double.isNaN(v) ? "" : String.valueOf(Math.round(v));
    }

    private void bindAutoJudgeWatchers() {
        attachCimoPagedMeasurementWatchers();
        if (this.appearanceRadioGroup != null) {
            this.appearanceRadioGroup.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup group, int checkedId) {
                    MainActivity.this.currentInputIndex = 17;
                    MainActivity.this.updateCurrentInputRowHighlight();
                    if (MainActivity.this.suppressWatcherCallback) {
                        return;
                    }
                    MainActivity.this.refreshFromInputsAndJudge();
                }
            });
        }
    }

    private EditText[] getAllInputFields() {
        return new EditText[]{this.inputOuterDiameter1, this.inputOuterDiameter2, this.inputOuterDiameter3, this.inputOuterDiameter4, this.inputEllipticity, this.inputConicity, this.inputHeight1, this.inputHeight2, this.inputParallelism, this.inputWarpage, this.inputVerticalDifference, this.inputOuterCoating, this.inputEndCoating, this.inputOuterRoughness, this.inputEndRoughness, this.inputCapacitance};
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int mapArrayIndexToLogicalIndex(int arrayIndex) {
        if (arrayIndex < 15) {
            return arrayIndex;
        }
        return arrayIndex + 1;
    }

    private int mapLogicalToArrayIndex(int logicalIndex) {
        if (logicalIndex < 0 || logicalIndex > 17 || logicalIndex == 15 || logicalIndex == 17) {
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

    private int resolveLogicalIndexForCimoVoiceNumeric() {
        EditText focused = getStrictlyFocusedMeasurementEditText();
        if (focused != null) {
            int li = editTextToLogicalIndex(focused);
            if (li >= 0) {
                return li;
            }
        }
        EditText byCurrentIndex = getMeasurementEditTextForLogicalIndex(this.currentInputIndex);
        if (byCurrentIndex != null) {
            return this.currentInputIndex;
        }
        if (this.cimoLastTouchedDataField != null) {
            long age = System.currentTimeMillis() - this.cimoLastDataFieldTouchTimeMs;
            if (age >= 0 && age < CIMO_VOICE_TOUCH_TARGET_MS) {
                int li2 = editTextToLogicalIndex(this.cimoLastTouchedDataField);
                if (li2 >= 0) {
                    return li2;
                }
            }
        }
        return this.currentInputIndex;
    }

    private EditText[] getOuterDiameterInputFields() {
        return new EditText[]{this.inputOuterDiameter1, this.inputOuterDiameter2, this.inputOuterDiameter3, this.inputOuterDiameter4};
    }

    private EditText[] getHeightInputFields() {
        return new EditText[]{this.inputHeight1, this.inputHeight2};
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void refreshFromInputsAndJudge() {
        mergeMeasurementDataFromCurrentViews();
        refreshTableResultViews();
        saveDraftInputs();
    }

    private double[] parseOuterDiameterValuesFromInputs() {
        return mergeOuterDiameterValuesFromInputs();
    }

    private double[] parseHeightDeviationsFromInputs() {
        return mergeHeightDeviationsFromInputs();
    }

    private Double parseDoubleOrNull(String input) {
        String value = input == null ? "" : input.trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Double.valueOf(Double.parseDouble(value));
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
        return value.contains("合格") ? true : null;
    }

    private void setResultTextMaybe(TextView view, String value) {
        if (view != null) {
            setResultText(view, value);
        }
    }

    private void refreshTableResultViews() {
        MeasurementData md = this.measurementData;
        if (md == null) {
            return;
        }
        String tOuter = evaluateOuterDeviations(md.getOuterDeviations());
        String tEll = evaluateMax(md.getEllipticity(), 3.0d);
        String tCon = evaluateMax(md.getConicity(), 3.0d);
        String tHeight = evaluateHeightDeviations(md.getHeightDeviations());
        String tPar = evaluateMax(md.getParallelism(), PARALLELISM_MAX);
        String tWar = evaluateNoRule(md.getWarpage());
        String tVer = evaluateNoRule(md.getVerticalDifference());
        String tOC = evaluateRange(md.getOuterCoatingThickness(), OUTER_COATING_MIN, OUTER_COATING_MAX);
        String tEC = evaluateRange(md.getEndCoatingThickness(), END_COATING_MIN, END_COATING_MAX);
        String tOR = evaluateMax(md.getOuterRoughness(), 1.0d);
        String tER = evaluateMax(md.getEndRoughness(), 1.0d);
        String tIns = evaluateInsulationResultChoice(md.getInsulationChoice());
        String tCap = evaluateLess(md.getCapacitance(), CAPACITANCE_MAX);
        String tApp = evaluateAppearance(md.isAppearance());
        setResultTextMaybe(this.resultOuterDiameter, tOuter);
        setResultTextMaybe(this.resultEllipticity, tEll);
        setResultTextMaybe(this.resultConicity, tCon);
        setResultTextMaybe(this.resultHeight, tHeight);
        setResultTextMaybe(this.resultParallelism, tPar);
        setResultTextMaybe(this.resultWarpage, tWar);
        setResultTextMaybe(this.resultVerticalDifference, tVer);
        setResultTextMaybe(this.resultOuterCoating, tOC);
        setResultTextMaybe(this.resultEndCoating, tEC);
        setResultTextMaybe(this.resultOuterRoughness, tOR);
        setResultTextMaybe(this.resultEndRoughness, tER);
        setResultTextMaybe(this.resultInsulation, tIns);
        setResultTextMaybe(this.resultCapacitance, tCap);
        setResultTextMaybe(this.resultAppearance, tApp);
        if (md.isComplete()) {
            boolean allQualified = "合格".equals(tOuter) && "合格".equals(tEll) && "合格".equals(tCon) && "合格".equals(tHeight) && "合格".equals(tPar) && "合格".equals(tOC) && "合格".equals(tEC) && "合格".equals(tOR) && "合格".equals(tER) && "合格".equals(tIns) && "合格".equals(tCap) && "合格".equals(tApp);
            setFinalConclusionText("结论：" + (allQualified ? "合格" : "不合格"));
        } else {
            setFinalConclusionText("结论：待判定（数据未录全）");
        }
    }

    private void setFinalConclusionText(CharSequence text) {
        if (this.finalConclusionTextView == null) {
            return;
        }
        this.finalConclusionTextView.setText(text);
        applyFinalConclusionAppearance(text);
    }

    private void applyFinalConclusionAppearance(CharSequence text) {
        int colorRes;
        if (this.finalConclusionTextView == null) {
            return;
        }
        if (text == null) {
            this.finalConclusionTextView.setTextColor(ContextCompat.getColor(this, R.color.result_muted));
            return;
        }
        String s = text.toString();
        if (s.contains("不合格")) {
            colorRes = R.color.result_fail;
        } else if (s.contains("合格")) {
            colorRes = R.color.result_pass;
        } else {
            colorRes = R.color.result_muted;
        }
        this.finalConclusionTextView.setTextColor(ContextCompat.getColor(this, colorRes));
    }

    private void setResultText(TextView view, String value) {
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
            if (Double.isNaN(v) || v < -10.0d || v > OUTER_DIAMETER_DEVIATION_MAX) {
                return "不合格";
            }
        }
        return "合格";
    }

    private String formatOuterDeviationsList(double[] v) {
        if (v == null || v.length != 4) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%s, %s, %s, %s", formatSignedDeviationSlotForUi(v[0]), formatSignedDeviationSlotForUi(v[1]), formatSignedDeviationSlotForUi(v[2]), formatSignedDeviationSlotForUi(v[3]));
    }

    private String evaluateHeightDeviations(double[] values) {
        if (values == null || values.length != 2) {
            return "--";
        }
        for (double v : values) {
            if (Double.isNaN(v) || v < HEIGHT_DEVIATION_MIN || v > -10.0d) {
                return "不合格";
            }
        }
        return "合格";
    }

    private String formatHeightDeviationsList(double[] v) {
        if (v == null || v.length != 2) {
            return "--";
        }
        return String.format(Locale.getDefault(), "%s, %s", formatSignedDeviationSlotForUi(v[0]), formatSignedDeviationSlotForUi(v[1]));
    }

    private String evaluateRange(Double value, double min, double max) {
        return value == null ? "--" : (value.doubleValue() < min || value.doubleValue() > max) ? "不合格" : "合格";
    }

    private String evaluateMax(Double value, double max) {
        return value == null ? "--" : value.doubleValue() <= max ? "合格" : "不合格";
    }

    private String evaluateLess(Double value, double max) {
        return value == null ? "--" : value.doubleValue() < max ? "合格" : "不合格";
    }

    private String evaluateInsulationResultChoice(Integer choice) {
        if (choice == null) {
            return "--";
        }
        return choice.intValue() == 2 ? "合格" : "不合格";
    }

    private String formatInsulationConclusionValue(Integer choice) {
        if (choice == null) {
            return "--";
        }
        if (choice.intValue() == 2) {
            return "＞1";
        }
        if (choice.intValue() == 1) {
            return "＝1";
        }
        return "＜1";
    }

    private String evaluateAppearance(Boolean value) {
        return value == null ? "--" : value.booleanValue() ? "合格" : "不合格";
    }

    private String evaluateNoRule(Double value) {
        return value == null ? "--" : "实测";
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void processVoiceForCurrentItem(String voiceText) {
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
        if (this.btnFormChunkPrev != null && this.btnFormChunkPrev.getVisibility() == 0) {
            if (cimoVoiceRequestsFormPageNext(normalized)) {
                cimoAdvanceFormChunkPage(1);
                return;
            } else if (cimoVoiceRequestsFormPagePrev(normalized)) {
                cimoAdvanceFormChunkPage(-1);
                return;
            }
        }
        if (applyInsulationVoiceShortcut(normalized) || tryCimoVoiceNumericDataFirst(normalized)) {
            return;
        }
        int targetIndex = resolveFieldIndexByVoice(normalized);
        if (targetIndex >= 0 && !containsAnyNumericToken(normalized)) {
            focusInputByIndex(targetIndex);
            showVoiceStatusToast("已跳转到" + getFieldLabelByIndex(targetIndex));
            return;
        }
        String cleanedText = removeControlCommands(normalized);
        if (!cleanedText.isEmpty()) {
            if (applyAppearanceVoiceShortcut(cleanedText)) {
                return;
            }
            boolean applied = parseMeasurementData(cleanedText);
            if (!applied) {
                String numeric = extractFirstNumberToken(cleanedText);
                EditText numericTarget = getMeasurementEditTextForLogicalIndex(resolveLogicalIndexForCimoVoiceNumeric());
                if (shouldBlockNumericFallbackForNextCommand(normalized, numeric)) {
                    moveFocusToNextInput();
                    return;
                } else if (numeric != null && numericTarget != null) {
                    int logicalForNumeric = resolveLogicalIndexForCimoVoiceNumeric();
                    numericTarget.setText(formatByFieldIndex(numeric, logicalForNumeric));
                    focusInputByIndex(logicalForNumeric);
                    showVoiceStatusToast("语音已写入当前项");
                    return;
                }
            } else {
                syncInputsFromMeasurementData();
                refreshTableResultViews();
                focusInputByIndex(this.currentInputIndex);
                showVoiceStatusToast("语音已录入当前项");
                return;
            }
        }
        boolean applied2 = isLikelyNextCommandIntent(normalized);
        if (applied2) {
            moveFocusToNextInput();
        } else if (isLikelyPreviousCommandIntent(normalized)) {
            moveFocusToPreviousInput();
        } else {
            showVoiceStatusToast("未识别到可写入数据，请先选中输入框或带项目名");
        }
    }

    private boolean applyAppearanceVoiceShortcut(String normalizedText) {
        Boolean appearance = parseAppearanceFromVoice(normalizedText);
        if (appearance == null) {
            return false;
        }
        boolean likelyAppearanceCommand = normalizedText.contains("外观") || this.currentInputIndex == 17 || isAppearanceFieldFocused() || isPureAppearanceCommand(normalizedText);
        if (!likelyAppearanceCommand) {
            return false;
        }
        writeAppearanceByVoiceResult(appearance.booleanValue());
        this.currentInputIndex = 17;
        refreshTableResultViews();
        focusInputByIndex(17);
        showVoiceStatusToast("语音已录入外观项");
        return true;
    }

    private void writeAppearanceByVoiceResult(boolean appearance) {
        this.measurementData.setAppearance(Boolean.valueOf(appearance));
        setAppearanceUiSelection(Boolean.valueOf(appearance));
        saveDraftInputs();
    }

    private Boolean parseAppearanceFromVoice(String normalizedText) {
        if (normalizedText == null || normalizedText.isEmpty()) {
            return null;
        }
        if (normalizedText.matches(".*不(合|和|河)(格|隔).*")) {
            return false;
        }
        if (!normalizedText.matches(".*(合|和|河)(格|隔).*")) {
            return null;
        }
        return true;
    }

    private boolean isPureAppearanceCommand(String normalizedText) {
        if (normalizedText == null) {
            return false;
        }
        return normalizedText.matches("^(外观)?不?(合|和|河)(格|隔)$");
    }

    private String removeControlCommands(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.replace("下一项", "").replace("下一向", "").replace("下一像", "").replace("下一项目", "").replace("下一个", "").replace("下个", "").replace("下项", "").replace("下一步", "").replace("下一页", "").replace("下1项", "").replace("下1步", "").replace("上一项", "").replace("上一步", "").replace("上一个", "").replace("上1项", "").replace("清空", "").replace("清除", "").replace("重置", "").replace("全部清空", "").replace("全部清除", "").replaceAll("下[一1]([项向像步页个]|项目)", "").replaceAll("上[一1]([项向像步页个]|项目)", "").trim();
    }

    private void moveFocusToNextInput() {
        if (getAllInputFields().length == 0) {
            return;
        }
        int nextIndex = (this.currentInputIndex + 1) % 18;
        focusInputByIndex(nextIndex);
        showVoiceStatusToast("已切换到下一项");
    }

    private void moveFocusToPreviousInput() {
        if (getAllInputFields().length == 0) {
            return;
        }
        int previousIndex = ((this.currentInputIndex - 1) + 18) % 18;
        focusInputByIndex(previousIndex);
        showVoiceStatusToast("已切换到上一项");
    }

    private String extractFirstNumberToken(String text) {
        String a = normalizeFullwidthNumberCharsToAscii(text);
        String n = normalizeSpokenMinusForNumberParse(normalizeDecimalSeparators(a));
        String normalized = normalizeChineseNumbers(n);
        Matcher matcher = Pattern.compile("[-+]?\\d*\\.?\\d+").matcher(normalized);
        if (matcher.find()) {
            return matcher.group();
        }
        return null;
    }

    private String normalizeChineseNumbers(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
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
        if (value == null) {
            return null;
        }
        return String.valueOf(value);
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
        boolean hasUnit;
        long section;
        if (token == null || token.isEmpty()) {
            return null;
        }
        boolean hasUnit2 = false;
        boolean hasDigit = false;
        long number = 0;
        long section2 = 0;
        long total = 0;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            int digit = chineseDigitValue(c);
            if (digit >= 0) {
                number = digit;
                hasDigit = true;
            } else {
                int unit = chineseUnitValue(c);
                if (unit > 0) {
                    if (unit == 10000) {
                        hasUnit = true;
                        total += ((long) unit) * (section2 + number);
                        section = 0;
                    } else {
                        hasUnit = true;
                        if (number == 0) {
                            number = 1;
                        }
                        section = (((long) unit) * number) + section2;
                    }
                    number = 0;
                    section2 = section;
                    hasUnit2 = hasUnit;
                } else {
                    return null;
                }
            }
        }
        if (!hasDigit && !hasUnit2) {
            return null;
        }
        if (!hasUnit2) {
            StringBuilder direct = new StringBuilder();
            for (int i2 = 0; i2 < token.length(); i2++) {
                int d = chineseDigitValue(token.charAt(i2));
                if (d < 0) {
                    return null;
                }
                direct.append(d);
            }
            try {
                return Long.valueOf(Long.parseLong(direct.toString()));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return Long.valueOf(total + section2 + number);
    }

    private int chineseDigitValue(char c) {
        switch (c) {
            case 12295:
            case 38646:
                return 0;
            case 19968:
            case 24186:
                return 1;
            case 19971:
                return 7;
            case 19977:
                return 3;
            case 20004:
            case 20108:
                return 2;
            case 20061:
                return 9;
            case 20116:
                return 5;
            case 20843:
                return 8;
            case 20845:
                return 6;
            case 22235:
                return 4;
            default:
                return -1;
        }
    }

    private int chineseUnitValue(char c) {
        switch (c) {
            case 19975:
                return 10000;
            case 21313:
                return 10;
            case 21315:
                return 1000;
            case 30334:
                return 100;
            default:
                return -1;
        }
    }

    private void setupCimoFormChunkPaging() {
        setCimoChunkButtonsVisible(true);
        if (this.btnFormChunkPrev != null) {
            this.btnFormChunkPrev.setOnClickListener(new View.OnClickListener() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda9
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    MainActivity.this.lambda$setupCimoFormChunkPaging$3(view);
                }
            });
        }
        this.cimoFormPageIndex = 0;
        updateCimoFormScrollEdgePadding();
        if (this.mainFormScrollView != null) {
            this.mainFormScrollView.post(new Runnable() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda10
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.lambda$setupCimoFormChunkPaging$4();
                }
            });
        } else {
            applyCimoFormPageVisibility();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$setupCimoFormChunkPaging$3(View v) {
        cimoAdvanceFormChunkPage(-1);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$setupCimoFormChunkPaging$4() {
        cimoApplyFormTableStretchLayout();
        applyCimoFormPagingChrome();
    }

    private void cimoApplyFormTableStretchLayout() {
        if (this.formMainCard == null || this.formTableBody == null) {
            return;
        }
        View sc = findViewById(R.id.mainScrollFormContent);
        setMatchParentHeight(sc);
        setMatchParentHeight(this.formMainPanel);
        setLinearHeightWeight(this.formMainCard, 0, 1.0f);
        ViewGroup cardInner = (ViewGroup) this.formTableBody.getParent();
        setMatchParentHeight(cardInner);
        setLinearHeightWeight(this.formTableBody, 0, 1.0f);
    }

    private void cimoApplyStretchToVisibleDataRows() {
        if (this.cimoFormPagedRowsHost == null) {
            return;
        }
        int cc = this.cimoFormPagedRowsHost.getChildCount();
        for (int i = 0; i < cc; i++) {
            View row = this.cimoFormPagedRowsHost.getChildAt(i);
            if (!(row.getTag() instanceof Integer)) {
                continue;
            }
            ViewGroup.LayoutParams rlp0 = row.getLayoutParams();
            if (rlp0 instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams rlp = (LinearLayout.LayoutParams) rlp0;
                rlp.height = 0;
                rlp.weight = 1.0f;
                if (row instanceof LinearLayout) {
                    LinearLayout rowLayout = (LinearLayout) row;
                    if (rowLayout.getChildCount() >= 3) {
                        View label = rowLayout.getChildAt(0);
                        View data = rowLayout.getChildAt(1);
                        View result = rowLayout.getChildAt(2);
                        applyCimoColumnWeight(label, CIMO_COL_WEIGHT_LABEL);
                        applyCimoColumnWeight(data, CIMO_COL_WEIGHT_DATA);
                        applyCimoColumnWeight(result, 0.75f);
                        cimoFillRowContentHeight(data);
                        cimoFillRowContentHeight(result);
                    }
                }
                row.setLayoutParams(rlp);
            }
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
        if (lp.height == -1) {
            return;
        }
        lp.height = -1;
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

    private static void cimoFillRowContentHeight(View container) {
        if (container == null) {
            return;
        }
        if ((container instanceof EditText) || (container instanceof RadioGroup) || (container instanceof TextView)) {
            ViewGroup.LayoutParams lp0 = container.getLayoutParams();
            if (!(lp0 instanceof LinearLayout.LayoutParams)) {
                return;
            }
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) lp0;
            lp.height = -1;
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

    private void updateCimoFormScrollEdgePadding() {
        if (this.mainFormScrollView == null) {
            return;
        }
        int side = 0;
        if (this.btnFormChunkPrev != null && this.btnFormChunkPrev.getVisibility() == 0) {
            side = (int) getResources().getDimension(R.dimen.form_side_nav_width);
        }
        this.mainFormScrollView.setPaddingRelative(side, this.mainFormScrollView.getPaddingTop(), side, this.mainFormScrollView.getPaddingBottom());
    }

    private void applyCimoFormSideNextButtonState(int maxPage) {
        if (this.btnFormChunkNext == null) {
            return;
        }
        final boolean onLastPage = this.cimoFormPageIndex >= maxPage;
        if (this.btnFormChunkNext instanceof TextView) {
            ((TextView) this.btnFormChunkNext).setText(getString(onLastPage ? R.string.form_chunk_export_vertical : R.string.form_chunk_next_vertical));
        }
        this.btnFormChunkNext.setEnabled(true);
        this.btnFormChunkNext.setAlpha(1.0f);
        this.btnFormChunkNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onLastPage) {
                    MainActivity.this.exportToFile();
                } else {
                    MainActivity.this.cimoAdvanceFormChunkPage(1);
                }
            }
        });
    }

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

    private void cimoFocusFirstFieldOnCurrentPage() {
        if (this.formTableBody == null || this.cimoFormPageIndex < 0 || this.cimoFormPageIndex >= CIMO_FORM_PAGE_ROWS.length) {
            return;
        }
        int firstDataRow = CIMO_FORM_PAGE_ROWS[this.cimoFormPageIndex][0];
        int logical = cimoFirstLogicalIndexForDataRow(firstDataRow);
        focusInputByIndex(logical);
    }

    private boolean cimoVoiceRequestsFormPageNext(String normalized) {
        return "下页".equals(normalized) || normalized.contains("下一页") || normalized.contains("后一页") || normalized.contains("下一组") || normalized.contains("后一组");
    }

    private boolean cimoVoiceRequestsFormPagePrev(String normalized) {
        return "上页".equals(normalized) || normalized.contains("上一页") || normalized.contains("前一页") || normalized.contains("上一组") || normalized.contains("前一组");
    }

    private void cimoAdvanceFormChunkPage(int delta) {
        int maxPage = cimoEffectiveLastPageIndex();
        long now = System.currentTimeMillis();
        if (delta > 0) {
            if (this.cimoFormPageIndex >= maxPage || now - this.lastCimoFormChunkNextMs < CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS) {
                return;
            }
            this.cimoFormPageIndex++;
            this.lastCimoFormChunkNextMs = now;
        } else {
            if (delta >= 0 || this.cimoFormPageIndex <= 0 || now - this.lastCimoFormChunkPrevMs < CIMO_FORM_CHUNK_STEP_DEBOUNCE_MS) {
                return;
            }
            this.cimoFormPageIndex--;
            this.lastCimoFormChunkPrevMs = now;
        }
        applyCimoFormPageVisibility();
        cimoFocusFirstFieldOnCurrentPage();
    }

    private int countFormDataRows() {
        return CIMO_FORM_DATA_ROW_COUNT;
    }

    private View formDataRowView(int rowIndex) {
        if (this.cimoFormPagedRowsHost == null) {
            return null;
        }
        int cc = this.cimoFormPagedRowsHost.getChildCount();
        for (int i = 0; i < cc; i++) {
            View c = this.cimoFormPagedRowsHost.getChildAt(i);
            if ((c.getTag() instanceof Integer) && ((Integer) c.getTag()).intValue() == rowIndex) {
                return c;
            }
        }
        return null;
    }

    private View dividerAfterFormRow(int rowIndex) {
        if (this.cimoFormPagedRowsHost == null) {
            return null;
        }
        View row = formDataRowView(rowIndex);
        if (row == null) {
            return null;
        }
        int idx = this.cimoFormPagedRowsHost.indexOfChild(row);
        if (idx < 0 || idx + 1 >= this.cimoFormPagedRowsHost.getChildCount()) {
            return null;
        }
        View next = this.cimoFormPagedRowsHost.getChildAt(idx + 1);
        return CIMO_DIVIDER_TAG.equals(next.getTag()) ? next : null;
    }

    private int cimoEffectiveLastPageIndex() {
        int n = countFormDataRows();
        if (n <= 0) {
            return 0;
        }
        return cimoFormPageForDataRow(n - 1);
    }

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
        if (n <= 0 || rowIndex < 0 || rowIndex >= n || this.cimoFormPageIndex < 0 || this.cimoFormPageIndex >= CIMO_FORM_PAGE_ROWS.length) {
            return false;
        }
        int a = CIMO_FORM_PAGE_ROWS[this.cimoFormPageIndex][0];
        int b = CIMO_FORM_PAGE_ROWS[this.cimoFormPageIndex][1];
        return rowIndex == a || (b >= 0 && b < n && rowIndex == b);
    }

    private void setAllFormRowsVisible(int rowCount) {
        for (int r = 0; r < rowCount; r++) {
            View dataRow = formDataRowView(r);
            if (dataRow != null) {
                dataRow.setVisibility(0);
            }
            View div = dividerAfterFormRow(r);
            if (div != null) {
                div.setVisibility(0);
            }
        }
    }

    private void setCimoChunkButtonsVisible(boolean visible) {
        int v = visible ? 0 : 8;
        if (this.btnFormChunkPrev != null) {
            this.btnFormChunkPrev.setVisibility(v);
        }
        if (this.btnFormChunkNext != null) {
            this.btnFormChunkNext.setVisibility(v);
        }
    }

    private void applyCimoFormPageVisibility() {
        if (this.formTableBody == null) {
            return;
        }
        if (this.cimoFormPageIndex < 0) {
            this.cimoFormPageIndex = 0;
        }
        int maxPage = cimoEffectiveLastPageIndex();
        if (this.cimoFormPageIndex > maxPage) {
            this.cimoFormPageIndex = maxPage;
        }
        rebuildCimoFormPagedSurface();
        applyCimoFormPagingChrome();
    }

    private void applyCimoFormPagingChrome() {
        int maxPage = cimoEffectiveLastPageIndex();
        boolean divVis;
        if (this.btnFormChunkPrev != null) {
            boolean canPrev = this.cimoFormPageIndex > 0;
            this.btnFormChunkPrev.setEnabled(canPrev);
            this.btnFormChunkPrev.setAlpha(canPrev ? 1.0f : 0.38f);
        }
        applyCimoFormSideNextButtonState(maxPage);
        if (this.formAppearanceSection != null) {
            divVis = this.cimoFormPageIndex >= maxPage;
            if (!divVis && isAppearanceInputFocusedOrSelected() && this.radioAppearancePass != null) {
                this.radioAppearancePass.clearFocus();
            }
            this.formAppearanceSection.setVisibility(divVis ? 0 : 8);
        }
        cimoApplyStretchToVisibleDataRows();
        updateCurrentInputRowHighlight();
    }

    private void clearAllFormRowHighlights() {
        if (this.formTableBody == null) {
            return;
        }
        int n = countFormDataRows();
        for (int r = 0; r < n; r++) {
            View dr = formDataRowView(r);
            if (dr != null) {
                dr.setBackgroundColor(0);
            }
        }
        if (this.formAppearanceDataRow != null) {
            this.formAppearanceDataRow.setBackgroundColor(0);
        }
    }

    private void resetAllInputOptionHighlights() {
        EditText[] fields = getAllInputFields();
        for (EditText et : fields) {
            if (et != null) {
                et.setBackgroundResource(R.drawable.bg_edit_field);
            }
        }
        if (this.insulationRadioGroup != null) {
            this.insulationRadioGroup.setBackgroundResource(0);
        }
        if (this.appearanceRadioGroup != null) {
            this.appearanceRadioGroup.setBackgroundResource(0);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateCurrentInputRowHighlight() {
        if (this.formTableBody == null) {
            return;
        }
        clearAllFormRowHighlights();
        resetAllInputOptionHighlights();
        int activeOptionBg = R.drawable.bg_input_option_active;
        if (this.currentInputIndex == 17) {
            if (this.formAppearanceSection != null && this.formAppearanceSection.getVisibility() == 0 && this.appearanceRadioGroup != null) {
                this.appearanceRadioGroup.setBackgroundResource(activeOptionBg);
                return;
            }
            return;
        }
        if (this.currentInputIndex == 15) {
            if (this.insulationRadioGroup != null) {
                this.insulationRadioGroup.setBackgroundResource(activeOptionBg);
                return;
            }
            return;
        }
        int arrayIndex = mapLogicalToArrayIndex(this.currentInputIndex);
        if (arrayIndex < 0) {
            return;
        }
        EditText[] fields = getAllInputFields();
        if (arrayIndex < fields.length && fields[arrayIndex] != null) {
            fields[arrayIndex].setBackgroundResource(activeOptionBg);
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
        return 12;
    }

    private void ensureCimoFormPageShowsLogicalField(int logicalIndex) {
        if (this.formTableBody == null) {
            return;
        }
        int row = formTableRowIndexForLogicalField(logicalIndex);
        int targetPage = Math.min(cimoFormPageForDataRow(row), cimoEffectiveLastPageIndex());
        if (targetPage == this.cimoFormPageIndex) {
            return;
        }
        this.cimoFormPageIndex = targetPage;
        applyCimoFormPageVisibility();
    }

    private EditText getFocusedDataInput() {
        int arrayIndex;
        View current = getCurrentFocus();
        if (isInsulationInputFocusedOrSelected() || isAppearanceInputFocusedOrSelected()) {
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
        if (fields.length != 0 && (arrayIndex = mapLogicalToArrayIndex(this.currentInputIndex)) >= 0) {
            return fields[arrayIndex];
        }
        return null;
    }

    private EditText getStrictlyFocusedMeasurementEditText() {
        View current = getCurrentFocus();
        if (!isInsulationInputFocusedOrSelected() && !isAppearanceInputFocusedOrSelected() && (current instanceof EditText)) {
            EditText focused = (EditText) current;
            for (EditText input : getAllInputFields()) {
                if (input == focused) {
                    return focused;
                }
            }
        }
        return null;
    }

    private EditText getMeasurementEditTextForLogicalIndex(int logicalIndex) {
        int arrayIndex;
        if (logicalIndex == 15 || logicalIndex == 17 || (arrayIndex = mapLogicalToArrayIndex(logicalIndex)) < 0) {
            return null;
        }
        EditText[] fields = getAllInputFields();
        if (arrayIndex >= fields.length) {
            return null;
        }
        return fields[arrayIndex];
    }

    private void attachCimoHideDigitsFromAccessibilityTree(EditText field, final int arrayIndex) {
        field.setAccessibilityDelegate(new View.AccessibilityDelegate() { // from class: com.example.voicerecorder.MainActivity.12
            @Override // android.view.View.AccessibilityDelegate
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                CharSequence hint = ((EditText) host).getHint();
                info.setText(hint != null ? hint : "");
                info.setContentDescription(MainActivity.cimoFieldAccessibilityNameByArrayIndex(arrayIndex));
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static String cimoFieldAccessibilityNameByArrayIndex(int arrayIndex) {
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

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isMeasurementDataEditText(EditText candidate) {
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

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.core.app.ComponentActivity, android.app.Activity, android.view.Window.Callback
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (tryCimoPreemptNumericKeyForFocusedField(event)) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private boolean tryCimoPreemptNumericKeyForFocusedField(KeyEvent event) {
        EditText et;
        String preview;
        if (event.getAction() != 0 || (et = cimoTargetEditTextForDataKey()) == null || (preview = cimoExtractDataEntryStringFromKeyEvent(event)) == null || preview.isEmpty()) {
            return false;
        }
        if (getStrictlyFocusedMeasurementEditText() == null && this.cimoLastTouchedDataField == et) {
            et.requestFocus();
        }
        return cimoConsumeKeyEventAsDataEntry(et, event);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean cimoConsumeKeyEventAsDataEntry(EditText et, KeyEvent event) {
        String s;
        if (event.getAction() != 0 || (s = cimoExtractDataEntryStringFromKeyEvent(event)) == null || s.isEmpty()) {
            return false;
        }
        insertTextAtEditTextSelection(et, s);
        return true;
    }

    private EditText cimoTargetEditTextForDataKey() {
        EditText strict = getStrictlyFocusedMeasurementEditText();
        if (strict != null) {
            return strict;
        }
        if (this.cimoLastTouchedDataField != null) {
            long age = System.currentTimeMillis() - this.cimoLastDataFieldTouchTimeMs;
            if (age >= 0 && age < CIMO_VOICE_TOUCH_TARGET_MS) {
                return this.cimoLastTouchedDataField;
            }
            return null;
        }
        return null;
    }

    private String cimoExtractDataEntryStringFromKeyEvent(KeyEvent event) {
        if (event.getAction() != 0) {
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
        if (code >= 7 && code <= 16) {
            return String.valueOf(code - 7);
        }
        if (code >= 144 && code <= 153) {
            return String.valueOf(code - 144);
        }
        if (code == 56 || code == 158) {
            return ".";
        }
        if (code == 69 || code == 156) {
            return "-";
        }
        char kn = event.getNumber();
        if (kn != 0 && isReasonableDataEntryChar(kn)) {
            return kn == ',' ? "." : String.valueOf(kn);
        }
        char kd = event.getDisplayLabel();
        if (kd == 0 || !isReasonableDataEntryChar(kd)) {
            return null;
        }
        return kd == ',' ? "." : String.valueOf(kd);
    }

    private static boolean isReasonableDataEntryChar(char ch) {
        return (ch >= '0' && ch <= '9') || ch == '.' || ch == ',' || ch == '-';
    }

    private static void insertTextAtEditTextSelection(EditText et, String s) {
        Editable ed;
        if (s == null || s.isEmpty() || et == null || (ed = et.getText()) == null) {
            return;
        }
        int n = ed.length();
        int st = et.getSelectionStart();
        int en = et.getSelectionEnd();
        if (st < 0) {
            st = 0;
        }
        if (en < 0) {
            en = 0;
        }
        int st2 = Math.min(st, n);
        int en2 = Math.min(en, n);
        int a = Math.min(st2, en2);
        int b = Math.max(st2, en2);
        ed.replace(a, b, s);
    }

    private boolean tryCimoVoiceNumericDataFirst(String normalized) {
        String cleaned;
        String numeric;
        int logical;
        EditText target;
        if (normalized == null || isExplicitCimoLineJumpIntent(normalized) || containsMeasurementFieldKeywordForCimoPriority(normalized) || (cleaned = removeControlCommands(normalized)) == null || cleaned.isEmpty() || (numeric = extractFirstNumberToken(cleaned)) == null || shouldBlockNumericFallbackForNextCommand(normalized, numeric) || (target = getMeasurementEditTextForLogicalIndex((logical = resolveLogicalIndexForCimoVoiceNumeric()))) == null) {
            return false;
        }
        target.setText(formatByFieldIndex(numeric, logical));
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
        return (t.contains("备注") && extractDigitLikePattern(t) != null) || t.matches(".*第[0-9零一二两三四五六七八九十]+[项行个条].*") || t.matches(".*[行项][0-9零一二两三四五六七八九十]+.*");
    }

    private String extractDigitLikePattern(String t) {
        if (t == null) {
            return null;
        }
        Matcher m = Pattern.compile("[0-9零一二两三四五六七八九十]+").matcher(t);
        if (!m.find()) {
            return null;
        }
        return m.group();
    }

    private boolean containsMeasurementFieldKeywordForCimoPriority(String text) {
        String t = normalizeSpeechText(text);
        return t.contains("外径") || t.contains("椭圆度") || t.contains("圆锥度") || t.contains("高度") || t.contains("平行度") || t.contains("翘曲") || t.contains("垂直差") || t.contains("外圆涂") || t.contains("端面涂") || t.contains("粗糙度") || containsInsulationPerformanceKeyword(t) || t.contains("电容") || t.contains("外观");
    }

    private boolean applyInsulationVoiceShortcut(String normalized) {
        Integer pick;
        if (normalized == null || normalized.trim().isEmpty() || (pick = parseInsulationDiscreteFromText(normalized)) == null) {
            return false;
        }
        setInsulationUiSelection(pick);
        this.currentInputIndex = 15;
        refreshFromInputsAndJudge();
        focusInputByIndex(15);
        showVoiceStatusToast("语音已录入绝缘项");
        return true;
    }

    private void focusInputByIndex(int logicalIndex) {
        this.currentInputIndex = Math.max(0, Math.min(logicalIndex, 17));
        ensureCimoFormPageShowsLogicalField(this.currentInputIndex);
        try {
            if (this.currentInputIndex == 15) {
                if (this.radioInsulationGt == null) {
                    return;
                }
                this.radioInsulationGt.requestFocus();
                requestViewOnScreen(this.radioInsulationGt);
                return;
            }
            if (this.currentInputIndex == 17) {
                if (this.radioAppearancePass == null) {
                    return;
                }
                this.radioAppearancePass.requestFocus();
                requestViewOnScreen(this.radioAppearancePass);
                return;
            }
            int arrayIndex = mapLogicalToArrayIndex(this.currentInputIndex);
            if (arrayIndex < 0) {
                return;
            }
            EditText[] fields = getAllInputFields();
            if (arrayIndex >= fields.length) {
                return;
            }
            EditText target = fields[arrayIndex];
            target.requestFocus();
            target.setSelection(target.getText() != null ? target.getText().length() : 0);
            requestViewOnScreen(target);
        } finally {
            updateCurrentInputRowHighlight();
        }
    }

    private void requestViewOnScreen(final View view) {
        if (view == null) {
            return;
        }
        view.post(new Runnable() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$requestViewOnScreen$7(view);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$requestViewOnScreen$7(View view) {
        view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), true);
        scrollMainFormToShowChild(view);
    }

    private void scrollMainFormToTop() {
    }

    private /* synthetic */ void lambda$scrollMainFormToTop$8() {
        this.mainFormScrollView.smoothScrollTo(0, 0);
    }

    private void scrollMainFormToShowChild(View child) {
    }

    private /* synthetic */ void lambda$scrollMainFormToShowChild$9(View child, View content) {
        int topInContent = distanceFromAncestorTop(child, content);
        int childH = Math.max(child.getHeight(), child.getMeasuredHeight());
        if (childH <= 0) {
            childH = (int) ((getResources().getDisplayMetrics().density * 48.0f) + 0.5f);
        }
        int scrollY = this.mainFormScrollView.getScrollY();
        int paddingTop = this.mainFormScrollView.getPaddingTop();
        int paddingBottom = this.mainFormScrollView.getPaddingBottom();
        int viewport = (this.mainFormScrollView.getHeight() - paddingTop) - paddingBottom;
        int margin = (int) ((getResources().getDisplayMetrics().density * 72.0f) + 0.5f);
        int childTopVisible = topInContent - scrollY;
        if (childTopVisible < margin) {
            this.mainFormScrollView.smoothScrollTo(0, Math.max(0, topInContent - margin));
        } else if (childTopVisible + childH > viewport - margin) {
            int overflow = (childTopVisible + childH) - (viewport - margin);
            this.mainFormScrollView.smoothScrollBy(0, overflow);
        }
    }

    private static int distanceFromAncestorTop(View child, View ancestor) {
        int y = 0;
        View v = child;
        while (v != null && v != ancestor) {
            y += v.getTop();
            Object parent = v.getParent();
            v = parent instanceof View ? (View) parent : null;
        }
        return y;
    }

    private void showExportSuccessSnackbar(String summary, final String absolutePath) {
        View anchor = this.btnFormChunkNext;
        if (anchor == null || anchor.getVisibility() != 0) {
            anchor = this.mainFormScrollView;
        }
        if (anchor == null) {
            Toast.makeText(this, summary + "\n" + absolutePath, 1).show();
            return;
        }
        Snackbar sb = Snackbar.make(anchor, summary, 0);
        sb.setAction(R.string.snackbar_copy_path, new View.OnClickListener() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda6
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                MainActivity.this.lambda$showExportSuccessSnackbar$10(absolutePath, view);
            }
        });
        sb.show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showExportSuccessSnackbar$10(String absolutePath, View v) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("xlsx", absolutePath));
            Toast.makeText(this, R.string.report_copied, 0).show();
        }
    }

    private boolean containsNextItemCommand(String text) {
        String normalized = normalizeSpeechText(text);
        if (normalized.contains("下一组") || normalized.contains("后一组") || normalized.contains("下一页") || normalized.contains("后一页")) {
            return false;
        }
        return normalized.contains("下一项") || normalized.contains("下一向") || normalized.contains("下一像") || normalized.contains("下一项目") || normalized.contains("下一个") || normalized.contains("下一步") || normalized.contains("下一页") || normalized.contains("下1项") || normalized.contains("下1步") || normalized.contains("下个") || normalized.contains("下项") || normalized.matches(".*下[一1]([项向像步页个]|项目).*");
    }

    private boolean containsPreviousItemCommand(String text) {
        String normalized = normalizeSpeechText(text);
        if (normalized.contains("上一组") || normalized.contains("前一组") || normalized.contains("上一页") || normalized.contains("前一页")) {
            return false;
        }
        return normalized.contains("上一项") || normalized.contains("上一向") || normalized.contains("上一像") || normalized.contains("上一项目") || normalized.contains("上一个") || normalized.contains("上一步") || normalized.contains("上一页") || normalized.contains("上1项") || normalized.contains("上1步") || normalized.contains("上个") || normalized.contains("上项") || normalized.matches(".*上[一1]([项向像步页个]|项目).*");
    }

    private boolean isLikelyNextCommandIntent(String normalizedText) {
        if (containsNextItemCommand(normalizedText)) {
            return true;
        }
        String normalized = normalizeSpeechText(normalizedText);
        if ("下页".equals(normalized) || normalized.contains("下一组") || normalized.contains("后一组") || normalized.contains("下一页") || normalized.contains("后一页")) {
            return false;
        }
        return normalized.matches("^(下)?[一1]个$") || normalized.matches("^(下)?[一1]项$") || normalized.matches("^下个$") || normalized.matches("^下项$") || normalized.matches("^下步$") || normalized.matches("^下页$");
    }

    private boolean isLikelyPreviousCommandIntent(String normalizedText) {
        if (containsPreviousItemCommand(normalizedText)) {
            return true;
        }
        String normalized = normalizeSpeechText(normalizedText);
        if ("上页".equals(normalized) || normalized.contains("上一组") || normalized.contains("前一组") || normalized.contains("上一页") || normalized.contains("前一页")) {
            return false;
        }
        return normalized.matches("^(上)?[一1]个$") || normalized.matches("^(上)?[一1]项$") || normalized.matches("^上个$") || normalized.matches("^上项$") || normalized.matches("^上步$") || normalized.matches("^上页$");
    }

    private int resolveFieldIndexByVoice(String normalizedText) {
        String text = normalizeSpeechText(normalizedText);
        if (text.isEmpty()) {
            return -1;
        }
        if (text.contains("外径")) {
            return 0;
        }
        if (text.contains("椭圆度")) {
            return 4;
        }
        if (text.contains("圆锥度")) {
            return 5;
        }
        if (text.contains("高度")) {
            return 6;
        }
        if (text.contains("平行度")) {
            return 8;
        }
        if (text.contains("翘曲")) {
            return 9;
        }
        if (text.contains("垂直差")) {
            return 10;
        }
        if (text.contains("外圆涂层厚度") || text.contains("外圆涂厚度")) {
            return 11;
        }
        if (text.contains("端面涂层厚度") || text.contains("端面涂厚度")) {
            return 12;
        }
        if (text.contains("外圆粗糙度")) {
            return 13;
        }
        if (text.contains("端面粗糙度") || text.contains("断面粗糙度")) {
            return 14;
        }
        if (text.contains("绝缘性能") || text.contains("缘性能")) {
            return 15;
        }
        if (text.contains("电容")) {
            return 16;
        }
        return text.contains("外观") ? 17 : -1;
    }

    private boolean containsAnyNumericToken(String text) {
        return extractFirstNumberToken(text) != null;
    }

    private String getFieldLabelByIndex(int index) {
        switch (index) {
        }
        return "外径";
    }

    private boolean shouldBlockNumericFallbackForNextCommand(String normalizedText, String numeric) {
        if (numeric == null) {
            return false;
        }
        if (!"1".equals(numeric) && !BuildConfig.VERSION_NAME.equals(numeric) && !"01".equals(numeric)) {
            return false;
        }
        String normalized = normalizeSpeechText(normalizedText);
        return normalized.contains("下") || normalized.contains("个") || normalized.contains("项") || normalized.contains("步") || normalized.contains("页");
    }

    private boolean containsClearCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("清空") || normalized.contains("清除") || normalized.contains("重置");
    }

    private boolean tryClearItemByVoice(String normalized) {
        if (!normalized.contains("清空") && !normalized.contains("清除")) {
            return false;
        }
        if (normalized.contains("全部清空") || normalized.contains("全部清除") || normalized.contains("清空全部") || normalized.contains("清除全部")) {
            showVoiceStatusToast("请用「清空」加项目名，如：清空外径、清空高度、清空当前项");
            return true;
        }
        if (normalized.contains("当前项") || normalized.contains("这一个") || normalized.contains("这一项") || normalized.contains("本项")) {
            int item = mapLogicalToClearItemKey(this.currentInputIndex);
            clearEntireLogicalItem(item);
            showVoiceStatusToast("已清空「" + getFieldLabelByIndex(item) + "」");
            return true;
        }
        int item2 = resolveClearItemKeyword(normalized);
        if (item2 < 0) {
            return false;
        }
        clearEntireLogicalItem(item2);
        showVoiceStatusToast("已清空「" + getFieldLabelByIndex(item2) + "」");
        return true;
    }

    private int mapLogicalToClearItemKey(int logicalIndex) {
        if (logicalIndex >= 0 && logicalIndex <= 3) {
            return 0;
        }
        if (logicalIndex != 6 && logicalIndex != 7) {
            return Math.max(0, Math.min(logicalIndex, 17));
        }
        return 6;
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

    private void clearEntireLogicalItem(int logicalIndex) {
        int key = mapLogicalToClearItemKey(logicalIndex);
        this.suppressWatcherCallback = true;
        try {
            String empty = "";
            if (key >= 0 && key <= 3) {
                if (this.inputOuterDiameter1 != null) {
                    this.inputOuterDiameter1.setText(empty);
                }
                if (this.inputOuterDiameter2 != null) {
                    this.inputOuterDiameter2.setText(empty);
                }
                if (this.inputOuterDiameter3 != null) {
                    this.inputOuterDiameter3.setText(empty);
                }
                if (this.inputOuterDiameter4 != null) {
                    this.inputOuterDiameter4.setText(empty);
                }
            } else if (key == 4) {
                if (this.inputEllipticity != null) {
                    this.inputEllipticity.setText(empty);
                }
            } else if (key == 5) {
                if (this.inputConicity != null) {
                    this.inputConicity.setText(empty);
                }
            } else if (key == 6) {
                if (this.inputHeight1 != null) {
                    this.inputHeight1.setText(empty);
                }
                if (this.inputHeight2 != null) {
                    this.inputHeight2.setText(empty);
                }
            } else if (key == 8) {
                if (this.inputParallelism != null) {
                    this.inputParallelism.setText(empty);
                }
            } else if (key == 9) {
                if (this.inputWarpage != null) {
                    this.inputWarpage.setText(empty);
                }
            } else if (key == 10) {
                if (this.inputVerticalDifference != null) {
                    this.inputVerticalDifference.setText(empty);
                }
            } else if (key == 11) {
                if (this.inputOuterCoating != null) {
                    this.inputOuterCoating.setText(empty);
                }
            } else if (key == 12) {
                if (this.inputEndCoating != null) {
                    this.inputEndCoating.setText(empty);
                }
            } else if (key == 13) {
                if (this.inputOuterRoughness != null) {
                    this.inputOuterRoughness.setText(empty);
                }
            } else if (key == 14) {
                if (this.inputEndRoughness != null) {
                    this.inputEndRoughness.setText(empty);
                }
            } else if (key == 15) {
                clearInsulationUiSelection();
                if (this.measurementData != null) {
                    this.measurementData.setInsulationChoice(null);
                }
            } else if (key == 16) {
                if (this.inputCapacitance != null) {
                    this.inputCapacitance.setText(empty);
                }
                if (this.measurementData != null) {
                    this.measurementData.setCapacitance(null);
                }
            } else if (key == 17) {
                clearAppearanceUiSelection();
                if (this.measurementData != null) {
                    this.measurementData.setAppearance(null);
                }
            }
            if (key >= 0 && key <= 3 && this.measurementData != null) {
                this.measurementData.setOuterDeviations(null);
            }
            if (key == 4 && this.measurementData != null) {
                this.measurementData.setEllipticity(null);
            }
            if (key == 5 && this.measurementData != null) {
                this.measurementData.setConicity(null);
            }
            if (key == 6 && this.measurementData != null) {
                this.measurementData.setHeightDeviations(null);
            }
            if (key == 8 && this.measurementData != null) {
                this.measurementData.setParallelism(null);
            }
            if (key == 9 && this.measurementData != null) {
                this.measurementData.setWarpage(null);
            }
            if (key == 10 && this.measurementData != null) {
                this.measurementData.setVerticalDifference(null);
            }
            if (key == 11 && this.measurementData != null) {
                this.measurementData.setOuterCoatingThickness(null);
            }
            if (key == 12 && this.measurementData != null) {
                this.measurementData.setEndCoatingThickness(null);
            }
            if (key == 13 && this.measurementData != null) {
                this.measurementData.setOuterRoughness(null);
            }
            if (key == 14 && this.measurementData != null) {
                this.measurementData.setEndRoughness(null);
            }
        } finally {
            this.suppressWatcherCallback = false;
        }
        refreshFromInputsAndJudge();
        focusInputByIndex(key);
        saveDraftInputs();
    }

    private boolean containsExportCommand(String text) {
        String normalized = normalizeSpeechText(text);
        if (containsContinueUploadCommand(normalized) || containsCancelUploadCommand(normalized)) {
            return false;
        }
        return normalized.contains("导出数据") || normalized.contains("导出") || normalized.contains("开始导出") || normalized.contains("去导出") || normalized.contains("提交导出") || normalized.contains("保存导出");
    }

    private boolean containsCancelUploadCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("取消导出") || normalized.contains("停止导出") || normalized.contains("暂停导出") || normalized.contains("取消上传") || normalized.contains("停止上传") || normalized.contains("暂停上传") || normalized.contains("取消识别") || normalized.contains("停止识别");
    }

    private boolean containsContinueUploadCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("继续导出") || normalized.contains("恢复导出") || normalized.contains("继续上传") || normalized.contains("恢复上传") || normalized.contains("继续识别") || normalized.contains("恢复识别") || normalized.contains("继续录入");
    }

    private boolean containsOpenKeyboardCommand(String text) {
        String normalized = normalizeSpeechText(text);
        return normalized.contains("打开键盘") || normalized.contains("开启键盘") || normalized.contains("显示键盘") || normalized.contains("调出键盘") || normalized.contains("弹出键盘") || normalized.contains("打开软键盘") || normalized.contains("显示软键盘") || normalized.contains("软键盘打开") || normalized.contains("把键盘打开") || normalized.contains("唤出键盘") || normalized.contains("出来键盘");
    }

    private void openSoftInputByVoiceCommand() {
        cimoShowSoftInputForUserResume();
        showVoiceStatusToast("已打开键盘");
    }

    private void syncInputsFromMeasurementData() {
        populateVisibleFieldsFromMeasurementModel();
        if (this.measurementData != null) {
            setAppearanceUiSelection(this.measurementData.isAppearance());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void cancelUploadAndRecognition() {
        this.cimoAllowVisibleSoftInputUntilMs = 0L;
        cimoHideSoftInput();
        bumpRecognitionSession();
        this.continuousRecognitionEnabled = false;
        this.pendingAutoStartRecording = false;
        this.currentAutoStopRecordingMs = BASE_AUTO_STOP_RECORDING_MS;
        this.speechDetectedInCurrentRecording = false;
        this.speechStartHitCount = 0;
        resetVadNoiseTracking();
        cancelAutoStopRecording();
        clearPendingRecognition();
        if (this.isRecording) {
            forceStopRecordingSilently();
        }
        Toast.makeText(this, R.string.export_flow_cancelled_toast, 0).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void continueUploadAndRecognition() {
        if (!hasRecordPermission()) {
            Toast.makeText(this, "请先授予录音权限", 0).show();
            this.requestRecordAudioLauncher.launch("android.permission.RECORD_AUDIO");
            return;
        }
        if (this.continuousRecognitionEnabled && this.isRecording) {
            Toast.makeText(this, R.string.export_flow_busy_toast, 0).show();
            return;
        }
        this.continuousRecognitionEnabled = true;
        this.pendingAutoStartRecording = true;
        this.currentAutoStopRecordingMs = BASE_AUTO_STOP_RECORDING_MS;
        this.speechDetectedInCurrentRecording = false;
        this.speechStartHitCount = 0;
        resetVadNoiseTracking();
        if (this.isServiceBound && this.recordingService != null) {
            this.pendingAutoStartRecording = false;
            if (!this.isRecording) {
                startRecording();
            }
        } else {
            bindRecordingService();
        }
        cimoShowSoftInputForUserResume();
        Toast.makeText(this, R.string.export_flow_resumed_toast, 0).show();
    }

    private void checkPermissions() {
        if (!hasRecordPermission()) {
            this.requestRecordAudioLauncher.launch("android.permission.RECORD_AUDIO");
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startRecording() {
        if (!hasRecordPermission()) {
            Toast.makeText(this, "请先授予录音权限", 0).show();
            this.requestRecordAudioLauncher.launch("android.permission.RECORD_AUDIO");
            return;
        }
        if (this.isRecording) {
            Toast.makeText(this, "录音已在进行中", 0).show();
            return;
        }
        if (!this.isServiceBound || this.recordingService == null) {
            this.pendingAutoStartRecording = true;
            Toast.makeText(this, "正在连接录音服务，请稍候", 0).show();
            bindRecordingService();
            return;
        }
        RecordingService.RecordingResult startResult = this.recordingService.startRecording();
        if (startResult.successful) {
            this.pendingAutoStartRecording = false;
            this.continuousRecognitionEnabled = true;
            this.audioFilePath = startResult.audioFilePath;
            this.isRecording = true;
            this.currentRecordingStartMs = System.currentTimeMillis();
            this.lastSpeechDetectedMs = this.currentRecordingStartMs;
            this.speechStartHitCount = 0;
            this.speechDetectedInCurrentRecording = false;
            resetVadNoiseTracking();
            scheduleAutoStopRecording();
            return;
        }
        this.pendingAutoStartRecording = false;
        this.isRecording = false;
        Toast.makeText(this, "启动录音失败: " + startResult.errorMessage, 1).show();
    }

    private void cimoMarkUserAllowSoftInputForWindow() {
        this.cimoAllowVisibleSoftInputUntilMs = System.currentTimeMillis() + PRE_SPEECH_TIMEOUT_MS;
    }

    private void cimoShowSoftInputForUserResume() {
        int arr;
        cimoMarkUserAllowSoftInputForWindow();
        View target = getStrictlyFocusedMeasurementEditText();
        if (target == null && (arr = mapLogicalToArrayIndex(this.currentInputIndex)) >= 0) {
            View[] list = getAllInputFields();
            if (arr < list.length) {
                target = list[arr];
            }
        }
        if (target == null) {
            return;
        }
        postRequestShowSoftInput(target);
    }

    private void postRequestShowSoftInput(final View showTarget) {
        if (showTarget == null) {
            return;
        }
        showTarget.post(new Runnable() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                MainActivity.this.lambda$postRequestShowSoftInput$11(showTarget);
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$postRequestShowSoftInput$11(View showTarget) {
        showTarget.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService("input_method");
        if (imm != null) {
            imm.showSoftInput(showTarget, 1);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void cimoSuppressImeIfFocusWithoutPermission() {
        if (System.currentTimeMillis() <= this.cimoAllowVisibleSoftInputUntilMs) {
            return;
        }
        cimoHideSoftInput();
    }

    private void cimoHideSoftInput() {
        View t = getCurrentFocus();
        if (t == null) {
            t = getWindow().getDecorView();
        }
        InputMethodManager imm = (InputMethodManager) getSystemService("input_method");
        if (imm != null) {
            imm.hideSoftInputFromWindow(t.getWindowToken(), 0);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void stopRecording() {
        cancelAutoStopRecording();
        if (this.isRecording) {
            if (!this.isServiceBound || this.recordingService == null) {
                this.isRecording = false;
                Toast.makeText(this, "录音服务未连接", 0).show();
                return;
            }
            try {
                RecordingService.RecordingResult stopResult = this.recordingService.stopRecording();
                this.isRecording = false;
                this.audioFilePath = stopResult.audioFilePath;
                if (!stopResult.successful) {
                    Toast.makeText(this, "录音停止失败: " + stopResult.errorMessage, 0).show();
                    return;
                }
                String currentAudioPath = this.audioFilePath;
                boolean hasSpeech = this.speechDetectedInCurrentRecording;
                this.speechDetectedInCurrentRecording = false;
                if (this.continuousRecognitionEnabled) {
                    scheduleNextRecognitionRound();
                }
                if (!hasSpeech) {
                    return;
                }
                showVoiceStatusToast("识别中…");
                enqueueRecognition(currentAudioPath);
                return;
            } catch (Throwable t) {
                this.isRecording = false;
                Toast.makeText(this, "录音停止异常: " + t.getClass().getSimpleName(), 1).show();
                return;
            }
        }
        Toast.makeText(this, "未在录音", 0).show();
    }

    private byte[] readAllBytes(File file) throws IOException {
        FileInputStream fis = new FileInputStream(file);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            byte[] chunk = new byte[4096];
            while (true) {
                int read = fis.read(chunk);
                if (read == -1) {
                    break;
                }
                buffer.write(chunk, 0, read);
            }
            byte[] byteArray = buffer.toByteArray();
            try {
                fis.close();
            } catch (IOException e) {
            }
            try {
                buffer.close();
            } catch (IOException e2) {
            }
            return byteArray;
        } finally {
        }
    }

    private void enqueueRecognition(String audioPath) {
        if (audioPath == null || audioPath.trim().isEmpty()) {
            return;
        }
        long sessionId = getRecognitionSessionId();
        synchronized (this.recognitionLock) {
            if (this.recognitionInProgress) {
                this.pendingRecognitionAudioPath = audioPath;
                return;
            }
            this.recognitionInProgress = true;
            if (1 != 0) {
                submitRecognitionTask(audioPath, sessionId);
            }
        }
    }

    private void submitRecognitionTask(final String audioPath, final long sessionId) {
        this.recognitionExecutor.execute(new Runnable() { // from class: com.example.voicerecorder.MainActivity.13
            @Override // java.lang.Runnable
            public void run() {
                try {
                    MainActivity.this.processRecognition(audioPath, sessionId);
                } finally {
                    MainActivity.this.drainPendingRecognition(sessionId);
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void processRecognition(String audioPath, final long sessionId) {
        try {
            if (!isRecognitionSessionValid(sessionId)) {
                return;
            }
            File audioFile = new File(audioPath);
            if (audioFile.exists() && audioFile.length() != 0) {
                byte[] audioData = readAllBytes(audioFile);
                AudioConfig audioConfig = resolveAudioConfig(audioPath);
                final AsrResult asrResult = recognizeWithRetry(audioData, audioConfig);
                if (!isRecognitionSessionValid(sessionId)) {
                    return;
                }
                runOnUiThreadSafe(new Runnable() { // from class: com.example.voicerecorder.MainActivity.14
                    @Override // java.lang.Runnable
                    public void run() {
                        if (!MainActivity.this.isRecognitionSessionValid(sessionId)) {
                            return;
                        }
                        if (!asrResult.successful) {
                            if (MainActivity.this.isFatalAsrError(asrResult.errorCode)) {
                                MainActivity.this.continuousRecognitionEnabled = false;
                                MainActivity.this.pendingAutoStartRecording = false;
                                MainActivity.this.cancelAutoStopRecording();
                                MainActivity.this.clearPendingRecognition();
                                if (MainActivity.this.isRecording) {
                                    MainActivity.this.forceStopRecordingSilently();
                                }
                                Toast.makeText(MainActivity.this, "识别服务权限异常，请检查百度语音配置", 1).show();
                                return;
                            }
                            if (MainActivity.this.isTransientAsrError(asrResult.errorCode)) {
                                MainActivity.this.adaptRecordingWindow(false);
                                MainActivity.this.showVoiceStatusToast("实时监听中…");
                                return;
                            } else {
                                MainActivity.this.adaptRecordingWindow(false);
                                MainActivity.this.showVoiceStatusToast("识别服务波动，自动重试中…");
                                return;
                            }
                        }
                        MainActivity.this.adaptRecordingWindow(true);
                        MainActivity.this.processVoiceForCurrentItem(AsrTextPostProcessor.enhance(asrResult.text));
                    }
                });
            }
        } catch (Throwable e) {
            e.printStackTrace();
            runOnUiThreadSafe(new Runnable() { // from class: com.example.voicerecorder.MainActivity.15
                @Override // java.lang.Runnable
                public void run() {
                    if (!MainActivity.this.isRecognitionSessionValid(sessionId)) {
                        return;
                    }
                    MainActivity.this.showVoiceStatusToast("实时监听中…");
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void drainPendingRecognition(long sessionId) {
        synchronized (this.recognitionLock) {
            if (!isRecognitionSessionValid(sessionId)) {
                this.recognitionInProgress = false;
                this.pendingRecognitionAudioPath = null;
                return;
            }
            String nextAudioPath = this.pendingRecognitionAudioPath;
            this.pendingRecognitionAudioPath = null;
            if (nextAudioPath != null && this.continuousRecognitionEnabled) {
                submitRecognitionTask(nextAudioPath, sessionId);
                return;
            }
            this.recognitionInProgress = false;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void clearPendingRecognition() {
        synchronized (this.recognitionLock) {
            this.pendingRecognitionAudioPath = null;
            this.recognitionInProgress = false;
        }
    }

    private synchronized long getRecognitionSessionId() {
        return this.recognitionSessionId;
    }

    private synchronized long bumpRecognitionSession() {
        this.recognitionSessionId++;
        return this.recognitionSessionId;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public synchronized boolean isRecognitionSessionValid(long sessionId) {
        return this.recognitionSessionId == sessionId;
    }

    private String extractRecognizedText(JSONObject result) {
        if (result == null) {
            return "";
        }
        JSONArray array = result.optJSONArray("result");
        if (array != null && array.length() > 0) {
            String bestFromArr = "";
            for (int i = 0; i < array.length(); i++) {
                String part = array.optString(i, "").trim();
                if (part.length() > bestFromArr.length()) {
                    bestFromArr = part;
                }
            }
            if (!bestFromArr.isEmpty()) {
                return bestFromArr;
            }
        }
        String best = result.optString("best_result", "").trim();
        if (best.isEmpty()) {
            return "";
        }
        return best;
    }

    private AsrResult parseAsrResult(JSONObject result) {
        if (result == null) {
            return new AsrResult(false, "", -1, "返回结果为空");
        }
        int errCode = result.optInt(result.has("err_no") ? "err_no" : "error_code", 0);
        String errMessage = result.optString(result.has("err_msg") ? "err_msg" : "error_msg", "");
        String text = extractRecognizedText(result);
        if (errCode != 0) {
            return new AsrResult(false, "", errCode, errMessage.isEmpty() ? "未知错误" : errMessage);
        }
        if (text == null || text.trim().isEmpty()) {
            return new AsrResult(false, "", -2, "未识别到有效文本");
        }
        return new AsrResult(true, text.trim(), 0, "");
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isFatalAsrError(int errorCode) {
        return errorCode == 6;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isTransientAsrError(int errorCode) {
        return errorCode == -2 || errorCode == 3301 || errorCode == 3302 || errorCode == 3304 || errorCode == 3305 || errorCode == 3310 || errorCode == 3316 || errorCode == -1;
    }

    private boolean isModelRelatedAsrError(int errorCode) {
        return errorCode == 3302 || errorCode == 3307;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void adaptRecordingWindow(boolean recognitionSuccess) {
        if (recognitionSuccess) {
            this.currentAutoStopRecordingMs = Math.max(MIN_AUTO_STOP_RECORDING_MS, this.currentAutoStopRecordingMs - AUTO_STOP_ADJUST_STEP_MS);
        } else {
            this.currentAutoStopRecordingMs = Math.min(MAX_AUTO_STOP_RECORDING_MS, this.currentAutoStopRecordingMs + AUTO_STOP_ADJUST_STEP_MS);
        }
    }

    private AudioConfig resolveAudioConfig(String audioPath) {
        if (audioPath == null) {
            return new AudioConfig(DEFAULT_AUDIO_FORMAT, DEFAULT_AUDIO_SAMPLE_RATE, 1536);
        }
        String path = audioPath.toLowerCase(Locale.ROOT);
        if (path.endsWith(".m4a")) {
            return new AudioConfig("m4a", 16000, DEV_PID_CHINESE_16K);
        }
        return new AudioConfig(DEFAULT_AUDIO_FORMAT, DEFAULT_AUDIO_SAMPLE_RATE, 1536);
    }

    private AsrResult recognizeWithRetry(byte[] audioData, AudioConfig audioConfig) throws Exception {
        AudioConfig fallbackConfig;
        AsrResult first = recognizeWithBaiduHttp(audioData, audioConfig);
        if (first.successful) {
            return first;
        }
        if (isModelRelatedAsrError(first.errorCode)) {
            if (audioConfig.sampleRate >= 16000) {
                fallbackConfig = audioConfig.withDevPid(1536);
            } else {
                fallbackConfig = audioConfig.withDevPid(DEV_PID_CHINESE_16K);
            }
            AsrResult fallback = recognizeWithBaiduHttp(audioData, fallbackConfig);
            if (fallback.successful) {
                return fallback;
            }
        }
        if (!isTransientAsrError(first.errorCode)) {
            return first;
        }
        try {
            Thread.sleep(50L);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        AsrResult second = recognizeWithBaiduHttp(audioData, audioConfig);
        return second.successful ? second : first;
    }

    private AsrResult recognizeWithBaiduHttp(byte[] audioData, AudioConfig audioConfig) throws Exception {
        String cuid = buildAsrCuid();
        JSONObject sdkJson = BaiduAipAsrClient.asrWithSdk(APP_ID, API_KEY, SECRET_KEY, audioData, audioConfig.format, audioConfig.sampleRate, audioConfig.devPid, cuid);
        if (sdkJson != null) {
            AsrResult sdkFirst = parseAsrResult(sdkJson);
            if (sdkFirst.successful || isFatalAsrError(sdkFirst.errorCode)) {
                return sdkFirst;
            }
        }
        String token = getBaiduAccessToken();
        AsrResult first = doRecognizeWithToken(audioData, token, audioConfig);
        if (first.errorCode == 110 || first.errorCode == 111) {
            synchronized (this) {
                this.baiduAccessToken = null;
                this.baiduTokenExpireAtMs = 0L;
            }
            String refreshedToken = getBaiduAccessToken();
            return doRecognizeWithToken(audioData, refreshedToken, audioConfig);
        }
        return first;
    }

    private String buildAsrCuid() {
        String androidId = Settings.Secure.getString(getContentResolver(), "android_id");
        return (androidId == null || androidId.trim().isEmpty()) ? getPackageName() : androidId;
    }

    private AsrResult doRecognizeWithToken(byte[] audioData, String token, AudioConfig audioConfig) throws Exception {
        String cuid = buildAsrCuid();
        JSONObject body = new JSONObject();
        body.put("format", audioConfig.format);
        body.put("rate", audioConfig.sampleRate);
        body.put("dev_pid", audioConfig.devPid);
        body.put("channel", 1);
        body.put("cuid", cuid);
        body.put("token", token);
        body.put("speech", Base64.encodeToString(audioData, 2));
        body.put("len", audioData.length);
        body.put("ptt", 0);
        Request request = new Request.Builder().url("https://vop.baidu.com/server_api").post(RequestBody.create(body.toString(), MediaType.parse("application/json; charset=utf-8"))).build();
        Response response = this.httpClient.newCall(request).execute();
        if (!response.isSuccessful()) {
            throw new IOException("ASR HTTP " + response.code());
        }
        String json = response.body() == null ? "" : response.body().string();
        JSONObject result = new JSONObject(json);
        return parseAsrResult(result);
    }

    private synchronized String getBaiduAccessToken() throws Exception {
        long now = System.currentTimeMillis();
        if (this.baiduAccessToken != null && now < this.baiduTokenExpireAtMs) {
            return this.baiduAccessToken;
        }
        Request request = new Request.Builder().url("https://aip.baidubce.com/oauth/2.0/token?grant_type=client_credentials&client_id=ScXbpuQOSBEEs4Vqj0B2YY2p&client_secret=aqkxhHthakmb4WYtepwz9WWWwkBjKeMe").post(RequestBody.create(new byte[0], (MediaType) null)).build();
        Response response = this.httpClient.newCall(request).execute();
        if (!response.isSuccessful()) {
            throw new IOException("TOKEN HTTP " + response.code());
        }
        String body = response.body() == null ? "" : response.body().string();
        JSONObject tokenJson = new JSONObject(body);
        String token = tokenJson.optString("access_token", "");
        int expiresIn = tokenJson.optInt("expires_in", 0);
        if (token.isEmpty()) {
            int errNo = tokenJson.optInt("error_code", tokenJson.optInt("err_no", -1));
            String errMsg = tokenJson.optString("error_description", tokenJson.optString("error_msg", tokenJson.optString("err_msg", "获取token失败")));
            throw new IOException("TOKEN ERR(" + errNo + "): " + errMsg);
        }
        this.baiduAccessToken = token;
        this.baiduTokenExpireAtMs = (((long) Math.max(0, expiresIn - 60)) * 1000) + now;
        return this.baiduAccessToken;
    }

    private static boolean isTextFieldTextEmpty(EditText et) {
        CharSequence t;
        return et == null || (t = et.getText()) == null || t.toString().trim().isEmpty();
    }

    private static boolean isValidHeightNumber(EditText et) {
        if (et == null || et.getText() == null) {
            return false;
        }
        String s = et.getText().toString().trim();
        return s.matches("[-+]?\\d+");
    }

    private int resolveInitialFocusIndex() {
        int firstMissing = findFirstMissingInputLogicalIndexForExport();
        if (firstMissing >= 0) {
            this.currentInputIndex = firstMissing;
            return firstMissing;
        }
        this.currentInputIndex = Math.max(0, Math.min(this.currentInputIndex, 17));
        return this.currentInputIndex;
    }

    private int findFirstMissingInputLogicalIndexForExport() {
        mergeMeasurementDataFromCurrentViews();
        MeasurementData md = this.measurementData;
        if (md == null) {
            return 0;
        }
        if (md.getOuterDeviations() == null) {
            return 0;
        }
        if (md.getEllipticity() == null) {
            return 4;
        }
        if (md.getConicity() == null) {
            return 5;
        }
        if (md.getHeightDeviations() == null) {
            return 6;
        }
        EditText[] heights = getHeightInputFields();
        for (int i2 = 0; i2 < heights.length; i2++) {
            if (heights[i2] != null && (isTextFieldTextEmpty(heights[i2]) || !isValidHeightNumber(heights[i2]))) {
                return i2 + 6;
            }
        }
        if (md.getParallelism() == null) {
            return 8;
        }
        if (md.getWarpage() == null) {
            return 9;
        }
        if (md.getVerticalDifference() == null) {
            return 10;
        }
        if (md.getOuterCoatingThickness() == null) {
            return 11;
        }
        if (md.getEndCoatingThickness() == null) {
            return 12;
        }
        if (md.getOuterRoughness() == null) {
            return 13;
        }
        if (md.getEndRoughness() == null) {
            return 14;
        }
        if (md.getInsulationChoice() == null) {
            return 15;
        }
        if (md.getCapacitance() == null) {
            return 16;
        }
        if (md.isAppearance() == null) {
            return 17;
        }
        return -1;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void exportToFile() {
        File directory;
        String message;
        File directory2 = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (directory2 != null) {
            directory = directory2;
        } else {
            directory = new File(getFilesDir(), "VoiceRecorder");
        }
        if (!directory.exists() && !directory.mkdirs()) {
            Toast.makeText(this, "无法创建目录", 1).show();
            return;
        }
        int firstMissing = findFirstMissingInputLogicalIndexForExport();
        if (firstMissing < 0) {
            SharedPreferences prefs = getSharedPreferences(EXPORT_PREFS_NAME, 0);
            int docIndex = prefs.getInt(KEY_EXPORT_DOC_INDEX, 1);
            int partCount = prefs.getInt(KEY_EXPORT_PART_COUNT, 0);
            if (partCount >= 50) {
                docIndex++;
                partCount = 0;
            }
            String fileName = String.format(Locale.getDefault(), "终检检验表_%03d.xlsx", Integer.valueOf(docIndex));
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
                int partCount2 = partCount + 1;
                boolean switchedToNextDocument = false;
                if (partCount2 >= 50) {
                    partCount2 = 0;
                    docIndex++;
                    switchedToNextDocument = true;
                    ensureNextDocumentPrepared(directory, docIndex);
                }
                prefs.edit().putInt(KEY_EXPORT_DOC_INDEX, docIndex).putInt(KEY_EXPORT_PART_COUNT, partCount2).remove(LEGACY_KEY_EXPORT_DOC_SIGNATURES).apply();
                if (switchedToNextDocument) {
                    message = getString(R.string.export_success_doc_switched);
                } else {
                    message = getString(R.string.export_success_part, new Object[]{Integer.valueOf(currentPartNo), 50});
                }
                showExportSuccessSnackbar(message, file.getAbsolutePath());
                startNewInputRoundAfterExport();
                return;
            } catch (Throwable e) {
                e.printStackTrace();
                String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                Toast.makeText(this, getString(R.string.export_failed_detail, new Object[]{detail}), 1).show();
                return;
            }
        }
        focusInputByIndex(firstMissing);
        String label = getFieldLabelByIndex(firstMissing);
        Toast.makeText(this, getString(R.string.export_toast_after_fill, new Object[]{label}), 1).show();
    }

    private FinalInspectionXlsxExport.RowData buildInspectionExportRow(int partNo) {
        mergeMeasurementDataFromCurrentViews();
        MeasurementData md = this.measurementData;
        FinalInspectionXlsxExport.RowData r = new FinalInspectionXlsxExport.RowData();
        r.partNo = String.valueOf(partNo);
        double[] od = md != null ? md.getOuterDeviations() : null;
        r.outer1 = od != null && od.length > 0 ? String.valueOf(Math.round(od[0])) : "";
        r.outer2 = od != null && od.length > 1 ? String.valueOf(Math.round(od[1])) : "";
        r.outer3 = od != null && od.length > 2 ? String.valueOf(Math.round(od[2])) : "";
        r.outer4 = od != null && od.length > 3 ? String.valueOf(Math.round(od[3])) : "";
        r.ellipticity = md != null && md.getEllipticity() != null ? formatInteger(md.getEllipticity()) : "";
        r.conicity = md != null && md.getConicity() != null ? formatInteger(md.getConicity()) : "";
        double[] hd = md != null ? md.getHeightDeviations() : null;
        r.height1 = hd != null && hd.length > 0 ? String.valueOf(Math.round(hd[0])) : "";
        r.height2 = hd != null && hd.length > 1 ? String.valueOf(Math.round(hd[1])) : "";
        r.parallelism = md != null && md.getParallelism() != null ? formatInteger(md.getParallelism()) : "";
        r.warpage = md != null && md.getWarpage() != null ? formatInteger(md.getWarpage()) : "";
        r.verticalDiff = md != null && md.getVerticalDifference() != null ? formatInteger(md.getVerticalDifference()) : "";
        r.outerCoat = md != null && md.getOuterCoatingThickness() != null ? formatTwoDecimals(md.getOuterCoatingThickness()) : "";
        r.endCoat = md != null && md.getEndCoatingThickness() != null ? formatDouble(md.getEndCoatingThickness()) : "";
        r.outerRough = md != null && md.getOuterRoughness() != null ? formatThreeDecimals(md.getOuterRoughness()) : "";
        r.endRough = md != null && md.getEndRoughness() != null ? formatThreeDecimals(md.getEndRoughness()) : "";
        r.insulation = formatInsulationConclusionValue(md != null ? md.getInsulationChoice() : null);
        r.capacitance = md != null && md.getCapacitance() != null ? formatTwoDecimals(md.getCapacitance()) : "";
        r.appearance = appearanceValueForExport();
        r.conclusion = (this.finalConclusionTextView == null || this.finalConclusionTextView.getText() == null) ? "" : this.finalConclusionTextView.getText().toString().trim();
        r.remarks = "";
        return r;
    }

    private String textOf(TextView view) {
        return (view == null || view.getText() == null) ? "" : view.getText().toString().trim();
    }

    private String appearanceValueForExport() {
        Boolean a = readAppearanceFromUi();
        if (a == null) {
            return "";
        }
        return a.booleanValue() ? "合格" : "不合格";
    }

    private void ensureNextDocumentPrepared(File directory, int nextDocIndex) {
        File nextFile = new File(directory, String.format(Locale.getDefault(), "终检检验表_%03d.xlsx", Integer.valueOf(nextDocIndex)));
        if (nextFile.exists()) {
            return;
        }
        try {
            FinalInspectionXlsxExport.createEmptyTemplate(nextFile, nextDocIndex);
        } catch (IOException e) {
        }
    }

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onDestroy() {
        this.mainHandler.removeCallbacks(this.dismissSplashRunnable);
        super.onDestroy();
        bumpRecognitionSession();
        clearPendingRecognition();
        forceStopRecordingSilently();
        this.recognitionExecutor.shutdownNow();
        unbindRecordingService();
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onPause() {
        super.onPause();
        saveDraftInputs();
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onResume() {
        super.onResume();
        if (!this.isServiceBound) {
            bindRecordingService();
        }
        if (this.recordingService != null) {
            this.isRecording = this.recordingService.isRecording();
        }
        boolean hasAudioPermission = ContextCompat.checkSelfPermission(this, "android.permission.RECORD_AUDIO") == 0;
        if (hasAudioPermission && !this.isRecording) {
            requestAutoStartRecording();
        }
        refreshTableResultViews();
    }

    private void showPermissionSettingsDialog() {
        new AlertDialog.Builder(this).setTitle("需要录音权限").setMessage("当前录音权限被永久拒绝，请到系统设置中手动开启麦克风权限。").setPositiveButton("去设置", new DialogInterface.OnClickListener() { // from class: com.example.voicerecorder.MainActivity$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                MainActivity.this.lambda$showPermissionSettingsDialog$12(dialogInterface, i);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$showPermissionSettingsDialog$12(DialogInterface dialog, int which) {
        Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
        intent.setData(Uri.parse("package:" + getPackageName()));
        intent.addFlags(268435456);
        startActivity(intent);
    }

    private void appendInspectionLine(StringBuilder sb, String item, String value, String limit, boolean qualified) {
        sb.append(item).append(": ").append(value).append(" | 要求: ").append(limit).append(" | 判定: ").append(qualified ? "合格" : "不合格").append("\n");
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
            if (fieldIndex != 11 && fieldIndex != 16) {
                if (fieldIndex != 13 && fieldIndex != 14) {
                    return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
                }
                return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
            }
            return decimal.setScale(2, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException e) {
            return rawNumber;
        }
    }

    private boolean isIntegerField(int fieldIndex) {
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
        Intent intent = new Intent(this, (Class<?>) RecordingService.class);
        bindService(intent, this.recordingServiceConnection, 1);
    }

    private void unbindRecordingService() {
        if (this.isServiceBound) {
            unbindService(this.recordingServiceConnection);
            this.isServiceBound = false;
            this.recordingService = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void forceStopRecordingSilently() {
        bumpRecognitionSession();
        this.continuousRecognitionEnabled = false;
        this.speechDetectedInCurrentRecording = false;
        this.speechStartHitCount = 0;
        resetVadNoiseTracking();
        cancelAutoStopRecording();
        clearPendingRecognition();
        if (this.recordingService != null && this.recordingService.isRecording()) {
            this.recordingService.forceStopRecordingSilently();
        }
        this.isRecording = false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean hasRecordPermission() {
        return ContextCompat.checkSelfPermission(this, "android.permission.RECORD_AUDIO") == 0;
    }

    private void requestAutoStartRecording() {
        if (this.autoStartAttempted) {
            return;
        }
        this.autoStartAttempted = true;
        if (!hasRecordPermission()) {
            return;
        }
        this.currentAutoStopRecordingMs = BASE_AUTO_STOP_RECORDING_MS;
        this.speechDetectedInCurrentRecording = false;
        this.speechStartHitCount = 0;
        resetVadNoiseTracking();
        this.continuousRecognitionEnabled = true;
        this.pendingAutoStartRecording = true;
        if (this.isServiceBound && this.recordingService != null) {
            this.pendingAutoStartRecording = false;
            startRecording();
        } else {
            bindRecordingService();
        }
    }

    private void scheduleAutoStopRecording() {
        cancelAutoStopRecording();
        this.mainHandler.postDelayed(this.autoStopRunnable, SPEECH_MONITOR_INTERVAL_MS);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void cancelAutoStopRecording() {
        this.mainHandler.removeCallbacks(this.autoStopRunnable);
    }

    private void resetVadNoiseTracking() {
        this.vadLevelEma = 0.0f;
        this.vadNoiseFloor = 0.0f;
    }

    private void runOnUiThreadSafe(final Runnable action) {
        if (action == null) {
            return;
        }
        runOnUiThread(new Runnable() { // from class: com.example.voicerecorder.MainActivity.16
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.isFinishing() || MainActivity.this.isDestroyed()) {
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
        String normalized = text.toLowerCase().replace("点", ".");
        return normalizeFullwidthNumberCharsToAscii(normalizeDecimalSeparators(normalized.replace("逗号", ",").replace("豆号", ",").replace("顿号", ","))).replace("！", "").replace("!", "").replace("？", "").replace("?", "").replace(" ", "").replace("\u3000", "").trim();
    }

    private String normalizeDecimalSeparators(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String normalized = text.replace((char) 65292, ',').replace((char) 65294, '.');
        return normalized.replace((char) 12290, '.');
    }

    private String normalizeFullwidthNumberCharsToAscii(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 65296 && c <= 65305) {
                sb.append((char) ((c - 65296) + 48));
            } else if (c == 65291) {
                sb.append('+');
            } else if (c == 65293 || c == 65123 || c == 8722) {
                sb.append('-');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private String normalizeSpokenMinusForNumberParse(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String s = text.replace((char) 65293, '-').replace((char) 65123, '-').replace((char) 8722, '-');
        /* 负十、减十、零下十 → 便于解析为 -10（ASR 有时不带 ASCII 负号） */
        s = Pattern.compile("(?:零下)\\s*(?=[0-9零〇一二两三四五六七八九十.])").matcher(s).replaceAll("-");
        return Pattern.compile("(?:负|减)\\s*(?=[0-9零〇一二两三四五六七八九十.])").matcher(s).replaceAll("-");
    }

    private String formatThreeDecimalString(String rawNumber) {
        if (rawNumber == null || rawNumber.trim().isEmpty()) {
            return rawNumber;
        }
        try {
            BigDecimal decimal = new BigDecimal(rawNumber.trim());
            return decimal.setScale(3, RoundingMode.HALF_UP).toPlainString();
        } catch (NumberFormatException e) {
            return rawNumber;
        }
    }

    private Double roundToIntegerDouble(Double value) {
        if (value == null) {
            return null;
        }
        return Double.valueOf(new BigDecimal(value.toString()).setScale(0, RoundingMode.HALF_UP).doubleValue());
    }

    private Double roundToTwoDecimals(Double value) {
        if (value == null) {
            return null;
        }
        return Double.valueOf(new BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_UP).doubleValue());
    }

    private Double roundToThreeDecimals(Double value) {
        if (value == null) {
            return null;
        }
        return Double.valueOf(new BigDecimal(value.toString()).setScale(3, RoundingMode.HALF_UP).doubleValue());
    }

    private boolean isAppearanceFieldFocused() {
        return isAppearanceInputFocusedOrSelected();
    }

    private void scheduleNextRecognitionRound() {
        if (!this.continuousRecognitionEnabled) {
            return;
        }
        this.mainHandler.postDelayed(new Runnable() { // from class: com.example.voicerecorder.MainActivity.17
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.continuousRecognitionEnabled && !MainActivity.this.isRecording) {
                    MainActivity.this.startRecording();
                }
            }
        }, 0L);
    }

    private static class AsrResult {
        final int errorCode;
        final String errorMessage;
        final boolean successful;
        final String text;

        AsrResult(boolean successful, String text, int errorCode, String errorMessage) {
            this.successful = successful;
            this.text = text;
            this.errorCode = errorCode;
            this.errorMessage = errorMessage;
        }
    }

    private static class AudioConfig {
        final int devPid;
        final String format;
        final int sampleRate;

        AudioConfig(String format, int sampleRate, int devPid) {
            this.format = format;
            this.sampleRate = sampleRate;
            this.devPid = devPid;
        }

        AudioConfig withDevPid(int pid) {
            return new AudioConfig(this.format, this.sampleRate, pid);
        }
    }

    private static class MeasurementData {
        private Boolean appearance;
        private Double capacitance;
        private Double conicity;
        private Double ellipticity;
        private Double endCoatingThickness;
        private Double endRoughness;
        private double[] heightDeviations;
        private Integer insulationChoice;
        private Double outerCoatingThickness;
        private double[] outerDeviations;
        private Double outerRoughness;
        private Double parallelism;
        private Double verticalDifference;
        private Double warpage;

        private MeasurementData() {
        }

        public double[] getOuterDeviations() {
            return this.outerDeviations;
        }

        public void setOuterDeviations(double[] outerDeviations) {
            this.outerDeviations = outerDeviations;
        }

        public boolean isOuterDeviationsQualified() {
            if (this.outerDeviations == null || this.outerDeviations.length != 4) {
                return false;
            }
            for (double v : this.outerDeviations) {
                if (Double.isNaN(v) || v < -10.0d || v > MainActivity.OUTER_DIAMETER_DEVIATION_MAX) {
                    return false;
                }
            }
            return true;
        }

        public Double getEllipticity() {
            return this.ellipticity;
        }

        public void setEllipticity(Double ellipticity) {
            this.ellipticity = ellipticity;
        }

        public Double getConicity() {
            return this.conicity;
        }

        public void setConicity(Double conicity) {
            this.conicity = conicity;
        }

        public double[] getHeightDeviations() {
            return this.heightDeviations;
        }

        public void setHeightDeviations(double[] heightDeviations) {
            this.heightDeviations = heightDeviations;
        }

        public boolean isHeightDeviationsQualified() {
            if (this.heightDeviations == null || this.heightDeviations.length != 2) {
                return false;
            }
            for (double v : this.heightDeviations) {
                if (Double.isNaN(v) || v < MainActivity.HEIGHT_DEVIATION_MIN || v > -10.0d) {
                    return false;
                }
            }
            return true;
        }

        public Double getParallelism() {
            return this.parallelism;
        }

        public void setParallelism(Double parallelism) {
            this.parallelism = parallelism;
        }

        public Double getWarpage() {
            return this.warpage;
        }

        public void setWarpage(Double warpage) {
            this.warpage = warpage;
        }

        public Double getVerticalDifference() {
            return this.verticalDifference;
        }

        public void setVerticalDifference(Double verticalDifference) {
            this.verticalDifference = verticalDifference;
        }

        public Double getOuterCoatingThickness() {
            return this.outerCoatingThickness;
        }

        public void setOuterCoatingThickness(Double outerCoatingThickness) {
            this.outerCoatingThickness = outerCoatingThickness;
        }

        public Double getEndCoatingThickness() {
            return this.endCoatingThickness;
        }

        public void setEndCoatingThickness(Double endCoatingThickness) {
            this.endCoatingThickness = endCoatingThickness;
        }

        public Double getOuterRoughness() {
            return this.outerRoughness;
        }

        public void setOuterRoughness(Double outerRoughness) {
            this.outerRoughness = outerRoughness;
        }

        public Double getEndRoughness() {
            return this.endRoughness;
        }

        public void setEndRoughness(Double endRoughness) {
            this.endRoughness = endRoughness;
        }

        public Integer getInsulationChoice() {
            return this.insulationChoice;
        }

        public void setInsulationChoice(Integer insulationChoice) {
            this.insulationChoice = insulationChoice;
        }

        public boolean isInsulationChoicePassing() {
            return this.insulationChoice != null && this.insulationChoice.intValue() == 2;
        }

        public Double getCapacitance() {
            return this.capacitance;
        }

        public void setCapacitance(Double capacitance) {
            this.capacitance = capacitance;
        }

        public Boolean isAppearance() {
            return this.appearance;
        }

        public void setAppearance(Boolean appearance) {
            this.appearance = appearance;
        }

        public boolean isComplete() {
            return (this.outerDeviations == null || this.ellipticity == null || this.conicity == null || this.heightDeviations == null || this.parallelism == null || this.outerCoatingThickness == null || this.endCoatingThickness == null || this.outerRoughness == null || this.endRoughness == null || this.insulationChoice == null || this.capacitance == null || this.appearance == null) ? false : true;
        }
    }
}
