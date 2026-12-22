package com.fimi.fix;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;
import java.util.HashMap;
import java.util.Locale;

/** Speaks the app's announcements with the Android speech engine instead of the Chinese one. */
public class Speech extends UtteranceProgressListener implements TextToSpeech.OnInitListener {
    private static Speech s;
    private TextToSpeech tts;
    private boolean ready;
    private boolean failed;
    private String pending;
    private Context ctx;
    private Locale lang;
    private com.fimi.kernel.d.b owner;
    private final Handler main = new Handler(Looper.getMainLooper());

    public static synchronized void say(com.fimi.kernel.d.b owner, Context c, String text, boolean flush) {
        try {
            if (text == null || c == null || text.trim().length() == 0) return;
            if (s == null) {
                s = new Speech();
                s.ctx = c.getApplicationContext();
                s.owner = owner;
                s.pending = text;
                s.tts = new TextToSpeech(s.ctx, s);
                return;
            }
            s.owner = owner;
            if (s.failed) return;
            if (!s.ready) {
                s.pending = text;
                return;
            }
            s.speak(text, flush);
        } catch (Throwable t) {
            Log.w("NetFix", "speech failed", t);
        }
    }

    public static synchronized void stop() {
        try {
            if (s != null && s.ready) s.tts.stop();
        } catch (Throwable t) {
        }
    }

    private void speak(String text, boolean flush) {
        Locale want = Lang.speech(ctx);
        if (!want.equals(lang)) {
            int r = tts.setLanguage(want);
            if (r < 0) tts.setLanguage(Locale.getDefault());
            lang = want;
        }
        HashMap<String, String> p = new HashMap<String, String>();
        p.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "midrone");
        tts.speak(text, flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD, p);
    }

    public void onInit(int status) {
        synchronized (Speech.class) {
            try {
                if (status != TextToSpeech.SUCCESS) {
                    failed = true;
                    Log.w("NetFix", "no speech engine, status " + status);
                    return;
                }
                tts.setOnUtteranceProgressListener(this);
                ready = true;
                Log.i("NetFix", "speech ready");
                if (pending != null) {
                    String t = pending;
                    pending = null;
                    speak(t, false);
                }
            } catch (Throwable t) {
                Log.w("NetFix", "speech init failed", t);
            }
        }
    }

    private void tell(final boolean start, final String id) {
        final com.fimi.kernel.d.b o = owner;
        if (o == null) return;
        main.post(new Runnable() {
            public void run() {
                try {
                    if (start) o.onSpeechStart(id);
                    else o.onSpeechFinish(id);
                } catch (Throwable t) {
                }
            }
        });
    }

    public void onStart(String id) {
        tell(true, id);
    }

    public void onDone(String id) {
        tell(false, id);
    }

    public void onError(String id) {
        tell(false, id);
    }
}
