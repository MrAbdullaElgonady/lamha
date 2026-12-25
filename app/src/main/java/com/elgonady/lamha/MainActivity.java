package com.elgonady.lamha;

import android.Manifest;
import android.content.ContentValues;
import android.app.Dialog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ColorMatrixColorFilter;
import android.os.Build;
import android.graphics.Matrix;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.MediaActionSound;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Range;
import android.util.Size;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.core.ZoomState;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.MediaStoreOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.util.Consumer;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** شاشة الكاميرا — تصوير أساسي أوفلاين بالكامل، بدون أي طلب شبكة. */
public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private static final int REQ_CAMERA = 101;
    private static final int REQ_STORAGE = 102;
    private static final int REQ_MIC = 103;

    private PreviewView previewView;
    private OverlayView overlay;
    private AspectRatioLayout previewBox;
    private TextView countdown;
    private ImageButton btnFlash;
    private ImageButton btnTorch;
    private ImageButton btnGrid;
    private TextView btnTimer;
    private TextView btnZoom;
    private ImageButton btnSwitch;
    private ImageButton btnSettings;
    private TextView btnRatio43;
    private TextView btnRatio169;
    private TextView btnRatio11;
    private ImageView thumb;
    private View shutter;
    private SeekBar exposureBar;
    private TextView btnMode;
    private TextView btnPause;
    private TextView recordTimer;
    private LinearLayout filterRow;
    private TextView filterName;
    private int filterIndex = 0;

    private ProcessCameraProvider cameraProvider;
    private Camera camera;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private boolean videoMode = false;
    private boolean recordingPaused = false;

    private Prefs prefs;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int lensFacing = CameraSelector.LENS_FACING_BACK;
    private int flashMode = ImageCapture.FLASH_MODE_OFF;
    private boolean torchOn = false;
    private boolean gridOn = true;
    private int timerSeconds = 0;
    private String ratioKey = "4:3";
    private float zoomRatio = 1f;
    private float pinchStartZoom = 1f;
    private boolean capturing = false;
    private Uri lastShotUri;

    private MediaActionSound shutterSound;
    private SensorManager sensorManager;
    private Sensor rotationSensor;

    private GestureDetector tapDetector;
    private ScaleGestureDetector scaleDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        prefs = new Prefs(this);
        bindViews();
        setupGestures();
        setupSensors();
        setupClicks();
        buildFilterChips();
        shutterSound = new MediaActionSound();
        shutterSound.load(MediaActionSound.SHUTTER_CLICK);
        updateFlashUi();
        updateTimerUi();
        updateRatioUi();
        refreshThumb();

        if (hasCameraPermission()) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }
        scheduleUpdateCheck();
    }

    private void bindViews() {
        previewView = findViewById(R.id.preview);
        overlay = findViewById(R.id.overlay);
        previewBox = findViewById(R.id.previewBox);
        countdown = findViewById(R.id.countdown);
        btnFlash = findViewById(R.id.btnFlash);
        btnTorch = findViewById(R.id.btnTorch);
        btnGrid = findViewById(R.id.btnGrid);
        btnTimer = findViewById(R.id.btnTimer);
        btnZoom = findViewById(R.id.btnZoom);
        btnSwitch = findViewById(R.id.btnSwitch);
        btnSettings = findViewById(R.id.btnSettings);
        btnRatio43 = findViewById(R.id.btnRatio43);
        btnRatio169 = findViewById(R.id.btnRatio169);
        btnRatio11 = findViewById(R.id.btnRatio11);
        thumb = findViewById(R.id.thumb);
        shutter = findViewById(R.id.shutter);
        exposureBar = findViewById(R.id.exposure);
        btnMode = findViewById(R.id.btnMode);
        btnPause = findViewById(R.id.btnPause);
        recordTimer = findViewById(R.id.recordTimer);
        filterRow = findViewById(R.id.filterRow);
        filterName = findViewById(R.id.filterName);

        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        SystemBars.apply(getWindow().getDecorView());
        // COMPATIBLE = TextureView، وده اللي بيسمح بتطبيق فلتر ألوان حي على المعاينة (أندرويد ١٢+)
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        overlay.setGridOn(gridOn);
        applyAspect();
    }

    private void setupGestures() {
        tapDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapUp(MotionEvent e) {
                focusAt(e.getX(), e.getY());
                return true;
            }
        });

        scaleDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                pinchStartZoom = zoomRatio;
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                setZoom(pinchStartZoom * detector.getScaleFactor(), false);
                return true;
            }
        });

        previewView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                scaleDetector.onTouchEvent(event);
                if (!scaleDetector.isInProgress()) {
                    tapDetector.onTouchEvent(event);
                }
                return true;
            }
        });
    }

    private void setupSensors() {
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        if (sensorManager != null) {
            rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        }
    }

    private void setupClicks() {
        shutter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (videoMode) {
                    onRecordButton();
                } else {
                    onShutterPressed();
                }
            }
        });

        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMode();
            }
        });

        btnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                togglePause();
            }
        });

        btnFlash.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleFlash();
            }
        });

        btnTorch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTorch();
            }
        });

        btnGrid.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                gridOn = !gridOn;
                overlay.setGridOn(gridOn);
                overlay.setLevelOn(gridOn);
                btnGrid.setSelected(gridOn);
            }
        });

        btnTimer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                timerSeconds = timerSeconds == 0 ? 3 : timerSeconds == 3 ? 5 : timerSeconds == 5 ? 10 : 0;
                updateTimerUi();
            }
        });

        btnZoom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleZoom();
            }
        });

        btnSwitch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchCamera();
            }
        });

        btnSettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSettings();
            }
        });

        btnRatio43.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setRatio("4:3");
            }
        });
        btnRatio169.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setRatio("16:9");
            }
        });
        btnRatio11.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setRatio("1:1");
            }
        });

        thumb.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, GalleryActivity.class));
            }
        });

        exposureBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || camera == null) {
                    return;
                }
                Range<Integer> range = camera.getCameraInfo().getExposureState().getExposureCompensationRange();
                camera.getCameraControl().setExposureCompensationIndex(range.getLower() + progress);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
    }

    /* ------------------------- الكاميرا ------------------------- */

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void startCamera() {
        final ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(new Runnable() {
            @Override
            public void run() {
                try {
                    cameraProvider = future.get();
                    bindUseCases();
                } catch (Exception e) {
                    toast(getString(R.string.camera_failed));
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private CameraSelector currentSelector() {
        return lensFacing == CameraSelector.LENS_FACING_FRONT
                ? CameraSelector.DEFAULT_FRONT_CAMERA
                : CameraSelector.DEFAULT_BACK_CAMERA;
    }

    private void bindUseCases() {
        if (cameraProvider == null) {
            return;
        }
        CameraSelector selector = currentSelector();
        try {
            if (!cameraProvider.hasCamera(selector)) {
                toast(getString(R.string.camera_failed));
                return;
            }
        } catch (Exception e) {
            toast(getString(R.string.camera_failed));
            return;
        }

        // دقة معاينة عالية: الافتراضي في CameraX بيبقى منخفض وبيطلع ضبابي على الشاشات الكبيرة
        Preview preview = new Preview.Builder()
                .setResolutionSelector(new ResolutionSelector.Builder()
                        .setResolutionStrategy(new ResolutionStrategy(new Size(1280, 960),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build())
                .build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageCapture.Builder builder = new ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setFlashMode(flashMode);

        // ملاحظة: CameraX بيرفض تجميع targetAspectRatio مع ResolutionSelector،
        // فبنختار واحد منهم بس.
        if (prefs.isHighRes()) {
            builder.setTargetAspectRatio("16:9".equals(ratioKey) ? AspectRatio.RATIO_16_9 : AspectRatio.RATIO_4_3);
        } else {
            Size medium = "16:9".equals(ratioKey) ? new Size(1920, 1080) : new Size(1440, 1080);
            builder.setResolutionSelector(new ResolutionSelector.Builder()
                    .setResolutionStrategy(new ResolutionStrategy(medium, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                    .build());
        }

        imageCapture = builder.build();

        Recorder recorder = new Recorder.Builder()
                .setQualitySelector(QualitySelector.fromOrderedList(
                        Arrays.asList(Quality.FHD, Quality.HD, Quality.SD),
                        FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                .build();
        videoCapture = VideoCapture.withOutput(recorder);

        try {
            cameraProvider.unbindAll();
            if (videoMode) {
                camera = cameraProvider.bindToLifecycle(this, selector, preview, imageCapture, videoCapture);
            } else {
                camera = cameraProvider.bindToLifecycle(this, selector, preview, imageCapture);
            }
        } catch (Exception e) {
            try {
                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(this, selector, preview, imageCapture);
                videoMode = false;
                toast(getString(R.string.video_failed));
            } catch (Exception inner) {
                toast(getString(R.string.camera_failed));
                return;
            }
        }

        previewView.setScaleX(lensFacing == CameraSelector.LENS_FACING_FRONT ? -1f : 1f);

        torchOn = false;
        btnTorch.setSelected(false);
        applyModeUi();

        updateExposureRange();
        // التعريض يبدأ متعادل كل مرة (٠) — عشان الصورة متطلعش فاتحة أو غامقة من إعداد قديم
        try {
            camera.getCameraControl().setExposureCompensationIndex(0);
            updateExposureRange();
        } catch (Exception ignored) {
        }
        setZoom(1f, true);
        updateZoomUi();
        applyPreviewFilter();
    }

    private void switchCamera() {
        lensFacing = lensFacing == CameraSelector.LENS_FACING_BACK
                ? CameraSelector.LENS_FACING_FRONT
                : CameraSelector.LENS_FACING_BACK;
        if (cameraProvider != null) {
            bindUseCases();
        }
    }

    private void cycleFlash() {
        if (camera == null || !camera.getCameraInfo().hasFlashUnit()) {
            toast("الكاميرا دي مفيهاش فلاش");
            return;
        }
        if (flashMode == ImageCapture.FLASH_MODE_OFF) {
            flashMode = ImageCapture.FLASH_MODE_AUTO;
        } else if (flashMode == ImageCapture.FLASH_MODE_AUTO) {
            flashMode = ImageCapture.FLASH_MODE_ON;
        } else {
            flashMode = ImageCapture.FLASH_MODE_OFF;
        }
        if (imageCapture != null) {
            imageCapture.setFlashMode(flashMode);
        }
        updateFlashUi();
    }

    private void updateFlashUi() {
        int label;
        if (flashMode == ImageCapture.FLASH_MODE_AUTO) {
            label = R.string.flash_auto;
        } else if (flashMode == ImageCapture.FLASH_MODE_ON) {
            label = R.string.flash_on;
        } else {
            label = R.string.flash_off;
        }
        btnFlash.setContentDescription(getString(label));
        btnFlash.setSelected(flashMode != ImageCapture.FLASH_MODE_OFF);
    }

    private void toggleTorch() {
        if (camera == null || !camera.getCameraInfo().hasFlashUnit()) {
            return;
        }
        torchOn = !torchOn;
        camera.getCameraControl().enableTorch(torchOn);
        btnTorch.setSelected(torchOn);
    }

    private void setZoom(float ratio, boolean absolute) {
        if (camera == null) {
            return;
        }
        ZoomState state = camera.getCameraInfo().getZoomState().getValue();
        float min = state != null ? state.getMinZoomRatio() : 1f;
        float max = state != null ? state.getMaxZoomRatio() : 1f;
        float value = Math.max(min, Math.min(max, ratio));
        zoomRatio = value;
        camera.getCameraControl().setZoomRatio(value);
        updateZoomUi();
    }

    private void cycleZoom() {
        if (camera == null) {
            return;
        }
        ZoomState state = camera.getCameraInfo().getZoomState().getValue();
        float min = state != null ? state.getMinZoomRatio() : 1f;
        float max = state != null ? state.getMaxZoomRatio() : 1f;
        List<Float> steps = new ArrayList<>();
        if (min < 0.95f) {
            steps.add(min);
        }
        steps.add(1f);
        if (max >= 2f) {
            steps.add(2f);
        }
        if (max >= 3f) {
            steps.add(3f);
        }
        steps.add(max);

        int next = 0;
        for (int i = 0; i < steps.size(); i++) {
            if (steps.get(i) > zoomRatio + 0.05f) {
                next = i;
                break;
            }
            next = (i + 1) % steps.size();
        }
        setZoom(steps.get(next), true);
    }

    private void updateZoomUi() {
        btnZoom.setText(arNum(String.format(Locale.US, "%.1f", zoomRatio)) + "×");
    }

    private void updateExposureRange() {
        if (camera == null) {
            exposureBar.setVisibility(View.GONE);
            return;
        }
        Range<Integer> range = camera.getCameraInfo().getExposureState().getExposureCompensationRange();
        int lower = range.getLower();
        int upper = range.getUpper();
        if (upper <= lower) {
            exposureBar.setVisibility(View.GONE);
            return;
        }
        exposureBar.setVisibility(View.VISIBLE);
        exposureBar.setMax(upper - lower);
        int current = camera.getCameraInfo().getExposureState().getExposureCompensationIndex();
        exposureBar.setProgress(Math.max(0, Math.min(upper - lower, current - lower)));
    }

    private void focusAt(float x, float y) {
        if (camera == null) {
            return;
        }
        overlay.showFocus(x, y);
        try {
            FocusMeteringAction action = new FocusMeteringAction.Builder(
                    previewView.getMeteringPointFactory().createPoint(x, y),
                    FocusMeteringAction.FLAG_AF | FocusMeteringAction.FLAG_AE)
                    .setAutoCancelDuration(4, java.util.concurrent.TimeUnit.SECONDS)
                    .build();
            camera.getCameraControl().startFocusAndMetering(action);
        } catch (Exception ignored) {
        }
    }

    /**
     * المعاينة بتملأ الشاشة كلها (center-crop) — مفيش أشرطة سودة.
     * النسبة بتتحكم في الصورة المحفوظة بس، مش في مقاس المعاينة.
     */
    private void applyAspect() {
        previewBox.setAspect(0f);
    }

    private void setRatio(String key) {
        if (key.equals(ratioKey)) {
            return;
        }
        ratioKey = key;
        applyAspect();
        updateRatioUi();
        if (cameraProvider != null) {
            bindUseCases();
        }
    }

    private void updateRatioUi() {
        btnRatio43.setSelected("4:3".equals(ratioKey));
        btnRatio169.setSelected("16:9".equals(ratioKey));
        btnRatio11.setSelected("1:1".equals(ratioKey));
    }

    private void updateTimerUi() {
        if (timerSeconds == 0) {
            btnTimer.setText(R.string.timer_off);
            btnTimer.setSelected(false);
        } else {
            btnTimer.setText(getString(R.string.timer_on, arNum(timerSeconds)));
            btnTimer.setSelected(true);
        }
    }

    /* ------------------------- الفلاتر ------------------------- */

    /** أرقام عربية-هندية في الواجهة كلها */
    static String arNum(Object v) {
        String s = String.valueOf(v);
        final char[] d = {'٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩'};
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') b.append(d[c - '0']);
            else if (c == '.') b.append('٫');
            else b.append(c);
        }
        return b.toString();
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void buildFilterChips() {
        filterRow.removeAllViews();
        for (int i = 0; i < Filters.ALL.length; i++) {
            final int index = i;
            TextView chip = new TextView(this);
            chip.setText(Filters.ALL[i].name);
            chip.setTextSize(12f);
            chip.setGravity(android.view.Gravity.CENTER);
            chip.setPadding(dp(12), 0, dp(12), 0);
            chip.setBackgroundResource(R.drawable.pill_selector);
            chip.setTextColor(androidx.core.content.ContextCompat.getColorStateList(this, R.color.pill_text));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
            params.setMarginEnd(dp(8));
            chip.setLayoutParams(params);
            chip.setSelected(i == filterIndex);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectFilter(index);
                }
            });
            filterRow.addView(chip);
        }
    }

    private void selectFilter(int index) {
        filterIndex = index;
        if (filterName != null) {
            filterName.setText(Filters.ALL[index].name);
        }
        for (int i = 0; i < filterRow.getChildCount(); i++) {
            View child = filterRow.getChildAt(i);
            child.setSelected(i == index);
        }
        applyPreviewFilter();
    }

    private void applyPreviewFilter() {
        Filters.Filter filter = Filters.ALL[filterIndex];
        overlay.setFilter(filter.tintColor, filter.tintAlpha, filter.grain, filter.vignette, filter.fade);
        ColorMatrixColorFilter cm = filterIndex == 0 ? null : new ColorMatrixColorFilter(filter.matrix);
        boolean applied = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                previewView.setRenderEffect(cm == null ? null
                        : android.graphics.RenderEffect.createColorFilterEffect(cm));
                applied = true;
            } catch (Throwable ignored) {
                // بعض الأجهزة مش بتدعم RenderEffect على المعاينة — بنجرّب مسار الـTextureView
            }
        }
        if (!applied) {
            // أندرويد ١١ وأقدم: بنركّب الفلتر على طبقة الـTextureView نفسها
            try {
                if (cm == null) {
                    previewView.setLayerType(View.LAYER_TYPE_NONE, null);
                } else {
                    android.graphics.Paint layerPaint = new android.graphics.Paint();
                    layerPaint.setColorFilter(cm);
                    previewView.setLayerType(View.LAYER_TYPE_HARDWARE, layerPaint);
                }
            } catch (Throwable ignored) {
                // لو مش مدعوم، المعاينة بتفضل زي ما هي — الصورة المحفوظة بتفضل بالفلاتر
            }
        }
    }

    /* ------------------------- الفيديو ------------------------- */

    private void applyModeUi() {
        btnMode.setText(videoMode ? R.string.mode_photo : R.string.mode_video);
        btnMode.setSelected(videoMode);
        boolean hasFlash = camera != null && camera.getCameraInfo().hasFlashUnit();
        btnFlash.setEnabled(hasFlash && !videoMode);
        btnFlash.setAlpha(btnFlash.isEnabled() ? 1f : 0.4f);
        btnTorch.setEnabled(hasFlash && lensFacing == CameraSelector.LENS_FACING_BACK);
        btnTorch.setAlpha(btnTorch.isEnabled() ? 1f : 0.4f);
        boolean rec = recording != null;
        btnPause.setVisibility(rec ? View.VISIBLE : View.GONE);
        recordTimer.setVisibility(rec ? View.VISIBLE : View.GONE);
    }

    private void toggleMode() {
        if (recording != null) {
            toast("أوقف التسجيل الأول");
            return;
        }
        videoMode = !videoMode;
        applyModeUi();
        if (cameraProvider != null) {
            bindUseCases();
        }
    }

    private void onRecordButton() {
        if (recording != null) {
            stopRecording();
        } else {
            startRecording();
        }
    }

    private void startRecording() {
        if (videoCapture == null) {
            toast(getString(R.string.video_failed));
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            toast(getString(R.string.mic_needed));
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }

        String name = "LAMHA_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Video.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_MOVIES + "/" + Prefs.ALBUM);
        } else {
            File dir = new File(android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_MOVIES), Prefs.ALBUM);
            if (!dir.exists() && !dir.mkdirs()) {
                toast(getString(R.string.video_failed));
                return;
            }
            values.put(MediaStore.Video.Media.DATA, new File(dir, name).getAbsolutePath());
        }

        MediaStoreOutputOptions options = new MediaStoreOutputOptions.Builder(
                getContentResolver(), MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setContentValues(values)
                .build();

        try {
            recording = videoCapture.getOutput()
                    .prepareRecording(this, options)
                    .withAudioEnabled()
                    .start(ContextCompat.getMainExecutor(this), new Consumer<VideoRecordEvent>() {
                        @Override
                        public void accept(VideoRecordEvent event) {
                            onVideoEvent(event);
                        }
                    });
            recordingPaused = false;
            recordTimer.setText("00:00");
        } catch (Exception e) {
            recording = null;
            toast(getString(R.string.video_failed));
        }
        applyModeUi();
    }

    private void onVideoEvent(VideoRecordEvent event) {
        if (event instanceof VideoRecordEvent.Status) {
            long seconds = TimeUnit.NANOSECONDS.toSeconds(
                    ((VideoRecordEvent.Status) event).getRecordingStats().getRecordedDurationNanos());
            recordTimer.setText(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60));
        } else if (event instanceof VideoRecordEvent.Finalize) {
            VideoRecordEvent.Finalize fin = (VideoRecordEvent.Finalize) event;
            boolean ok = !fin.hasError();
            recording = null;
            recordingPaused = false;
            applyModeUi();
            toast(ok ? getString(R.string.video_saved) : getString(R.string.video_failed));
        }
    }

    private void togglePause() {
        if (recording == null) {
            return;
        }
        try {
            if (recordingPaused) {
                recording.resume();
                recordingPaused = false;
                btnPause.setText(R.string.pause);
            } else {
                recording.pause();
                recordingPaused = true;
                btnPause.setText(R.string.resume);
            }
        } catch (Exception ignored) {
        }
    }

    private void stopRecording() {
        if (recording == null) {
            return;
        }
        try {
            recording.stop();
        } catch (Exception ignored) {
        }
    }

    /* ------------------------- التصوير ------------------------- */

    private boolean ensureStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return true;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
        return false;
    }

    private void onShutterPressed() {
        if (capturing || imageCapture == null) {
            return;
        }
        if (!ensureStoragePermission()) {
            toast("اسمح بالصور والميديا عشان الحفظ يشتغل، وبعدها دوس تصوير تاني");
            return;
        }
        if (timerSeconds > 0) {
            runCountdown(timerSeconds);
        } else {
            capture();
        }
    }

    private void runCountdown(final int seconds) {
        capturing = true;
        shutter.setEnabled(false);
        countdown.setVisibility(View.VISIBLE);
        countdown.setText(String.valueOf(seconds));

        final int[] remaining = {seconds};
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                remaining[0]--;
                if (remaining[0] > 0) {
                    countdown.setText(String.valueOf(remaining[0]));
                    handler.postDelayed(this, 1000);
                } else {
                    countdown.setVisibility(View.GONE);
                    capturing = false;
                    shutter.setEnabled(true);
                    capture();
                }
            }
        }, 1000);
    }

    private void capture() {
        if (imageCapture == null) {
            return;
        }
        capturing = true;
        shutter.setEnabled(false);
        if (prefs.isShutterSound() && shutterSound != null) {
            shutterSound.play(MediaActionSound.SHUTTER_CLICK);
        }

        imageCapture.takePicture(io, new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy image) {
                Bitmap bitmap = null;
                try {
                    Bitmap raw = image.toBitmap();
                    int rotation = image.getImageInfo().getRotationDegrees();
                    Bitmap oriented = orient(raw, rotation);
                    if (filterIndex > 0 && oriented != null) {
                        Bitmap filtered = FilterRenderer.apply(oriented, Filters.ALL[filterIndex]);
                        if (filtered != oriented) {
                            oriented.recycle();
                        }
                        bitmap = filtered;
                    } else {
                        bitmap = oriented;
                    }
                } catch (Exception e) {
                    bitmap = null;
                } finally {
                    image.close();
                }

                final Uri uri = bitmap == null ? null : MediaStoreHelper.saveImage(MainActivity.this, bitmap, prefs);
                if (bitmap != null && uri == null) {
                    MediaStoreHelper.saveToAppStorage(MainActivity.this, bitmap, prefs);
                }
                if (bitmap != null) {
                    bitmap.recycle();
                }

                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        capturing = false;
                        shutter.setEnabled(true);
                        if (uri != null) {
                            lastShotUri = uri;
                            loadThumb(uri);
                            toast(getString(R.string.saved));
                        } else {
                            toast(getString(R.string.save_failed));
                        }
                    }
                });
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        capturing = false;
                        shutter.setEnabled(true);
                        toast(getString(R.string.capture_failed));
                    }
                });
            }
        });
    }

    private Bitmap orient(Bitmap source, int rotationDegrees) {
        Bitmap result = source;
        if (rotationDegrees != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotationDegrees);
            result = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
            if (result != source) {
                source.recycle();
            }
        }
        if ("1:1".equals(ratioKey)) {
            int side = Math.min(result.getWidth(), result.getHeight());
            Bitmap cropped = Bitmap.createBitmap(result,
                    (result.getWidth() - side) / 2,
                    (result.getHeight() - side) / 2,
                    side, side);
            if (cropped != result) {
                result.recycle();
            }
            result = cropped;
        }
        return result;
    }

    private void loadThumb(final Uri uri) {
        io.execute(new Runnable() {
            @Override
            public void run() {
                final Bitmap bitmap = MediaStoreHelper.decode(MainActivity.this, uri, 240);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (bitmap != null) {
                            thumb.setImageBitmap(bitmap);
                        }
                    }
                });
            }
        });
    }

    private void refreshThumb() {
        io.execute(new Runnable() {
            @Override
            public void run() {
                List<MediaStoreHelper.Shot> shots = MediaStoreHelper.queryAlbum(MainActivity.this);
                if (shots.isEmpty()) {
                    return;
                }
                lastShotUri = shots.get(0).uri;
                loadThumb(lastShotUri);
            }
        });
    }

    /* ------------------------- الإعدادات ------------------------- */

    private void showSettings() {
        final String[] items = new String[]{
                "مكان الحفظ: " + (prefs.isDcim() ? "DCIM/لمحة" : "Pictures/لمحة"),
                "الدقة: " + (prefs.isHighRes() ? "أعلى دقة" : "متوسطة"),
                "جودة الصورة: " + arNum(prefs.getQuality()) + "٪",
                "صوت الشاتر: " + (prefs.isShutterSound() ? "مفعّل" : "مكتوم")
        };

        new AlertDialog.Builder(this)
                .setTitle("إعدادات لمحة")
                .setItems(items, new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        if (which == 0) {
                            prefs.setDcim(!prefs.isDcim());
                        } else if (which == 1) {
                            prefs.setHighRes(!prefs.isHighRes());
                            if (cameraProvider != null) {
                                bindUseCases();
                            }
                        } else if (which == 2) {
                            prefs.setQuality(prefs.getQuality() == 95 ? 85 : 95);
                        } else if (which == 3) {
                            prefs.setShutterSound(!prefs.isShutterSound());
                        }
                        showSettings();
                    }
                })
                .setNegativeButton("قفل", null)
                .show();
    }

    /* ------------------------- الأذونات والحياة ------------------------- */

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                toast(getString(R.string.no_camera_permission));
                new AlertDialog.Builder(this)
                        .setMessage("لمحة محتاجة إذن الكاميرا. تقدر تسمح به من إعدادات التطبيق.")
                        .setPositiveButton("افتح الإعدادات", new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(android.content.DialogInterface dialog, int which) {
                                startActivity(new android.content.Intent(
                                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.parse("package:" + getPackageName())));
                            }
                        })
                        .setNegativeButton("بعدين", null)
                        .show();
            }
        } else if (requestCode == REQ_MIC) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                toast("الإذن اتفعّل — دوس تسجيل");
            }
        } else if (requestCode == REQ_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                toast("الإذن اتفعّل — دوس تصوير تاني");
            }
        }
    }

    /* ------------------------- إشعار التحديث ------------------------- */

    private void scheduleUpdateCheck() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkForUpdate();
            }
        }, 4000);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkForUpdate();
            }
        }, 12L * 60 * 60 * 1000);
    }

    private String currentVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private void checkForUpdate() {
        UpdateChecker.check(new UpdateChecker.Callback() {
            @Override
            public void onResult(UpdateChecker.Info info) {
                if (info == null || info.url == null || isFinishing()) {
                    return;
                }
                String current = currentVersionName();
                boolean forced = info.minSupported != null && !info.minSupported.isEmpty()
                        && UpdateChecker.compare(current, info.minSupported) < 0;
                long until = prefs.getUpdateDeferUntil();
                int count = prefs.getUpdateDeferCount();
                boolean deferred = until > System.currentTimeMillis() && count < 3;
                if (!forced && deferred) {
                    return;
                }
                if (UpdateChecker.compare(info.version, current) <= 0) {
                    return;
                }
                showUpdateSheet(info, forced);
            }
        });
    }

    private void showUpdateSheet(final UpdateChecker.Info info, final boolean forced) {
        final Dialog dialog = new Dialog(this, R.style.SheetDialog);
        dialog.setContentView(R.layout.sheet_update);
        TextView title = dialog.findViewById(R.id.updateTitle);
        TextView notes = dialog.findViewById(R.id.updateNotes);
        View later = dialog.findViewById(R.id.btnUpdateLater);
        if (title != null && forced) {
            title.setText(R.string.update_forced_title);
        }
        if (notes != null) {
            if (info.notes != null && !info.notes.isEmpty()) {
                notes.setText(info.notes);
                notes.setVisibility(View.VISIBLE);
            } else {
                notes.setVisibility(View.GONE);
            }
        }
        if (later != null) {
            later.setVisibility(forced ? View.GONE : View.VISIBLE);
        }
        dialog.findViewById(R.id.btnUpdateNow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setUpdateDeferUntil(0L);
                prefs.setUpdateDeferCount(0);
                dialog.dismiss();
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(info.url)));
                } catch (Exception e) {
                    toast(getString(R.string.update_now));
                }
            }
        });
        if (later != null) {
            later.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    prefs.setUpdateDeferUntil(System.currentTimeMillis() + 3L * 24 * 60 * 60 * 1000);
                    prefs.setUpdateDeferCount(prefs.getUpdateDeferCount() + 1);
                    dialog.dismiss();
                }
            });
        }
        Window w = dialog.getWindow();
        if (w != null) {
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshThumb();
        if (sensorManager != null && rotationSensor != null) {
            sensorManager.registerListener(this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopRecording();
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR) {
            return;
        }
        float[] rotationMatrix = new float[9];
        float[] orientation = new float[3];
        try {
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
            SensorManager.getOrientation(rotationMatrix, orientation);
            overlay.setRoll((float) Math.toDegrees(orientation[2]));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
