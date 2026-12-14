package app.chatgpt.flow;

import android.content.SharedPreferences;
import android.util.Log;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Mirror allowlisted conversation and appearance settings into framework-owned preferences. */
final class RemoteSettingsBridge {
    private static final String TAG = "ChatGPTFlow";
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    private static volatile SharedPreferences local;
    private static volatile XposedService service;
    private static boolean registered;
    private static final SharedPreferences.OnSharedPreferenceChangeListener CHANGE = (p,k) -> {
        sync();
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
                SharedPreferences.Editor visual = s.getRemotePreferences("visual_appearance").edit();
                visual.putBoolean("enabled",p.getBoolean("enabled",true))
                    .putInt(AppearanceStyle.KEY,AppearanceStyle.style(p.getInt(AppearanceStyle.KEY,AppearanceStyle.GLASS)))
                    .putInt(AppearanceStyle.TONE_KEY,AppearanceStyle.tone(p.getInt(AppearanceStyle.TONE_KEY,AppearanceStyle.SYSTEM)))
                    .putBoolean(AppearanceStyle.DYNAMIC_KEY,p.getBoolean(AppearanceStyle.DYNAMIC_KEY,true))
                    .putBoolean("ime_compat",p.getBoolean("ime_compat",false))
                    .putBoolean("glass_enabled",p.getBoolean("glass_enabled",true))
                    .putBoolean(SettingsProvider.LIQUID_GLASS_PREF,SettingsProvider.liquidGlassEnabled(p))
                    .putBoolean("footer_frosted",p.getBoolean("footer_frosted",true))
                    .putBoolean(FlowModule.HIGH_REFRESH_KEY,p.getBoolean(FlowModule.HIGH_REFRESH_KEY,false))
                    .putBoolean(FlowModule.PERFORMANCE_MODE_KEY,p.getBoolean(FlowModule.PERFORMANCE_MODE_KEY,true))
                    .putBoolean(GravityTilt.PREF_KEY,p.getBoolean(GravityTilt.PREF_KEY,false))
                    .putInt("speed",p.getInt("speed",55))
                    .putInt("strength",p.getInt("strength",70))
                    .putInt("glass_blur",p.getInt("glass_blur",22))
                    .putInt("glass_tint",p.getInt("glass_tint",38))
                    .putInt(ComposerOptics.TRANSPARENCY_KEY,p.getInt(ComposerOptics.TRANSPARENCY_KEY,ComposerOptics.DEFAULT_TRANSPARENCY))
                    .putInt(ComposerOptics.REFRACTION_KEY,p.getInt(ComposerOptics.REFRACTION_KEY,ComposerOptics.DEFAULT_REFRACTION))
                    .putInt(ComposerOptics.DISPERSION_KEY,p.getInt(ComposerOptics.DISPERSION_KEY,ComposerOptics.DEFAULT_DISPERSION))
                    .putInt(ComposerOptics.HIGHLIGHT_KEY,p.getInt(ComposerOptics.HIGHLIGHT_KEY,ComposerOptics.DEFAULT_HIGHLIGHT))
                    .putBoolean("initialized",true);
                Log.i(TAG,"Native appearance sync="+visual.commit());
            } catch (RuntimeException | LinkageError e) {
                Log.w(TAG, "Native settings sync failed", e);
            }
        });
    }
}
