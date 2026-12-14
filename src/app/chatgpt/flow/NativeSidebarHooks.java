package app.chatgpt.flow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import android.os.Looper;

/** Callback registration is scoped to an actual history row composition. */
final class NativeRowFrame {
    final String active,id;
    final Object action;
    boolean registered;
    NativeRowFrame(String active,String id,Object action){this.active=active;this.id=id;this.action=action;}
}

/** Exact 2634222 history composition; C0 is B0 filtered to ordinary conversation models. */
final class NativeSidebarHooks {
    static void install(FlowModule module,ClassLoader loader,ConversationExtras extras)throws Exception {
        Class<?> owner=type(loader,"pbo0"),row=type(loader,"w3c0");
        Class<?> context=type(loader,"jx61"),state=type(loader,"nx61");
        Class<?> fn0=type(loader,"kotlin.jvm.functions.Function0"),fn1=type(loader,"kotlin.jvm.functions.Function1");
        Class<?> modifier=type(loader,"y3o0"), composer=type(loader,"baq");
        Method render=owner.getDeclaredMethod("t",context,state,type(loader,"a0h0"),fn1,
                type(loader,"ub"),fn0,float.class,modifier,type(loader,"gur0"),type(loader,"gur0"),
                type(loader,"ax61"),fn0,fn1,java.util.List.class,composer,int.class,int.class,int.class);
        if(render.getReturnType()!=void.class)throw new NoSuchMethodException("History render return type");
        Method match=type(loader,"kv31").getDeclaredMethod("G",row,String.class);
        if(match.getReturnType()!=boolean.class)throw new NoSuchMethodException("Sidebar identity predicate");
        Field current=field(context,"a",String.class),ordered=field(state,"C0",java.util.ArrayList.class);
        Field id=field(row,"a",String.class),title=field(row,"b",String.class);
        Method compact=type(loader,"squ").getDeclaredMethod("invoke",Object.class,Object.class);
        Method expanded=type(loader,"wqu").getDeclaredMethod("invoke",Object.class,Object.class);
        render.setAccessible(true);match.setAccessible(true);
        Method rowRender=owner.getDeclaredMethod("g",row,fn0,fn0,modifier,java.util.Set.class,
                boolean.class,String.class,type(loader,"zio0"),type(loader,"ub"),type(loader,"j9"),
                boolean.class,composer,int.class,int.class,int.class);
        Method clickable=type(loader,"androidx.compose.foundation.c").getDeclaredMethod("e",modifier,
                type(loader,"zio0"),type(loader,"sve0"),boolean.class,String.class,type(loader,"mi21"),
                String.class,fn0,fn0,boolean.class,fn0,int.class);
        Method invoke=fn0.getMethod("invoke");
        rowRender.setAccessible(true);clickable.setAccessible(true);invoke.setAccessible(true);
        ThreadLocal<NativeRowFrame> frames=new ThreadLocal<>();
        module.glassHook(render,chain->{
            if(Looper.myLooper()==Looper.getMainLooper() && extras.capturingNativeHistory()){
                try{
                    String active=(String)current.get(chain.getArg(0));
                    java.util.List<?> models=(java.util.List<?>)ordered.get(chain.getArg(1));
                    extras.beginNativeOrder();
                    if(active==null||active.isEmpty()||models==null||models.size()>400){
                        extras.rejectNativeHistory();
                    }else{
                        for(Object model:models){
                            if(!row.isInstance(model)){extras.rejectNativeHistory();break;}
                            extras.observeOrderedHistory(active,(String)id.get(model),(String)title.get(model),
                                    Boolean.TRUE.equals(match.invoke(null,model,active)));
                        }
                    }
                }catch(Throwable error){extras.rejectNativeHistory();module.glassError("Native ordered history unavailable",error);}
            }
            return chain.proceed();
        });
        module.glassHook(rowRender,chain->{
            if(Looper.myLooper()!=Looper.getMainLooper()||!extras.capturingNativeHistory())return chain.proceed();
            NativeRowFrame f=null,previous=frames.get();
            try{
                Object model=chain.getArg(0),action=chain.getArg(1);
                String active=(String)chain.getArg(6);
                if(row.isInstance(model)&&fn0.isInstance(action)&&active!=null)
                    f=new NativeRowFrame(active,(String)id.get(model),action);
            }catch(Throwable error){module.glassError("Native row action observation unavailable",error);}
            if(f==null)return chain.proceed();
            frames.set(f);
            Object result;
            try{result=chain.proceed();}
            finally{if(previous==null)frames.remove();else frames.set(previous);}
            if(f.registered){
                final Object action=f.action;
                extras.registerNativeRowAction(f.active,f.id,()->{
                    try{invoke.invoke(action);}
                    catch(ReflectiveOperationException e){throw new IllegalStateException("Native row action failed",e);}
                });
            }
            return result;
        });
        module.glassHook(clickable,chain->{
            Object result=chain.proceed();
            NativeRowFrame f=frames.get();
            // pbo0.g's normal row click installs its arg1 as foundation.c.e arg10.
            // 0x19c is the exact observed default mask for that registration.
            if(f!=null&&chain.getArg(10)==f.action&&Integer.valueOf(0x19c).equals(chain.getArg(11)))
                f.registered=true;
            return result;
        });
        module.glassDeopt(rowRender);module.glassDeopt(compact);module.glassDeopt(expanded);
    }
    private static Class<?> type(ClassLoader l,String name)throws Exception{return Class.forName(name,false,l);}
    private static Field field(Class<?> c,String n,Class<?> t)throws Exception{
        Field f=c.getDeclaredField(n);
        if(f.getType()!=t)throw new NoSuchFieldException(c.getName()+"."+n);
        f.setAccessible(true);return f;
    }
    private NativeSidebarHooks(){}
}
