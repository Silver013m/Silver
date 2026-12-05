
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

    private JSONArray conversationHistory = new JSONArray();
    private SharedPreferences preferences;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private static final String SERVER_URL =
            "https://silver-ai.ali23456789mano.workers.dev/";

    private static final String MEMORY_KEY =
            "silver_chat_history";

    private final int BACKGROUND = Color.rgb(9, 12, 19);
    private final int PANEL = Color.rgb(20, 25, 36);
    private final int SILVER = Color.rgb(205, 215, 230);
    private final int BLUE = Color.rgb(75, 135, 220);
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

    private GradientDrawable shape(
            int color, int radius) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(color);
        drawable.setCornerRadius(radius);

        return drawable;
    }

    private TextView text(
            String value,
            int size,
            int color) {

        TextView view = new TextView(this);

        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);

        return view;
    }

    private void buildInterface() {

        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BACKGROUND);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(20, 18, 20, 18);
        header.setBackgroundColor(PANEL);

        LinearLayout titleArea = new LinearLayout(this);
        titleArea.setOrientation(LinearLayout.VERTICAL);

        TextView logo = text("SILVER", 25, SILVER);
        logo.setTypeface(null, Typeface.BOLD);
        logo.setLetterSpacing(0.16f);

        TextView status = text(
                "دستیار هوشمند شخصی تو  •  آنلاین",
                12,
                Color.LTGRAY
        );

        titleArea.addView(logo);
        titleArea.addView(status);

        TextView clearButton = text(
                "پاک کردن",
                13,
                SILVER
        );

        clearButton.setGravity(Gravity.CENTER);
        clearButton.setPadding(14, 12, 14, 12);
        clearButton.setBackground(
                shape(Color.rgb(42, 48, 62), 24)
        );

        clearButton.setOnClickListener(v -> clearHistory());

        header.addView(titleArea,
                new LinearLayout.LayoutParams(0, -2, 1));

        header.addView(clearButton);

        root.addView(header);

        // Chat area
        chatLayout = new LinearLayout(this);
        chatLayout.setOrientation(LinearLayout.VERTICAL);
        chatLayout.setPadding(15, 20, 15, 20);

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.addView(chatLayout);

        root.addView(scrollView,
                new LinearLayout.LayoutParams(-1, 0, 1));

        // Input panel
        LinearLayout inputPanel = new LinearLayout(this);
        inputPanel.setOrientation(LinearLayout.HORIZONTAL);
        inputPanel.setGravity(Gravity.CENTER_VERTICAL);
        inputPanel.setPadding(12, 12, 12, 12);
        inputPanel.setBackgroundColor(PANEL);

        messageInput = new EditText(this);
        messageInput.setHint("پیامت رو برای سیلور بنویس...");
        messageInput.setTextColor(WHITE);
        messageInput.setHintTextColor(Color.GRAY);
        messageInput.setTextSize(15);
        messageInput.setSingleLine(false);
        messageInput.setMaxLines(4);
        messageInput.setPadding(15, 12, 15, 12);
        messageInput.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        messageInput.setTextDirection(View.TEXT_DIRECTION_RTL);
        messageInput.setBackground(
                shape(Color.rgb(35, 42, 56), 25)
        );

        sendButton = new Button(this);
        sendButton.setText("ارسال");
        sendButton.setTextColor(WHITE);
        sendButton.setBackground(
                shape(BLUE, 25)
        );

        sendButton.setOnClickListener(v -> sendMessage());

        inputPanel.addView(messageInput,
                new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(-2, 52);

        buttonParams.setMargins(10, 0, 0, 0);

        inputPanel.addView(sendButton, buttonParams);

        root.addView(inputPanel);

        setContentView(root);
    }

    private void addBubble(
            String message,
            boolean user) {

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        row.setGravity(
                user ? Gravity.RIGHT : Gravity.LEFT
        );

        TextView label = text(
                user ? "تو" : "SILVER",
                12,
                user ? SILVER : BLUE
        );

        label.setTypeface(null, Typeface.BOLD);
        label.setPadding(5, 0, 5, 6);

        TextView bubble = text(message, 16, WHITE);
        bubble.setPadding(16, 13, 16, 13);
        bubble.setBackground(
                shape(
                        user
                                ? Color.rgb(43, 74, 120)
                                : Color.rgb(30, 36, 49),
                        22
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

        params.setMargins(0, 0, 0, 18);

        chatLayout.addView(row, params);
    }

    private void showHistory() {

        chatLayout.removeAllViews();

        if (conversationHistory.length() == 0) {

            TextView welcome = text(
                    "سلام! من سیلور هستم.\n\n"
                    + "آماده‌ام تا در کنار تو باشم.\n"
                    + "چه کاری می‌تونم برات انجام بدم؟",
                    18,
                    SILVER
            );

            welcome.setGravity(Gravity.CENTER);
            welcome.setPadding(20, 70, 20, 70);

            chatLayout.addView(welcome);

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
                "تاریخچه مکالمات پاک شد",
                Toast.LENGTH_SHORT
        ).show();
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

        addBubble("در حال فکر کردن...", false);

        sendButton.setEnabled(false);
        sendButton.setText("...");

        String historyJson =
                conversationHistory.toString();

        executor.execute(() -> {

            String answer = askSilver(historyJson);

            runOnUiThread(() -> {

                addMessage("assistant", answer);

                showHistory();

                sendButton.setEnabled(true);
                sendButton.setText("ارسال");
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
                return "خطای سرور. HTTP " + status;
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
