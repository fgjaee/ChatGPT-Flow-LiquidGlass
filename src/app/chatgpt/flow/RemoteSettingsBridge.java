package app.chatgpt.flow;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Mirror only the two opt-in conversation flags into framework-owned preferences. */
final class RemoteSettingsBridge {
    private static final String TAG = "ChatGPTFlow";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static volatile SharedPreferences local;
    private static volatile XposedService service;
    private static boolean registered;
    private static final SharedPreferences.OnSharedPreferenceChangeListener CHANGE = (p,k) -> {
        if (k == null || ConversationExtras.SWIPE.equals(k) || ConversationExtras.AUTO_READ.equals(k)) sync();
    };

    static synchronized void start(SharedPreferences prefs) {
        if (local != prefs) {
            if (local != null) local.unregisterOnSharedPreferenceChangeListener(CHANGE);
            local = prefs;
            prefs.registerOnSharedPreferenceChangeListener(CHANGE);
        }
        if (!registered) {
            registered = true;
            try {
                XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener() {
                    @Override public void onServiceBind(XposedService s) {
                        service = s;
                        Log.i(TAG, "Native Xposed settings service connected");
                        sync();
                    }
                    @Override public void onServiceDied(XposedService s) {
                        if (service == s) service = null;
                        Log.w(TAG, "Native Xposed settings service disconnected");
                    }
                });
            } catch (RuntimeException | LinkageError e) {
                registered = false;
                Log.w(TAG, "Native Xposed service registration failed", e);
            }
        }
        sync();
    }

    static void sync() {
        WORK.execute(() -> {
            SharedPreferences p = local;
            XposedService s = service;
            if (p == null || s == null) return;
            try {
                boolean swipe = p.getBoolean(ConversationExtras.SWIPE, false);
                boolean read = p.getBoolean(ConversationExtras.AUTO_READ, false);
                boolean ok = s.getRemotePreferences("conversation_extras").edit()
                    .putBoolean(ConversationExtras.SWIPE, swipe)
                    .putBoolean(ConversationExtras.AUTO_READ, read)
                    .putBoolean("initialized", true).commit();
                Log.i(TAG, "Native settings sync=" + ok + "; swipe=" + swipe + "; autoRead=" + read);
            } catch (RuntimeException | LinkageError e) {
                Log.w(TAG, "Native settings sync failed", e);
            }
        });
    }
}
