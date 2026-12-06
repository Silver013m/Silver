
package com.silver.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.Toast;
import android.widget.ScrollView;
import android.widget.FrameLayout;
import android.widget.SeekBar;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Locale;
import java.util.ArrayList;

public class MainActivity extends Activity {

    private EditText messageInput;
    private LinearLayout chatLayout;
    private LinearLayout root;
    private ScrollView scrollView;

    private Button sendButton;
    private Button micButton;
    private Button speakerButton;

    private TextView orb;
    private TextView statusText;

    private JSONArray conversationHistory = new JSONArray();
    private JSONArray longTermMemory = new JSONArray();

    private SharedPreferences preferences;

    private SpeechRecognizer speechRecognizer;
    private TextToSpeech textToSpeech;

    private boolean ttsReady = false;
    private boolean isListening = false;
    private boolean wakeMode = false;
    private boolean conversationMode = false;
    private boolean waitingForReply = false;
    private boolean activityResumed = false;
    private boolean pendingWakePermission = false;

    private float voiceRate = 0.95f;
    private float voicePitch = 1.0f;

    private String assistantStyle = "friendly";
    private String lastAnswer = "";

    private int accentColor = Color.rgb(80, 145, 255);

    private static final int AUDIO_PERMISSION_CODE = 1001;

    private static final String SERVER_URL =
            "https://silver-ai.ali23456789mano.workers.dev/";

    private static final String MEMORY_KEY =
            "silver_chat_history";

    private static final String LONG_MEMORY_KEY =
            "silver_long_term_memory";

    private final int BG = Color.rgb(5, 7, 12);
    private final int PANEL = Color.rgb(17, 21, 30);
    private final int SILVER = Color.rgb(220, 226, 238);
    private final int MUTED = Color.rgb(130, 143, 165);
    private final int WHITE = Color.WHITE;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable listenRunnable = () -> startListeningCycle();

    private AnimatorSet orbAnimator;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(
                "SILVER_MEMORY",
                MODE_PRIVATE
        );

        loadSettings();
        loadMemory();
        loadLongTermMemory();
        initializeVoice();
        buildInterface();
        showHistory();
    }

    // ================= SETTINGS =================

    private void loadSettings() {
        accentColor = preferences.getInt(
                "silver_theme_color",
                Color.rgb(80, 145, 255)
        );

        assistantStyle = preferences.getString(
                "assistant_style",
                "friendly"
        );

        voiceRate = preferences.getFloat(
                "voice_rate",
                0.95f
        );

        voicePitch = preferences.getFloat(
                "voice_pitch",
                1.0f
        );
    }

    private String getStyleInstruction() {
        switch (assistantStyle) {
            case "formal":
                return "با لحنی رسمی، دقیق و حرفه‌ای پاسخ بده.";

            case "funny":
                return "شخصیتی شوخ‌طبع، بانمک و پرانرژی داشته باش.";

            case "calm":
                return "با لحنی آرام، صمیمی و ملایم پاسخ بده.";

            case "professional":
                return "مانند یک دستیار حرفه‌ای، باهوش و دقیق رفتار کن.";

            default:
                return "با لحنی دوستانه، صمیمی و طبیعی صحبت کن.";
        }
    }

    // ================= VOICE INITIALIZATION =================

    private void initializeVoice() {

        textToSpeech = new TextToSpeech(this, status -> {

            if (status == TextToSpeech.SUCCESS) {

                int result = textToSpeech.setLanguage(
                        new Locale("fa", "IR")
                );

                if (result >= TextToSpeech.LANG_AVAILABLE) {

                    ttsReady = true;

                    textToSpeech.setSpeechRate(voiceRate);
                    textToSpeech.setPitch(voicePitch);

                    textToSpeech.setOnUtteranceProgressListener(
                            new UtteranceProgressListener() {

                                @Override
                                public void onStart(String id) {
                                }

                                @Override
                                public void onDone(String id) {
                                    handler.post(() -> {
                                        if (wakeMode && activityResumed
                                                && !waitingForReply) {
                                            scheduleListening();
                                        }
                                    });
                                }

                                @Override
                                public void onError(String id) {
                                    handler.post(() -> {
                                        if (wakeMode && activityResumed) {
                                            scheduleListening();
                                        }
                                    });
                                }
                            }
                    );

                } else {

                    ttsReady = false;

                    runOnUiThread(() -> Toast.makeText(
                            this,
                            "صدای فارسی روی گوشی موجود نیست.",
                            Toast.LENGTH_LONG
                    ).show());
                }
            }
        });

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = null;
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);

        speechRecognizer.setRecognitionListener(
                new RecognitionListener() {

                    @Override
                    public void onReadyForSpeech(Bundle params) {
                        isListening = true;
                        updateVoiceStatus("گوش می‌کنم...");
                    }

                    @Override
                    public void onBeginningOfSpeech() {
                        updateVoiceStatus("در حال شنیدن صدای تو...");
                    }

                    @Override
                    public void onRmsChanged(float rmsdB) {
                    }

                    @Override
                    public void onBufferReceived(byte[] buffer) {
                    }

                    @Override
                    public void onEndOfSpeech() {
                        updateVoiceStatus("در حال پردازش صدا...");
                    }

                    @Override
                    public void onError(int error) {

                        isListening = false;

                        if (micButton != null) {
                            micButton.setText(wakeMode ? "●" : "🎙");
                        }

                        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            wakeMode = false;
                            conversationMode = false;
                            updateVoiceStatus("مجوز میکروفون لازم است.");
                            return;
                        }

                        if (wakeMode && activityResumed && !waitingForReply) {

                            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                                try {
                                    speechRecognizer.cancel();
                                } catch (Exception ignored) {
                                }
                            }

                            scheduleListening();
                            return;
                        }

                        String message = "";

                        if (error == SpeechRecognizer.ERROR_NETWORK
                                || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                            message = "اتصال اینترنت را بررسی کن.";
                        } else if (error == SpeechRecognizer.ERROR_AUDIO) {
                            message = "خطا در ضبط صدا.";
                        } else if (error == SpeechRecognizer.ERROR_NO_MATCH) {
                            message = "صدایی تشخیص داده نشد.";
                        }

                        updateVoiceStatus("آماده برای کمک به تو");

                        if (!message.isEmpty()) {
                            Toast.makeText(
                                    MainActivity.this,
                                    message,
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    }

                    @Override
                    public void onResults(Bundle results) {

                        isListening = false;

                        if (micButton != null) {
                            micButton.setText(wakeMode ? "●" : "🎙");
                        }

                        ArrayList<String> matches =
                                results.getStringArrayList(
                                        SpeechRecognizer.RESULTS_RECOGNITION
                                );

                        if (matches == null || matches.isEmpty()) {
                            if (wakeMode) scheduleListening();
                            return;
                        }

                        processVoiceInput(matches.get(0));
                    }

                    @Override
                    public void onPartialResults(Bundle partialResults) {
                    }

                    @Override
                    public void onEvent(int eventType, Bundle params) {
                    }
                }
        );
    }

    private void updateVoiceStatus(String text) {
        handler.post(() -> {
            if (statusText != null) {
                statusText.setText(text);
            }
        });
    }

    // ================= WAKE WORD =================

    private void toggleWakeMode() {

        if (wakeMode) {

            wakeMode = false;
            conversationMode = false;

            handler.removeCallbacks(listenRunnable);
            stopVoiceRecognition();

            if (micButton != null) {
                micButton.setText("🎙");
            }

            updateVoiceStatus("حالت شنیدن خاموش شد");

            return;
        }

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

            pendingWakePermission = true;

            requestPermissions(
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    AUDIO_PERMISSION_CODE
            );

            return;
        }

        if (speechRecognizer == null) {
            Toast.makeText(
                    this,
                    "سرویس تشخیص گفتار روی گوشی پیدا نشد.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        wakeMode = true;
        conversationMode = false;

        micButton.setText("●");

        updateVoiceStatus("منتظر عبارت «سلام سیلور» هستم");

        scheduleListening();
    }

    private void scheduleListening() {

        if (!wakeMode || !activityResumed || waitingForReply) {
            return;
        }

        if (textToSpeech != null && textToSpeech.isSpeaking()) {
            return;
        }

        handler.removeCallbacks(listenRunnable);
        handler.postDelayed(listenRunnable, 1000);
    }

    private void startListeningCycle() {

        if (!wakeMode || !activityResumed || waitingForReply
                || isListening || speechRecognizer == null) {
            return;
        }

        if (textToSpeech != null && textToSpeech.isSpeaking()) {
            return;
        }

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        try {

            Intent intent = new Intent(
                    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "fa-IR"
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                    "fa-IR"
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    1
            );

            intent.putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
            );

            isListening = true;

            speechRecognizer.startListening(intent);

        } catch (Exception e) {

            isListening = false;
            scheduleListening();
        }
    }

    private void processVoiceInput(String spokenText) {

        if (spokenText == null) return;

        String text = spokenText.trim();

        if (text.isEmpty()) {
            if (wakeMode) scheduleListening();
            return;
        }

        if (!conversationMode) {

            String normalized = normalizeText(text);
            String wakePhrase = "سلام سیلور";

            int index = normalized.indexOf(wakePhrase);

            if (index < 0) {
                scheduleListening();
                return;
            }

            conversationMode = true;

            String remaining = normalized.substring(
                    index + wakePhrase.length()
            ).trim();

            if (!remaining.isEmpty()) {

                if (handleVoiceCommand(remaining)) return;

                messageInput.setText(remaining);
                sendMessage();

            } else {

                speakAnswer("جانم، گوش می‌کنم.");
            }

            return;
        }

        String normalized = normalizeText(text);

        if (handleVoiceCommand(normalized)) {
            return;
        }

        messageInput.setText(text);
        sendMessage();
    }

    private String normalizeText(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace('ي', 'ی')
                .replace('ك', 'ک')
                .replace("،", " ")
                .replace(".", " ")
                .replace("!", " ")
                .replace("؟", " ")
                .trim();
    }

    // ================= VOICE COMMANDS =================

    private boolean handleVoiceCommand(String command) {

        String text = normalizeText(command);

        if (text.contains("پایان مکالمه")
                || text.contains("خداحافظ سیلور")
                || text.contains("فعلا سیلور")) {

            conversationMode = false;

            speakAnswer("باشه، هر وقت صدایم کنی اینجا هستم.");

            return true;
        }

        if (text.contains("تکرار پاسخ")
                || text.contains("دوباره بگو")) {

            if (!lastAnswer.isEmpty()) {
                speakAnswer(lastAnswer);
            } else {
                speakAnswer("هنوز پاسخی برای تکرار ندارم.");
            }

            return true;
        }

        if (text.contains("پاک کردن گفتگو")
                || text.contains("پاک کن تاریخچه")) {

            clearHistory();
            speakAnswer("تاریخچه گفت‌وگو پاک شد.");

            if (wakeMode) scheduleListening();

            return true;
        }

        // فرمان‌های حافظه بلندمدت
        if (handleMemoryCommand(command)) {
            return true;
        }

        if (text.contains("شخصیت سیلور")
                || text.contains("شخصیت")
                || text.contains("شخصی سازی")
                || text.contains("تنظیم صدای سیلور")) {

            showPersonalization();
            return true;
        }

        if (text.contains("تغییر رنگ")
                || text.contains("رنگ تم")) {

            showThemeColorPicker();
            return true;
        }

        if (text.contains("چه فرمان هایی")
                || text.contains("راهنما")) {

            speakAnswer(
                    "برای پایان مکالمه بگو پایان مکالمه. "
                            + "برای تکرار پاسخ بگو دوباره بگو. "
                            + "برای پاک کردن گفتگو بگو پاک کردن گفتگو. "
                            + "برای تنظیمات بگو شخصیت سیلور. "
                            + "برای تغییر رنگ بگو تغییر رنگ تم. "
                            + "برای ذخیره خاطره بگو یادت باشه. "
                            + "برای دیدن خاطرات بگو چی یادت هست. "
                            + "برای حذف خاطره بگو فراموش کن."
            );

            return true;
        }

        return false;
    }

    // ================= SPEECH OUTPUT =================

    private void speakAnswer(String answer) {

        if (answer == null || answer.trim().isEmpty()) {
            if (wakeMode) scheduleListening();
            return;
        }

        lastAnswer = answer;

        if (!ttsReady || textToSpeech == null) {
            if (wakeMode) scheduleListening();
            return;
        }

        try {
            textToSpeech.setSpeechRate(voiceRate);
            textToSpeech.setPitch(voicePitch);

            textToSpeech.speak(
                    answer,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "SILVER_REPLY"
            );

        } catch (Exception e) {
            if (wakeMode) scheduleListening();
        }
    }

    private void stopSpeaking() {

        if (textToSpeech != null) {
            textToSpeech.stop();
        }

        Toast.makeText(
                this,
                "پخش صدا متوقف شد.",
                Toast.LENGTH_SHORT
        ).show();

        if (wakeMode) scheduleListening();
    }

    private void stopVoiceRecognition() {

        handler.removeCallbacks(listenRunnable);

        if (speechRecognizer != null && isListening) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }
        }

        isListening = false;
    }

    // ================= PERMISSION RESULT =================

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == AUDIO_PERMISSION_CODE) {

            boolean granted = grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED;

            boolean shouldStartWake = pendingWakePermission;

            pendingWakePermission = false;

            if (granted) {

                if (shouldStartWake && !wakeMode) {
                    toggleWakeMode();
                }

            } else {

                Toast.makeText(
                        this,
                        "برای استفاده از میکروفون باید مجوز بدهی.",
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }

    // ================= PERSONALIZATION =================

    private void showPersonalization() {

        String[] styles = {
                "دوستانه و صمیمی",
                "رسمی و حرفه‌ای",
                "شوخ‌طبع و بانمک",
                "آرام و ملایم",
                "باهوش و دقیق"
        };

        String[] values = {
                "friendly",
                "formal",
                "funny",
                "calm",
                "professional"
        };

        int selected = 0;

        for (int i = 0; i < values.length; i++) {
            if (assistantStyle.equals(values[i])) {
                selected = i;
                break;
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("شخصیت SILVER")
                .setSingleChoiceItems(
                        styles,
                        selected,
                        (d, which) -> {

                            assistantStyle = values[which];

                            preferences.edit()
                                    .putString(
                                            "assistant_style",
                                            assistantStyle
                                    )
                                    .apply();

                            Toast.makeText(
                                    this,
                                    "شخصیت جدید ذخیره شد.",
                                    Toast.LENGTH_SHORT
                            ).show();

                            d.dismiss();
                        }
                )
                .setPositiveButton(
                        "تنظیم صدای SILVER",
                        (d, which) -> showVoiceSettings()
                )
                .setNeutralButton(
                        "تغییر رنگ تم",
                        (d, which) -> showThemeColorPicker()
                )
                .setNegativeButton("بستن", null)
                .create();

        dialog.setOnDismissListener(d -> {
            if (wakeMode) scheduleListening();
        });

        dialog.show();
    }

    private void showVoiceSettings() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 15, 25, 10);

        TextView rateLabel = makeText(
                "سرعت صحبت کردن",
                14,
                SILVER
        );

        SeekBar rateBar = new SeekBar(this);
        rateBar.setMax(150);
        rateBar.setProgress(
                Math.max(0, Math.min(150,
                        Math.round((voiceRate - 0.5f) * 100)))
        );

        TextView pitchLabel = makeText(
                "زیر و بمی صدا",
                14,
                SILVER
        );

        SeekBar pitchBar = new SeekBar(this);
        pitchBar.setMax(150);
        pitchBar.setProgress(
                Math.max(0, Math.min(150,
                        Math.round((voicePitch - 0.5f) * 100)))
        );

        layout.addView(rateLabel);
        layout.addView(rateBar);
        layout.addView(pitchLabel);
        layout.addView(pitchBar);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("تنظیم صدای SILVER")
                .setView(layout)
                .setPositiveButton("ذخیره", (d, which) -> {

                    voiceRate = 0.5f + rateBar.getProgress() / 100f;
                    voicePitch = 0.5f + pitchBar.getProgress() / 100f;

                    preferences.edit()
                            .putFloat("voice_rate", voiceRate)
                            .putFloat("voice_pitch", voicePitch)
                            .apply();

                    if (textToSpeech != null && ttsReady) {
                        textToSpeech.setSpeechRate(voiceRate);
                        textToSpeech.setPitch(voicePitch);
                    }

                    Toast.makeText(
                            this,
                            "تنظیمات صدا ذخیره شد.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton("لغو", null)
                .create();

        dialog.setOnDismissListener(d -> {
            if (wakeMode) scheduleListening();
        });

        dialog.show();
    }

    // ================= THEME COLOR PICKER =================

    private void showThemeColorPicker() {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(25, 15, 25, 10);

        TextView preview = makeText(
                "پیش‌نمایش رنگ انتخابی SILVER",
                16,
                WHITE
        );

        preview.setGravity(Gravity.CENTER);
        preview.setPadding(10, 20, 10, 20);
        preview.setBackground(gradient(
                accentColor,
                darkenColor(accentColor),
                20
        ));

        layout.addView(preview);

        int red = Color.red(accentColor);
        int green = Color.green(accentColor);
        int blue = Color.blue(accentColor);

        TextView redLabel = makeText("قرمز", 13, SILVER);
        SeekBar redBar = new SeekBar(this);
        redBar.setMax(255);
        redBar.setProgress(red);

        TextView greenLabel = makeText("سبز", 13, SILVER);
        SeekBar greenBar = new SeekBar(this);
        greenBar.setMax(255);
        greenBar.setProgress(green);

        TextView blueLabel = makeText("آبی", 13, SILVER);
        SeekBar blueBar = new SeekBar(this);
        blueBar.setMax(255);
        blueBar.setProgress(blue);

        layout.addView(redLabel);
        layout.addView(redBar);
        layout.addView(greenLabel);
        layout.addView(greenBar);
        layout.addView(blueLabel);
        layout.addView(blueBar);

        final int[] selectedColor = {accentColor};

        Runnable updatePreview = () -> {

            selectedColor[0] = Color.rgb(
                    redBar.getProgress(),
                    greenBar.getProgress(),
                    blueBar.getProgress()
            );

            preview.setBackground(gradient(
                    selectedColor[0],
                    darkenColor(selectedColor[0]),
                    20
            ));
        };

        redBar.setOnSeekBarChangeListener(simpleSeekListener(updatePreview));
        greenBar.setOnSeekBarChangeListener(simpleSeekListener(updatePreview));
        blueBar.setOnSeekBarChangeListener(simpleSeekListener(updatePreview));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("انتخاب رنگ دلخواه")
                .setView(layout)
                .setPositiveButton("ذخیره رنگ", (d, which) -> {

                    accentColor = selectedColor[0];

                    preferences.edit()
                            .putInt("silver_theme_color", accentColor)
                            .apply();

                    buildInterface();
                    showHistory();

                    Toast.makeText(
                            this,
                            "رنگ جدید ذخیره شد.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNeutralButton("بازگشت به آبی", (d, which) -> {

                    accentColor = Color.rgb(80, 145, 255);

                    preferences.edit()
                            .putInt("silver_theme_color", accentColor)
                            .apply();

                    buildInterface();
                    showHistory();
                })
                .setNegativeButton("لغو", null)
                .create();

        dialog.setOnDismissListener(d -> {
            if (wakeMode) scheduleListening();
        });

        dialog.show();
    }

    private SeekBar.OnSeekBarChangeListener simpleSeekListener(
            Runnable update) {

        return new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar seekBar,
                    int progress,
                    boolean fromUser) {
                update.run();
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        };
    }

    private int darkenColor(int color) {
        return Color.rgb(
                (int) (Color.red(color) * 0.48f),
                (int) (Color.green(color) * 0.48f),
                (int) (Color.blue(color) * 0.48f)
        );
    }

    // ================= DESIGN =================

    private GradientDrawable gradient(
            int color1,
            int color2,
            int radius) {

        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{color1, color2}
        );

        d.setCornerRadius(radius);
        d.setStroke(1, Color.rgb(65, 78, 100));

        return d;
    }

    private GradientDrawable circle(int color) {

        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        d.setStroke(2, accentColor);

        return d;
    }

    private TextView makeText(
            String value,
            int size,
            int color) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);

        return t;
    }

    private void buildInterface() {

        if (orbAnimator != null) {
            orbAnimator.cancel();
            orbAnimator = null;
        }

        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // HEADER

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(20, 17, 20, 17);
        header.setBackgroundColor(BG);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);

        TextView logo = makeText("S I L V E R", 23, SILVER);
        logo.setTypeface(Typeface.create(
                "sans-serif-light",
                Typeface.BOLD
        ));

        TextView subtitle = makeText(
                "PERSONAL AI ASSISTANT",
                9,
                MUTED
        );

        subtitle.setLetterSpacing(0.20f);

        brand.addView(logo);
        brand.addView(subtitle);

        TextView menu = makeText("⋮", 30, SILVER);
        menu.setGravity(Gravity.CENTER);
        menu.setOnClickListener(v -> showMenu());

        header.addView(
                brand,
                new LinearLayout.LayoutParams(0, -2, 1)
        );

        header.addView(
                menu,
                new LinearLayout.LayoutParams(45, 50)
        );

        root.addView(header);

        View line = new View(this);
        line.setBackgroundColor(Color.rgb(38, 48, 65));

        root.addView(
                line,
                new LinearLayout.LayoutParams(-1, 1)
        );

        // CONTENT

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(18, 8, 18, 8);

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.addView(content);

        root.addView(
                scrollView,
                new LinearLayout.LayoutParams(-1, 0, 1)
        );

        // AI ORB

        LinearLayout orbArea = new LinearLayout(this);
        orbArea.setOrientation(LinearLayout.VERTICAL);
        orbArea.setGravity(Gravity.CENTER);
        orbArea.setPadding(0, 10, 0, 5);

        FrameLayout orbFrame = new FrameLayout(this);
        orbFrame.setLayoutParams(
                new LinearLayout.LayoutParams(190, 190)
        );

        View outerGlow = new View(this);
        outerGlow.setBackground(circle(darkenColor(accentColor)));

        FrameLayout.LayoutParams glowParams =
                new FrameLayout.LayoutParams(184, 184);

        glowParams.gravity = Gravity.CENTER;
        orbFrame.addView(outerGlow, glowParams);

        View middle = new View(this);
        middle.setBackground(gradient(
                accentColor,
                Color.rgb(13, 21, 37),
                100
        ));

        FrameLayout.LayoutParams middleParams =
                new FrameLayout.LayoutParams(145, 145);

        middleParams.gravity = Gravity.CENTER;
        orbFrame.addView(middle, middleParams);

        orb = makeText("✦", 65, SILVER);
        orb.setGravity(Gravity.CENTER);
        orb.setShadowLayer(25, 0, 0, accentColor);

        FrameLayout.LayoutParams orbParams =
                new FrameLayout.LayoutParams(110, 110);

        orbParams.gravity = Gravity.CENTER;
        orbFrame.addView(orb, orbParams);

        orbArea.addView(orbFrame);
        startOrbAnimation();

        TextView welcome = makeText(
                "من سیلور هستم",
                23,
                SILVER
        );

        welcome.setGravity(Gravity.CENTER);
        welcome.setTypeface(Typeface.create(
                "sans-serif-light",
                Typeface.NORMAL
        ));

        welcome.setPadding(0, 4, 0, 5);

        statusText = makeText(
                wakeMode
                        ? "منتظر عبارت «سلام سیلور» هستم"
                        : "آماده برای کمک به تو",
                12,
                MUTED
        );

        statusText.setGravity(Gravity.CENTER);

        orbArea.addView(welcome);
        orbArea.addView(statusText);

        content.addView(orbArea);

        // CHAT

        TextView chatTitle = makeText("گفت‌وگو", 14, SILVER);
        chatTitle.setPadding(5, 14, 5, 12);
        content.addView(chatTitle);

        chatLayout = new LinearLayout(this);
        chatLayout.setOrientation(LinearLayout.VERTICAL);
        chatLayout.setPadding(4, 4, 4, 10);

        content.addView(chatLayout);

        // INPUT PANEL

        LinearLayout inputPanel = new LinearLayout(this);
        inputPanel.setOrientation(LinearLayout.HORIZONTAL);
        inputPanel.setGravity(Gravity.CENTER_VERTICAL);
        inputPanel.setPadding(10, 12, 10, 12);
        inputPanel.setBackgroundColor(PANEL);

        messageInput = new EditText(this);
        messageInput.setHint("با سیلور صحبت کن...");
        messageInput.setTextColor(WHITE);
        messageInput.setHintTextColor(MUTED);
        messageInput.setTextSize(15);
        messageInput.setMaxLines(4);
        messageInput.setPadding(16, 13, 16, 13);
        messageInput.setGravity(
                Gravity.RIGHT | Gravity.CENTER_VERTICAL
        );

        messageInput.setTextDirection(View.TEXT_DIRECTION_RTL);

        messageInput.setBackground(gradient(
                Color.rgb(29, 35, 48),
                Color.rgb(19, 24, 35),
                30
        ));

        // MICROPHONE

        micButton = new Button(this);
        micButton.setText(wakeMode ? "●" : "🎙");
        micButton.setTextSize(19);
        micButton.setTextColor(WHITE);
        micButton.setAllCaps(false);

        micButton.setBackground(gradient(
                accentColor,
                darkenColor(accentColor),
                25
        ));

        micButton.setOnClickListener(v -> toggleWakeMode());

        // SEND

        sendButton = new Button(this);
        sendButton.setText("➤");
        sendButton.setTextSize(21);
        sendButton.setTextColor(WHITE);
        sendButton.setAllCaps(false);

        sendButton.setBackground(gradient(
                accentColor,
                darkenColor(accentColor),
                30
        ));

        sendButton.setOnClickListener(v -> sendMessage());

        // SPEAKER

        speakerButton = new Button(this);
        speakerButton.setText("🔊");
        speakerButton.setTextSize(17);
        speakerButton.setTextColor(WHITE);
        speakerButton.setAllCaps(false);

        speakerButton.setBackground(gradient(
                Color.rgb(55, 85, 130),
                Color.rgb(30, 48, 80),
                25
        ));

        speakerButton.setOnClickListener(v -> stopSpeaking());

        inputPanel.addView(
                messageInput,
                new LinearLayout.LayoutParams(0, 55, 1)
        );

        LinearLayout.LayoutParams micParams =
                new LinearLayout.LayoutParams(49, 55);

        micParams.setMargins(7, 0, 0, 0);
        inputPanel.addView(micButton, micParams);

        LinearLayout.LayoutParams sendParams =
                new LinearLayout.LayoutParams(52, 55);

        sendParams.setMargins(7, 0, 0, 0);
        inputPanel.addView(sendButton, sendParams);

        LinearLayout.LayoutParams speakerParams =
                new LinearLayout.LayoutParams(48, 55);

        speakerParams.setMargins(7, 0, 0, 0);
        inputPanel.addView(speakerButton, speakerParams);

        root.addView(inputPanel);

        TextView footer = makeText(
                "POWERED BY SILVER AI",
                9,
                MUTED
        );

        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, 7, 0, 9);
        footer.setLetterSpacing(0.15f);

        root.addView(footer);

        setContentView(root);
    }

    private void startOrbAnimation() {

        ObjectAnimator scaleX = ObjectAnimator.ofFloat(
                orb,
                "scaleX",
                0.94f,
                1.08f
        );

        ObjectAnimator scaleY = ObjectAnimator.ofFloat(
                orb,
                "scaleY",
                0.94f,
                1.08f
        );

        scaleX.setDuration(1800);
        scaleY.setDuration(1800);

        scaleX.setRepeatCount(ObjectAnimator.INFINITE);
        scaleY.setRepeatCount(ObjectAnimator.INFINITE);

        scaleX.setRepeatMode(ObjectAnimator.REVERSE);
        scaleY.setRepeatMode(ObjectAnimator.REVERSE);

        orbAnimator = new AnimatorSet();
        orbAnimator.playTogether(scaleX, scaleY);
        orbAnimator.start();
    }

    // ================= CHAT =================

    private void addBubble(String message, boolean user) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        row.setGravity(user ? Gravity.RIGHT : Gravity.LEFT);

        TextView label = makeText(
                user ? "YOU" : "SILVER",
                10,
                user ? accentColor : SILVER
        );

        label.setLetterSpacing(0.12f);
        label.setPadding(5, 0, 5, 6);

        TextView bubble = makeText(message, 15, WHITE);
        bubble.setPadding(17, 14, 17, 14);

        bubble.setBackground(gradient(
                user ? accentColor : Color.rgb(28, 34, 47),
                user ? darkenColor(accentColor) : Color.rgb(17, 23, 34),
                23
        ));

        bubble.setMaxWidth(
                (int) (
                        getResources()
                                .getDisplayMetrics()
                                .widthPixels * 0.78
                )
        );

        row.addView(label);
        row.addView(bubble);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.setMargins(0, 0, 0, 17);

        chatLayout.addView(row, params);
    }

    private void showHistory() {

        chatLayout.removeAllViews();

        if (conversationHistory.length() == 0) {

            TextView empty = makeText(
                    "هنوز گفت‌وگویی شروع نشده.\n\n"
                            + "هر چیزی می‌خوای از من بپرس.",
                    15,
                    MUTED
            );

            empty.setGravity(Gravity.CENTER);
            empty.setPadding(10, 15, 10, 25);

            chatLayout.addView(empty);

        } else {

            for (int i = 0; i < conversationHistory.length(); i++) {

                JSONObject item =
                        conversationHistory.optJSONObject(i);

                if (item == null) continue;

                boolean user = "user".equals(
                        item.optString("role")
                );

                addBubble(
                        item.optString("content"),
                        user
                );
            }
        }

        scrollToBottom();
    }

    private void scrollToBottom() {
        scrollView.post(() ->
                scrollView.fullScroll(View.FOCUS_DOWN)
        );
    }

    // ================= CHAT MEMORY =================

    private void loadMemory() {

        try {
            String saved = preferences.getString(
                    MEMORY_KEY,
                    "[]"
            );

            conversationHistory = new JSONArray(saved);

        } catch (Exception e) {
            conversationHistory = new JSONArray();
        }
    }

    private void saveMemory() {

        preferences.edit()
                .putString(
                        MEMORY_KEY,
                        conversationHistory.toString()
                )
                .apply();
    }

    private void addMessage(String role, String content) {

        try {

            JSONObject item = new JSONObject();

            item.put("role", role);
            item.put("content", content);

            conversationHistory.put(item);

            while (conversationHistory.length() > 20) {
                conversationHistory.remove(0);
            }

            saveMemory();

        } catch (Exception e) {

            Toast.makeText(
                    this,
                    "خطا در ذخیره حافظه",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void clearHistory() {

        conversationHistory = new JSONArray();

        saveMemory();
        showHistory();

        Toast.makeText(
                this,
                "تاریخچه پاک شد",
                Toast.LENGTH_SHORT
        ).show();
    }

    // ================= LONG TERM MEMORY 6.0 =================

    private void loadLongTermMemory() {

        try {

            String saved = preferences.getString(
                    LONG_MEMORY_KEY,
                    "[]"
            );

            longTermMemory = new JSONArray(saved);

        } catch (Exception e) {

            longTermMemory = new JSONArray();
        }
    }

    private void saveLongTermMemory() {

        preferences.edit()
                .putString(
                        LONG_MEMORY_KEY,
                        longTermMemory.toString()
                )
                .apply();
    }

    private boolean addLongTermMemory(String memory) {

        if (memory == null || memory.trim().isEmpty()) {
            return false;
        }

        String value = memory.trim();

        for (int i = 0; i < longTermMemory.length(); i++) {

            String old = longTermMemory.optString(i, "");

            if (normalizeText(old).equals(normalizeText(value))) {
                return false;
            }
        }

        try {

            longTermMemory.put(value);

            while (longTermMemory.length() > 50) {
                longTermMemory.remove(0);
            }

            saveLongTermMemory();

            return true;

        } catch (Exception e) {

            return false;
        }
    }

    private boolean handleMemoryCommand(String message) {

        if (message == null) return false;

        String text = normalizeText(message);

        String[] saveCommands = {
                "یادت باشه",
                "این رو به خاطر بسپار",
                "این را به خاطر بسپار",
                "ذخیره کن"
        };

        for (String command : saveCommands) {

            if (text.startsWith(command)) {

                int index = text.indexOf(command);

                String memory = message.substring(
                        Math.min(
                                message.length(),
                                index + command.length()
                        )
                ).trim();

                if (memory.isEmpty()) {

                    speakAnswer(
                            "بگو چه چیزی را باید به خاطر بسپارم."
                    );

                    return true;
                }

                boolean saved = addLongTermMemory(memory);

                if (saved) {

                    speakAnswer(
                            "حتماً، این موضوع را در حافظه بلندمدتم ذخیره کردم."
                    );

                } else {

                    speakAnswer(
                            "این مورد قبلاً در حافظه من وجود دارد."
                    );
                }

                return true;
            }
        }

        if (text.contains("چی یادت هست")
                || text.contains("حافظه ات چیه")
                || text.contains("حافظه بلندمدت")
                || text.contains("خاطرات من")) {

            showLongTermMemory();

            return true;
        }

        if (text.startsWith("فراموش کن")) {

            String target = message.substring(
                    Math.min(
                            message.length(),
                            text.indexOf("فراموش کن")
                                    + "فراموش کن".length()
                    )
            ).trim();

            if (target.isEmpty()) {

                speakAnswer(
                        "بگو کدام خاطره را فراموش کنم."
                );

                return true;
            }

            boolean removed = false;

            for (int i = longTermMemory.length() - 1; i >= 0; i--) {

                String item = longTermMemory.optString(i, "");

                if (normalizeText(item).contains(
                        normalizeText(target)
                )) {

                    longTermMemory.remove(i);
                    removed = true;
                }
            }

            saveLongTermMemory();

            speakAnswer(
                    removed
                            ? "خاطره موردنظر را از حافظه حذف کردم."
                            : "چنین خاطره‌ای در حافظه پیدا نکردم."
            );

            return true;
        }

        if (text.contains("پاک کردن حافظه بلندمدت")
                || text.contains("پاک کن حافظه بلندمدت")) {

            confirmClearLongTermMemory();

            return true;
        }

        return false;
    }

    private void showLongTermMemory() {

        StringBuilder content = new StringBuilder();

        if (longTermMemory.length() == 0) {

            content.append(
                    "هنوز هیچ خاطره‌ای ذخیره نکرده‌ام."
            );

        } else {

            for (int i = 0; i < longTermMemory.length(); i++) {

                content.append("• ");
                content.append(longTermMemory.optString(i));
                content.append("\n\n");
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(
                        "حافظه بلندمدت SILVER ("
                                + longTermMemory.length()
                                + ")"
                )
                .setMessage(content.toString())
                .setPositiveButton("باشه", null)
                .setNeutralButton(
                        "پاک کردن همه",
                        (d, w) -> confirmClearLongTermMemory()
                )
                .setNegativeButton("بستن", null)
                .show();
    }

    private void confirmClearLongTermMemory() {

        new AlertDialog.Builder(this)
                .setTitle("پاک کردن حافظه")
                .setMessage(
                        "آیا مطمئنی تمام خاطرات ذخیره‌شده پاک شوند؟"
                )
                .setPositiveButton("بله، پاک کن", (d, w) -> {

                    longTermMemory = new JSONArray();

                    saveLongTermMemory();

                    Toast.makeText(
                            this,
                            "تمام خاطرات بلندمدت پاک شدند.",
                            Toast.LENGTH_SHORT
                    ).show();

                    speakAnswer("تمام خاطرات بلندمدت پاک شدند.");
                })
                .setNegativeButton("انصراف", null)
                .show();
    }

    private String getLongTermMemoryInstruction() {

        if (longTermMemory.length() == 0) {
            return "";
        }

        return "اطلاعات حافظه بلندمدت ذخیره‌شده توسط کاربر:\n"
                + longTermMemory.toString()
                + "\nاین اطلاعات را فقط در موارد مرتبط "
                + "برای شخصی‌سازی پاسخ‌ها استفاده کن. "
                + "این اطلاعات را با حدس و گمان تغییر نده. "
                + "اگر پاسخ در حافظه وجود ندارد، صادقانه بگو.";
    }

    // ================= MENU =================

    private void showMenu() {

        String[] options = {
                "شخصیت و صدای SILVER",
                "تغییر رنگ تم",
                "مدیریت حافظه بلندمدت",
                "پاک کردن تاریخچه مکالمات",
                "درباره SILVER",
                "لغو"
        };

        new AlertDialog.Builder(this)
                .setTitle("منوی SILVER")
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        showPersonalization();
                    }

                    if (which == 1) {
                        showThemeColorPicker();
                    }

                    if (which == 2) {
                        showLongTermMemory();
                    }

                    if (which == 3) {
                        clearHistory();
                    }

                    if (which == 4) {

                        new AlertDialog.Builder(this)
                                .setTitle("SILVER 6.0")
                                .setMessage(
                                        "دستیار هوشمند شخصی تو\n\n"
                                                + "گفت‌وگوی متنی و صوتی\n"
                                                + "فعال‌سازی با عبارت سلام سیلور\n"
                                                + "شخصی‌سازی شخصیت و صدا\n"
                                                + "انتخاب رنگ دلخواه\n"
                                                + "حافظه بلندمدت هوشمند\n"
                                                + "قدرت گرفته از Cloudflare Workers AI"
                                )
                                .setPositiveButton("باشه", null)
                                .show();
                    }
                })
                .show();
    }

    // ================= SEND MESSAGE =================

    private void sendMessage() {

        String message = messageInput.getText()
                .toString()
                .trim();

        if (message.isEmpty()) {

            Toast.makeText(
                    this,
                    "اول پیامت رو بنویس",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        if (handleMemoryCommand(message)) {
            messageInput.setText("");
            return;
        }

        if (waitingForReply) {
            Toast.makeText(
                    this,
                    "لطفاً صبر کن تا پاسخ قبلی آماده شود.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        if (isListening) {
            stopVoiceRecognition();
        }

        messageInput.setText("");

        InputMethodManager imm =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE
                );

        if (imm != null) {
            imm.hideSoftInputFromWindow(
                    messageInput.getWindowToken(),
                    0
            );
        }

        addMessage("user", message);
        showHistory();

        waitingForReply = true;

        statusText.setText("در حال پردازش درخواست...");
        orb.setShadowLayer(35, 0, 0, accentColor);

        sendButton.setEnabled(false);
        sendButton.setText("...");

        String historyJson = conversationHistory.toString();

        executor.execute(() -> {

            String answer = askSilver(historyJson);

            runOnUiThread(() -> {

                waitingForReply = false;

                addMessage("assistant", answer);
                showHistory();

                statusText.setText(
                        wakeMode
                                ? "گوش می‌کنم..."
                                : "آماده برای کمک به تو"
                );

                orb.setShadowLayer(25, 0, 0, accentColor);

                sendButton.setEnabled(true);
                sendButton.setText("➤");

                speakAnswer(answer);

                if (!ttsReady && wakeMode) {
                    scheduleListening();
                }
            });
        });
    }

    // ================= SERVER =================

    private String askSilver(String historyJson) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(SERVER_URL);

            connection = (HttpURLConnection) url.openConnection();

            connection.setRequestMethod("POST");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);

            connection.setRequestProperty(
                    "Content-Type",
                    "application/json; charset=UTF-8"
            );

            connection.setRequestProperty(
                    "Accept",
                    "application/json"
            );

            JSONArray history = new JSONArray(historyJson);
            JSONArray requestMessages = new JSONArray();

            JSONObject styleMessage = new JSONObject();

            styleMessage.put("role", "user");

            styleMessage.put(
                    "content",
                    "تنظیمات رفتاری دستیار: "
                            + getStyleInstruction()
                            + " این تنظیمات را در تمام پاسخ‌ها رعایت کن."
            );

            requestMessages.put(styleMessage);

            // حافظه بلندمدت
            String memoryInstruction =
                    getLongTermMemoryInstruction();

            if (!memoryInstruction.isEmpty()) {

                JSONObject memoryMessage = new JSONObject();

                memoryMessage.put("role", "user");
                memoryMessage.put(
                        "content",
                        memoryInstruction
                );

                requestMessages.put(memoryMessage);
            }

            int start = Math.max(0, history.length() - 19);

            for (int i = start; i < history.length(); i++) {
                requestMessages.put(history.getJSONObject(i));
            }

            JSONObject requestBody = new JSONObject();

            requestBody.put("messages", requestMessages);

            byte[] data = requestBody.toString().getBytes(
                    StandardCharsets.UTF_8
            );

            try (OutputStream output = connection.getOutputStream()) {
                output.write(data);
                output.flush();
            }

            int status = connection.getResponseCode();

            InputStream input;

            if (status >= 200 && status < 300) {
                input = connection.getInputStream();
            } else {
                input = connection.getErrorStream();
            }

            if (input == null) {
                return "خطای سرور HTTP " + status;
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            input,
                            StandardCharsets.UTF_8
                    )
            )) {

                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONObject result = new JSONObject(response.toString());

            if (status >= 200 && status < 300) {

                String reply = result.optString("reply", "");

                if (reply.isEmpty()) {
                    return "سرور پاسخ متنی ارسال نکرد.";
                }

                return reply;

            } else {

                return "خطای سرور HTTP " + status
                        + "\n"
                        + result.optString(
                                "details",
                                result.optString(
                                        "error",
                                        response.toString()
                                )
                        );
            }

        } catch (Exception e) {

            return "خطای ارتباط:\n"
                    + e.getClass().getSimpleName()
                    + "\n"
                    + String.valueOf(e.getMessage());

        } finally {

            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    // ================= ACTIVITY LIFECYCLE =================

    @Override
    protected void onResume() {
        super.onResume();

        activityResumed = true;

        if (wakeMode) {
            scheduleListening();
        }
    }

    @Override
    protected void onPause() {

        activityResumed = false;

        handler.removeCallbacks(listenRunnable);

        if (speechRecognizer != null && isListening) {
            try {
                speechRecognizer.cancel();
            } catch (Exception ignored) {
            }
        }

        isListening = false;

        super.onPause();
    }

    @Override
    protected void onDestroy() {

        handler.removeCallbacksAndMessages(null);

        if (orbAnimator != null) {
            orbAnimator.cancel();
            orbAnimator = null;
        }

        if (speechRecognizer != null) {

            try {
                speechRecognizer.cancel();
                speechRecognizer.destroy();
            } catch (Exception ignored) {
            }

            speechRecognizer = null;
        }

        if (textToSpeech != null) {

            textToSpeech.stop();
            textToSpeech.shutdown();

            textToSpeech = null;
        }

        executor.shutdownNow();

        super.onDestroy();
    }
}
