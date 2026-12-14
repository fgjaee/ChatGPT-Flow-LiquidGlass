package app.chatgpt.flow;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;

/** Exact 2634222 native message readiness and inline Read Aloud callback. */
final class NativeReadHooks {
    private final ConversationExtras extras;
    private final FlowModule module;
    private final NativeReadGate gate;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ThreadLocal<Frame> frame=new ThreadLocal<>();
    private final HashSet<String> unknownStatus=new HashSet<>();
    private final Class<?> message,ordinary,callback,eligibleContext;
    private final Field id,scope,role,status,finished,hidden,ownerMessage,ownerRow,enabled,
            callbackKind,callbackMessage,callbackContext,contextType,callbackSource;
    private final Object assistant,inline,successStatus;
    private final Method rowMessage,incomplete,blocked,nativeEligible,invoke;
    private static final class Frame {
        final Object row,model;
        final String scope,id;
        final boolean allowed;
        boolean eligibilityObserved;
        Object action;
        Frame(Object row,Object model,String scope,String id,boolean allowed){
            this.row=row;this.model=model;this.scope=scope;this.id=id;this.allowed=allowed;
        }
    }
    private NativeReadHooks(FlowModule m,ClassLoader l,ConversationExtras e)throws Exception {
        module=m;extras=e;gate=e.nativeReadGate;
        Class<?> k=type(l,"k1n0"),owner=type(l,"w0n0"),qot=type(l,"qot");
        message=type(l,"bpm0");ordinary=type(l,"gpt");callback=type(l,"mxt");
        eligibleContext=type(l,"tf8");
        Class<?> fn0=type(l,"kotlin.jvm.functions.Function0"),fn1=type(l,"kotlin.jvm.functions.Function1");
        Class<?> composer=type(l,"baq"),modifier=type(l,"y3o0"),source=type(l,"src0");
        id=field(message,"a",String.class);scope=field(message,"e",String.class);
        role=field(message,"g",type(l,"ki21"));status=field(message,"s",type(l,"rwm0"));
        successStatus=NativeCompletionStatus.resolve(status.getType());
        Log.i("ConversationExtras","Native successful status mapped="+(successStatus!=null));
        finished=field(message,"N2",boolean.class);hidden=field(message,"A",boolean.class);
        assistant=field(type(l,"ki21"),"c",type(l,"ki21")).get(null);
        ownerMessage=field(owner,"b",message);ownerRow=field(owner,"d",qot);
        enabled=field(owner,"i",boolean.class);
        callbackKind=field(callback,"a",byte.class);callbackMessage=field(callback,"e",Object.class);
        callbackContext=field(callback,"c",Object.class);callbackSource=field(callback,"f",Object.class);
        contextType=field(type(l,"c30"),"a",type(l,"xf8"));
        inline=field(type(l,"s0z0"),"a",type(l,"s0z0")).get(null);
        rowMessage=method(qot,"j",message);incomplete=method(message,"i",boolean.class);
        blocked=method(message,"l",boolean.class);invoke=method(callback,"invoke",Object.class);
        nativeEligible=method(k,"g",boolean.class,qot,boolean.class);
        Method outer=method(k,"e",void.class,qot,boolean.class,type(l,"bzn0"),
                boolean.class,boolean.class,boolean.class,type(l,"w3n0"),boolean.class,
                type(l,"r3n0"),boolean.class,boolean.class,fn1,fn1,modifier,
                boolean.class,boolean.class,type(l,"s1n0"),boolean.class,boolean.class,
                java.util.List.class,java.util.Set.class,source,type(l,"o3f0"),type(l,"zvm0"),
                composer,int.class,int.class,int.class,int.class);
        Method render=method(owner,"invoke",Object.class,Object.class,Object.class,Object.class);
        Method button=method(k,"a",void.class,String.class,source,int.class,fn0,modifier,
                boolean.class,boolean.class,composer,int.class,int.class);

        // Resolve all reflection before installing the version-scoped hooks.
        module.glassHook(outer,chain->{
            if(active())try{Object model=model(chain.getArg(0));if(model!=null)observe(model);}
            catch(Throwable error){gate.reset();module.glassError("Native read state unavailable",error);}
            return chain.proceed();
        });
        module.glassHook(render,chain->{
            if(!active())return chain.proceed();
            Frame f=null,previous=frame.get();
            try{
                Object self=chain.getThisObject(),row=ownerRow.get(self),model=model(row);
                Object rendered=ownerMessage.get(self);
                if(model!=null && same(model,rendered))
                    f=new Frame(row,rendered,(String)scope.get(rendered),(String)id.get(rendered),enabled.getBoolean(self));
            }catch(Throwable error){gate.reset();module.glassError("Native read render scope unavailable",error);}
            if(f==null)return chain.proceed();
            frame.set(f);
            Object result;
            try{result=chain.proceed();}
            finally{if(previous==null)frame.remove();else frame.set(previous);}
            try{finish(f);}
            catch(Throwable error){gate.reset();module.glassError("Native read scheduling unavailable",error);}
            return result;
        });
        module.glassHook(nativeEligible,chain->{
            Object result=chain.proceed();
            Frame f=frame.get();
            if(f!=null&&chain.getArg(0)==f.row&&Boolean.valueOf(f.allowed).equals(chain.getArg(1)))
                f.eligibilityObserved=Boolean.TRUE.equals(result);
            return result;
        });
        module.glassHook(button,chain->{
            Object result=chain.proceed();
            Frame f=frame.get();
            if(f!=null&&f.eligibilityObserved&&"read_aloud".equals(chain.getArg(0))
                    &&Integer.valueOf(0x7f130d1f).equals(chain.getArg(2))){
                try{
                    Object action=chain.getArg(3);
                    if(validCallback(action,f.model))f.action=action;
                }catch(Throwable error){module.glassError("Native read control unavailable",error);}
            }
            return result;
        });
        module.glassHook(invoke,chain->{
            if(active())try{
                Object action=chain.getThisObject();
                if(callbackKind.getByte(action)==1){
                    Object model=callbackMessage.get(action);
                    if(message.isInstance(model))gate.manual((String)scope.get(model),(String)id.get(model));
                }
            }catch(Throwable error){gate.reset();module.glassError("Native manual read observation unavailable",error);}
            return chain.proceed();
        });
        module.glassDeopt(render);
        module.glassDeopt(outer);
    }
    static void install(FlowModule m,ClassLoader l,ConversationExtras e)throws Exception{
        new NativeReadHooks(m,l,e);
    }
    private boolean active(){
        return Looper.myLooper()==Looper.getMainLooper()&&extras.nativeReadActive();
    }
    private Object model(Object row)throws Exception{
        if(row==null||row.getClass()!=ordinary)return null; // aggregate/image/tool rows are not assumed equivalent
        Object m=rowMessage.invoke(row);
        return message.isInstance(m)&&role.get(m)==assistant?m:null;
    }
    private boolean same(Object a,Object b)throws Exception{
        return message.isInstance(a)&&message.isInstance(b)
                &&java.util.Objects.equals(id.get(a),id.get(b))
                &&java.util.Objects.equals(scope.get(a),scope.get(b));
    }
    private void observe(Object m)throws Exception{
        gate.observe((String)scope.get(m),(String)id.get(m),
                Boolean.TRUE.equals(incomplete.invoke(m)),SystemClock.uptimeMillis());
    }
    private boolean validCallback(Object action,Object m)throws Exception{
        if(action==null||action.getClass()!=callback||callbackKind.getByte(action)!=1
                ||callbackSource.get(action)!=inline||callbackMessage.get(action)!=m)return false;
        Object ctx=callbackContext.get(action);
        return ctx!=null&&contextType.getDeclaringClass().isInstance(ctx)
                &&eligibleContext.isInstance(contextType.get(ctx));
    }
    private void finish(Frame f)throws Exception{
        if(!active()){gate.reset();return;}
        observe(f.model);
        if(!f.eligibilityObserved||f.action==null||!f.allowed||!finished.getBoolean(f.model)
                ||hidden.getBoolean(f.model)||Boolean.TRUE.equals(blocked.invoke(f.model)))return;
        Object value=status.get(f.model);
        String name=value instanceof Enum?((Enum<?>)value).name():null;
        long ticket=gate.ready(f.scope,f.id,SystemClock.uptimeMillis());
        if(ticket==0)return;
        if(successStatus==null||value!=successStatus){
            if(unknownStatus.size()<12&&unknownStatus.add(name))
                Log.i("ConversationExtras","Native completion status not verified: "+name);
            return;
        }
        handler.post(()->{
            if(!active()){gate.reset();return;}
            try{
                Object latest=model(f.row);
                if(!same(f.model,latest)||status.get(latest)!=successStatus
                        ||!validCallback(f.action,f.model)
                        ||!Boolean.TRUE.equals(nativeEligible.invoke(null,f.row,f.allowed)))return;
                if(!gate.consume(f.scope,f.id,ticket,SystemClock.uptimeMillis()))return;
                invoke.invoke(f.action);
                Log.i("ConversationExtras","Native inline read invoked");
            }catch(Throwable error){module.glassError("Native read invocation unavailable",error);}
        });
    }
    private static Class<?> type(ClassLoader l,String n)throws Exception{return Class.forName(n,false,l);}
    private static Field field(Class<?> c,String n,Class<?> t)throws Exception{
        Field f=c.getDeclaredField(n);if(f.getType()!=t)throw new NoSuchFieldException(c.getName()+"."+n);
        f.setAccessible(true);return f;
    }
    private static Method method(Class<?> c,String n,Class<?> r,Class<?>... p)throws Exception{
        Method m=c.getDeclaredMethod(n,p);if(m.getReturnType()!=r)throw new NoSuchMethodException(c.getName()+"."+n);
        m.setAccessible(true);return m;
    }
}
