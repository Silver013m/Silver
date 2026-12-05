
package com.silver.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.EditText;
import android.widget.Button;
import android.widget.Toast;

public class MainActivity extends Activity {

    private EditText messageInput;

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

        TextView welcome = new TextView(this);
        welcome.setText("سلام! من سیلور هستم.\nچطور می‌تونم کمکت کنم؟");
        welcome.setTextSize(21);
        welcome.setTextColor(Color.WHITE);
        welcome.setGravity(Gravity.CENTER);
        welcome.setPadding(0, 55, 0, 55);

        messageInput = new EditText(this);
        messageInput.setHint("پیامت رو اینجا بنویس...");
        messageInput.setTextColor(Color.WHITE);
        messageInput.setHintTextColor(Color.GRAY);
        messageInput.setTextSize(16);
        messageInput.setPadding(18, 15, 18, 15);
        messageInput.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        messageInput.setBackgroundColor(Color.rgb(35, 44, 60));

        Button sendButton = new Button(this);
        sendButton.setText("ارسال پیام");
        sendButton.setOnClickListener(v -> {
            String message = messageInput.getText().toString().trim();

            if (message.isEmpty()) {
                Toast.makeText(this, "اول پیامت رو بنویس", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,
                    "اتصال هوش مصنوعی در مرحله بعد فعال می‌شود",
                    Toast.LENGTH_LONG).show();
            }
        });

        Button voiceButton = new Button(this);
        voiceButton.setText("🎙 صحبت با سیلور");
        voiceButton.setOnClickListener(v ->
            Toast.makeText(this,
                "قابلیت صوتی به‌زودی فعال می‌شود",
                Toast.LENGTH_SHORT).show()
        );

        root.addView(logo);
        root.addView(subtitle);

        root.addView(welcome,
            new LinearLayout.LayoutParams(
                -1, 0, 1
            ));

        root.addView(messageInput,
            new LinearLayout.LayoutParams(-1, 55));

        root.addView(sendButton);
        root.addView(voiceButton);

        setContentView(root);
    }
}
