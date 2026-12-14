package app.chatgpt.flow;

import android.app.Activity;
import android.content.Context;
import android.graphics.BlendMode;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.ref.WeakReference;

/** Static surface tint only. No scene recording, RenderNode, blur, touch hook or frame loop. */
final class FlatThemeHooks {
    private final FlowModule module;
    private final int style;
    private final boolean dynamic;
    private final Field layout, modifiers, nativePaint, themeGroup, themeBackground;
    private final Method fold, parent, themeColors;
    private final Object tags, chatTags;
    private final ThreadLocal<Scope> current=new ThreadLocal<>();
    private WeakReference<Activity> activity=new WeakReference<>(null);
    private boolean verified;
    private boolean dark;
    private AppearanceStyle.Colors colors;
    private static final class Scope {
        Object coordinator; float width,height; int role=-1;
    }
    FlatThemeHooks(FlowModule m,ClassLoader loader,ComposeSymbols s,int style,boolean dynamic)throws Exception {
        module=m;this.style=style;this.dynamic=dynamic;
        Class<?> modifier=s.type("g5i0"), function2=s.type("kotlin.jvm.functions.Function2");
        Class<?> coordinator=s.type("qwj0"), bridge=s.type("pib0"), wrapper=s.type("ol2"), paint=s.type("ew2");
        layout=field(coordinator,"u");
        modifiers=s.field("androidx.compose.ui.node.LayoutNode","N1");
        nativePaint=field(paint,"a");
        parent=s.type("androidx.compose.ui.node.LayoutNode").getDeclaredMethod("F");parent.setAccessible(true);
        fold=modifier.getMethod("a",Object.class,function2);fold.setAccessible(true);
        themeColors=s.method("x3t0","c",s.type("a1q"));themeColors.setAccessible(true);
        themeGroup=field(themeColors.getReturnType(),"c");themeBackground=field(themeGroup.getType(),"g");
        tags=Proxy.newProxyInstance(loader,new Class<?>[]{function2},(p,method,args)->{
            if(method.getDeclaringClass()==Object.class)return objectMethod(p,method,args);
            int role=(Integer)args[0];String tag=tag(args[1]);
            return tag==null?role:GlassPolicy.combine(role,"HistoryListItem".equals(tag)?GlassPolicy.MENU:GlassPolicy.kind(tag));
        });
        chatTags=Proxy.newProxyInstance(loader,new Class<?>[]{function2},(p,method,args)->{
            if(method.getDeclaringClass()==Object.class)return objectMethod(p,method,args);
            if(Boolean.TRUE.equals(args[0]))return true;
            String tag=tag(args[1]);
            return "ConversationScreenContentScaffold".equals(tag) || "CodexRemoteHomeScaffoldContent".equals(tag)
                || "CodexRemoteOpenedThreadSurface".equals(tag) || "CodexRemotePromptComposerContent".equals(tag);
        });
        Method scaffold=null;
        for(Method method:s.methodOwner("isv0","a").getDeclaredMethods()){
            Class<?>[] p=method.getParameterTypes();
            if(method.getName().equals(s.methodName("isv0","a")) && p.length==13 && p[0]==modifier && p[5]==long.class)scaffold=method;
        }
        if(scaffold==null)throw new NoSuchMethodException("Static conversation scaffold");
        scaffold.setAccessible(true);
        Method draw=bridge.getDeclaredMethod("b",s.type("wjf"),long.class,coordinator,s.type("b600"),s.type("ec60"));draw.setAccessible(true);
        Method round=wrapper.getDeclaredMethod("e",float.class,float.class,float.class,float.class,float.class,float.class,paint);
        Method rectangle=s.method("ol2","s",float.class,float.class,float.class,float.class,paint);
        Class<?> pathType=s.type("sw2");Field nativePath=field(pathType,"a");
        Method pathDraw=s.method("ol2","o",pathType,paint);
        // Resolve every required mapping before installing any visual hooks.
        module.glassHook(Activity.class.getDeclaredMethod("onCreate",android.os.Bundle.class),chain->{
            Object a=chain.getThisObject();
            if(a instanceof Activity && a.getClass().getName().equals("com.openai.chatgpt.MainActivity")){
                try{
                    Activity host=(Activity)a;activity=new WeakReference<>(host);
                    verified=host.getPackageManager().getPackageInfo("com.openai.chatgpt",0).versionCode==s.build;
                }catch(Exception e){verified=false;}
            }
            return chain.proceed();
        });
        module.glassHook(scaffold,chain->{
            Object[] replacement=null;
            if(verified)try{
                if(Boolean.TRUE.equals(fold.invoke(chain.getArg(0),Boolean.FALSE,chatTags))){
                    int defaults=(Integer)chain.getArg(12);
                    long packed=(Long)chain.getArg(5);
                    if((defaults&32)!=0){
                        Object theme=themeColors.invoke(null,chain.getArg(10));
                        packed=themeBackground.getLong(themeGroup.get(theme));
                    }
                    if((packed&63L)==0 && ((int)(packed>>>32)>>>24)==255){
                        boolean nativeDark=Palette.isDark((int)(packed>>>32));
                        if(colors==null || dark!=nativeDark){
                            dark=nativeDark;colors=AndroidThemeColors.resolve(activity.get(),style,dark,dynamic);
                        }
                        replacement=chain.getArgs().toArray();
                        replacement[5]=((long)colors.background)<<32;
                        replacement[11]=((Integer)replacement[11]&~196608)|131072;
                        replacement[12]=defaults&~32;
                    }
                }
            }catch(Throwable e){module.glassError("Static scaffold tint unavailable",e);}
            return replacement==null?chain.proceed():chain.proceed(replacement);
        });
        module.glassHook(draw,chain->{
            if(!verified || colors==null)return chain.proceed();
            Scope previous=current.get(),scope=new Scope();
            scope.coordinator=chain.getArg(2);long size=(Long)chain.getArg(1);
            scope.width=Float.intBitsToFloat((int)(size>>>32));scope.height=Float.intBitsToFloat((int)size);
            current.set(scope);
            try{return chain.proceed();}finally{if(previous==null)current.remove();else current.set(previous);}
        });
        for(Method method:new Method[]{round,rectangle,pathDraw}){
            method.setAccessible(true);
            module.glassHook(method,chain->{
                Paint target=null;int old=0,newColor=0;
                try{
                    Scope scope=current.get();
                    if(scope!=null && colors!=null){
                        Paint p=(Paint)nativePaint.get(chain.getArg(method==pathDraw?1:method==round?6:4));
                        int color=p.getColor();
                        if(p.getStyle()==Paint.Style.FILL && p.getShader()==null && p.getColorFilter()==null
                            && (p.getXfermode()==null || p.getBlendMode()==BlendMode.SRC_OVER)
                            && AppearanceStyle.neutralBacking(color,dark)){
                            float w,h;
                            if(method==pathDraw){
                                Path path=(Path)nativePath.get(chain.getArg(0));
                                if(path.isInverseFillType()||!path.isConvex()){w=0;h=0;}
                                else{RectF bounds=new RectF();path.computeBounds(bounds,true);w=bounds.width();h=bounds.height();}
                            }else{
                                w=(Float)chain.getArg(2)-(Float)chain.getArg(0);
                                h=(Float)chain.getArg(3)-(Float)chain.getArg(1);
                            }
                            Activity a=activity.get();float d=a==null?1:a.getResources().getDisplayMetrics().density;
                            if(w>=28*d && h>=26*d){
                                int role=role(scope);
                                if(allowed(role) && (method==pathDraw
                                        ?GlassPolicy.panelPathEligible(role,w,h,scope.width,scope.height,d,color,dark)
                                        :GlassPolicy.eligible(role,w,h,scope.width,scope.height,d,color,dark))){
                                    target=p;old=color;newColor=AppearanceStyle.surfaceColor(colors,role);
                                }
                            }
                        }
                    }
                }catch(Throwable e){module.glassError("Static control tint unavailable",e);}
                if(target==null)return chain.proceed();
                target.setColor(newColor);
                try{return chain.proceed();}finally{target.setColor(old);}
            });
        }
        String caller=s.methodName("mut","f");
        for(Method method:s.methodOwner("mut","f").getDeclaredMethods())if(method.getName().equals(caller))module.glassDeopt(method);
    }
    private int role(Scope scope)throws Exception {
        if(scope.role>=0)return scope.role;
        Object node=layout.get(scope.coordinator);int role=GlassPolicy.NONE;
        for(int depth=0;depth<12 && node!=null;depth++){
            int local=(Integer)fold.invoke(modifiers.get(node),GlassPolicy.NONE,tags);
            role=GlassPolicy.inherit(role,local);
            if(role==GlassPolicy.EXCLUDE)break;
            node=parent.invoke(node);
        }
        return scope.role=role;
    }
    private static boolean allowed(int role){
        return role==GlassPolicy.INPUT || role==GlassPolicy.PILL || role==GlassPolicy.MENU
            || role==GlassPolicy.COMPOSER_MENU || role==GlassPolicy.SETTINGS_CARD
            || role==GlassPolicy.MODE_TRACK || role==GlassPolicy.SELECTED_TAB;
    }
    private Field tagField;
    private String tag(Object e)throws Exception{
        if(e==null || !e.getClass().getName().equals("io.sentry.compose.SentryModifier$SentryTagModifierNodeElement"))return null;
        if(tagField==null)tagField=field(e.getClass(),"tag");
        return (String)tagField.get(e);
    }
    private static Field field(Class<?> c,String n)throws Exception{Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
    private static Object objectMethod(Object p,Method m,Object[] a){
        if(m.getName().equals("equals"))return p==a[0];
        if(m.getName().equals("hashCode"))return System.identityHashCode(p);
        return "FlowStaticTheme";
    }
}
