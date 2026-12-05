
package com.silver.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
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
    private TextView conversationView;
    private Button sendButton;
    private ScrollView scrollView;

    private JSONArray conversationHistory = new JSONArray();

    private SharedPreferences preferences;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private static final String SERVER_URL =
            "https://silver-ai.ali23456789mano.workers.dev/";

    private static final String MEMORY_KEY = "silver_chat_history";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = getSharedPreferences(
                "SILVER_MEMORY",
                MODE_PRIVATE
        );

        loadMemory();

        getWindow().setStatusBarColor(Color.rgb(12, 18, 30));
        getWindow().setNavigationBarColor(Color.rgb(12, 18, 30));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(28, 35, 28, 28);
        root.setBackgroundColor(Color.rgb(12, 18, 30));

        TextView logo = new TextView(this);
        logo.setText("SILVER");
        logo.setTextSize(36);
        logo.setTextColor(Color.WHITE);
        logo.setGravity(Gravity.CENTER);
        logo.setLetterSpacing(0.15f);

        TextView subtitle = new TextView(this);
        subtitle.setText("دستیار هوشمند شخصی تو");
        subtitle.setTextSize(17);
        subtitle.setTextColor(Color.LTGRAY);
        subtitle.setGravity(Gravity.CENTER);

        conversationView = new TextView(this);
        conversationView.setTextSize(18);
        conversationView.setTextColor(Color.WHITE);
        conversationView.setGravity(Gravity.TOP | Gravity.RIGHT);
        conversationView.setTextDirection(View.TEXT_DIRECTION_RTL);
        conversationView.setPadding(12, 35, 12, 25);

        scrollView = new ScrollView(this);
        scrollView.addView(conversationView);

        messageInput = new EditText(this);
        messageInput.setHint("پیامت رو اینجا بنویس...");
        messageInput.setTextColor(Color.WHITE);
        messageInput.setHintTextColor(Color.GRAY);
        messageInput.setTextSize(16);
        messageInput.setPadding(18, 15, 18, 15);
        messageInput.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        messageInput.setTextDirection(View.TEXT_DIRECTION_RTL);
        messageInput.setBackgroundColor(Color.rgb(35, 44, 60));

        sendButton = new Button(this);
        sendButton.setText("ارسال پیام");
        sendButton.setOnClickListener(v -> sendMessage());

        Button voiceButton = new Button(this);
        voiceButton.setText("🎙 صحبت با سیلور");
        voiceButton.setOnClickListener(v ->
                Toast.makeText(this,
                        "قابلیت صوتی در مرحله بعد فعال می‌شود",
                        Toast.LENGTH_SHORT).show()
        );

        root.addView(logo);
        root.addView(subtitle);

        root.addView(scrollView,
                new LinearLayout.LayoutParams(-1, 0, 1));

        root.addView(messageInput,
                new LinearLayout.LayoutParams(-1, 55));

        root.addView(sendButton);
        root.addView(voiceButton);

        setContentView(root);

        refreshConversation();

    }

    private void loadMemory() {

        try {
            String saved = preferences.getString(
                    MEMORY_KEY, "[]"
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
            Toast.makeText(this,
                    "ذخیره مکالمه انجام نشد",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshConversation() {

        StringBuilder display = new StringBuilder();

        if (conversationHistory.length() == 0) {

            display.append(
                    "سلام! من سیلور هستم.\nچطور می‌تونم کمکت کنم؟"
            );

        } else {

            for (int i = 0;
                 i < conversationHistory.length();
                 i++) {

                JSONObject item =
                        conversationHistory.optJSONObject(i);

                if (item == null) continue;

                String role = item.optString("role");
                String content = item.optString("content");

                if ("user".equals(role)) {
                    display.append("\n\nتو:\n");
                } else {
                    display.append("\n\nسیلور:\n");
                }

                display.append(content);
            }
        }

        conversationView.setText(display.toString());

        scrollView.post(() ->
                scrollView.fullScroll(View.FOCUS_DOWN));
    }

    private void sendMessage() {

        String message =
                messageInput.getText().toString().trim();

        if (message.isEmpty()) {
            Toast.makeText(this,
                    "اول پیامت رو بنویس",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        messageInput.setText("");

        InputMethodManager imm =
                (InputMethodManager) getSystemService(
                        Context.INPUT_METHOD_SERVICE);

        if (imm != null) {
            imm.hideSoftInputFromWindow(
                    messageInput.getWindowToken(), 0);
        }

        addMessage("user", message);

        refreshConversation();

        conversationView.append(
                "\n\nسیلور: در حال فکر کردن..."
        );

        sendButton.setEnabled(false);
        sendButton.setText("در حال ارسال...");

        final String historyJson =
                conversationHistory.toString();

        executor.execute(() -> {

            String answer = askSilver(historyJson);

            runOnUiThread(() -> {

                addMessage("assistant", answer);

                refreshConversation();

                sendButton.setEnabled(true);
                sendButton.setText("ارسال پیام");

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

            JSONArray history =
                    new JSONArray(historyJson);

            JSONObject requestBody = new JSONObject();

            requestBody.put("messages", history);

            byte[] data = requestBody.toString().getBytes(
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
                return "خطای سرور. کد HTTP: " + status;
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader =
                         new BufferedReader(
                                 new InputStreamReader(
                                         input,
                                         StandardCharsets.UTF_8
                                 ))) {

                String line;

                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONObject result =
                    new JSONObject(response.toString());

            if (status >= 200 && status < 300) {

                String reply = result.optString("reply", "");

                if (reply.isEmpty()) {
                    return "سرور پاسخ متنی ارسال نکرد.";
                }

                return reply;

            } else {

                return "خطای سرور (HTTP " + status + "):\n" +
                        result.optString(
                                "error",
                                response.toString()
                        );
            }

        } catch (Exception e) {

            return "خطای ارتباط:\n" +
                    e.getClass().getSimpleName() +
                    "\n" +
                    String.valueOf(e.getMessage());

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
