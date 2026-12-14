package app.chatgpt.flow;

import java.util.LinkedHashSet;
import java.util.Objects;

/** Single-message foreground transition latch. Only an observed pending-to-terminal message can play. */
final class NativeReadGate {
    static final long MAX_PENDING_MS=30*60*1000L, MAX_READY_MS=8000L;
    private static final int MAX_SEEN=512;
    private final LinkedHashSet<Key> seen=new LinkedHashSet<>();
    private String scope;
    private Key pending;
    private long lastPending, completedAt=-1, ticket;
    private boolean ambiguous;
    private static final class Key {
        final String scope,id;
        Key(String scope,String id){this.scope=scope;this.id=id;}
        @Override public boolean equals(Object o){
            if(!(o instanceof Key))return false;
            Key k=(Key)o;return scope.equals(k.scope)&&id.equals(k.id);
        }
        @Override public int hashCode(){return Objects.hash(scope,id);}
    }
    private static boolean valid(String s){return s!=null&&!s.isEmpty();}
    private Key key(String s,String id){return valid(s)&&valid(id)?new Key(s,id):null;}
    private void remember(Key k){
        if(k==null)return;
        seen.add(k);
        if(seen.size()>MAX_SEEN)seen.remove(seen.iterator().next());
    }
    private void discard(){remember(pending);pending=null;completedAt=-1;lastPending=0;ticket++;}
    void reset(){discard();scope=null;ambiguous=false;}
    private void enter(String s){if(!Objects.equals(scope,s)){reset();scope=s;}}
    private void expire(long now){
        if(pending==null)return;
        long base=completedAt>=0?completedAt:lastPending;
        long limit=completedAt>=0?MAX_READY_MS:MAX_PENDING_MS;
        if(now<base||now-base>limit)discard();
    }
    void observe(String s,String id,boolean incomplete,long now){
        Key k=key(s,id);if(k==null)return;
        enter(s);expire(now);
        if(!incomplete){
            if(k.equals(pending)){if(completedAt<0){completedAt=now;ticket++;}}
            else remember(k);
            return;
        }
        if(seen.contains(k))return;
        if(ambiguous){remember(k);return;}
        if(pending!=null){
            if(completedAt>=0){
                boolean same=k.equals(pending);discard();
                if(same)return;
            }else if(!pending.equals(k)){
                remember(k);discard();ambiguous=true;return;
            }
        }
        pending=k;lastPending=now;ticket++;
    }
    long ready(String s,String id,long now){
        expire(now);
        Key k=key(s,id);
        if(k==null||ambiguous||completedAt<0||!k.equals(pending)||seen.contains(k))return 0;
        return ++ticket;
    }
    boolean consume(String s,String id,long token,long now){
        expire(now);
        Key k=key(s,id);
        if(token==0||token!=ticket||k==null||completedAt<0||!k.equals(pending)||ambiguous||seen.contains(k))return false;
        discard();return true;
    }
    void manual(String s,String id){Key k=key(s,id);if(k==null)return;remember(k);if(k.equals(pending))discard();}
    static boolean successfulStatus(String name){
        return name!=null&&name.replace("_","").equalsIgnoreCase("FinishedSuccessfully");
    }
}
