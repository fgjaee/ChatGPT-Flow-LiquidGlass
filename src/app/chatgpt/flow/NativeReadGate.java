package app.chatgpt.flow;

import java.util.LinkedHashSet;
import java.util.Objects;

/** Foreground, single-message pending-to-ready latch. Never arm an already completed row. */
final class NativeReadGate {
    static final long MAX_PENDING_MS=30*60*1000L;
    private static final int MAX_SEEN=512;
    private final LinkedHashSet<Key> seen=new LinkedHashSet<>();
    private String scope;
    private Key pending;
    private long lastPending, ticket;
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
    private void remember(Key k){
        if(k==null)return;
        seen.add(k);
        if(seen.size()>MAX_SEEN)seen.remove(seen.iterator().next());
    }
    private Key key(String s,String id){return valid(s)&&valid(id)?new Key(s,id):null;}
    private void enter(String s){
        if(!Objects.equals(scope,s)){reset();scope=s;}
    }
    void reset(){remember(pending);pending=null;scope=null;ambiguous=false;lastPending=0;ticket++;}
    void observe(String s,String id,boolean incomplete,long now){
        Key k=key(s,id);if(k==null)return;
        enter(s);
        if(!incomplete){if(!k.equals(pending))remember(k);return;}
        if(seen.contains(k))return;
        if(ambiguous){remember(k);return;}
        if(pending!=null&&!pending.equals(k)){
            remember(pending);remember(k);pending=null;ambiguous=true;ticket++;return;
        }
        pending=k;lastPending=now;ticket++;
    }
    long ready(String s,String id,long now){
        Key k=key(s,id);
        if(k==null||ambiguous||!k.equals(pending)||seen.contains(k))return 0;
        if(now<lastPending||now-lastPending>MAX_PENDING_MS){reset();return 0;}
        return ++ticket;
    }
    boolean consume(String s,String id,long token){
        Key k=key(s,id);
        if(token==0||token!=ticket||k==null||!k.equals(pending)||ambiguous||seen.contains(k))return false;
        remember(k);pending=null;ticket++;return true;
    }
    void manual(String s,String id){
        Key k=key(s,id);if(k==null)return;
        remember(k);if(k.equals(pending)){pending=null;ticket++;}
    }
    static boolean successfulStatus(String name){
        return name!=null&&name.replace("_", "").equalsIgnoreCase("FinishedSuccessfully");
    }
}
