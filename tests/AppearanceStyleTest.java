package app.chatgpt.flow;
public final class AppearanceStyleTest {
    private static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        check(AppearanceStyle.style(-1)==AppearanceStyle.GLASS);
        check(AppearanceStyle.style(99)==AppearanceStyle.GLASS);
        check(AppearanceStyle.flat(AppearanceStyle.MIUIX));
        check(AppearanceStyle.flat(AppearanceStyle.MATERIAL));
        check(!AppearanceStyle.flat(AppearanceStyle.NATIVE));
        check(AppearanceStyle.dark(AppearanceStyle.DARK,false));
        check(!AppearanceStyle.dark(AppearanceStyle.LIGHT,true));
        check(AppearanceStyle.dark(AppearanceStyle.SYSTEM,true));
        check(AppearanceStyle.neutralBacking(0xfff1f1f1,false));
        check(!AppearanceStyle.neutralBacking(0xff222222,false));
        check(!AppearanceStyle.neutralBacking(0xffeeeeee,true));
        check(!AppearanceStyle.neutralBacking(0x99eeeeee,false));
        check(!AppearanceStyle.neutralBacking(0xff00ff00,false));
        check(AppearanceStyle.neutralBacking(0xff333333,true));
        AppearanceStyle.Colors a=AppearanceStyle.colors(AppearanceStyle.MATERIAL,false,0xff234567);
        check(a.accent==0xff234567 && !Palette.isDark(a.background));
        check(Palette.isDark(AppearanceStyle.colors(AppearanceStyle.MIUIX,true,0).background));
        check(AppearanceStyle.surfaceColor(a,GlassPolicy.SELECTED_TAB)==a.accentSoft);
        System.out.println("AppearanceStyleTest: all checks passed");
    }
}
