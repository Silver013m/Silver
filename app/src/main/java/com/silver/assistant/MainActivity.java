
package com.silver.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.Toast;
import android.widget.ScrollView;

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

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private final Handler mainHandler =
            new Handler(Looper.getMainLooper());

    private static final String SERVER_URL =
            "https://silver-ai.ali23456789mano.workers.dev/";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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
        conversationView.setText(
                "سلام! من سیلور هستم.\nچطور می‌تونم کمکت کنم؟"
        );
        conversationView.setTextSize(18);
        conversationView.setTextColor(Color.WHITE);
        conversationView.setGravity(Gravity.TOP | Gravity.RIGHT);
        conversationView.setTextDirection(View.TEXT_DIRECTION_RTL);
        conversationView.setPadding(12, 35, 12, 25);

        ScrollView scrollView = new ScrollView(this);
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
                new LinearLayout.LayoutParams(
                        -1, 0, 1
                ));

        root.addView(messageInput,
                new LinearLayout.LayoutParams(-1, 55));

        root.addView(sendButton);
        root.addView(voiceButton);

        setContentView(root);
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
                        Context.INPUT_METHOD_SERVICE
                );

        if (imm != null) {
            imm.hideSoftInputFromWindow(
                    messageInput.getWindowToken(), 0
            );
        }

        conversationView.append("\n\nتو:\n" + message);
        conversationView.append("\n\nسیلور: در حال فکر کردن...");

        sendButton.setEnabled(false);
        sendButton.setText("در حال ارسال...");

        ScrollView parent =
                (ScrollView) conversationView.getParent();

        parent.post(() -> parent.fullScroll(View.FOCUS_DOWN));

        executor.execute(() -> {

            String answer = askSilver(message);

            mainHandler.post(() -> {

                String current =
                        conversationView.getText().toString();

                current = current.replace(
                        "سیلور: در حال فکر کردن...",
                        "سیلور:\n" + answer
                );

                conversationView.setText(current);

                sendButton.setEnabled(true);
                sendButton.setText("ارسال پیام");

                parent.post(() ->
                        parent.fullScroll(View.FOCUS_DOWN)
                );
            });
        });
    }

    private String askSilver(String message) {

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
                    "Content-Type", "application/json; charset=UTF-8"
            );

            JSONObject requestBody = new JSONObject();
            requestBody.put("message", message);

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
                return "پاسخی از سرور دریافت نشد.";
            }

            StringBuilder response = new StringBuilder();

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

                return result.optString(
                        "reply",
                        "پاسخ خالی از سرور دریافت شد."
                );

            } else {

                return "خطای سرور: " +
                        result.optString(
                                "error",
                                "خطای ناشناخته"
                        );
            }

        } catch (Exception e) {

    return "جزئیات خطا: " +
            e.getClass().getSimpleName() +
            "\n" +
            String.valueOf(e.getMessage());

        }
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
