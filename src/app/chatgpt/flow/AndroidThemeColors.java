package app.chatgpt.flow;

import android.content.Context;
import android.content.res.Resources;

/** Android 12+ Monet tonal palette, with a deterministic fallback. */
final class AndroidThemeColors {
    static AppearanceStyle.Colors resolve(Context context,int style,boolean dark,boolean dynamic) {
        int color=0;
        if (style==AppearanceStyle.MATERIAL && dynamic && context!=null) {
            try {
                Resources r=context.getResources();
                int id=r.getIdentifier(dark?"system_accent1_200":"system_accent1_700","color","android");
                if(id!=0) color=r.getColor(id,context.getTheme());
            } catch(RuntimeException ignored) {}
        }
        return AppearanceStyle.colors(style,dark,color);
    }
    private AndroidThemeColors(){}
}
