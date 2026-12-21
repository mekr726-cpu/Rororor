package com.lab.ransomsim;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class MainActivity extends Activity {

    private static final String PREFS = "lab_prefs";
    private static final String PREF_KEY = "aes_key_b64";
    private static final int IV_LEN = 12;

    private TextView logView;
    private File labDir;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // المجلد التجريبي داخل التخزين الخاص بالتطبيق (لا يمسّ ملفات المستخدم)
        labDir = new File(getFilesDir(), "lab");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("RansomSim – مختبر تعليمي");
        title.setTextSize(20);
        root.addView(title);

        logView = new TextView(this);
        logView.setTextSize(13);
        logView.setText("جاهز. المجلد التجريبي: " + labDir.getAbsolutePath());
        ScrollView sv = new ScrollView(this);
        sv.addView(logView);
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        addButton(root, "1) إنشاء ملفات تجريبية", v -> prepareLab());
        addButton(root, "2) تشفير AES-256-GCM", v -> encryptLab());
        addButton(root, "3) فك التشفير", v -> decryptLab());
        addButton(root, "4) عرض شاشة الفدية (محاكاة)", v ->
                startActivity(new Intent(this, LockActivity.class)));

        setContentView(root);
    }

    private void addButton(LinearLayout parent, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        parent.addView(b);
    }

    private void log(String s) {
        logView.append("\n" + s);
    }

    // ---------- الخطوة 1 ----------
    private void prepareLab() {
        if (!labDir.exists() && !labDir.mkdirs()) {
            log("تعذّر إنشاء المجلد");
            return;
        }
        try {
            for (int i = 1; i <= 3; i++) {
                File f = new File(labDir, "note_" + i + ".txt");
                if (!f.exists()) {
                    writeBytes(f, ("ملف تجريبي رقم " + i + " — محتوى وهمي للاختبار\n").getBytes("UTF-8"));
                }
            }
            File[] list = labDir.listFiles();
            log("تم التجهيز: " + (list == null ? 0 : list.length) + " عنصرًا في المجلد");
        } catch (Exception e) {
            log("خطأ: " + e.getMessage());
        }
    }

    // ---------- الخطوة 2 ----------
    private void encryptLab() {
        File[] files = labDir.listFiles();
        if (files == null || files.length == 0) {
            log("لا توجد ملفات — نفّذ الخطوة 1 أولًا");
            return;
        }
        int done = 0;
        try {
            byte[] key = getOrCreateKey();
            for (File f : files) {
                if (!f.isFile() || f.getName().endsWith(".locked")) continue;

                byte[] plain = readBytes(f);
                byte[] iv = new byte[IV_LEN];
                new SecureRandom().nextBytes(iv);

                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                        new GCMParameterSpec(128, iv));
                byte[] ct = c.doFinal(plain);

                byte[] out = new byte[IV_LEN + ct.length];
                System.arraycopy(iv, 0, out, 0, IV_LEN);
                System.arraycopy(ct, 0, out, IV_LEN, ct.length);

                File locked = new File(f.getParentFile(), f.getName() + ".locked");
                writeBytes(locked, out);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                done++;
            }
            log("تم تشفير " + done + " ملف — الامتداد: .locked");
            log("المفتاح محفوظ في SharedPreferences (للمختبر فقط، ليس تصميمًا آمنًا)");
        } catch (Exception e) {
            log("خطأ في التشفير: " + e.getMessage());
        }
    }

    // ---------- الخطوة 3 ----------
    private void decryptLab() {
        File[] files = labDir.listFiles();
        if (files == null) return;
        int done = 0;
        try {
            byte[] key = getOrCreateKey();
            for (File f : files) {
                if (!f.isFile() || !f.getName().endsWith(".locked")) continue;

                byte[] data = readBytes(f);
                if (data.length <= IV_LEN) continue;

                byte[] iv = new byte[IV_LEN];
                System.arraycopy(data, 0, iv, 0, IV_LEN);
                byte[] ct = new byte[data.length - IV_LEN];
                System.arraycopy(data, IV_LEN, ct, 0, ct.length);

                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                        new GCMParameterSpec(128, iv));
                byte[] plain = c.doFinal(ct);

                String original = f.getName().substring(0, f.getName().length() - ".locked".length());
                File out = new File(f.getParentFile(), original);
                writeBytes(out, plain);
                //noinspection ResultOfMethodCallIgnored
                f.delete();
                done++;
            }
            log("تم فك تشفير " + done + " ملف واستعادة الأسماء الأصلية");
        } catch (Exception e) {
            log("خطأ في فك التشفير: " + e.getMessage());
        }
    }

    // ---------- أدوات ----------
    private byte[] getOrCreateKey() {
        SharedPreferences sp = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(PREF_KEY, null);
        if (saved != null) {
            return Base64.decode(saved, Base64.NO_WRAP);
        }
        byte[] key = new byte[32]; // AES-256
        new SecureRandom().nextBytes(key);
        sp.edit().putString(PREF_KEY, Base64.encodeToString(key, Base64.NO_WRAP)).apply();
        return key;
    }

    private static byte[] readBytes(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toByteArray();
        }
    }

    private static void writeBytes(File f, byte[] data) throws Exception {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(data);
            out.flush();
        }
    }
}
