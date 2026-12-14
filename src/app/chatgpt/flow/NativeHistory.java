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
    private String current;
    private boolean invalid;
    void clear(){rows.clear();current=null;invalid=false;}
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
