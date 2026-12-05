
package com.silver.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.Toast;
import android.widget.ScrollView;
import android.widget.FrameLayout;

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

public class MainActivity extends Activity {

    private EditText messageInput;
    private LinearLayout chatLayout;
    private LinearLayout root;
    private ScrollView scrollView;
    private Button sendButton;
    private TextView orb;
    private TextView statusText;

    private JSONArray conversationHistory = new JSONArray();
    private SharedPreferences preferences;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private static final String SERVER_URL =
            "https://silver-ai.ali23456789mano.workers.dev/";

    private static final String MEMORY_KEY =
            "silver_chat_history";

    private final int BG = Color.rgb(5, 7, 12);
    private final int PANEL = Color.rgb(17, 21, 30);
    private final int SILVER = Color.rgb(220, 226, 238);
    private final int BLUE = Color.rgb(80, 145, 255);
    private final int MUTED = Color.rgb(130, 143, 165);
    private final int WHITE = Color.WHITE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(
                "SILVER_MEMORY",
                MODE_PRIVATE
        );

        loadMemory();
        buildInterface();
        showHistory();
    }

    private GradientDrawable gradient(
            int color1, int color2, int radius) {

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
        d.setStroke(2, Color.rgb(110, 140, 190));
        return d;
    }

    private TextView makeText(
            String value, int size, int color) {

        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }

    private void buildInterface() {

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
                "sans-serif-light", Typeface.BOLD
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

        header.addView(brand,
                new LinearLayout.LayoutParams(0, -2, 1));

        header.addView(menu,
                new LinearLayout.LayoutParams(45, 50));

        root.addView(header);

        // DIVIDER

        View line = new View(this);
        line.setBackgroundColor(Color.rgb(38, 48, 65));

        root.addView(line,
                new LinearLayout.LayoutParams(-1, 1));

        // SCROLL AREA

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(18, 8, 18, 8);

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.addView(content);

        root.addView(scrollView,
                new LinearLayout.LayoutParams(-1, 0, 1));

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
        outerGlow.setBackground(circle(
                Color.rgb(20, 40, 75)
        ));

        FrameLayout.LayoutParams glowParams =
                new FrameLayout.LayoutParams(184, 184);

        glowParams.gravity = Gravity.CENTER;
        orbFrame.addView(outerGlow, glowParams);

        View middle = new View(this);
        middle.setBackground(gradient(
                Color.rgb(75, 110, 160),
                Color.rgb(13, 21, 37),
                100
        ));

        FrameLayout.LayoutParams middleParams =
                new FrameLayout.LayoutParams(145, 145);

        middleParams.gravity = Gravity.CENTER;
        orbFrame.addView(middle, middleParams);

        orb = makeText("✦", 65, SILVER);
        orb.setGravity(Gravity.CENTER);
        orb.setShadowLayer(25, 0, 0, BLUE);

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
        welcome.setTypeface(
                Typeface.create("sans-serif-light", Typeface.NORMAL)
        );

        welcome.setPadding(0, 4, 0, 5);

        statusText = makeText(
                "آماده برای کمک به تو",
                12,
                MUTED
        );

        statusText.setGravity(Gravity.CENTER);

        orbArea.addView(welcome);
        orbArea.addView(statusText);

        content.addView(orbArea);

        // CHAT HISTORY

        TextView chatTitle = makeText(
                "گفت‌وگو",
                14,
                SILVER
        );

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
        inputPanel.setPadding(12, 12, 12, 12);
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
        messageInput.setTextDirection(
                View.TEXT_DIRECTION_RTL
        );
        messageInput.setBackground(
                gradient(
                        Color.rgb(29, 35, 48),
                        Color.rgb(19, 24, 35),
                        30
                )
        );

        sendButton = new Button(this);
        sendButton.setText("➤");
        sendButton.setTextSize(21);
        sendButton.setTextColor(WHITE);
        sendButton.setBackground(
                gradient(
                        Color.rgb(70, 125, 210),
                        Color.rgb(35, 65, 115),
                        30
                )
        );

        sendButton.setOnClickListener(v -> sendMessage());

        inputPanel.addView(messageInput,
                new LinearLayout.LayoutParams(0, 55, 1));

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(58, 55);

        buttonParams.setMargins(10, 0, 0, 0);

        inputPanel.addView(sendButton, buttonParams);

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

        ObjectAnimator scaleX =
                ObjectAnimator.ofFloat(
                        orb, "scaleX", 0.94f, 1.08f
                );

        ObjectAnimator scaleY =
                ObjectAnimator.ofFloat(
                        orb, "scaleY", 0.94f, 1.08f
                );

        scaleX.setDuration(1800);
        scaleY.setDuration(1800);

        scaleX.setRepeatCount(
                ObjectAnimator.INFINITE
        );

        scaleY.setRepeatCount(
                ObjectAnimator.INFINITE
        );

        scaleX.setRepeatMode(
                ObjectAnimator.REVERSE
        );

        scaleY.setRepeatMode(
                ObjectAnimator.REVERSE
        );

        AnimatorSet set = new AnimatorSet();

        set.playTogether(scaleX, scaleY);
        set.start();
    }

    private void addBubble(
            String message,
            boolean user) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        row.setGravity(
                user ? Gravity.RIGHT : Gravity.LEFT
        );

        TextView label = makeText(
                user ? "YOU" : "SILVER",
                10,
                user ? BLUE : SILVER
        );

        label.setLetterSpacing(0.12f);
        label.setPadding(5, 0, 5, 6);

        TextView bubble = makeText(
                message,
                15,
                WHITE
        );

        bubble.setPadding(17, 14, 17, 14);

        bubble.setBackground(
                gradient(
                        user
                                ? Color.rgb(40, 68, 108)
                                : Color.rgb(28, 34, 47),
                        user
                                ? Color.rgb(25, 42, 70)
                                : Color.rgb(17, 23, 34),
                        23
                )
        );

        bubble.setMaxWidth(
                (int) (getResources()
                        .getDisplayMetrics().widthPixels * 0.78)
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

            for (int i = 0;
                 i < conversationHistory.length();
                 i++) {

                JSONObject item =
                        conversationHistory.optJSONObject(i);

                if (item == null) continue;

                boolean user =
                        "user".equals(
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

    private void loadMemory() {

        try {

            String saved = preferences.getString(
                    MEMORY_KEY,
                    "[]"
            );

            conversationHistory =
                    new JSONArray(saved);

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

    private void addMessage(
            String role,
            String content) {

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

    private void showMenu() {

        String[] options = {
                "پاک کردن تاریخچه مکالمات",
                "درباره SILVER",
                "لغو"
        };

        new android.app.AlertDialog.Builder(this)
                .setTitle("منوی SILVER")
                .setItems(options, (dialog, which) -> {

                    if (which == 0) {
                        clearHistory();
                    }

                    if (which == 1) {

                        new android.app.AlertDialog.Builder(this)
                                .setTitle("SILVER 3.0")
                                .setMessage(
                                        "دستیار هوشمند شخصی تو\n\n"
                                        + "قدرت گرفته از Cloudflare Workers AI"
                                )
                                .setPositiveButton("باشه", null)
                                .show();
                    }
                })
                .show();
    }

    private void sendMessage() {

        String message =
                messageInput.getText()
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

        statusText.setText("در حال پردازش درخواست...");
        orb.setShadowLayer(35, 0, 0, BLUE);

        sendButton.setEnabled(false);
        sendButton.setText("...");

        String historyJson =
                conversationHistory.toString();

        executor.execute(() -> {

            String answer = askSilver(historyJson);

            runOnUiThread(() -> {

                addMessage("assistant", answer);
                showHistory();

                statusText.setText(
                        "آماده برای کمک به تو"
                );

                orb.setShadowLayer(25, 0, 0, BLUE);

                sendButton.setEnabled(true);
                sendButton.setText("➤");
            });
        });
    }

    private String askSilver(String historyJson) {

        HttpURLConnection connection = null;

        try {

            URL url = new URL(SERVER_URL);

            connection =
                    (HttpURLConnection) url.openConnection();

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

            JSONObject requestBody = new JSONObject();

            requestBody.put(
                    "messages",
                    new JSONArray(historyJson)
            );

            byte[] data =
                    requestBody.toString().getBytes(
                            StandardCharsets.UTF_8
                    );

            try (OutputStream output =
                         connection.getOutputStream()) {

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

            StringBuilder response =
                    new StringBuilder();

            try (BufferedReader reader =
                         new BufferedReader(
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

            JSONObject result =
                    new JSONObject(response.toString());

            if (status >= 200 && status < 300) {

                String reply =
                        result.optString("reply", "");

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

    @Override
    protected void onDestroy() {

        executor.shutdownNow();
        super.onDestroy();
    }
}
