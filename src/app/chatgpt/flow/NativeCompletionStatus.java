package app.chatgpt.flow;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.Set;

/** Resolve the host's success constant by semantic enum metadata, never by guessed ordinal. */
final class NativeCompletionStatus {
    static Object resolve(Class<?> type){
        Object[] constants=type.getEnumConstants();
        if(constants==null)return null;
        Set<Object> matches=new LinkedHashSet<>();
        for(Object value:constants){
            Enum<?> e=(Enum<?>)value;
            if(NativeReadGate.successfulStatus(e.name()))matches.add(value);
        }
        try{
            for(Field f:type.getDeclaredFields()){
                if(!f.isEnumConstant())continue;
                for(Annotation a:f.getDeclaredAnnotations()){
                    if(!a.annotationType().getName().equals("kotlinx.serialization.SerialName"))continue;
                    Object name=a.annotationType().getMethod("value").invoke(a);
                    if(name instanceof String&&NativeReadGate.successfulStatus((String)name)){
                        f.setAccessible(true);matches.add(f.get(null));
                    }
                }
            }
        }catch(ReflectiveOperationException|RuntimeException ignored){}
        // Kotlin enum serializers preserve wire names even when JVM fields are obfuscated.
        try{
            Field companionField=type.getDeclaredField("Companion");companionField.setAccessible(true);
            if(Modifier.isStatic(companionField.getModifiers())){
                Object companion=companionField.get(null);
                Method serializer=companion.getClass().getMethod("serializer");serializer.setAccessible(true);
                Object codec=serializer.invoke(companion);
                Method descriptor=codec.getClass().getMethod("getDescriptor");descriptor.setAccessible(true);
                Object desc=descriptor.invoke(codec);
                Method count=desc.getClass().getMethod("getElementsCount"),name=desc.getClass().getMethod("getElementName",int.class);
                count.setAccessible(true);name.setAccessible(true);
                if(Integer.valueOf(constants.length).equals(count.invoke(desc))){
                    for(Object value:constants){
                        Object serial=name.invoke(desc,((Enum<?>)value).ordinal());
                        if(serial instanceof String&&NativeReadGate.successfulStatus((String)serial))matches.add(value);
                    }
                }
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return matches.size()==1?matches.iterator().next():null;
    }
    private NativeCompletionStatus(){}
}
