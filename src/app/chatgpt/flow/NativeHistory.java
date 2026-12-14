package app.chatgpt.flow;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;

/** A single sidebar-open transaction. No persisted IDs, titles or stale callbacks. */
final class NativeHistory {
    private static final class Row {
        final String title;
        final boolean selected;
        Row(String title,boolean selected){this.title=title;this.selected=selected;}
    }
    private final Map<String,Row> rows=new LinkedHashMap<>();
    private final Map<String,Runnable> actions=new LinkedHashMap<>();
    private final java.util.Set<String> ambiguousActions=new java.util.HashSet<>();
    private final java.util.ArrayList<String> ordered=new java.util.ArrayList<>();
    private boolean snapshot;
    private String current;
    private boolean invalid;
    void clear(){rows.clear();ordered.clear();actions.clear();ambiguousActions.clear();snapshot=false;current=null;invalid=false;}
    boolean hasOrder(){return snapshot&&!invalid&&current!=null;}
    void beginOrder(){clear();snapshot=true;}
    void addOrdered(String active,String id,String title,boolean selected){
        if(id==null || ordered.contains(id)){invalid=true;return;}
        observe(active,id,title,selected);
        if(!invalid)ordered.add(id);
    }
    String adjacentId(int direction){
        if(!hasOrder() || (direction!=1&&direction!=-1))return null;
        String active=selectedId();if(active==null)return null;
        int i=ordered.indexOf(active);if(i<0)return null;
        int next=i+direction;
        return next>=0&&next<ordered.size()?ordered.get(next):null;
    }
    int visibleNeighbor(List<String> visible,int direction){
        String target=adjacentId(direction);if(target==null)return -1;
        int result=-1;
        for(int i=0;i<visible.size();i++)if(target.equals(visible.get(i))){
            if(result>=0)return -1;result=i;
        }
        return result;
    }
    void registerAction(String active,String id,Runnable action){
        if(!hasOrder()||!current.equals(active)||!rows.containsKey(id)||action==null||ambiguousActions.contains(id))return;
        if(actions.containsKey(id)){actions.remove(id);ambiguousActions.add(id);return;}
        actions.put(id,action);
    }
    Runnable takeAction(int direction){
        String target=adjacentId(direction);
        return target==null||ambiguousActions.contains(target)?null:actions.remove(target);
    }
    boolean observed(){return current!=null || invalid;}
    void observe(String active,String id,String title,boolean selected){
        if(active==null || active.isEmpty() || id==null || id.isEmpty()){invalid=true;return;}
        if(current==null)current=active;
        else if(!current.equals(active)){invalid=true;return;}
        if(rows.size()>=400 && !rows.containsKey(id)){invalid=true;return;}
        String normalized=title==null?"":title.trim().toLowerCase(Locale.ROOT);
        Row old=rows.get(id);
        if(old!=null && (!old.title.equals(normalized) || old.selected!=selected)){invalid=true;return;}
        rows.put(id,new Row(normalized,selected));
    }
    /** Resolve visible semantics only if one native ID owns the label. */
    String idFor(String title,String tag){
        if(invalid || current==null)return null;
        if(tag!=null && tag.startsWith("SidebarConversation_")){
            String id=tag.substring("SidebarConversation_".length());
            return rows.containsKey(id)?id:null;
        }
        String result=null;
        for(Map.Entry<String,Row> e:rows.entrySet()){
            if(title==null || title.isEmpty() || !title.equals(e.getValue().title))continue;
            if(result!=null)return null;
            result=e.getKey();
        }
        return result;
    }
    String selectedId(){
        if(invalid || current==null)return null;
        String id=null;
        for(Map.Entry<String,Row> e:rows.entrySet())if(e.getValue().selected){
            if(id!=null)return null;
            id=e.getKey();
        }
        return id;
    }
    int selectedIndex(List<String> ids){
        String selected=selectedId();int found=-1;
        if(selected==null)return -1;
        for(int i=0;i<ids.size();i++)if(selected.equals(ids.get(i))){
            if(found>=0)return -1;
            found=i;
        }
        return found;
    }
}
