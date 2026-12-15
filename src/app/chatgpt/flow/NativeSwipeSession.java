package app.chatgpt.flow;

import java.util.*;
import java.util.function.Predicate;
import java.util.function.BiPredicate;

/** One user-initiated, live sidebar transaction. No IDs, titles or actions persisted. */
final class NativeSwipeSession {
    private final List<Object> rows=new ArrayList<>();
    private final IdentityHashMap<Object,Action> actions=new IdentityHashMap<>();
    private final Set<Object> conflicts=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());
    private String active;
    private int selected=-1;
    private boolean invalid,consumed;
    private int orderCalls,rowCalls,drawCalls,clickCalls,registeredCalls,missingCurrent,foreignRows,reconciledRows,currentCalls;
    void noteDraw(){drawCalls++;}
    void noteClick(){clickCalls++;}
    String summary(){return "orderCalls="+orderCalls+"; rows="+rows.size()+"; rowCalls="+rowCalls
            +"; currentCalls="+currentCalls+"; missingCurrent="+missingCurrent+"; foreignRows="+foreignRows
            +"; reconciledRows="+reconciledRows+"; selectedIndex="+selected+"; drawCalls="+drawCalls+"; clickCalls="+clickCalls
            +"; registeredCalls="+registeredCalls+"; availableActions="+actions.size()+"; invalid="+invalid;}
    private static final class Action {
        final Object identity;final Runnable run;
        Action(Object id,Runnable r){identity=id;run=r;}
    }
    void clear(){rows.clear();actions.clear();conflicts.clear();active=null;selected=-1;invalid=consumed=false;
        orderCalls=rowCalls=drawCalls=clickCalls=registeredCalls=missingCurrent=foreignRows=reconciledRows=currentCalls=0;}
    void reject(){invalid=true;actions.clear();}
    boolean hasObservation(){return invalid||!rows.isEmpty()||active!=null;}
    int index(Object row){for(int i=0;i<rows.size();i++)if(rows.get(i)==row)return i;return -1;}
    boolean contains(Object row){return !invalid&&!consumed&&index(row)>=0;}
    void order(List<?> ordered){
        orderCalls++;
        if(invalid||consumed)return;
        if(ordered==null||ordered.size()>400){reject();return;}
        // The opening composition can contain a loading/empty state before real history arrives.
        if(ordered.isEmpty()){if(active!=null)reject();else{rows.clear();actions.clear();conflicts.clear();}return;}
        boolean same=rows.size()==ordered.size();
        for(int i=0;same&&i<rows.size();i++)same=rows.get(i)==ordered.get(i);
        if(same)return;
        if(active!=null){reject();return;}
        rows.clear();actions.clear();conflicts.clear();
        for(Object row:ordered){if(row==null||index(row)>=0){reject();return;}rows.add(row);}
    }
    boolean observeCurrent(String value,Predicate<Object> predicate){
        currentCalls++;
        if(invalid||consumed||rows.isEmpty())return false;
        if(value==null||value.isEmpty()){missingCurrent++;return selected>=0;}
        if(active!=null){
            if(!active.equals(value)){reject();return false;}
            return selected>=0;
        }
        int found=-1;
        for(int i=0;i<rows.size();i++)if(predicate.test(rows.get(i))){
            if(found>=0){reject();return false;}found=i;
        }
        // A nonempty current identity outside ordinary history is not a license to
        // choose the first conversation. Retain diagnostics and wait for live state.
        if(found<0)return false;
        active=value;selected=found;return true;
    }
    boolean current(Object row,String value,Predicate<Object> predicate){
        rowCalls++;
        return observeCurrent(value,predicate)&&contains(row);
    }
    /** Resolve a rendered model to the authoritative ordered row. Native identity
     * aliases are tested by the host predicate, not equals(), title or field order. */
    Object canonical(Object rendered,List<String> candidates,BiPredicate<Object,String> predicate){
        if(invalid||consumed||rendered==null)return null;
        int same=index(rendered);
        if(same>=0)return rows.get(same);
        int found=-1;
        for(String key:new LinkedHashSet<>(candidates)){
            if(key==null||key.isEmpty()||!predicate.test(rendered,key))continue;
            int match=-1;
            for(int i=0;i<rows.size();i++)if(predicate.test(rows.get(i),key)){
                if(match>=0){foreignRows++;return null;}
                match=i;
            }
            if(match<0)continue;
            if(found>=0&&found!=match){foreignRows++;return null;}
            found=match;
        }
        if(found<0){foreignRows++;return null;}
        reconciledRows++;return rows.get(found);
    }
    Object observeRow(Object rendered,String value,List<String> candidates,BiPredicate<Object,String> predicate){
        rowCalls++;
        if(!observeCurrent(value,o->predicate.test(o,value)))return null;
        return canonical(rendered,candidates,predicate);
    }
    void action(Object row,Object identity,Runnable run){
        registeredCalls++;
        if(!contains(row)||active==null||selected<0||identity==null||run==null||conflicts.contains(row))return;
        Action old=actions.get(row);
        if(old!=null){if(old.identity!=identity){actions.remove(row);conflicts.add(row);}return;}
        actions.put(row,new Action(identity,run));
    }
    Runnable take(int direction){
        if(invalid||consumed||selected<0||(direction!=1&&direction!=-1))return null;
        int next=selected+direction;if(next<0||next>=rows.size())return null;
        Action action=actions.get(rows.get(next));if(action==null)return null;
        consumed=true;actions.clear();return action.run;
    }
    String reason(int direction){
        if(invalid)return "ambiguous or changed native history";
        if(rows.isEmpty())return "native history not observed";
        if(selected<0)return missingCurrent==currentCalls?"native current conversation ID absent":"active conversation not in native history";
        int next=selected+direction;
        if(next<0||next>=rows.size())return "end of native history";
        if(conflicts.contains(rows.get(next)))return "ambiguous adjacent action";
        if(actions.containsKey(rows.get(next)))return "adjacent action ready but sidebar visibility unconfirmed";
        return "adjacent row action not composed";
    }
}
