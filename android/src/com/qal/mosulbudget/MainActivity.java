package com.qal.mosulbudget;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private static final int REQ_EXPORT_FILE = 2002;
    private static final int REQ_IMPORT_FILE = 2003;
    private static final int REQ_MIC_PERM = 2004;

    private WebView webView;
    private boolean pageReady = false;
    private String pendingWidgetAction = null;
    private String pendingExportContent = null;
    private ValueCallback<Uri[]> filePathCallback = null;

    // Modern Headless SpeechRecognizer (NO ugly 2000s popup!)
    private SpeechRecognizer speechRecognizer = null;
    private boolean isSpeechActive = false;

    // Raw Audio Recorder for Gemini / OpenAI AI Audio Mode
    private MediaRecorder mediaRecorder = null;
    private File recordedAudioFile = null;
    private boolean isAudioRecording = false;
    private String pendingMicMode = null; // "speech" | "audio"

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable amplitudePoller = new Runnable() {
        @Override
        public void run() {
            if (!isAudioRecording || mediaRecorder == null) return;
            try {
                int amp = mediaRecorder.getMaxAmplitude();
                float level = Math.min(1.0f, amp / 18000.0f);
                evalJs("window.onNativeVoiceRms && window.onNativeVoiceRms(" + level + ");");
            } catch (Exception ignored) {}
            mainHandler.postDelayed(this, 65);
        }
    };

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        applySystemBarColor("#0A0F14", false);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0A0F14"));
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setTextZoom(100);

        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.addJavascriptInterface(new QalNativeBridge(), "QalAndroid");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && ("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))) {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    return true;
                }
                return false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageReady = true;
                dispatchPendingWidgetAction();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams fileChooserParams) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, "اختر ملف الباك أب (JSON)"), REQ_IMPORT_FILE);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        captureIntentAction(getIntent());
        webView.loadUrl("file:///android_asset/www/index.html");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        captureIntentAction(intent);
        dispatchPendingWidgetAction();
    }

    @Override
    protected void onDestroy() {
        stopHeadlessSpeechInternal();
        cancelAudioRecordingInternal();
        super.onDestroy();
    }

    private void captureIntentAction(Intent intent) {
        if (intent == null) return;
        String action = intent.getStringExtra(QalWidgetProvider.EXTRA_WIDGET_ACTION);
        if (action != null && !action.isEmpty() && !"open".equals(action)) {
            pendingWidgetAction = action;
        }
    }

    private void dispatchPendingWidgetAction() {
        if (!pageReady || pendingWidgetAction == null) return;
        final String action = pendingWidgetAction;
        pendingWidgetAction = null;
        runOnUiThread(() -> {
            if ("voice".equals(action)) {
                evalJs("window.openVoiceSheet && window.openVoiceSheet(true);");
            } else if ("add".equals(action)) {
                evalJs("window.openManualSheet && window.openManualSheet();");
            }
        });
    }

    private boolean ensureMicPermission(String mode) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        pendingMicMode = mode;
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC_PERM);
        return false;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                String mode = pendingMicMode;
                pendingMicMode = null;
                if ("audio".equals(mode)) {
                    startAudioRecordingInternal();
                } else if ("speech".equals(mode)) {
                    startHeadlessSpeechInternal();
                }
            } else {
                pendingMicMode = null;
                evalJs("window.onNativeVoiceError && window.onNativeVoiceError('يرجى السماح بصلاحية المايكروفون لتسجيل المصاريف بالصوت');");
            }
        }
    }

    // ==================== 1. HEADLESS IN-APP SPEECH RECOGNIZER (NO 2000s POPUP!) ====================
    private void startHeadlessSpeechInternal() {
        stopHeadlessSpeechInternal();
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            evalJs("window.onNativeVoiceError && window.onNativeVoiceError('خدمة التعرّف الصوتي غير مفعّلة — يمكنك تفعيل صوت Gemini الذكي من الإعدادات');");
            return;
        }
        vibratePulse(28);
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                isSpeechActive = true;
                evalJs("window.onNativeVoiceState && window.onNativeVoiceState('listening');");
            }

            @Override
            public void onBeginningOfSpeech() {}

            @Override
            public void onRmsChanged(float rmsdB) {
                float norm = Math.max(0.05f, Math.min(1.0f, (rmsdB + 2.0f) / 12.0f));
                evalJs("window.onNativeVoiceRms && window.onNativeVoiceRms(" + norm + ");");
            }

            @Override
            public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                evalJs("window.onNativeVoiceState && window.onNativeVoiceState('processing');");
            }

            @Override
            public void onError(int error) {
                isSpeechActive = false;
                String msg;
                switch (error) {
                    case SpeechRecognizer.ERROR_NO_MATCH:
                        msg = "ما التقطت الكلام واضح — جرّب مرة ثانية بهدوء";
                        break;
                    case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                        msg = "ما سمعت صوت — اضغط المايك واحجي بمصلاويك";
                        break;
                    case SpeechRecognizer.ERROR_NETWORK:
                    case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                        msg = "تأكد من اتصال الإنترنت لصوت Google";
                        break;
                    default:
                        msg = "توقف الاستماع — اضغط المايك للمحاولة مرة ثانية";
                }
                evalJs("window.onNativeVoiceError && window.onNativeVoiceError(" + escapeJs(msg) + ");");
                destroySpeechRecognizer();
            }

            @Override
            public void onResults(Bundle results) {
                isSpeechActive = false;
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    // Send ALL top hypotheses as a JSON array so JS picks the best Moslawi match!
                    StringBuilder arr = new StringBuilder("[");
                    int count = Math.min(matches.size(), 5);
                    for (int i = 0; i < count; i++) {
                        if (i > 0) arr.append(",");
                        arr.append(escapeJs(matches.get(i)));
                    }
                    arr.append("]");
                    vibratePulse(35);
                    evalJs("window.onNativeSpeechHypotheses && window.onNativeSpeechHypotheses(" + arr + ");");
                } else {
                    evalJs("window.onNativeVoiceError && window.onNativeVoiceError('ما التقطت الكلام — جرّب مرة ثانية');");
                }
                destroySpeechRecognizer();
            }

            @Override
            public void onPartialResults(Bundle partialResults) {
                ArrayList<String> partial = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (partial != null && !partial.isEmpty()) {
                    evalJs("window.onNativeVoicePartial && window.onNativeVoicePartial(" + escapeJs(partial.get(0)) + ");");
                }
            }

            @Override
            public void onEvent(int eventType, Bundle params) {}
        });

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-IQ");
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-IQ");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        // Patient timeouts so it does NOT cut off the user quickly!
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4200L);
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L);
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 5000L);

        try {
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            evalJs("window.onNativeVoiceError && window.onNativeVoiceError('تعذّر تشغيل المايك الآن');");
            destroySpeechRecognizer();
        }
    }

    private void stopHeadlessSpeechInternal() {
        if (speechRecognizer != null) {
            try {
                if (isSpeechActive) speechRecognizer.stopListening();
            } catch (Exception ignored) {}
        }
    }

    private void destroySpeechRecognizer() {
        if (speechRecognizer != null) {
            try {
                speechRecognizer.cancel();
                speechRecognizer.destroy();
            } catch (Exception ignored) {}
            speechRecognizer = null;
        }
        isSpeechActive = false;
    }

    // ==================== 2. RAW AUDIO RECORDING FOR GEMINI / OPENAI AI ====================
    private void startAudioRecordingInternal() {
        cancelAudioRecordingInternal();
        try {
            recordedAudioFile = new File(getCacheDir(), "qal_voice_" + System.currentTimeMillis() + ".m4a");
            mediaRecorder = new MediaRecorder();
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioEncodingBitRate(64000);
            mediaRecorder.setAudioSamplingRate(16000);
            mediaRecorder.setOutputFile(recordedAudioFile.getAbsolutePath());
            mediaRecorder.prepare();
            mediaRecorder.start();
            isAudioRecording = true;
            vibratePulse(28);
            evalJs("window.onNativeVoiceState && window.onNativeVoiceState('recording_ai');");
            mainHandler.post(amplitudePoller);
        } catch (Exception e) {
            cancelAudioRecordingInternal();
            evalJs("window.onNativeVoiceError && window.onNativeVoiceError('تعذّر بدء تسجيل الصوت');");
        }
    }

    private void stopAndSendAudioRecordingInternal() {
        if (!isAudioRecording || mediaRecorder == null) return;
        mainHandler.removeCallbacks(amplitudePoller);
        isAudioRecording = false;
        try {
            mediaRecorder.stop();
        } catch (Exception ignored) {}
        try {
            mediaRecorder.release();
        } catch (Exception ignored) {}
        mediaRecorder = null;

        if (recordedAudioFile != null && recordedAudioFile.exists() && recordedAudioFile.length() > 500) {
            try (FileInputStream fis = new FileInputStream(recordedAudioFile);
                 ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
                String b64 = Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP);
                recordedAudioFile.delete();
                recordedAudioFile = null;
                vibratePulse(35);
                evalJs("window.onNativeAudioReady && window.onNativeAudioReady(" + escapeJs(b64) + ", 'audio/mp4');");
                return;
            } catch (Exception ignored) {}
        }
        cancelAudioRecordingInternal();
        evalJs("window.onNativeVoiceError && window.onNativeVoiceError('التسجيل قصير جداً — جرّب تحجي شوية أطول');");
    }

    private void cancelAudioRecordingInternal() {
        mainHandler.removeCallbacks(amplitudePoller);
        isAudioRecording = false;
        if (mediaRecorder != null) {
            try { mediaRecorder.stop(); } catch (Exception ignored) {}
            try { mediaRecorder.release(); } catch (Exception ignored) {}
            mediaRecorder = null;
        }
        if (recordedAudioFile != null) {
            try { recordedAudioFile.delete(); } catch (Exception ignored) {}
            recordedAudioFile = null;
        }
    }

    // ==================== FILE & ACTIVITY RESULTS ====================
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_EXPORT_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingExportContent != null) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out != null) {
                        out.write(pendingExportContent.getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        Toast.makeText(this, "تم حفظ الملف بنجاح ✓", Toast.LENGTH_SHORT).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "تعذّر حفظ الملف", Toast.LENGTH_SHORT).show();
                }
            }
            pendingExportContent = null;
            return;
        }

        if (requestCode == REQ_IMPORT_FILE) {
            if (filePathCallback != null) {
                Uri[] results = (resultCode == RESULT_OK && data != null && data.getData() != null)
                    ? new Uri[]{ data.getData() }
                    : null;
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript("(function(){ return window.handleAndroidBack ? window.handleAndroidBack() : false; })()", value -> {
            if (!"true".equals(value)) {
                runOnUiThread(() -> super.onBackPressed());
            }
        });
    }

    private void vibratePulse(int ms) {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        } catch (Exception ignored) {}
    }

    private void evalJs(String js) {
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(js, null);
        });
    }

    private void applySystemBarColor(String hex, boolean lightIcons) {
        Window window = getWindow();
        int color = Color.parseColor(hex);
        window.setStatusBarColor(color);
        window.setNavigationBarColor(color);
        View decor = window.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (lightIcons) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        } else {
            flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        decor.setSystemUiVisibility(flags);
    }

    private String escapeJs(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                default: sb.append(c);
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    private class QalNativeBridge {
        @JavascriptInterface
        public void startHeadlessSpeech() {
            runOnUiThread(() -> {
                if (ensureMicPermission("speech")) {
                    startHeadlessSpeechInternal();
                }
            });
        }

        @JavascriptInterface
        public void stopHeadlessSpeech() {
            runOnUiThread(() -> stopHeadlessSpeechInternal());
        }

        @JavascriptInterface
        public void cancelVoice() {
            runOnUiThread(() -> {
                destroySpeechRecognizer();
                cancelAudioRecordingInternal();
            });
        }

        @JavascriptInterface
        public void startAudioRecording() {
            runOnUiThread(() -> {
                if (ensureMicPermission("audio")) {
                    startAudioRecordingInternal();
                }
            });
        }

        @JavascriptInterface
        public void stopAudioRecording() {
            runOnUiThread(() -> stopAndSendAudioRecordingInternal());
        }

        @JavascriptInterface
        public void haptic(int ms) {
            vibratePulse(Math.max(10, Math.min(80, ms)));
        }

        @JavascriptInterface
        public void exportFile(String filename, String mimeType, String content) {
            runOnUiThread(() -> {
                pendingExportContent = content;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(mimeType != null ? mimeType : "application/json");
                intent.putExtra(Intent.EXTRA_TITLE, filename);
                try {
                    startActivityForResult(intent, REQ_EXPORT_FILE);
                } catch (Exception e) {
                    pendingExportContent = null;
                    Toast.makeText(MainActivity.this, "تعذّر فتح مدير الملفات", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void shareText(String text) {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(intent, "مشاركة الكشف"));
            });
        }

        @JavascriptInterface
        public void setSystemTheme(String theme) {
            runOnUiThread(() -> {
                if ("light".equals(theme)) {
                    applySystemBarColor("#F7FAFC", true);
                } else {
                    applySystemBarColor("#0A0F14", false);
                }
            });
        }
    }
}
