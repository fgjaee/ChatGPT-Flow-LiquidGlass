package app.chatgpt.flow;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/** Module settings, diagnostics, floating Liquid Glass bottom bar, and interactive optical sandbox. */
public final class MainActivity extends Activity {
    private static final long TAB_DURATION = 320;
    private static final String VERSION = "1.0.33-lg.3.en12";
    private static final AtomicBoolean RESTARTING = new AtomicBoolean();
    private static final List<String> CONTROL_IDS = Arrays.asList(
            "enabled", "speed", "strength", "glass_enabled", "glass_blur", "glass_tint",
            "footer_frosted", "ime_compat", SettingsProvider.LIQUID_GLASS_PREF,
            ComposerOptics.TRANSPARENCY_KEY, ComposerOptics.REFRACTION_KEY,
            ComposerOptics.DISPERSION_KEY, ComposerOptics.HIGHLIGHT_KEY,
            FlowModule.PERFORMANCE_MODE_KEY, FlowModule.HIGH_REFRESH_KEY, GravityTilt.PREF_KEY,
            ConversationExtras.SWIPE, ConversationExtras.AUTO_READ, AppearanceStyle.DYNAMIC_KEY
    );
    private static WeakReference<MainActivity> activeSettings = new WeakReference<>(null);

    private SharedPreferences prefs;
    private ComposerOptics composerOptics;
    private final GravityTilt previewGravity = new GravityTilt();
    private Preview preview;
    private boolean dark;
    private int interfaceStyle=AppearanceStyle.GLASS;
    private boolean opticalStyle(){return interfaceStyle==AppearanceStyle.GLASS;}
    private int text, muted, background, surface, subtle, accent, accentSoft, line, okColor, warnColor;
    private FrameLayout pages;
    private ScrollView scroll;
    private ScrollView outgoingPage;
    private ValueAnimator pageAnimation, navAnimation, pressAnimation;
    private LiquidNavBar liquidNav;
    private View navIndicator;
    private LinearLayout navRow;
    private float indicatorIndex = 0f;
    private float dropletPress = 0f;
    private float dropletTilt = 0f;
    private TextView restartButton;
    private TextView hookStatusValue, versionStatusValue;
    private int page = -1;
    private final int[] offsets = new int[3];
    private final LinearLayout[] navItems = new LinearLayout[3];
    private final TextView[] navLabels = new TextView[3];
    private final Icon[] navIcons = new Icon[3];
    private TextView effectLabel;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences(SettingsProvider.PREFS, 0);
        PreferenceMigration.importOnce(this, prefs);
        interfaceStyle=AppearanceStyle.style(prefs.getInt(AppearanceStyle.KEY,AppearanceStyle.GLASS));
        dark = AppearanceStyle.dark(AppearanceStyle.tone(prefs.getInt(AppearanceStyle.TONE_KEY,AppearanceStyle.SYSTEM)),
                (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
        int theme = getResources().getIdentifier(dark ? "Theme.Material.NoActionBar" : "Theme.Material.Light.NoActionBar", "style", "android");
        if (theme != 0) setTheme(theme);
        SettingsProvider.ensureClearDefaults(prefs);
        SettingsProvider.liquidGlassEnabled(prefs);
        RemoteSettingsBridge.start(prefs);
        readComposerOptics();

        AppearanceStyle.Colors colors=AndroidThemeColors.resolve(this,interfaceStyle,dark,prefs.getBoolean(AppearanceStyle.DYNAMIC_KEY,true));
        text=colors.text;muted=colors.muted;background=colors.background;surface=colors.surface;
        subtle=colors.subtle;accent=colors.accent;accentSoft=colors.accentSoft;line=colors.line;
        okColor = dark ? 0xff4ade80 : 0xff15803d;
        warnColor = dark ? 0xfffbbf24 : 0xffb45309;
        systemBars();

        previewGravity.setCallback(() -> {
            if (preview != null) preview.invalidate();
            if (liquidNav != null) liquidNav.invalidate();
        });

        FrameLayout root = new FrameLayout(this);
        root.setClipChildren(false);
        root.setBackgroundColor(background);

        pages = new FrameLayout(this);
        root.addView(pages, new FrameLayout.LayoutParams(-1, -1));

        liquidNav = new LiquidNavBar(this);
        if (!opticalStyle() || Build.VERSION.SDK_INT < 33) {
            liquidNav.setBackground(round(surface, 30));
            navIndicator = new View(this);
            navIndicator.setBackground(round(accentSoft, 24));
            liquidNav.addView(navIndicator, new FrameLayout.LayoutParams(0, dp(54)));
        }
        navRow = new LinearLayout(this);
        navRow.setGravity(Gravity.CENTER);
        navRow.setPadding(dp(10), dp(12), dp(10), dp(12));
        liquidNav.addView(navRow, new FrameLayout.LayoutParams(-1, -1));
        navRow.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            if (page >= 0 && (r - l != or - ol || b - t != ob - ot)) updateNavigation(false);
        });
        FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(
                dp(316), dp(78), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        navLp.bottomMargin = dp(10);
        root.addView(liquidNav, navLp);

        String[] titles = {"Overview", "Appearance", "About"}, icons = {"home", "sliders", "info"};
        for (int i = 0; i < 3; i++) {
            final int target = i;
            LinearLayout item = new LinearLayout(this);
            item.setGravity(Gravity.CENTER);
            item.setOrientation(LinearLayout.VERTICAL);
            Icon icon = new Icon(icons[i], muted);
            item.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView label = label(titles[i], 11, muted, true);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(-2, -2);
            labelLp.topMargin = dp(3);
            item.addView(label, labelLp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            lp.leftMargin = dp(2);
            lp.rightMargin = dp(2);
            navRow.addView(item, lp);
            item.setContentDescription(titles[i]);
            item.setOnClickListener(v -> showPage(target));
            item.setFocusable(true);
            navItems[i] = item;
            navLabels[i] = label;
            navIcons[i] = icon;
        }
        setContentView(root);
        int initial = 0;
        if (saved != null) {
            initial = Palette.clamp(saved.getInt("page", 0), 0, 2);
            int[] old = saved.getIntArray("offsets");
            if (old != null && old.length == 3) System.arraycopy(old, 0, offsets, 0, 3);
        }
        indicatorIndex = initial;
        showPage(initial);
    }

    private void systemBars() {
        try {
            getWindow().getClass().getMethod("setStatusBarColor", int.class).invoke(getWindow(), background);
            getWindow().getClass().getMethod("setNavigationBarColor", int.class).invoke(getWindow(), background);
            getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : 0x2000 | 0x10);
            getWindow().getClass().getMethod("setNavigationBarContrastEnforced", boolean.class).invoke(getWindow(), false);
        } catch (ReflectiveOperationException ignored) {}
    }

    private void showPage(int next) {
        if (page == next) {
            animateIndicatorTo(next, false);
            return;
        }
        int previous = page;
        finishPageTransition();
        ScrollView old = scroll;
        if (old != null && previous >= 0) offsets[previous] = old.getScrollY();
        boolean animate = previous >= 0 && pages.getWidth() > 0 && animationsAllowed();
        page = next;
        preview = null;
        effectLabel = null;
        restartButton = null;
        hookStatusValue = null;
        versionStatusValue = null;
        if (!animate) pages.removeAllViews();
        else ((PageScrollView) old).interactive = false;
        scroll = new PageScrollView();
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setId(0x5100 + next);
        FrameLayout shell = new FrameLayout(this);
        LinearLayout content = column();
        content.setPadding(dp(22), dp(20), dp(22), dp(112));
        int width = Math.min(getResources().getDisplayMetrics().widthPixels, dp(620));
        shell.addView(content, new FrameLayout.LayoutParams(width, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        scroll.addView(shell, new ScrollView.LayoutParams(-1, -2));
        pages.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        if (next == 0) overview(content);
        else if (next == 1) appearance(content);
        else about(content);
        updateNavigation(animate);
        final ScrollView current = scroll;
        final int position = offsets[next];
        current.post(() -> {
            current.scrollTo(0, position);
            if (liquidNav != null) liquidNav.invalidate();
        });
        if (animate) animatePage(old, current, next > previous ? 1 : -1);
    }

    private boolean animationsAllowed() {
        try {
            return (Boolean) ValueAnimator.class.getMethod("areAnimatorsEnabled").invoke(null);
        } catch (ReflectiveOperationException ignored) {
            return true;
        }
    }

    private void animatePage(ScrollView old, ScrollView incoming, int direction) {
        outgoingPage = old;
        float distance = direction * pages.getWidth();
        incoming.setTranslationX(distance);
        incoming.setAlpha(0.75f);
        ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
        pageAnimation = animation;
        animation.setDuration(TAB_DURATION);
        animation.setInterpolator(new DecelerateInterpolator(1.5f));
        animation.addUpdateListener(value -> {
            float fraction = (Float) value.getAnimatedValue();
            incoming.setTranslationX(distance * (1 - fraction));
            incoming.setAlpha(0.75f + 0.25f * fraction);
            old.setTranslationX(-distance * fraction);
            old.setAlpha(1 - 0.25f * fraction);
            if (liquidNav != null) liquidNav.invalidate();
        });
        animation.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator finished) {
                if (pageAnimation != animation) return;
                incoming.setTranslationX(0);
                incoming.setAlpha(1);
                pages.removeView(old);
                outgoingPage = null;
                pageAnimation = null;
                if (liquidNav != null) liquidNav.invalidate();
            }
        });
        animation.start();
    }

    private void finishPageTransition() {
        if (pageAnimation != null) {
            ValueAnimator animation = pageAnimation;
            pageAnimation = null;
            animation.removeAllListeners();
            animation.cancel();
        }
        if (outgoingPage != null) {
            pages.removeView(outgoingPage);
            outgoingPage = null;
        }
        if (scroll != null) {
            scroll.setTranslationX(0);
            scroll.setAlpha(1);
            ((PageScrollView) scroll).interactive = true;
        }
    }

    private void updateNavigation(boolean animate) {
        for (int i = 0; i < 3; i++) {
            navItems[i].setSelected(i == page);
            navItems[i].setContentDescription(new String[]{"Overview", "Appearance", "About"}[i] + (i == page ? ", current page" : ""));
        }
        if (opticalStyle() && Build.VERSION.SDK_INT >= 33) {
            for (int i = 0; i < 3; i++) {
                navLabels[i].setTextColor(muted);
                navIcons[i].color(muted);
            }
            animateIndicatorTo(page, animate);
            return;
        }
        if (navAnimation != null) {
            navAnimation.cancel();
            navAnimation = null;
        }
        View target = navItems[page];
        float fromX = navIndicator.getTranslationX(), toX = target.getLeft();
        if (target.getWidth() > 0) {
            ViewGroup.LayoutParams lp = navIndicator.getLayoutParams();
            if (lp.width != target.getWidth() || lp.height != target.getHeight()) {
                lp.width = target.getWidth();
                lp.height = target.getHeight();
                navIndicator.setLayoutParams(lp);
            }
            navIndicator.setTranslationY(target.getTop());
        }
        if (!animate || target.getWidth() == 0 || !animationsAllowed()) {
            navIndicator.setTranslationX(toX);
            for (int i = 0; i < 3; i++) {
                int color = i == page ? accent : muted;
                navLabels[i].setTextColor(color);
                navIcons[i].color(color);
            }
            return;
        }
        int[] from = new int[3], to = new int[3];
        for (int i = 0; i < 3; i++) {
            from[i] = navLabels[i].getCurrentTextColor();
            to[i] = i == page ? accent : muted;
        }
        ValueAnimator animation = ValueAnimator.ofFloat(0, 1);
        navAnimation = animation;
        animation.setDuration(TAB_DURATION);
        animation.setInterpolator(new DecelerateInterpolator(1.5f));
        animation.addUpdateListener(value -> {
            float fraction = (Float) value.getAnimatedValue();
            navIndicator.setTranslationX(fromX + (toX - fromX) * fraction);
            for (int i = 0; i < 3; i++) {
                int color = blendColor(from[i], to[i], fraction);
                navLabels[i].setTextColor(color);
                navIcons[i].color(color);
            }
        });
        animation.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator finished) {
                if (navAnimation == animation) navAnimation = null;
            }
        });
        animation.start();
    }

    private void animateIndicatorTo(float targetIndex, boolean pulsePress) {
        if (navAnimation != null) {
            navAnimation.cancel();
            navAnimation = null;
        }
        if (!animationsAllowed()) {
            indicatorIndex = targetIndex;
            dropletTilt = 0f;
            if (liquidNav != null) liquidNav.invalidate();
            return;
        }
        final float startIndex = indicatorIndex;
        final float delta = targetIndex - startIndex;
        if (Math.abs(delta) < 0.002f) {
            indicatorIndex = targetIndex;
            if (liquidNav != null) liquidNav.invalidate();
            return;
        }
        dropletTilt = Math.max(-1f, Math.min(1f, delta));
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        navAnimation = anim;
        anim.setDuration(TAB_DURATION);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(v -> {
            float f = (Float) v.getAnimatedValue();
            indicatorIndex = startIndex + delta * f;
            if (pulsePress) {
                float arc = (float) Math.sin(f * Math.PI);
                dropletPress = Math.max(dropletPress, arc * 0.65f);
            }
            dropletTilt = Math.max(-1f, Math.min(1f, delta * (1f - f)));
            if (liquidNav != null) liquidNav.invalidate();
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (navAnimation == anim) {
                    navAnimation = null;
                    indicatorIndex = targetIndex;
                    dropletTilt = 0f;
                    if (pulsePress && dropletPress > 0f) animateDropletPress(0f);
                    if (liquidNav != null) liquidNav.invalidate();
                }
            }
        });
        anim.start();
    }

    private void animateDropletPress(float target) {
        if (pressAnimation != null) {
            pressAnimation.cancel();
            pressAnimation = null;
        }
        if (!animationsAllowed()) {
            dropletPress = target;
            if (liquidNav != null) liquidNav.invalidate();
            return;
        }
        final float start = dropletPress;
        if (Math.abs(target - start) < 0.005f) {
            dropletPress = target;
            return;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(start, target);
        pressAnimation = anim;
        anim.setDuration(target > start ? 160 : 240);
        anim.setInterpolator(new DecelerateInterpolator(1.5f));
        anim.addUpdateListener(v -> {
            dropletPress = (Float) v.getAnimatedValue();
            if (liquidNav != null) liquidNav.invalidate();
        });
        anim.start();
    }

    private int blendColor(int from, int to, float fraction) {
        int result = 0xff000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >>> shift) & 255, b = (to >>> shift) & 255;
            result |= Math.round(a + (b - a) * fraction) << shift;
        }
        return result;
    }

    @Override protected void onPause() {
        previewGravity.stop();
        finishPageTransition();
        if (page >= 0) updateNavigation(false);
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        activeSettings = new WeakReference<>(this);
        grantChatSettingsAccess();
        RemoteSettingsBridge.sync();
        syncPreviewSensor();
        updateRestartButton();
        refreshDiagnostics();
        if (liquidNav != null) liquidNav.invalidate();
    }

    private void syncPreviewSensor() {
        boolean wantSensor = opticalStyle() && Build.VERSION.SDK_INT >= 33
                && prefs.getBoolean(GravityTilt.PREF_KEY, false)
                && prefs.getBoolean(SettingsProvider.LIQUID_GLASS_PREF, true);
        previewGravity.update(this, wantSensor);
    }

    private final class PageScrollView extends ScrollView {
        boolean interactive = true;
        PageScrollView() { super(MainActivity.this); }
        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            return !interactive || super.dispatchTouchEvent(event);
        }
        @Override protected void onScrollChanged(int l, int t, int oldl, int oldt) {
            super.onScrollChanged(l, t, oldl, oldt);
            if (liquidNav != null) liquidNav.invalidate();
        }
    }

    /**
     * Floating Apple iOS 26-style Liquid Glass bottom bar:
     * frosted pill rail + crystal-clear unblurred 7-band dispersive active droplet.
     */
    private final class LiquidNavBar extends FrameLayout {
        private LiquidGlassRenderer lensRenderer;
        private final LiquidGlassRenderer.OpticsParams railOptics = new LiquidGlassRenderer.OpticsParams();
        private final LiquidGlassRenderer.OpticsParams dropletOptics = new LiquidGlassRenderer.OpticsParams();
        private final RectF railRect = new RectF();
        private final RectF dropletRect = new RectF();
        private final RectF shadowRect = new RectF();
        private final Path dropletClip = new Path();
        private final Paint railPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean capturing;
        private boolean dragging;
        private float downX;
        private float lastX;

        LiquidNavBar(Context context) {
            super(context);
            setWillNotDraw(false);
            setClipChildren(false);
            setClipToPadding(false);
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (!opticalStyle() || Build.VERSION.SDK_INT < 33) return super.onInterceptTouchEvent(ev);
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = lastX = ev.getX();
                dragging = false;
                animateDropletPress(1f);
            } else if (action == MotionEvent.ACTION_MOVE) {
                if (Math.abs(ev.getX() - downX) > dp(7)) {
                    dragging = true;
                    return true;
                }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                animateDropletPress(0f);
            }
            return super.onInterceptTouchEvent(ev);
        }

        @Override public boolean onTouchEvent(MotionEvent ev) {
            if (!opticalStyle() || Build.VERSION.SDK_INT < 33) return super.onTouchEvent(ev);
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = lastX = ev.getX();
                dragging = false;
                animateDropletPress(1f);
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float x = ev.getX();
                if (Math.abs(x - downX) > dp(6)) dragging = true;
                if (dragging && navRow.getWidth() > 0) {
                    if (navAnimation != null) {
                        navAnimation.cancel();
                        navAnimation = null;
                    }
                    float padL = navRow.getPaddingLeft();
                    float innerW = Math.max(1f, navRow.getWidth() - padL - navRow.getPaddingRight());
                    float tabW = innerW / 3f;
                    float pos = (x - padL) / tabW - 0.5f;
                    indicatorIndex = Math.max(0f, Math.min(2f, pos));
                    dropletTilt = Math.max(-1f, Math.min(1f, (x - lastX) / Math.max(1f, dp(5))));
                    lastX = x;
                    invalidate();
                }
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                int target = Math.max(0, Math.min(2, Math.round(indicatorIndex)));
                if (!dragging) {
                    float padL = navRow.getPaddingLeft();
                    float innerW = Math.max(1f, navRow.getWidth() - padL - navRow.getPaddingRight());
                    target = Math.max(0, Math.min(2, (int) ((ev.getX() - padL) / (innerW / 3f))));
                    performClick();
                }
                dragging = false;
                dropletTilt = 0f;
                animateDropletPress(0f);
                showPage(target);
                return true;
            }
            return super.onTouchEvent(ev);
        }

        @Override public boolean performClick() {
            return super.performClick();
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            if (capturing) return;
            if (!opticalStyle() || Build.VERSION.SDK_INT < 33 || !canvas.isHardwareAccelerated() || getWidth() <= 0 || getHeight() <= 0) {
                super.dispatchDraw(canvas);
                return;
            }
            if (lensRenderer == null) lensRenderer = new LiquidGlassRenderer();
            float density = getResources().getDisplayMetrics().density;
            float w = getWidth();
            float h = getHeight();
            railRect.set(dp(4), dp(7), w - dp(4), h - dp(7));
            float railCorner = railRect.height() * 0.5f;
            float sensorX = previewGravity.tiltX();
            float sensorY = previewGravity.tiltY();
            float dispScale = composerOptics.dispersionScale();
            float rimScale = composerOptics.highlightScale();
            float refScale = composerOptics.refractionScale();
            boolean powerSave = !prefs.getBoolean(FlowModule.HIGH_REFRESH_KEY, false)
                    && prefs.getBoolean(FlowModule.PERFORMANCE_MODE_KEY, true);

            shadowPaint.setColor(dark ? 0x36000000 : 0x14162038);
            shadowRect.set(railRect.left + dp(2), railRect.top + dp(3), railRect.right - dp(2), railRect.bottom + dp(4));
            canvas.drawRoundRect(shadowRect, railCorner, railCorner, shadowPaint);

            railOptics.setUniformRadius(railCorner);
            railOptics.bevel = dp(14);
            railOptics.refractAmount = dp(12) * refScale;
            railOptics.dispersion = 0.20f * dispScale;
            railOptics.blurPx = dp(8);
            railOptics.density = density;
            railOptics.dark = dark;
            railOptics.powerSave = powerSave;
            railOptics.tint = dark ? 0xc21a1d26 : 0xd6fbfcff;
            railOptics.pressure = dropletPress * 0.25f;
            railOptics.tilt = Math.max(-1f, Math.min(1f, sensorX + dropletTilt * 0.4f));
            railOptics.tiltY = sensorY;
            railOptics.focus = (indicatorIndex - 1f);
            railOptics.focusY = 0f;
            railOptics.materialOpacity = dark ? 0.76f : 0.84f;
            railOptics.rimStrength = 0.78f * rimScale;
            railOptics.innerShadow = 0.50f;
            boolean railDrawn = lensRenderer.draw(canvas, "navRail", railRect, w, h, railOptics,
                    (rec, left, top, right, bottom) -> {
                        rec.drawColor(background);
                        drawPagesInto(rec);
                        return true;
                    }, null);
            if (!railDrawn) {
                railPaint.setColor(dark ? 0xe61d1f25 : 0xf2ffffff);
                canvas.drawRoundRect(railRect, railCorner, railCorner, railPaint);
            }

            for (int i = 0; i < 3; i++) {
                navLabels[i].setTextColor(muted);
                navIcons[i].color(muted);
            }
            super.dispatchDraw(canvas);

            float padL = navRow.getPaddingLeft();
            float innerW = Math.max(1f, w - padL - navRow.getPaddingRight());
            float tabW = innerW / 3f;
            float centerX = padL + (indicatorIndex + 0.5f) * tabW;
            float centerY = h * 0.5f;
            float dropW = tabW + dp(6) + dp(18) * dropletPress;
            float dropH = dp(54) + dp(16) * dropletPress;
            dropletRect.set(centerX - dropW * 0.5f, centerY - dropH * 0.5f,
                    centerX + dropW * 0.5f, centerY + dropH * 0.5f);
            float dropCorner = dropH * 0.5f;

            int shadowSave = canvas.save();
            try {
                dropletClip.rewind();
                dropletClip.addRoundRect(dropletRect, dropCorner, dropCorner, Path.Direction.CW);
                canvas.clipOutPath(dropletClip);
                shadowPaint.setColor(dark ? 0x38000000 : 0x1612203b);
                shadowRect.set(dropletRect.left, dropletRect.top + dp(2), dropletRect.right, dropletRect.bottom + dp(4));
                canvas.drawRoundRect(shadowRect, dropCorner, dropCorner, shadowPaint);
            } finally {
                canvas.restoreToCount(shadowSave);
            }

            dropletOptics.setUniformRadius(dropCorner);
            dropletOptics.bevel = Math.min(dropH * 0.45f, density * 16.5f);
            dropletOptics.refractAmount = density * (15.5f + 7.5f * dropletPress) * refScale;
            dropletOptics.dispersion = 0.46f * dispScale;
            dropletOptics.blurPx = 0f;
            dropletOptics.density = density;
            dropletOptics.dark = dark;
            dropletOptics.powerSave = powerSave;
            dropletOptics.tint = dark ? 0x09ffffff : 0x04000000;
            dropletOptics.pressure = 0.35f + 0.65f * dropletPress;
            dropletOptics.tilt = Math.max(-1f, Math.min(1f, sensorX + dropletTilt));
            dropletOptics.tiltY = sensorY;
            dropletOptics.focus = 0f;
            dropletOptics.focusY = 0f;
            dropletOptics.materialOpacity = 0f;
            dropletOptics.rimStrength = 1.18f * rimScale;
            dropletOptics.innerShadow = 1.06f;

            lensRenderer.draw(canvas, "navDroplet", dropletRect, w, h, dropletOptics,
                    (rec, left, top, right, bottom) -> {
                        rec.drawColor(background);
                        drawPagesInto(rec);
                        railPaint.setColor(dark ? 0xde1b1d25 : 0xf0fafcff);
                        rec.drawRoundRect(railRect, railCorner, railCorner, railPaint);
                        for (int i = 0; i < 3; i++) {
                            navLabels[i].setTextColor(accent);
                            navIcons[i].color(accent);
                        }
                        int s = rec.save();
                        float mag = 1.04f + 0.08f * dropletPress;
                        rec.scale(mag, mag, centerX, centerY);
                        super.dispatchDraw(rec);
                        rec.restoreToCount(s);
                        for (int i = 0; i < 3; i++) {
                            navLabels[i].setTextColor(muted);
                            navIcons[i].color(muted);
                        }
                        return true;
                    }, null);
        }

        private void drawPagesInto(Canvas rec) {
            if (pages == null) return;
            capturing = true;
            int save = rec.save();
            try {
                rec.translate(-getLeft(), -getTop());
                pages.draw(rec);
            } finally {
                rec.restoreToCount(save);
                capturing = false;
            }
        }
    }

    private void heading(LinearLayout parent, String title, String subtitle) {
        LinearLayout brand = row();
        brand.setGravity(Gravity.CENTER_VERTICAL);
        TextView word = label("CHATGPT  /  FLOW", 11, muted, true);
        brand.addView(word, new LinearLayout.LayoutParams(0, -2, 1));
        TextView version = label("v" + VERSION, 11, accent, true);
        version.setPadding(dp(10), dp(5), dp(10), dp(5));
        version.setBackground(round(accentSoft, 12));
        brand.addView(version);
        parent.addView(brand);
        space(parent, 16);
        parent.addView(label(title, 32, text, true));
        space(parent, 6);
        parent.addView(label(subtitle, 13, muted, false));
        space(parent, 24);
    }

    private void overview(LinearLayout parent) {
        heading(parent, opticalStyle()?"Animated background":"Overview", opticalStyle()?"Give every conversation its own color.":"Your interface and conversation tools.");
        if(opticalStyle()) {
        // Interactive Preview Sandbox: top segmented capsule + draggable simulated messages + bottom composer.
        FrameLayout hero = new FrameLayout(this);
        preview = new Preview();
        preview.setContentDescription("Interactive liquid glass preview");
        hero.addView(preview, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout overlay = column();
        overlay.setPadding(dp(18), dp(16), dp(18), dp(18));

        // Top simulated ChatGPT chrome inside sandbox
        LinearLayout topChrome = row();
        topChrome.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout leftBtn = new FrameLayout(this);
        Icon menuGlyph = new Icon("menu", text);
        leftBtn.addView(menuGlyph, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        preview.topLeftBtn = leftBtn;
        topChrome.addView(leftBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));

        View spacerL = new View(this);
        topChrome.addView(spacerL, new LinearLayout.LayoutParams(0, 1, 1));

        LinearLayout modePill = row();
        modePill.setGravity(Gravity.CENTER_VERTICAL);
        modePill.setPadding(dp(4), dp(3), dp(4), dp(3));
        TextView tabChat = label("Chat", 12, text, true);
        tabChat.setGravity(Gravity.CENTER);
        tabChat.setPadding(dp(16), dp(7), dp(16), dp(7));
        TextView tabWork = label("Work", 12, muted, true);
        tabWork.setGravity(Gravity.CENTER);
        tabWork.setPadding(dp(16), dp(7), dp(16), dp(7));
        modePill.addView(tabChat);
        modePill.addView(tabWork);
        modePill.setOnClickListener(v -> preview.toggleModeTab(tabChat, tabWork));
        preview.modeTrackView = modePill;
        preview.tabChatView = tabChat;
        preview.tabWorkView = tabWork;
        topChrome.addView(modePill, new LinearLayout.LayoutParams(-2, dp(38)));

        View spacerR = new View(this);
        topChrome.addView(spacerR, new LinearLayout.LayoutParams(0, 1, 1));

        FrameLayout rightBtn = new FrameLayout(this);
        Icon sparkGlyph = new Icon("spark", text);
        rightBtn.addView(sparkGlyph, new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER));
        preview.topRightBtn = rightBtn;
        topChrome.addView(rightBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));

        overlay.addView(topChrome, new LinearLayout.LayoutParams(-1, -2));
        space(overlay, 18);

        TextView tag = label("INTERACTIVE SANDBOX  ·  Drag to preview refraction", 10, dark ? 0xffb6c7ff : 0xff3b59b8, true);
        overlay.addView(tag);
        space(overlay, 6);
        overlay.addView(label("Clear liquid glass", 23, text, true));
        space(overlay, 3);
        overlay.addView(label("Tap Chat or Work, or hold the input bar to preview elastic glass.", 11, dark ? 0xffc5c6d5 : 0xff5e647a, false));
        space(overlay, 22);

        LinearLayout composer = row();
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(14), dp(12), dp(14), dp(12));
        preview.composer = composer;
        Icon plus = new Icon("plus", text);
        composer.addView(plus, new LinearLayout.LayoutParams(dp(19), dp(19)));
        TextView prompt = label("Ask ChatGPT", 13, dark ? 0xffd0d4e0 : 0xff6f7588, false);
        LinearLayout.LayoutParams promptLp = new LinearLayout.LayoutParams(0, -2, 1);
        promptLp.leftMargin = dp(12);
        composer.addView(prompt, promptLp);
        Icon wave = new Icon("wave", accent);
        composer.addView(wave, new LinearLayout.LayoutParams(dp(22), dp(22)));
        overlay.addView(composer, new LinearLayout.LayoutParams(-1, -2));

        hero.addView(overlay, new FrameLayout.LayoutParams(-1, -2));
        overlay.measure(
                View.MeasureSpec.makeMeasureSpec(Math.min(getResources().getDisplayMetrics().widthPixels, dp(620)) - dp(44), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        parent.addView(hero, new LinearLayout.LayoutParams(-1, Math.max(dp(236), overlay.getMeasuredHeight())));
        space(parent, 18);

        LinearLayout master = card(parent);
        toggle(master, "flow", "Enable animated background", "When disabled, use the native light or dark background. Liquid glass remains active.", "enabled", true);
        space(parent, 16);

        } else {
            LinearLayout selected=card(parent);
            info(selected,"Selected style",AppearanceStyle.name(interfaceStyle));
            divider(selected);
            description(selected,interfaceStyle==AppearanceStyle.NATIVE?"Original ChatGPT interface. No appearance hooks.":"Static tonal surfaces. No refraction, blur or continuous rendering.");
            space(parent,18);
        }
        restartButton = action(parent, "Restart ChatGPT", this::restartChatGPT);
        updateRestartButton();
        space(parent, 10);
        TextView hint = label("With root, force-stop and reopen automatically. Otherwise, open app info to stop manually.", 11, muted, false);
        hint.setGravity(Gravity.CENTER);
        parent.addView(hint);

        section(parent, "Diagnostics", "Strict version allowlist");
        LinearLayout diag = card(parent);
        hookStatusValue = statusRow(diag, "LSPosed injection status", "Checking…");
        divider(diag);
        versionStatusValue = statusRow(diag, "ChatGPT compatibility", "Checking…");
        refreshDiagnostics();

        if(!opticalStyle())return;
        section(parent, "Current optical settings", "Global optical controls");
        LinearLayout stats = row();
        stat(stats, "Panel transparency", prefs.getInt(ComposerOptics.TRANSPARENCY_KEY, ComposerOptics.DEFAULT_TRANSPARENCY) + "%", "glass");
        View gap = new View(this);
        stats.addView(gap, new LinearLayout.LayoutParams(dp(12), 1));
        stat(stats, "Chromatic dispersion", prefs.getInt(ComposerOptics.DISPERSION_KEY, ComposerOptics.DEFAULT_DISPERSION) + "%", "spark");
        parent.addView(stats);
    }

    private TextView statusRow(LinearLayout parent, String name, String initial) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(16), dp(20), dp(16));
        row.addView(label(name, 13, text, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView value = label(initial, 12, muted, true);
        value.setGravity(Gravity.END);
        row.addView(value);
        parent.addView(row);
        return value;
    }

    private void refreshDiagnostics() {
        if (hookStatusValue == null || versionStatusValue == null) return;
        long installedCode = -1;
        String installedName = null;
        try {
            PackageInfo info = getPackageManager().getPackageInfo(ChatGptRestart.PACKAGE, 0);
            installedName = info.versionName;
            installedCode = info.getLongVersionCode();
        } catch (PackageManager.NameNotFoundException ignored) {
        }

        if (installedCode < 0) {
            versionStatusValue.setText("ChatGPT not installed");
            versionStatusValue.setTextColor(warnColor);
            hookStatusValue.setText("Waiting for ChatGPT installation");
            hookStatusValue.setTextColor(muted);
            return;
        }

        boolean supported = ComposeSymbols.isSupportedBuild(installedCode);
        if (supported) {
            versionStatusValue.setText(installedName + " (" + installedCode + ") · " + ((installedCode == 2634214 || installedCode == 2634222 || installedCode == 2634224) ? "Mapping available · device verification pending" : "Supported mapping"));
            versionStatusValue.setTextColor(okColor);
        } else {
            versionStatusValue.setText(installedName + " (" + installedCode + ") · Visuals unsupported");
            versionStatusValue.setTextColor(warnColor);
        }

        SharedPreferences diag = getSharedPreferences(SettingsProvider.DIAG_PREFS, 0);
        int extrasBuild = diag.getInt("extras_build", -1);
        long extrasTime = diag.getLong("extras_time", 0L);
        int hookBuild = diag.getInt("hook_build", -1);
        int matchedBuild = diag.getInt("matched_build", -1);
        long hookTime = diag.getLong("hook_time", 0L);
        if (!opticalStyle()) {
            hookStatusValue.setText(extrasBuild == installedCode && extrasTime>0 ? "Conversation connection recorded · restart to apply style" : "Check native settings and runtime logs");
            hookStatusValue.setTextColor(muted);
            if(interfaceStyle==AppearanceStyle.NATIVE){
                versionStatusValue.setText(installedName+" · Native appearance");
                versionStatusValue.setTextColor(okColor);
            }
            return;
        }
        if (hookTime > 0 && hookBuild == installedCode) {
            if (hookBuild == matchedBuild && supported) {
                hookStatusValue.setText("Active · Handshake successful");
                hookStatusValue.setTextColor(okColor);
            } else {
                hookStatusValue.setText("Injected · Blocked by version allowlist");
                hookStatusValue.setTextColor(warnColor);
            }
        } else if (extrasBuild == installedCode && extrasTime > 0) {
            hookStatusValue.setText("Conversation settings connected · Visual mapping pending");
            hookStatusValue.setTextColor(okColor);
        } else {
            hookStatusValue.setText("Native settings enabled · check runtime logs");
            hookStatusValue.setTextColor(muted);
        }
    }

    private void appearance(LinearLayout parent) {
        heading(parent, "Appearance", "Choose your interface, colors and conversation features.");
        stylePicker(parent);
        if(opticalStyle()) {
        if (Build.VERSION.SDK_INT >= 33) {
            sectionLabel(parent, "Optical presets", "spark");
            LinearLayout presetGrid = column();
            LinearLayout row1 = row();
            presetChip(row1, "Apple standard", "96% transparent · Standard prism", () -> applyOpticalPreset(96, 78, 68, 76, "Apple standard preset applied"));
            View g1 = new View(this);
            row1.addView(g1, new LinearLayout.LayoutParams(dp(10), 1));
            presetChip(row1, "Clear glass", "98% transparent · No rainbow edge", () -> applyOpticalPreset(98, 74, 0, 68, "Clear preset applied"));
            presetGrid.addView(row1);
            space(presetGrid, 10);
            LinearLayout row2 = row();
            presetChip(row2, "High refraction", "Strong lens · Vibrant dispersion", () -> applyOpticalPreset(96, 96, 95, 92, "High-refraction preset applied"));
            View g2 = new View(this);
            row2.addView(g2, new LinearLayout.LayoutParams(dp(10), 1));
            presetChip(row2, "Soft translucent", "72% transparent · Soft backdrop", () -> applyOpticalPreset(72, 58, 32, 70, "Soft translucent preset applied"));
            presetGrid.addView(row2);
            parent.addView(presetGrid);
            space(parent, 24);

            sectionLabel(parent, "Global liquid glass optics", "glass");
            LinearLayout optics = card(parent);
            slider(optics, "Panel and input transparency", ComposerOptics.TRANSPARENCY_KEY,
                    ComposerOptics.DEFAULT_TRANSPARENCY, 0, 100, "%");
            description(optics, "Controls transparency of the input, sidebar and dialogs. At 90% and above, the input has no frosting.");
            divider(optics);
            slider(optics, "Global edge refraction", ComposerOptics.REFRACTION_KEY,
                    ComposerOptics.DEFAULT_REFRACTION, 0, 100, "%");
            description(optics, "Controls distortion behind the input, top capsules, circular buttons, sidebar and dialogs.");
            divider(optics);
            slider(optics, "Chromatic dispersion strength", ComposerOptics.DISPERSION_KEY,
                    ComposerOptics.DEFAULT_DISPERSION, 0, 100, "%");
            description(optics, "Controls the seven-band prism effect. Set to 0% for clear glass without rainbow edges.");
            divider(optics);
            slider(optics, "Specular edge highlight strength", ComposerOptics.HIGHLIGHT_KEY,
                    ComposerOptics.DEFAULT_HIGHLIGHT, 0, 100, "%");
            description(optics, "Controls the brightness of specular edge highlights and caustic reflections.");
            space(parent, 24);
        }

        sectionLabel(parent, "Performance and motion", "speed");
        LinearLayout perf = card(parent);
        performanceModePicker(perf);
        if (Build.VERSION.SDK_INT >= 33) {
            divider(perf);
            toggle(perf, "spark", "Tilt-responsive highlights",
                    "Enable 360° highlights and refraction that respond to tilt. Pauses when flat or in the background.",
                    GravityTilt.PREF_KEY, false);
        }
        space(parent, 24);

        sectionLabel(parent, "Animated background", "flow");
        LinearLayout flow = card(parent);
        slider(flow, "Animation speed", "speed", 55, 1, 100, "");
        description(flow, "Higher values make the gradient move faster.");
        divider(flow);
        slider(flow, "Color intensity", "strength", 70, 0, 100, "%");
        description(flow, "Adjust background vibrancy. Set to 0% or disable animation for the native background with liquid glass.");
        space(parent, 24);

        boolean liquidOn = Build.VERSION.SDK_INT >= 33
                && prefs.getBoolean(SettingsProvider.LIQUID_GLASS_PREF, true);
        sectionLabel(parent, liquidOn ? "Material settings" : "Materials and frosted fallback", "glass");
        LinearLayout glass = card(parent);
        if (Build.VERSION.SDK_INT >= 33) {
            toggle(glass, "glass", "Liquid glass",
                    liquidOn
                            ? "Real-time refraction is enabled. Disable to configure traditional frosted glass."
                            : "Liquid glass is disabled. Frosted glass and scroll edge blur settings are shown below.",
                    SettingsProvider.LIQUID_GLASS_PREF, true);
        }
        if (!liquidOn) {
            if (Build.VERSION.SDK_INT >= 33) divider(glass);
            toggle(glass, "glass", "Frosted glass (fallback)", "Use traditional Gaussian blur for the sidebar and dialogs when liquid glass is disabled.", "glass_enabled", false);
            divider(glass);
            slider(glass, "Frosted glass blur radius", "glass_blur", 22, 0, 60, " dp");
            description(glass, "Adjust the Gaussian blur radius.");
            divider(glass);
            slider(glass, "Frosted glass tint intensity", "glass_tint", 38, 0, 100, "%");
            description(glass, "Adjust the tint mixed into the frosted glass.");
        }
        space(parent, 24);

        sectionLabel(parent, liquidOn ? "Keyboard compatibility" : "Edges and keyboard", liquidOn ? "keyboard" : "shade");
        LinearLayout edges = card(parent);
        if (!liquidOn) {
            toggle(edges, "shade", "Frosted scroll edges", "In frosted mode, replace dark scroll gradients at the top and bottom with soft blur.", "footer_frosted", true);
            divider(edges);
        }
        toggle(edges, "keyboard", "Remove dark keyboard overlay", "Experimental: extend the animated background beneath the keyboard. Close and reopen the keyboard after enabling.", "ime_compat", false);
        space(parent, 24);

        } // Optical-only settings retain their saved values in other styles.
        sectionLabel(parent, "Conversation features (experimental)", "spark");
        note(parent, "Uses native Xposed remote settings. Check logcat tag ConversationExtras for connection and action status.");
        LinearLayout extras = card(parent);
        toggle(extras, "menu", "Swipe between chats", "Two-finger swipe left for the next older chat, right for the previous newer chat. Requires visible, identifiable history rows.", ConversationExtras.SWIPE, false);
        divider(extras);
        toggle(extras, "spark", "Automatically read completed responses", "Uses ChatGPT Read aloud after a newly observed response finishes. No playback for existing messages.", ConversationExtras.AUTO_READ, false);
        space(parent, 24);

        sectionLabel(parent, "Backup and sharing (clipboard JSON)", "info");
        LinearLayout backupRow = row();
        TextView exportBtn = secondaryAction(backupRow, "Export to clipboard", this::exportConfigToClipboard);
        LinearLayout.LayoutParams expLp = new LinearLayout.LayoutParams(0, -2, 1);
        backupRow.updateViewLayout(exportBtn, expLp);
        View gap = new View(this);
        backupRow.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
        TextView importBtn = secondaryAction(backupRow, "Import from clipboard", this::importConfigFromClipboard);
        LinearLayout.LayoutParams impLp = new LinearLayout.LayoutParams(0, -2, 1);
        backupRow.updateViewLayout(importBtn, impLp);
        parent.addView(backupRow);
        note(parent, "Copy JSON settings to back up or share without storage permission.");
    }

    private void stylePicker(LinearLayout parent) {
        sectionLabel(parent,"Interface style","glass");
        LinearLayout box=card(parent);
        String[] descriptions={"Existing optical renderer","Soft grouped surfaces","Wallpaper-inspired tonal colors","Unmodified ChatGPT"};
        for(int mode=0;mode<4;mode++){
            final int choice=mode;
            LinearLayout item=row();item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(18),dp(14),dp(18),dp(14));
            item.addView(styleSwatch(choice),new LinearLayout.LayoutParams(dp(46),dp(46)));
            LinearLayout copy=column();
            copy.addView(label(AppearanceStyle.name(choice),15,text,true));
            space(copy,4);copy.addView(label(descriptions[choice],12,muted,false));
            LinearLayout.LayoutParams copyParams=new LinearLayout.LayoutParams(0,-2,1);
            copyParams.leftMargin=dp(12);copyParams.rightMargin=dp(8);
            item.addView(copy,copyParams);
            if(choice==interfaceStyle)item.addView(label("Selected",12,accent,true));
            item.setSelected(choice==interfaceStyle);item.setFocusable(true);
            item.setOnClickListener(v->{if(choice!=interfaceStyle){
                prefs.edit().putInt(AppearanceStyle.KEY,choice).apply();
                refreshStyle("Style saved. Restart ChatGPT to apply.");
            }});
            box.addView(item);if(mode<3)divider(box);
        }
        space(parent,16);
        sectionLabel(parent,"Color theme","shade");
        LinearLayout tones=card(parent);LinearLayout options=row();options.setPadding(dp(8),dp(8),dp(8),dp(8));
        String[] names={"System","Light","Dark"};
        int current=AppearanceStyle.tone(prefs.getInt(AppearanceStyle.TONE_KEY,AppearanceStyle.SYSTEM));
        for(int i=0;i<3;i++){
            final int choice=i;TextView chip=label(names[i],13,i==current?accent:muted,true);
            chip.setGravity(Gravity.CENTER);chip.setPadding(dp(6),dp(12),dp(6),dp(12));
            chip.setBackground(round(i==current?accentSoft:surface,16));chip.setSelected(i==current);
            chip.setFocusable(true);chip.setOnClickListener(v->{
                prefs.edit().putInt(AppearanceStyle.TONE_KEY,choice).apply();refreshStyle("Settings theme applied");
            });options.addView(chip,new LinearLayout.LayoutParams(0,-2,1));
        }
        tones.addView(options);
        if(interfaceStyle==AppearanceStyle.MATERIAL){
            divider(tones);toggle(tones,"spark","Wallpaper colors","Use Android dynamic accent colors in supported surfaces. Restart ChatGPT after changing.",AppearanceStyle.DYNAMIC_KEY,true);
        }
        note(parent,"Light/dark controls this settings app. ChatGPT retains its own light/dark preference. Interface style and wallpaper color changes require a ChatGPT restart.");
        if(!opticalStyle())themeSample(parent);
    }
    private View styleSwatch(int style){
        AppearanceStyle.Colors c=AndroidThemeColors.resolve(this,style,dark,prefs.getBoolean(AppearanceStyle.DYNAMIC_KEY,true));
        LinearLayout swatch=column();swatch.setPadding(dp(6),dp(6),dp(6),dp(6));
        swatch.setBackground(round(c.background,13));
        View header=new View(this);header.setBackground(round(c.accentSoft,5));
        swatch.addView(header,new LinearLayout.LayoutParams(-1,dp(9)));
        space(swatch,4);
        View bubble=new View(this);bubble.setBackground(round(c.surface,5));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(dp(23),dp(10));right.gravity=Gravity.END;
        swatch.addView(bubble,right);
        space(swatch,3);
        View bar=new View(this);bar.setBackground(round(c.accent,3));
        swatch.addView(bar,new LinearLayout.LayoutParams(dp(15),dp(4)));
        return swatch;
    }

    /** Static sample of the selected palette, not a captured ChatGPT screen. */
    private void themeSample(LinearLayout parent){
        sectionLabel(parent,"Interface preview","glass");
        AppearanceStyle.Colors c=AndroidThemeColors.resolve(this,interfaceStyle,dark,prefs.getBoolean(AppearanceStyle.DYNAMIC_KEY,true));
        int radius=interfaceStyle==AppearanceStyle.MIUIX?24:18;
        LinearLayout sample=column();sample.setPadding(dp(14),dp(14),dp(14),dp(14));
        sample.setBackground(round(c.background,28));
        LinearLayout top=row();top.setGravity(Gravity.CENTER_VERTICAL);
        Icon menu=new Icon("menu",c.accent);
        menu.setPadding(dp(8),dp(8),dp(8),dp(8));menu.setBackground(round(c.accentSoft,14));
        top.addView(menu,new LinearLayout.LayoutParams(dp(38),dp(38)));
        TextView title=label("ChatGPT",17,c.text,true);title.setGravity(Gravity.CENTER);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Icon more=new Icon("spark",c.accent);
        more.setPadding(dp(8),dp(8),dp(8),dp(8));more.setBackground(round(c.surface,14));
        top.addView(more,new LinearLayout.LayoutParams(dp(38),dp(38)));
        sample.addView(top);space(sample,18);
        TextView prompt=label("A fresh look for every chat.",13,c.text,false);
        prompt.setPadding(dp(14),dp(12),dp(14),dp(12));prompt.setBackground(round(c.accentSoft,radius));
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(-2,-2);right.gravity=Gravity.END;
        sample.addView(prompt,right);space(sample,12);
        TextView answer=label("Soft surfaces, readable text, and your favorite colors.",13,c.text,false);
        answer.setPadding(dp(14),dp(12),dp(14),dp(12));answer.setBackground(round(c.surface,radius));
        sample.addView(answer,new LinearLayout.LayoutParams(-1,-2));space(sample,15);
        LinearLayout composer=row();composer.setGravity(Gravity.CENTER_VERTICAL);composer.setPadding(dp(12),dp(9),dp(9),dp(9));
        composer.setBackground(round(c.surface,26));
        composer.addView(label("Message ChatGPT",13,c.muted,false),new LinearLayout.LayoutParams(0,-2,1));
        TextView send=label("↑",20,Palette.isDark(c.accent)?0xffffffff:0xff161616,true);
        send.setGravity(Gravity.CENTER);send.setBackground(round(c.accent,20));composer.addView(send,new LinearLayout.LayoutParams(dp(34),dp(34)));
        sample.addView(composer);parent.addView(sample,new LinearLayout.LayoutParams(-1,-2));
        note(parent,"Palette preview. Actual ChatGPT component coverage depends on its supported build.");
    }

    private void refreshStyle(String message){
        RemoteSettingsBridge.sync();
        getContentResolver().notifyChange(SettingsProvider.URI,null);
        Toast.makeText(this,message,Toast.LENGTH_SHORT).show();
        recreate();
    }

    private void performanceModePicker(LinearLayout parent) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(18), dp(20), dp(16));
        LinearLayout header = row();
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(label("Performance and frame rate", 15, text, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = label("", 11, accent, true);
        badge.setPadding(dp(9), dp(4), dp(9), dp(4));
        badge.setBackground(round(accentSoft, 10));
        header.addView(badge);
        box.addView(header);
        space(box, 12);

        LinearLayout track = row();
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        track.setBackground(round(subtle, 16));
        final String[] titles = {"Battery saver", "Adaptive quality", "Always 120 Hz"};
        final String[] badges = {"0 fps idle", "7-band quality", "Full frame rate"};
        final String[] descs = {
                "Recommended: clear glass, 0 fps idle, 60 fps while scrolling, and lightweight 3-channel dispersion.",
                "Balanced: 16 fps idle, 120 Hz interaction, full 7-band dispersion and enhanced colors.",
                "Maximum smoothness: continuous 120 Hz rendering and full 7-band dispersion, with higher power use."
        };
        final TextView[] options = new TextView[3];
        final TextView caption = label("", 11, muted, false);

        int initialMode = prefs.getBoolean(FlowModule.HIGH_REFRESH_KEY, false) ? 2
                : (prefs.getBoolean(FlowModule.PERFORMANCE_MODE_KEY, true) ? 0 : 1);

        final Runnable[] refreshRef = new Runnable[1];
        final int[] selected = {initialMode};
        refreshRef[0] = () -> {
            int cur = selected[0];
            badge.setText(badges[cur]);
            caption.setText(descs[cur]);
            for (int i = 0; i < 3; i++) {
                boolean active = i == cur;
                options[i].setTextColor(active ? 0xffffffff : muted);
                options[i].setBackground(active ? round(accent, 12) : null);
            }
        };

        for (int i = 0; i < 3; i++) {
            final int mode = i;
            TextView opt = label(titles[i], 12, muted, true);
            opt.setGravity(Gravity.CENTER);
            opt.setPadding(dp(6), dp(10), dp(6), dp(10));
            opt.setFocusable(true);
            opt.setOnClickListener(v -> {
                if (selected[0] == mode) return;
                selected[0] = mode;
                prefs.edit()
                        .putBoolean(FlowModule.PERFORMANCE_MODE_KEY, mode == 0)
                        .putBoolean(FlowModule.HIGH_REFRESH_KEY, mode == 2)
                        .apply();
                getContentResolver().notifyChange(SettingsProvider.URI, null);
                refreshRef[0].run();
                if (preview != null) preview.invalidate();
                if (liquidNav != null) liquidNav.invalidate();
            });
            options[i] = opt;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) lp.leftMargin = dp(4);
            track.addView(opt, lp);
        }
        box.addView(track, new LinearLayout.LayoutParams(-1, -2));
        space(box, 10);
        box.addView(caption);
        refreshRef[0].run();
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
    }

    private void presetChip(LinearLayout row, String title, String subtitle, Runnable onClick) {
        LinearLayout chip = column();
        chip.setPadding(dp(16), dp(14), dp(16), dp(14));
        chip.setBackground(buttonBackground(surface, accentSoft, 20));
        chip.addView(label(title, 14, text, true));
        space(chip, 4);
        chip.addView(label(subtitle, 11, muted, false));
        chip.setOnClickListener(v -> onClick.run());
        chip.setFocusable(true);
        row.addView(chip, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void applyOpticalPreset(int transparency, int refraction, int dispersion, int highlight, String message) {
        prefs.edit()
                .putBoolean(SettingsProvider.LIQUID_GLASS_PREF, true)
                .putBoolean("glass_enabled", false)
                .putInt("glass_tint", ComposerOptics.CLEAR_TINT)
                .putInt(ComposerOptics.TRANSPARENCY_KEY, transparency)
                .putInt(ComposerOptics.REFRACTION_KEY, refraction)
                .putInt(ComposerOptics.DISPERSION_KEY, dispersion)
                .putInt(ComposerOptics.HIGHLIGHT_KEY, highlight)
                .apply();
        readComposerOptics();
        getContentResolver().notifyChange(SettingsProvider.URI, null);
        reloadAppearancePage();
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void exportConfigToClipboard() {
        String json = ConfigBackup.exportPreferences(prefs);
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) {
            Toast.makeText(this, "Cannot access the clipboard", Toast.LENGTH_SHORT).show();
            return;
        }
        cm.setPrimaryClip(ClipData.newPlainText("ChatGPT-Flow-LiquidGlass", json));
        Toast.makeText(this, "Current JSON settings copied to clipboard", Toast.LENGTH_SHORT).show();
    }

    private void importConfigFromClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null || !cm.hasPrimaryClip() || cm.getPrimaryClip() == null
                || cm.getPrimaryClip().getItemCount() == 0) {
            Toast.makeText(this, "Clipboard is empty. Copy a settings JSON first.", Toast.LENGTH_SHORT).show();
            return;
        }
        CharSequence raw = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
        if (raw == null || !ConfigBackup.importPreferences(prefs, raw.toString())) {
            Toast.makeText(this, "Clipboard does not contain valid module settings JSON", Toast.LENGTH_LONG).show();
            return;
        }
        readComposerOptics();
        syncPreviewSensor();
        getContentResolver().notifyChange(SettingsProvider.URI, null);
        refreshStyle("Settings imported. Restart ChatGPT if interface style changed.");
    }

    private void reloadAppearancePage() {
        if (scroll != null) offsets[1] = scroll.getScrollY();
        page = -1;
        showPage(1);
    }

    private void about(LinearLayout parent) {
        heading(parent, "About", "Simple settings for a fresh chat experience.");
        LinearLayout identity = card(parent);
        identity.setPadding(dp(23), dp(24), dp(23), dp(24));
        LinearLayout titleRow = row();
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        Icon mark = new Icon("flow", accent);
        mark.setPadding(dp(11), dp(11), dp(11), dp(11));
        mark.setBackground(round(accentSoft, 17));
        titleRow.addView(mark, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout names = column();
        LinearLayout.LayoutParams namesLp = new LinearLayout.LayoutParams(0, -2, 1);
        namesLp.leftMargin = dp(15);
        names.addView(label("ChatGPT Flow - Liquid Glass (English)", 18, text, true));
        space(names, 5);
        names.addView(label("FLOW  ·  " + VERSION, 11, muted, true));
        titleRow.addView(names, namesLp);
        identity.addView(titleRow);
        space(identity, 18);
        identity.addView(label("Miuix and Material-inspired static surfaces, optional Liquid Glass and independent conversation tools.", 13, muted, false));
        section(parent, "Getting started", "Three simple steps");
        LinearLayout guide = card(parent);
        step(guide, "01", "Enable the module", "Enable ChatGPT Flow - Liquid Glass (English) in LSPosed.");
        divider(guide);
        step(guide, "02", "Select scope", "Select ChatGPT.");
        divider(guide);
        step(guide, "03", "Reopen the app", "Tap Restart ChatGPT in Overview. Grant root or force-stop manually from app info.");
        section(parent, "Version information", null);
        LinearLayout versions = card(parent);
        info(versions, "Module version", VERSION);
        divider(versions);
        info(versions, "Supported ChatGPT versions", "1.2026.307 / 1.2026.314 / 1.2026.321 / 1.2026.328 / 1.2026.335 / 1.2026.342");
        divider(versions);
        info(versions, "Supported build codes", "2630709 / 2630717 / 2630718 / 2631421 / 2631424 / 2631428 / 2631431 / 2631432 / 2632100 / 2632116 / 2632128 / 2632129 / 2632815 / 2633521 / 2634214 / 2634222 / 2634224");
        divider(versions);
        info(versions, "Framework API", "LSPosed API 102");
        space(parent, 22);
        TextView footer = label("FLOW WITH YOUR CONVERSATION", 10, muted, true);
        footer.setGravity(Gravity.CENTER);
        parent.addView(footer);
    }

    private void stat(LinearLayout row, String title, String value, String icon) {
        LinearLayout box = column();
        box.setPadding(dp(18), dp(17), dp(18), dp(16));
        box.setBackground(round(surface, 24));
        Icon glyph = new Icon(icon, accent);
        box.addView(glyph, new LinearLayout.LayoutParams(dp(21), dp(21)));
        space(box, 13);
        box.addView(label(value, 28, text, true));
        space(box, 3);
        box.addView(label(title, 12, muted, false));
        row.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void toggle(LinearLayout parent, String icon, String title, String subtitle, String key, boolean fallback) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(17), dp(14), dp(17));
        row.setMinimumHeight(dp(82));
        Icon glyph = new Icon(icon, accent);
        glyph.setPadding(dp(8), dp(8), dp(8), dp(8));
        glyph.setBackground(round(accentSoft, 13));
        row.addView(glyph, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout copy = column();
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(0, -2, 1);
        copyLp.leftMargin = dp(13);
        copyLp.rightMargin = dp(10);
        copy.addView(label(title, 15, text, true));
        space(copy, 5);
        TextView caption = label(subtitle, 11, muted, false);
        copy.addView(caption);
        if (key.equals("enabled")) {
            effectLabel = caption;
            caption.setText(prefs.getBoolean(key, fallback) ? "Animated background enabled · Pauses in background" : "Animated background disabled · Liquid glass remains active");
        }
        row.addView(copy, copyLp);
        Switch control = new Switch(this);
        control.setId(id(key));
        control.setTextOn("");
        control.setTextOff("");
        control.setContentDescription(title);
        control.setSwitchMinWidth(dp(54));
        control.setSwitchPadding(0);
        control.setPadding(0, 0, 0, 0);
        GradientDrawable thumb = round(0xffffffff, 20);
        thumb.setSize(dp(24), dp(24));
        control.setThumbDrawable(new InsetDrawable(thumb, dp(3)));
        StateListDrawable track = new StateListDrawable();
        GradientDrawable on = round(0xff2962f6, 18), off = round(dark ? 0xff484c58 : 0xffdfe2ea, 18);
        on.setSize(dp(54), dp(30));
        off.setSize(dp(54), dp(30));
        track.addState(new int[]{android.R.attr.state_checked}, on);
        track.addState(new int[]{}, off);
        control.setTrackDrawable(track);
        try {
            Switch.class.getMethod("setSplitTrack", boolean.class).invoke(control, false);
        } catch (ReflectiveOperationException ignored) {}
        control.setChecked(prefs.getBoolean(key, fallback));
        control.setOnCheckedChangeListener((button, checked) -> save(key, checked));
        row.addView(control, new LinearLayout.LayoutParams(dp(56), dp(48)));
        row.setOnClickListener(v -> control.toggle());
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    private void slider(LinearLayout parent, String title, String key, int fallback, int minimum, int maximum, String unit) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(18), dp(20), dp(10));
        LinearLayout labels = row();
        labels.setGravity(Gravity.CENTER_VERTICAL);
        labels.addView(label(title, 14, text, true), new LinearLayout.LayoutParams(0, -2, 1));
        int value = Palette.clamp(prefs.getInt(key, fallback), minimum, maximum);
        TextView valueLabel = label(value + unit, 12, accent, true);
        valueLabel.setGravity(Gravity.CENTER);
        valueLabel.setMinWidth(dp(48));
        valueLabel.setPadding(dp(10), dp(5), dp(10), dp(5));
        valueLabel.setBackground(round(accentSoft, 10));
        labels.addView(valueLabel);
        box.addView(labels);
        SeekBar bar = new SeekBar(this);
        bar.setId(id(key));
        bar.setMax(maximum - minimum);
        bar.setPadding(dp(6), dp(8), dp(6), dp(8));
        android.graphics.drawable.Drawable rail = new SliderRail(dark ? 0xff393d48 : 0xffe9ecf4), fill = new SliderRail(accent);
        LayerDrawable progress = new LayerDrawable(new android.graphics.drawable.Drawable[]{rail, new ClipDrawable(fill, Gravity.LEFT, ClipDrawable.HORIZONTAL)});
        progress.setId(0, android.R.id.background);
        progress.setId(1, android.R.id.progress);
        bar.setProgressDrawable(progress);
        GradientDrawable thumb = round(accent, 12);
        thumb.setSize(dp(20), dp(20));
        bar.setThumb(thumb);
        bar.setThumbOffset(dp(10));
        bar.setProgress(value - minimum);
        bar.setContentDescription(title + "，" + value + unit);
        box.addView(bar, new LinearLayout.LayoutParams(-1, dp(44)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                int next = progress + minimum;
                valueLabel.setText(next + unit);
                seek.setContentDescription(title + "，" + next + unit);
                if (fromUser) save(key, next);
            }
            @Override public void onStartTrackingTouch(SeekBar seek) {}
            @Override public void onStopTrackingTouch(SeekBar seek) {}
        });
        parent.addView(box, new LinearLayout.LayoutParams(-1, -2));
    }

    private void save(String key, Object value) {
        SharedPreferences.Editor edit = prefs.edit();
        if (value instanceof Boolean) edit.putBoolean(key, (Boolean) value);
        else edit.putInt(key, (Integer) value);
        edit.apply();
        if(key.equals(AppearanceStyle.DYNAMIC_KEY)){refreshStyle("Wallpaper colors saved. Restart ChatGPT to apply.");return;}
        if (key.equals(ComposerOptics.TRANSPARENCY_KEY) || key.equals(ComposerOptics.REFRACTION_KEY)
                || key.equals(ComposerOptics.DISPERSION_KEY) || key.equals(ComposerOptics.HIGHLIGHT_KEY)) {
            readComposerOptics();
        }
        if (key.equals(GravityTilt.PREF_KEY) || key.equals(SettingsProvider.LIQUID_GLASS_PREF)) {
            syncPreviewSensor();
        }
        getContentResolver().notifyChange(SettingsProvider.URI, null);
        if (preview != null) preview.invalidate();
        if (liquidNav != null) liquidNav.invalidate();
        if (effectLabel != null && key.equals("enabled")) {
            effectLabel.setText((Boolean) value ? "Animated background enabled · Pauses in background" : "Animated background disabled · Liquid glass remains active");
        }
        if (page == 1 && key.equals(SettingsProvider.LIQUID_GLASS_PREF)) {
            reloadAppearancePage();
        }
    }

    private void readComposerOptics() {
        composerOptics = new ComposerOptics(
                prefs.getInt(ComposerOptics.TRANSPARENCY_KEY, ComposerOptics.DEFAULT_TRANSPARENCY),
                prefs.getInt(ComposerOptics.REFRACTION_KEY, ComposerOptics.DEFAULT_REFRACTION),
                prefs.getInt(ComposerOptics.DISPERSION_KEY, ComposerOptics.DEFAULT_DISPERSION),
                prefs.getInt(ComposerOptics.HIGHLIGHT_KEY, ComposerOptics.DEFAULT_HIGHLIGHT));
    }

    private void updateRestartButton() {
        if (restartButton == null) return;
        boolean busy = RESTARTING.get();
        restartButton.setEnabled(!busy);
        restartButton.setAlpha(busy ? .62f : 1f);
        restartButton.setText(busy ? "Restarting ChatGPT…" : "Restart ChatGPT");
    }

    private void openChatGptAppDetails(Context context) {
        try {
            Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", ChatGptRestart.PACKAGE, null));
            details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(details);
        } catch (ActivityNotFoundException | SecurityException ignored) {
        }
    }

    /** Grant access only to the read-only configuration URI, not the entire provider. */
    private void grantChatSettingsAccess() { grantChatSettingsAccess(this); }

    private static void grantChatSettingsAccess(Context context) {
        try {
            context.grantUriPermission(ChatGptRestart.PACKAGE, SettingsProvider.URI,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            android.util.Log.i("ChatGPTFlow", "Settings URI read grant issued to ChatGPT");
        } catch (RuntimeException error) {
            android.util.Log.w("ChatGPTFlow", "Could not grant ChatGPT settings URI access", error);
        }
    }

    private void restartChatGPT() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(ChatGptRestart.PACKAGE);
        if (intent == null) {
            Toast.makeText(this, "ChatGPT not found for the current Android user", Toast.LENGTH_LONG).show();
            return;
        }
        if (!RESTARTING.compareAndSet(false, true)) return;
        updateRestartButton();
        new Thread(() -> {
            ChatGptRestart.Result result = ChatGptRestart.forceStop(android.os.Process.myUid());
            runOnUiThread(() -> {
                RESTARTING.set(false);
                MainActivity settings = activeSettings.get();
                boolean open = settings != null && !settings.isFinishing() && !settings.isDestroyed();
                if (open) settings.updateRestartButton();
                Context context = open ? settings : getApplicationContext();
                if (result == ChatGptRestart.Result.STOPPED) {
                    try {
                        // A force-stop may revoke transient URI grants. Grant only after it finishes.
                        grantChatSettingsAccess(context);
                        intent.setClipData(ClipData.newRawUri("Flow settings", SettingsProvider.URI));
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    } catch (ActivityNotFoundException | SecurityException error) {
                        Toast.makeText(context, "ChatGPT stopped, but could not be reopened", Toast.LENGTH_LONG).show();
                    }
                    return;
                }
                if (result == ChatGptRestart.Result.NO_ROOT || result == ChatGptRestart.Result.DENIED) {
                    openChatGptAppDetails(context);
                    Toast.makeText(context, "Root not granted. Tap Force stop in app info, then reopen ChatGPT.", Toast.LENGTH_LONG).show();
                    return;
                }
                String message;
                switch (result) {
                    case STOP_FAILED: message = "Root granted, but ChatGPT could not be force-stopped"; break;
                    case TIMED_OUT: message = "Timed out waiting for root access or ChatGPT to stop"; break;
                    default: message = "ChatGPT restart interrupted";
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show();
            });
        }, "chatgpt-restart").start();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (scroll != null && page >= 0) offsets[page] = scroll.getScrollY();
        out.putInt("page", page);
        out.putIntArray("offsets", offsets);
        super.onSaveInstanceState(out);
    }

    private void step(LinearLayout parent, String number, String title, String subtitle) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(18), dp(20), dp(18));
        TextView n = label(number, 13, accent, true);
        n.setGravity(Gravity.CENTER);
        n.setBackground(round(accentSoft, 12));
        row.addView(n, new LinearLayout.LayoutParams(dp(35), dp(35)));
        LinearLayout copy = column();
        copy.addView(label(title, 14, text, true));
        space(copy, 5);
        copy.addView(label(subtitle, 12, muted, false));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.leftMargin = dp(14);
        row.addView(copy, lp);
        parent.addView(row);
    }

    private void info(LinearLayout parent, String name, String value) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(18), dp(20), dp(18));
        row.addView(label(name, 13, text, false), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(label(value, 12, muted, false));
        parent.addView(row);
    }

    private void section(LinearLayout parent, String title, String subtitle) {
        space(parent, 26);
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(label(title, 18, text, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (subtitle != null) row.addView(label(subtitle, 11, muted, false));
        parent.addView(row);
        space(parent, 13);
    }

    private void sectionLabel(LinearLayout parent, String title, String icon) {
        LinearLayout row = row();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(3), 0, 0, 0);
        row.addView(new Icon(icon, muted), new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView label = label(title, 12, muted, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.leftMargin = dp(7);
        row.addView(label, lp);
        parent.addView(row);
        space(parent, 12);
    }

    private void note(LinearLayout parent, String value) {
        TextView note = label(value, 11, muted, false);
        note.setPadding(dp(6), dp(11), dp(6), dp(24));
        parent.addView(note);
    }

    private void description(LinearLayout parent, String value) {
        TextView note = label(value, 12, muted, false);
        note.setPadding(dp(20), 0, dp(20), dp(18));
        parent.addView(note);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = column();
        card.setBackground(round(surface, interfaceStyle==AppearanceStyle.MIUIX?26:24));
        parent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private void divider(LinearLayout parent) {
        View v = new View(this);
        v.setBackgroundColor(line);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(1));
        lp.leftMargin = dp(20);
        lp.rightMargin = dp(20);
        parent.addView(v, lp);
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(3), 1);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.HORIZONTAL); return v; }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private GradientDrawable round(int color, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d; }

    private TextView action(LinearLayout parent, String title, Runnable click) {
        int normal=opticalStyle()?0xff2962f6:accent;
        int pressed=opticalStyle()?0xff1b4ed8:Palette.blend(normal,background,.18f);
        TextView button = label(title, 15, Palette.isDark(normal)?0xffffffff:0xff161616, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(20), dp(17), dp(20), dp(17));
        button.setBackground(buttonBackground(normal,pressed,22));
        button.setOnClickListener(v -> click.run());
        button.setFocusable(true);
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    private TextView secondaryAction(LinearLayout parent, String title, Runnable click) {
        TextView button = label(title, 13, accent, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(14), dp(15), dp(14), dp(15));
        button.setBackground(buttonBackground(surface, accentSoft, 20));
        button.setOnClickListener(v -> click.run());
        button.setFocusable(true);
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    private StateListDrawable buttonBackground(int normal, int pressed, int radius) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, round(pressed, radius));
        d.addState(new int[]{}, round(normal, radius));
        return d;
    }

    private void space(LinearLayout parent, int height) { parent.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height))); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private int id(String key) { return 0x5200 + CONTROL_IDS.indexOf(key); }

    /**
     * Interactive Liquid Glass preview sandbox:
     * supports dragging simulated conversation cards/chips beneath top & bottom glass controls,
     * 2D spring press on the composer, and animated switching on the top mode capsule.
     */
    private final class Preview extends View {
        private final FlowRenderer renderer = new FlowRenderer();
        private final GlassRenderer material = new GlassRenderer();
        private final GlassPress sandboxPress = new GlassPress();
        private final Path clip = new Path();
        private final RectF bounds = new RectF();
        private final RectF composerBounds = new RectF();
        private final RectF trackBounds = new RectF();
        private final RectF tabBounds = new RectF();
        private final RectF btnBounds = new RectF();
        private final RectF sampleChip = new RectF();
        private final Paint composerFallback = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint samplePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private View composer, topLeftBtn, topRightBtn, modeTrackView, tabChatView, tabWorkView;
        private int selectedTab = 0;
        private float tabProgress = 0f;
        private float tabPulse = 0f;
        private ValueAnimator tabAnim;
        private float scrollOffsetY = 0f;
        private float lastTouchY;

        Preview() { super(MainActivity.this); }

        void toggleModeTab(TextView chatLabel, TextView workLabel) {
            selectedTab = 1 - selectedTab;
            chatLabel.setTextColor(selectedTab == 0 ? text : muted);
            workLabel.setTextColor(selectedTab == 1 ? text : muted);
            if (tabAnim != null) tabAnim.cancel();
            final float start = tabProgress;
            final float end = selectedTab;
            if (!animationsAllowed()) {
                tabProgress = end;
                invalidate();
                return;
            }
            tabAnim = ValueAnimator.ofFloat(0f, 1f);
            tabAnim.setDuration(280);
            tabAnim.setInterpolator(new DecelerateInterpolator(1.5f));
            tabAnim.addUpdateListener(v -> {
                float f = (Float) v.getAnimatedValue();
                tabProgress = start + (end - start) * f;
                tabPulse = (float) Math.sin(f * Math.PI) * 0.75f;
                invalidate();
            });
            tabAnim.start();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            long now = SystemClock.uptimeMillis();
            sandboxPress.observe(event, now);
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                lastTouchY = event.getY();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                invalidate();
                return true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dy = event.getY() - lastTouchY;
                lastTouchY = event.getY();
                scrollOffsetY = Math.max(-dp(110), Math.min(dp(110), scrollOffsetY + dy));
                invalidate();
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }

        private void viewRectInPreview(View child, RectF out) {
            out.set(0, 0, child.getWidth(), child.getHeight());
            View cursor = child;
            while (cursor != null && cursor != getParent()) {
                out.offset(cursor.getLeft(), cursor.getTop());
                Object p = cursor.getParent();
                cursor = p instanceof View ? (View) p : null;
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            int save = canvas.save();
            bounds.set(0, 0, getWidth(), getHeight());
            clip.reset();
            clip.addRoundRect(bounds, dp(28), dp(28), Path.Direction.CW);
            canvas.clipPath(clip);

            boolean on = opticalStyle() && prefs.getBoolean("enabled", true);
            int strength = prefs.getInt("strength", 70);
            int base = opticalStyle() ? (dark ? 0xff1b1d24 : 0xfff8f9fc) : background;
            int speed = prefs.getInt("speed", 55);
            float density = getResources().getDisplayMetrics().density;
            int blurDp = prefs.getInt("glass_blur", 22);
            int tintPct = prefs.getInt("glass_tint", 38);
            boolean frosted = opticalStyle() && prefs.getBoolean("glass_enabled", false);
            boolean highFps = prefs.getBoolean(FlowModule.HIGH_REFRESH_KEY, false);
            boolean powerSave = !highFps && prefs.getBoolean(FlowModule.PERFORMANCE_MODE_KEY, true);
            boolean liquid = opticalStyle() && Build.VERSION.SDK_INT >= 33
                    && prefs.getBoolean(SettingsProvider.LIQUID_GLASS_PREF, true);
            long time = SystemClock.uptimeMillis();

            drawPreviewBackdrop(canvas, on, base, speed, strength, time);

            LiquidGlassRenderer.BackdropRecorder recorder = (rec, left, top, right, bottom) -> {
                drawPreviewBackdrop(rec, on, base, speed, strength, time);
                return true;
            };

            float sx = previewGravity.tiltX();
            float sy = previewGravity.tiltY();

            // 1. Top circular buttons & mode switch capsule
            if (liquid || (on && frosted)) {
                if (topLeftBtn != null && topLeftBtn.getWidth() > 0) {
                    viewRectInPreview(topLeftBtn, btnBounds);
                    float r = btnBounds.height() * 0.5f;
                    material.draw(canvas, "prevLeftBtn", btnBounds, r, r, 0, 0, renderer, getWidth(), getHeight(),
                            base, base, speed, strength, time, density, blurDp, tintPct, false, null, null,
                            liquid ? GlassPolicy.BUTTON : GlassPolicy.NONE, 0, sx, sy, 0, 0, composerOptics, frosted, powerSave, recorder);
                }
                if (topRightBtn != null && topRightBtn.getWidth() > 0) {
                    viewRectInPreview(topRightBtn, btnBounds);
                    float r = btnBounds.height() * 0.5f;
                    material.draw(canvas, "prevRightBtn", btnBounds, r, r, 0, 0, renderer, getWidth(), getHeight(),
                            base, base, speed, strength, time, density, blurDp, tintPct, false, null, null,
                            liquid ? GlassPolicy.BUTTON : GlassPolicy.NONE, 0, sx, sy, 0, 0, composerOptics, frosted, powerSave, recorder);
                }
                if (modeTrackView != null && modeTrackView.getWidth() > 0 && tabChatView != null && tabWorkView != null) {
                    viewRectInPreview(modeTrackView, trackBounds);
                    float tr = trackBounds.height() * 0.5f;
                    material.draw(canvas, "prevTrack", trackBounds, tr, tr, 0, 0, renderer, getWidth(), getHeight(),
                            base, base, speed, strength, time, density, blurDp, tintPct, false, null, null,
                            liquid ? GlassPolicy.MODE_TRACK : GlassPolicy.NONE, 0, sx, sy, 0, 0, composerOptics, frosted, powerSave, recorder);
                    float halfW = (trackBounds.width() - dp(8)) * 0.5f;
                    float left = trackBounds.left + dp(4) + tabProgress * halfW;
                    tabBounds.set(left, trackBounds.top + dp(3), left + halfW, trackBounds.bottom - dp(3));
                    float sr = tabBounds.height() * 0.5f;
                    material.draw(canvas, "prevSelector", tabBounds, sr, sr, 0, 0, renderer, getWidth(), getHeight(),
                            base, base, speed, strength, time, density, blurDp, tintPct, true, null, null,
                            liquid ? GlassPolicy.SELECTED_TAB : GlassPolicy.NONE, tabPulse, sx, sy, 0, 0, composerOptics, frosted, powerSave, recorder);
                }
            }

            // 2. Bottom composer lens with live 2D spring press
            if (composer != null && composer.getWidth() > 0 && composer.getHeight() > 0) {
                viewRectInPreview(composer, composerBounds);
                float radius = composerBounds.height() * 0.5f;
                int[] loc = new int[2];
                getLocationOnScreen(loc);
                float screenL = loc[0] + composerBounds.left;
                float screenT = loc[1] + composerBounds.top;
                boolean hit = sandboxPress.hits(screenL, screenT, composerBounds.width(), composerBounds.height());
                float p = hit ? sandboxPress.amount(time) : 0f;
                float tx = hit ? Math.max(-1f, Math.min(1f, sx + sandboxPress.tilt(density))) : sx;
                float ty = hit ? Math.max(-1f, Math.min(1f, sy + sandboxPress.tiltY(density))) : sy;
                float fx = hit ? sandboxPress.focus(screenL, composerBounds.width()) : 0f;
                float fy = hit ? sandboxPress.focusY(screenT, composerBounds.height()) : 0f;
                if ((!on && !liquid) || !material.draw(canvas, "previewComposer", composerBounds, radius, radius, 0, 0,
                        renderer, getWidth(), getHeight(), base, base, speed, strength, time,
                        density, blurDp, tintPct, false, null, null, liquid ? GlassPolicy.INPUT : GlassPolicy.NONE,
                        p, tx, ty, fx, fy, composerOptics, frosted, powerSave, recorder)) {
                    composerFallback.setColor(opticalStyle() ? (dark ? 0xff34343a : 0xfff6f6f6) : surface);
                    canvas.drawRoundRect(composerBounds, radius, radius, composerFallback);
                }
            }
            canvas.restoreToCount(save);

            boolean activeAnim = opticalStyle() && (sandboxPress.animating(time) || (tabAnim != null && tabAnim.isRunning()));
            if (hasWindowFocus() && getVisibility() == VISIBLE && (activeAnim || (on && strength > 0 && (!powerSave || highFps)))) {
                if (activeAnim || highFps) postInvalidateOnAnimation();
                else postInvalidateDelayed(60);
            }
        }

        private void drawPreviewBackdrop(Canvas c, boolean on, int base, int speed, int strength, long time) {
            renderer.drawAt(c, getWidth(), getHeight(), base, base, on, speed, strength, time);
            // Draw crisp simulated message cards & colorful pills that slide with scrollOffsetY
            // across both the top capsule and bottom composer so refraction & 7-band dispersion are vivid.
            float w = getWidth();
            float yShift = scrollOffsetY;
            samplePaint.setColor(dark ? 0x663b82f6 : 0x522563eb);
            sampleChip.set(dp(26), dp(36) + yShift, dp(164), dp(58) + yShift);
            c.drawRoundRect(sampleChip, dp(11), dp(11), samplePaint);

            samplePaint.setColor(dark ? 0x58ec4899 : 0x45db2777);
            sampleChip.set(w - dp(158), dp(42) + yShift, w - dp(28), dp(64) + yShift);
            c.drawRoundRect(sampleChip, dp(11), dp(11), samplePaint);

            if (composer != null && composer.getTop() > 0) {
                float cy = composer.getTop() + dp(6) + yShift;
                samplePaint.setColor(dark ? 0x682563eb : 0x552563eb);
                sampleChip.set(dp(34), cy - dp(12), dp(172), cy + dp(10));
                c.drawRoundRect(sampleChip, dp(11), dp(11), samplePaint);

                samplePaint.setColor(dark ? 0x5ca855f7 : 0x488b5cf6);
                sampleChip.set(w - dp(164), cy - dp(6), w - dp(32), cy + dp(16));
                c.drawRoundRect(sampleChip, dp(11), dp(11), samplePaint);

                samplePaint.setColor(dark ? 0x5010b981 : 0x42059669);
                sampleChip.set(w * 0.30f, cy + dp(24), w * 0.72f, cy + dp(44));
                c.drawRoundRect(sampleChip, dp(10), dp(10), samplePaint);
            }
        }

        @Override public void onWindowFocusChanged(boolean focused) {
            super.onWindowFocusChanged(focused);
            if (focused) invalidate();
        }
    }

    private final class SliderRail extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint(3);
        SliderRail(int color) { paint.setColor(color); }
        @Override public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float y = b.exactCenterY();
            canvas.drawRoundRect(new RectF(b.left, y - dp(2), b.right, y + dp(2)), dp(2), dp(2), paint);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicHeight() { return dp(4); }
    }

    /** Small monochrome line icons, drawn at any density without a font dependency. */
    private final class Icon extends View {
        private final String kind;
        private final Paint paint = new Paint(3);
        private final Path path = new Path();

        Icon(String kind, int color) {
            super(MainActivity.this);
            this.kind = kind;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.8f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void color(int color) { paint.setColor(color); invalidate(); }
        private void segment(Canvas c, float x, float y, float a, float b) { c.drawLine(x, y, a, b, paint); }

        @Override protected void onDraw(Canvas canvas) {
            int saved = canvas.save();
            float size = Math.min(getWidth() - getPaddingLeft() - getPaddingRight(), getHeight() - getPaddingTop() - getPaddingBottom());
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24f, size / 24f);
            path.reset();
            if (kind.equals("home")) {
                path.moveTo(3, 10); path.lineTo(12, 3); path.lineTo(21, 10); path.lineTo(21, 20);
                path.lineTo(15, 20); path.lineTo(15, 14); path.lineTo(9, 14); path.lineTo(9, 20); path.lineTo(3, 20);
                path.close(); canvas.drawPath(path, paint);
            } else if (kind.equals("sliders")) {
                segment(canvas, 5, 3, 5, 21); segment(canvas, 12, 3, 12, 21); segment(canvas, 19, 3, 19, 21);
                canvas.drawCircle(5, 8, 2.2f, paint); canvas.drawCircle(12, 16, 2.2f, paint); canvas.drawCircle(19, 9, 2.2f, paint);
            } else if (kind.equals("info")) {
                canvas.drawCircle(12, 12, 9, paint); segment(canvas, 12, 11, 12, 17); canvas.drawCircle(12, 7.5f, 0.5f, paint);
            } else if (kind.equals("plus")) {
                segment(canvas, 5, 12, 19, 12); segment(canvas, 12, 5, 12, 19);
            } else if (kind.equals("menu")) {
                segment(canvas, 4, 8, 20, 8); segment(canvas, 4, 15, 15, 15);
            } else if (kind.equals("wave")) {
                segment(canvas, 4, 10, 4, 14); segment(canvas, 8, 6, 8, 18); segment(canvas, 12, 3, 12, 21);
                segment(canvas, 16, 7, 16, 17); segment(canvas, 20, 10, 20, 14);
            } else if (kind.equals("flow")) {
                path.moveTo(2, 8); path.cubicTo(8, -1, 16, 17, 22, 8); canvas.drawPath(path, paint);
                path.reset(); path.moveTo(2, 16); path.cubicTo(8, 7, 16, 25, 22, 16); canvas.drawPath(path, paint);
            } else if (kind.equals("glass")) {
                canvas.drawRoundRect(new RectF(3, 3, 21, 21), 5, 5, paint);
                segment(canvas, 8, 15, 15, 8); segment(canvas, 12, 17, 17, 12);
            } else if (kind.equals("keyboard")) {
                canvas.drawRoundRect(new RectF(2, 5, 22, 19), 3, 3, paint);
                for (int r = 0; r < 2; r++) for (int col = 0; col < 4; col++) segment(canvas, 6 + col * 4, 9 + r * 4, 6.5f + col * 4, 9 + r * 4);
                segment(canvas, 8, 16, 16, 16);
            } else if (kind.equals("shade")) {
                canvas.drawRoundRect(new RectF(4, 3, 20, 21), 4, 4, paint);
                segment(canvas, 7, 8, 17, 8); segment(canvas, 8, 12, 16, 12); segment(canvas, 9, 16, 15, 16);
            } else if (kind.equals("speed")) {
                canvas.drawArc(new RectF(3, 4, 21, 22), 180, 180, false, paint);
                segment(canvas, 12, 13, 17, 8); segment(canvas, 3, 14, 3, 16); segment(canvas, 21, 14, 21, 16);
            } else if (kind.equals("spark")) {
                path.moveTo(12, 2); path.lineTo(15, 9); path.lineTo(22, 12); path.lineTo(15, 15);
                path.lineTo(12, 22); path.lineTo(9, 15); path.lineTo(2, 12); path.lineTo(9, 9);
                path.close(); canvas.drawPath(path, paint);
            } else {
                path.moveTo(9, 6); path.lineTo(15, 12); path.lineTo(9, 18); canvas.drawPath(path, paint);
            }
            canvas.restoreToCount(saved);
        }
    }
}
