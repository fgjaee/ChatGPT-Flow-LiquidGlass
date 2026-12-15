package app.chatgpt.flow;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.lang.reflect.*;
import java.util.*;

/** Discover exact native sidebar call graph once per process, outside the UI thread.
 * No stale callbacks, guessed obfuscated aliases, synthetic row taps or title-based selection.
 */
final class NativeSidebarHooks {
    static void install(FlowModule module,ClassLoader loader,ConversationExtras extras)throws Exception {
        Activity host=extras.nativeHost();
        if(host==null)throw new IllegalStateException("No resumed host");
        int build=host.getPackageManager().getPackageInfo("com.openai.chatgpt",0).versionCode;
        android.content.pm.ApplicationInfo app=host.getApplicationInfo();
        List<File> apks=new ArrayList<>();apks.add(new File(app.sourceDir));
        if(app.splitSourceDirs!=null)for(String p:app.splitSourceDirs)apks.add(new File(p));
        Handler main=new Handler(Looper.getMainLooper());
        extras.nativeSidebarState(false,true);
        Thread scan=new Thread(()->{
            try{
                ComposeSymbols s=ComposeSymbols.select(loader);
                if(s.build!=build||!s.uses342Signatures())throw new IllegalStateException("No exact supported sidebar anchor for "+build);
                Class<?> state=s.type("yd01"),paging=s.type("tpb0"),mod=s.type("g5i0"),composer=s.type("a1q"),
                        section=s.type("j3c1"),fn0=type(loader,NativeSwipeDex.FN0),fn1=type(loader,NativeSwipeDex.FN1);
                Method outer=null;
                for(Method m:s.type("t0u").getDeclaredMethods()){
                    Class<?>[] p=m.getParameterTypes();
                    if(!Modifier.isStatic(m.getModifiers())||m.getReturnType()!=void.class||p.length!=14
                            ||p[0]!=state||p[3]!=fn0||p[4]!=fn1||p[5]!=fn1||p[6]!=List.class
                            ||p[7]!=fn1||p[8]!=section||p[9]!=Set.class||p[10]!=mod||p[11]!=composer
                            ||p[12]!=int.class||p[13]!=int.class)continue;
                    if(outer!=null)throw new IllegalStateException("Ambiguous sidebar state composition");
                    outer=m;
                }
                if(outer==null)throw new NoSuchMethodException("Sidebar state composition");
                outer.setAccessible(true);
                NativeSwipeDex.Mapping map=NativeSwipeDex.discover(apks,desc(state),desc(outer.getParameterTypes()[2]),desc(paging),desc(mod),desc(composer));
                final Method stateRender=outer,history=method(loader,map.history),row=method(loader,map.row),
                        draw=method(loader,map.draw),selected=method(loader,map.selected),
                        click=method(loader,map.click),dispatcher=method(loader,map.dispatcher),invoke=fn0.getMethod("invoke");
                final Class<?> rowType=row.getParameterTypes()[0];
                Field order=state.getDeclaredField(map.order.name);
                if(order.getType()!=ArrayList.class||!Modifier.isFinal(order.getModifiers()))
                    throw new NoSuchFieldException("Ordered native conversation list");
                order.setAccessible(true);invoke.setAccessible(true);
                List<Field> identityFields=new ArrayList<>();
                for(Field f:rowType.getDeclaredFields()){
                    if(f.getType()==String.class&&!Modifier.isStatic(f.getModifiers())&&Modifier.isFinal(f.getModifiers())){
                        f.setAccessible(true);identityFields.add(f);
                    }
                }
                if(identityFields.size()>64)throw new NoSuchFieldException("Too many native row identity candidates");
                Field contextId=null;
                if(map.currentContext!=null){
                    Field f=history.getParameterTypes()[0].getDeclaredField(map.currentContext.name);
                    if(f.getType()==String.class&&!Modifier.isStatic(f.getModifiers())&&Modifier.isFinal(f.getModifiers())){
                        f.setAccessible(true);contextId=f;
                    }
                }
                final Field nativeContextId=contextId;
                main.post(()->{
                    try{
                        bind(module,extras,stateRender,history,row,draw,selected,click,dispatcher,invoke,order,rowType,identityFields,nativeContextId);
                        extras.nativeSidebarState(true,false);
                        android.util.Log.i("ConversationExtras","Native swipe fingerprints resolved for "+build
                                +"; history="+map.history.owner+"#"+map.history.name+"; row="+map.row.name
                                +"; selected="+map.selected.owner+"#"+map.selected.name+"; order="+map.order.name
                                +"; currentContext="+(nativeContextId==null?"row argument":nativeContextId.getName()));
                    }catch(Throwable error){
                        extras.nativeSidebarState(false,false);module.glassError("Native swipe binding unavailable",error);
                    }
                });
            }catch(Throwable error){
                main.post(()->{extras.nativeSidebarState(false,false);module.glassError("Native swipe discovery unavailable",error);});
            }
        },"FlowNativeSwipeScan");
        scan.start();
    }
    private static final class RowFrame{
        final Object row,canonical;Object action;boolean registered;
        RowFrame(Object row,Object canonical){this.row=row;this.canonical=canonical;}
    }
    private static void bind(FlowModule module,ConversationExtras extras,Method outer,Method history,
                             Method row,Method draw,Method selected,Method click,Method dispatcher,
                             Method invoke,Field order,Class<?> rowType,List<Field> identityFields,Field nativeContextId)throws Exception {
        ThreadLocal<RowFrame> frames=new ThreadLocal<>();
        java.util.function.BiPredicate<Object,String> predicate=(model,key)->{
            try{return Boolean.TRUE.equals(selected.invoke(null,model,key));}
            catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        };
        for(Method m:new Method[]{outer,history})module.glassHook(m,chain->{
            if(active(extras))try{
                Object state=chain.getArg(m==outer?0:1);
                Object list=order.get(state);
                if(!(list instanceof List))extras.nativeSwipe.reject();
                else{
                    for(Object item:(List<?>)list)if(!rowType.isInstance(item)){extras.nativeSwipe.reject();break;}
                    extras.nativeSwipe.order((List<?>)list);
                    if(nativeContextId!=null){
                        // The live renderer context, never a remembered previous chat.
                        Object context=chain.getArg(m==outer?2:0);
                        String value=context==null?null:(String)nativeContextId.get(context);
                        extras.nativeSwipe.observeCurrent(value,item->predicate.test(item,value));
                    }
                }
            }catch(Throwable e){extras.nativeSwipe.reject();module.glassError("Native history observation unavailable",e);}
            return chain.proceed();
        });
        module.glassHook(row,chain->{
            if(!active(extras))return chain.proceed();
            RowFrame previous=frames.get(),f=null;
            try{
                Object model=chain.getArg(0);String current=(String)chain.getArg(4);
                List<String> keys=new ArrayList<>();
                if(rowType.isInstance(model)&&!extras.nativeSwipe.contains(model)){
                    for(Field field:identityFields){
                        String key=(String)field.get(model);
                        if(key!=null&&!key.isEmpty()&&predicate.test(model,key))keys.add(key);
                    }
                }
                Object canonical=extras.nativeSwipe.observeRow(model,current,keys,predicate);
                if(canonical!=null)f=new RowFrame(model,canonical);
            }catch(Throwable e){extras.nativeSwipe.reject();module.glassError("Native selection predicate unavailable",e);}
            if(f==null)return chain.proceed();
            frames.set(f);
            Object result;
            try{result=chain.proceed();}finally{if(previous==null)frames.remove();else frames.set(previous);}
            if(f.registered&&f.action!=null){
                Object action=f.action;
                extras.nativeSwipe.action(f.canonical,action,()->{
                    try{invoke.invoke(action);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
                });
            }
            return result;
        });
        module.glassHook(draw,chain->{
            RowFrame f=frames.get();
            if(f!=null&&chain.getArg(0)==f.row&&chain.getArg(1)!=null){
                extras.nativeSwipe.noteDraw();f.action=chain.getArg(1);f.registered=false;
            }
            return chain.proceed();
        });
        module.glassHook(click,chain->{
            Object result=chain.proceed();RowFrame f=frames.get();
            if(f!=null&&f.action!=null&&chain.getArg(10)==f.action)extras.nativeSwipe.noteClick();
            // Exact action identity and the verified default-enabled registration mask.
            if(f!=null&&f.action!=null&&chain.getArg(10)==f.action&&Integer.valueOf(0x19c).equals(chain.getArg(11)))f.registered=true;
            return result;
        });
        for(Method m:new Method[]{outer,history,dispatcher,row,draw})module.glassDeopt(m);
    }
    private static boolean active(ConversationExtras extras){return Looper.myLooper()==Looper.getMainLooper()&&extras.capturingNativeHistory();}
    private static String desc(Class<?> c){
        if(c.isArray())return c.getName().replace('.','/');
        if(c==int.class)return "I";if(c==boolean.class)return "Z";if(c==float.class)return "F";if(c==void.class)return "V";
        return "L"+c.getName().replace('.','/')+";";
    }
    private static Class<?> type(ClassLoader loader,String d)throws ClassNotFoundException{
        switch(d){case "I":return int.class;case "Z":return boolean.class;case "F":return float.class;
            case "V":return void.class;case "J":return long.class;case "B":return byte.class;
            case "S":return short.class;case "C":return char.class;case "D":return double.class;}
        return Class.forName(d.startsWith("L")?d.substring(1,d.length()-1).replace('/','.'):d.replace('/','.'),false,loader);
    }
    private static Method method(ClassLoader loader,NativeSwipeDex.Ref r)throws Exception{
        Class<?>[] p=new Class<?>[r.params.length];for(int i=0;i<p.length;i++)p[i]=type(loader,r.params[i]);
        Method m=type(loader,r.owner).getDeclaredMethod(r.name,p);
        if(!Modifier.isStatic(m.getModifiers())||m.getReturnType()!=type(loader,r.result))throw new NoSuchMethodException(r.key());
        m.setAccessible(true);return m;
    }
    private NativeSidebarHooks(){}
}
