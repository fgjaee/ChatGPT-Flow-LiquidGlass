package app.chatgpt.flow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import android.os.Looper;

/** Exact 2634222 sidebar row renderer; observe the same ID predicate as the native UI. */
final class NativeSidebarHooks {
    static void install(FlowModule module,ClassLoader loader,ConversationExtras extras)throws Exception {
        Class<?> owner=Class.forName("pbo0",false,loader);
        Class<?> row=Class.forName("w3c0",false,loader);
        Class<?> fn=Class.forName("kotlin.jvm.functions.Function1",false,loader);
        Class<?> modifier=Class.forName("y3o0",false,loader);
        Class<?> ub=Class.forName("ub",false,loader);
        Class<?> j9=Class.forName("j9",false,loader);
        Class<?> composer=Class.forName("baq",false,loader);
        Method render=owner.getDeclaredMethod("i",row,java.util.Set.class,fn,fn,String.class,
                boolean.class,modifier,boolean.class,ub,j9,boolean.class,composer,int.class,int.class);
        if(render.getReturnType()!=void.class)throw new NoSuchMethodException("Sidebar row return type");
        Method match=Class.forName("kv31",false,loader).getDeclaredMethod("G",row,String.class);
        if(match.getReturnType()!=boolean.class)throw new NoSuchMethodException("Sidebar identity predicate");
        Field id=row.getDeclaredField("a"),title=row.getDeclaredField("b");
        if(id.getType()!=String.class || title.getType()!=String.class)throw new NoSuchFieldException("Sidebar identity fields");
        render.setAccessible(true);match.setAccessible(true);id.setAccessible(true);title.setAccessible(true);
        // The exact row dispatcher is the only caller deoptimized. No input or drawing hooks.
        Class<?> entry=Class.forName("dt61",false,loader);
        Class<?> context=Class.forName("jx61",false,loader);
        Class<?> paging=Class.forName("cwp0",false,loader);
        Method caller=owner.getDeclaredMethod("s",entry,java.util.Set.class,boolean.class,boolean.class,
                boolean.class,boolean.class,boolean.class,context,fn,fn,ub,boolean.class,boolean.class,
                paging,modifier,j9,boolean.class,boolean.class,composer,int.class,int.class,int.class);
        module.glassHook(render,chain->{
            if(Looper.myLooper()==Looper.getMainLooper() && extras.capturingNativeHistory()){
                try{
                    Object model=chain.getArg(0);
                    String current=(String)chain.getArg(4);
                    if(model!=null && current!=null){
                        boolean selected=Boolean.TRUE.equals(match.invoke(null,model,current));
                        extras.observeNativeHistory(current,(String)id.get(model),(String)title.get(model),selected);
                    }
                }catch(Throwable error){extras.rejectNativeHistory();module.glassError("Native sidebar identity unavailable",error);}
            }
            return chain.proceed();
        });
        module.glassDeopt(caller);
    }
    private NativeSidebarHooks(){}
}
