package app.chatgpt.flow;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import android.os.Looper;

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
        module.glassDeopt(compact);module.glassDeopt(expanded);
    }
    private static Class<?> type(ClassLoader l,String name)throws Exception{return Class.forName(name,false,l);}
    private static Field field(Class<?> c,String n,Class<?> t)throws Exception{
        Field f=c.getDeclaredField(n);
        if(f.getType()!=t)throw new NoSuchFieldException(c.getName()+"."+n);
        f.setAccessible(true);return f;
    }
    private NativeSidebarHooks(){}
}
