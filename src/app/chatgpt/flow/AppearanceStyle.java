package app.chatgpt.flow;

/** Pure policy: UI style, independent manager tone, and contrast-safe static palettes. */
public final class AppearanceStyle {
    public static final String KEY = "interface_style", TONE_KEY = "interface_tone", DYNAMIC_KEY = "material_dynamic_color";
    public static final int GLASS = 0, MIUIX = 1, MATERIAL = 2, NATIVE = 3;
    public static final int SYSTEM = 0, LIGHT = 1, DARK = 2;
    private AppearanceStyle() {}
    public static int style(int n) { return n >= GLASS && n <= NATIVE ? n : GLASS; }
    public static int tone(int n) { return n >= SYSTEM && n <= DARK ? n : SYSTEM; }
    public static boolean flat(int n) { return n == MIUIX || n == MATERIAL; }
    public static boolean dark(int tone, boolean systemDark) {
        return tone == DARK || (tone != LIGHT && systemDark);
    }
    public static String name(int n) {
        switch(style(n)) { case MIUIX: return "Miuix"; case MATERIAL: return "Material 3"; case NATIVE: return "Native"; default: return "Liquid Glass"; }
    }
    public static final class Colors {
        public final int background, surface, subtle, accent, accentSoft, text, muted, line;
        Colors(int bg,int s,int sub,int a,int soft,int t,int m,int l) {
            background=bg;surface=s;subtle=sub;accent=a;accentSoft=soft;text=t;muted=m;line=l;
        }
    }
    public static Colors colors(int style, boolean dark, int wallpaperAccent) {
        if (style == MIUIX) return dark
            ? new Colors(0xff18211f,0xff232e2b,0xff2a3935,0xff9cd8cb,0xff304c46,0xffedf5f2,0xffb2c4be,0xff35433f)
            : new Colors(0xffe4eeeb,0xfff5faf8,0xffe8f2ef,0xff1d685d,0xffc9e6df,0xff263330,0xff52635e,0xffdce9e5);
        if (style == MATERIAL) {
            int a = wallpaperAccent == 0 ? (dark ? 0xffa2d6cb : 0xff176b60) : wallpaperAccent | 0xff000000;
            int bg = Palette.blend(dark ? 0xff151918 : 0xfffafcfb,a,dark?.10f:.07f);
            int s = Palette.blend(dark ? 0xff202625 : 0xffffffff,a,dark?.16f:.045f);
            int soft = Palette.blend(dark ? 0xff29312f : 0xffffffff,a,dark?.24f:.22f);
            return new Colors(bg,s,Palette.blend(bg,a,.08f),a,soft,dark?0xffedf5f2:0xff202a27,dark?0xffb8c8c2:0xff52615d,Palette.blend(bg,a,.13f));
        }
        if (style == NATIVE) return dark
            ? new Colors(0xff171717,0xff242424,0xff303030,0xffdedede,0xff383838,0xfff4f4f4,0xffb7b7b7,0xff383838)
            : new Colors(0xfff7f7f7,0xffffffff,0xffeeeeee,0xff242424,0xffe7e7e7,0xff202020,0xff666666,0xffe5e5e5);
        return dark
            ? new Colors(0xff101114,0xff1d1f25,0xff282b34,0xff62a8ff,0xff2b354b,0xfff2f3f7,0xffa4a9b8,0xff2b2e37)
            : new Colors(0xfff4f6fa,0xffffffff,0xfff1f3f8,0xff1658e0,0xffeaf0ff,0xff1b1d24,0xff596070,0xfff0f1f5);
    }
    /** Only tint opaque, low-chroma backing paints near the native theme's luminance.
     * Foreground ink, images, semantic colors and transparent effects are untouched. */
    public static boolean neutralBacking(int color, boolean dark) {
        if ((color >>> 24) != 255) return false;
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        return Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b)) <= 28
            && (dark ? Math.max(r,Math.max(g,b)) <= 100 : Math.min(r,Math.min(g,b)) >= 170);
    }
    public static int surfaceColor(Colors c,int role) {
        if (role == GlassPolicy.SELECTED_TAB) return c.accentSoft;
        if (role == GlassPolicy.MODE_TRACK || role == GlassPolicy.PILL) return c.subtle;
        return c.surface;
    }
}
