package com.fimi.fix;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentCallbacks;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import java.util.HashMap;
import java.util.Locale;

/** App language: "" = follow the system, "de" = German, "en" = English. */
public class Lang implements Application.ActivityLifecycleCallbacks, ComponentCallbacks {
    private static final String PREF = "netfix";
    private static final String KEY = "lang";
    private static Application app;
    private static final HashMap<String, String> EN = new HashMap<String, String>();

    static {
        EN.put(" Min. zuvor", " min ago");
        EN.put("dd.MM.  HH:mm", "dd/MM  HH:mm");
        EN.put("Heute", "Today");
        EN.put("Gerade eben", "Just now");
        EN.put("Fehler", "Error");
        EN.put("Sonntag", "Sunday");
        EN.put("Montag", "Monday");
        EN.put("Dienstag", "Tuesday");
        EN.put("Mittwoch", "Wednesday");
        EN.put("Donnerstag", "Thursday");
        EN.put("Freitag", "Friday");
        EN.put("Samstag", "Saturday");
        EN.put("Download fehlgeschlagen", "Download failed");
        EN.put("Zeit\u00fcberschreitung bei Kameraverbindung", "Camera connection timed out");
        EN.put("Wetter nicht abrufbar", "Weather unavailable");
        EN.put("Maximale H\u00f6he fast erreicht, bitte Gimbal-Winkel anpassen", "Near maximum altitude, please adjust the gimbal angle");
        EN.put("0 Fotos", "0 photos");
        EN.put(" Fotos", " photos");
        EN.put("Bitte Wegpunkt festlegen", "Please set a waypoint");
        EN.put("Daten werden geladen", "Loading data");
        EN.put("Erfolgreich, Repeater startet neu", "Done, repeater is restarting");
        EN.put("Vorgang fehlgeschlagen", "Operation failed");
        EN.put("Neustart beginnt", "Restarting");
        EN.put("Zur\u00fccksetzen fehlgeschlagen, bitte Verbindung zur Fernsteuerung pr\u00fcfen", "Reset failed, please check the remote connection");
        EN.put("Einstellung gespeichert", "Setting saved");
        EN.put("Einstellung fehlgeschlagen, bitte Repeater-Netzwerk pr\u00fcfen", "Setting failed, please check the repeater network");
        EN.put("Werkseinstellungen", "Factory settings");
        EN.put("Wiederherstellen", "Restore");
        EN.put("Kein Netzwerk", "No network");
    }

    public static void init(Application a) {
        try {
            app = a;
            apply(a);
            Lang l = new Lang();
            a.registerActivityLifecycleCallbacks(l);
            a.registerComponentCallbacks(l);
        } catch (Throwable t) {
        }
    }

    public static Context app() {
        return app;
    }

    public static String choice(Context c) {
        try {
            return c.getSharedPreferences(PREF, 0).getString(KEY, "");
        } catch (Throwable t) {
            return "";
        }
    }

    public static void setChoice(Context c, String v) {
        c.getSharedPreferences(PREF, 0).edit().putString(KEY, v).commit();
    }

    private static Locale system() {
        return Resources.getSystem().getConfiguration().locale;
    }

    /** Locale the resources should use. */
    public static Locale target(Context c) {
        String ch = choice(c);
        if ("de".equals(ch)) return Locale.GERMANY;
        if ("en".equals(ch)) return Locale.UK;
        return system();
    }

    public static boolean german(Context c) {
        return "de".equals(target(c).getLanguage());
    }

    /** Locale for speech output: German or English, matching what the screen shows. */
    public static Locale speech(Context c) {
        Locale t = target(c);
        String l = t.getLanguage();
        if ("de".equals(l) || "en".equals(l)) return t;
        return Locale.UK;
    }

    public static void apply(Context c) {
        try {
            Locale l = target(c);
            Resources r = c.getResources();
            Configuration cf = new Configuration(r.getConfiguration());
            if (l.equals(cf.locale)) return;
            cf.setLocale(l);
            r.updateConfiguration(cf, r.getDisplayMetrics());
        } catch (Throwable t) {
        }
    }

    /** Translates a German text that is fixed in the code when the app runs in English. */
    /** Readable firmware name for the update screens; the names from the server are unreadable. */
    public static String fw(int id, String orig) {
        try {
            boolean de = app == null || german(app);
            switch (id) {
                case 0: return de ? "Flugsteuerung" : "Flight controller";
                case 1: return de ? "Fernsteuerung" : "Remote controller";
                case 2: return de ? "Empf\u00e4nger" : "Receiver";
                case 3: case 12: return "Gimbal";
                case 4: case 13: return de ? "Kamera" : "Camera";
                case 5: return de ? "WLAN-Modul" : "Wi-Fi module";
                case 9: return de ? "Optischer Fluss" : "Optical flow";
                case 10: return de ? "Flugverbotszonen" : "No-fly zones";
                case 11: return de ? "Relais" : "Relay";
            }
            if (orig != null && orig.length() > 0) {
                boolean ok = true;
                for (int i = 0; i < orig.length(); i++) {
                    char c = orig.charAt(i);
                    if (c == '?' || c > 0x7e) { ok = false; break; }
                }
                if (ok) return orig;
            }
            return "Firmware " + id;
        } catch (Throwable e) {
            return orig;
        }
    }

    /** Update notes from the server are unreadable (question marks); show a plain text instead. */
    public static String notes(String orig) {
        try {
            if (orig == null) return "";
            boolean bad = orig.indexOf("??") >= 0;
            for (int i = 0; !bad && i < orig.length(); i++) {
                if (orig.charAt(i) > 0x2000) bad = true;
            }
            if (!bad) return orig;
            return (app == null || german(app)) ? "Firmware-Update" : "Firmware update";
        } catch (Throwable e) {
            return orig;
        }
    }

    public static String t(String s) {
        try {
            if (s == null || app == null || german(app)) return s;
            String e = EN.get(s);
            return e != null ? e : s;
        } catch (Throwable t) {
            return s;
        }
    }

    public void onActivityCreated(Activity a, Bundle b) {
        apply(a);
        if (app != null) apply(app);
    }

    public void onActivityStarted(Activity a) {
    }

    public void onActivityResumed(Activity a) {
        UiFix.watch(a);
    }

    public void onActivityPaused(Activity a) {
    }

    public void onActivityStopped(Activity a) {
    }

    public void onActivitySaveInstanceState(Activity a, Bundle b) {
    }

    public void onActivityDestroyed(Activity a) {
    }

    public void onConfigurationChanged(Configuration c) {
        if (app != null) apply(app);
    }

    public void onLowMemory() {
    }
}
