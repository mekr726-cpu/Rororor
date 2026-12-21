package com.lab.ransomsim;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class LockActivity extends Activity {

    private static final String UNLOCK_CODE = "hacker123";
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        root.setBackgroundColor(Color.parseColor("#0B0F14"));

        TextView title = new TextView(this);
        title.setText("ملفاتك مشفّرة!");
        title.setTextColor(Color.parseColor("#FF3B30"));
        title.setTextSize(26);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("هذه محاكاة تعليمية فقط — لا يوجد أي طلب دفع حقيقي.\n\n"
                + "رمز الفتح التجريبي: hacker123");
        note.setTextColor(Color.WHITE);
        note.setTextSize(16);
        root.addView(note);

        statusView = new TextView(this);
        statusView.setTextColor(Color.parseColor("#FFCC00"));
        statusView.setTextSize(18);
        root.addView(statusView);

        EditText input = new EditText(this);
        input.setHint("أدخل رمز الفتح");
        root.addView(input);

        Button unlock = new Button(this);
        unlock.setText("فك القفل");
        unlock.setOnClickListener(v -> {
            if (UNLOCK_CODE.equals(input.getText().toString().trim())) {
                finish();
            } else {
                statusView.setText("رمز خاطئ — حاول مرة أخرى");
            }
        });
        root.addView(unlock);

        setContentView(root);

        new CountDownTimer(24L * 3600L * 1000L, 1000) {
            @Override public void onTick(long ms) {
                long s = ms / 1000;
                statusView.setText(String.format("المؤقت: %02d:%02d:%02d",
                        s / 3600, (s % 3600) / 60, s % 60));
            }
            @Override public void onFinish() { }
        }.start();
    }

    @Override
    public void onBackPressed() {
        // منع زر الرجوع لمحاكاة القفل
    }
}
