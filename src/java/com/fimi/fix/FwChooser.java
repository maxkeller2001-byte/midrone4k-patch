package com.fimi.fix;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Extras screen: choose the gimbal firmware to flash and the app language. */
public class FwChooser extends Activity implements View.OnClickListener {
    private static final int ID_SYS = 1, ID_DE = 2, ID_EN = 3, ID_START = 4;
    private TextView status;
    private TextView langStatus;

    private static File dir() {
        return new File(Environment.getExternalStorageDirectory(), "MiDrone/firmware");
    }

    private static int version(File f) {
        try {
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[4];
            int n = in.read(b);
            in.close();
            if (n == 4) return (b[2] & 0xff) | ((b[3] & 0xff) << 8);
        } catch (Throwable t) {
        }
        return -1;
    }

    private String tr(String de, String en) {
        return Lang.german(this) ? de : en;
    }

    private String statusText() {
        int v = version(new File(dir(), "MI_GC_4K"));
        if (v <= 0) return tr("Aktive Gimbal-Datei: keine", "Active gimbal file: none");
        String who = (v == 2006) ? tr(" (Drohne)", " (drone)") : (v == 2030 ? tr(" (Handgriff)", " (handheld)") : "");
        return tr("Aktive Gimbal-Datei: ", "Active gimbal file: ") + v + who;
    }

    private String langText() {
        String c = Lang.choice(this);
        String n = "de".equals(c) ? "Deutsch" : ("en".equals(c) ? "English" : tr("wie System", "follow system"));
        return tr("Sprache: ", "Language: ") + n;
    }

    private TextView text(LinearLayout ll, String s, float size, int top, int bottom) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setPadding(0, top, 0, bottom);
        ll.addView(t);
        return t;
    }

    private void button(LinearLayout ll, String s, int id) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setId(id);
        b.setOnClickListener(this);
        ll.addView(b);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Lang.apply(this);
        setTitle("MiDrone Extras");
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        int q = p / 2;
        ll.setPadding(p, p, p, p);

        text(ll, tr("Gimbal-Firmware", "Gimbal firmware"), 20, 0, 0);
        status = text(ll, "", 15, q, q);
        button(ll, tr("Drohne \u2013 Gimbal 2006", "Drone \u2013 gimbal 2006"), 2006);
        button(ll, tr("Handgriff \u2013 Gimbal 2030", "Handheld \u2013 gimbal 2030"), 2030);
        text(ll, tr("Nach der Auswahl die Mi-Drone-App \u00f6ffnen, das Ger\u00e4t verbinden und die Firmware-Pr\u00fcfung aufrufen. Die gew\u00e4hlte Version wird dann aufgespielt.",
                "After choosing, open the Mi Drone app, connect the device and run the firmware check. The chosen version is then installed."), 13, q, p);

        text(ll, tr("Sprache", "Language"), 20, 0, 0);
        langStatus = text(ll, "", 15, q, q);
        button(ll, tr("Wie System", "Follow system"), ID_SYS);
        button(ll, "Deutsch", ID_DE);
        button(ll, "English", ID_EN);
        text(ll, tr("Gilt auch f\u00fcr die Sprachansagen.", "Also applies to the voice announcements."), 13, q, p);

        button(ll, tr("Mi Drone starten", "Start Mi Drone"), ID_START);

        ScrollView sv = new ScrollView(this);
        sv.addView(ll);
        setContentView(sv);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        status.setText(statusText());
        langStatus.setText(langText());
    }

    private void startMain() {
        try {
            Intent i = new Intent();
            i.setClassName(getPackageName(), "com.fimi.soul.module.login.LaunchedActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, String.valueOf(t.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onClick(View v) {
        int id = v.getId();
        if (id == ID_START) {
            startMain();
            return;
        }
        if (id == ID_SYS || id == ID_DE || id == ID_EN) {
            Lang.setChoice(this, id == ID_DE ? "de" : (id == ID_EN ? "en" : ""));
            Lang.apply(getApplicationContext());
            Lang.apply(this);
            recreate();
            return;
        }
        String src = (id == 2006) ? "MI_GC_4K.2006" : "MI_GC_4K.2030";
        File dir = dir();
        File s = new File(dir, src);
        File d = new File(dir, "MI_GC_4K");
        try {
            if (!s.exists()) {
                Toast.makeText(this, tr("Datei fehlt: ", "File missing: ") + src, Toast.LENGTH_LONG).show();
                return;
            }
            copy(s, d);
            new File(dir, "MI_GC_4K.crc").delete();
            Toast.makeText(this, tr("Gew\u00e4hlt: Gimbal ", "Selected: gimbal ") + id, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, tr("Fehler: ", "Error: ") + t.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private static void copy(File s, File d) throws Exception {
        InputStream in = new FileInputStream(s);
        OutputStream out = new FileOutputStream(d);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        out.flush();
        out.close();
        in.close();
    }
}
