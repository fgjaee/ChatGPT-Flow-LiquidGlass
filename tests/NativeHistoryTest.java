package app.chatgpt.flow;
import java.util.Arrays;
final class NativeHistoryTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        NativeHistory h=new NativeHistory();
        h.observe("current","id1","First",false);
        h.observe("current","id2","Second",true);
        h.observe("current","id3","Third",false);
        check(h.selectedIndex(Arrays.asList("id1","id2","id3"))==1);
        check("id2".equals(h.idFor("second",null)));
        h.observe("current","id4","Second",false);
        check(h.idFor("second",null)==null);
        check("id2".equals(h.idFor("second","SidebarConversation_id2")));
        check(h.selectedIndex(Arrays.asList("id2","id2"))==-1);
        h.observe("newcurrent","id5","Other",true);
        check(h.selectedId()==null);
        h.clear();check(!h.observed());
        h.observe("current","id1","First",true);
        h.observe("current","id2","Second",true);
        check(h.selectedId()==null);
        h.clear();h.observe(null,null,null,false);
        check(h.observed() && h.selectedId()==null);
        h.beginOrder();
        h.addOrdered("a","id1","First",false);
        h.addOrdered("a","id2","Second",true);
        h.addOrdered("a","id3","Third",false);
        h.addOrdered("a","id4","Fourth",false);
        check(h.hasOrder());
        check("id3".equals(h.adjacentId(1)));
        check("id1".equals(h.adjacentId(-1)));
        check(h.visibleNeighbor(Arrays.asList("id1","id3","id4"),1)==1);
        check(h.visibleNeighbor(Arrays.asList("id2","id4"),1)==-1);
        check(h.visibleNeighbor(Arrays.asList("id3","id3"),1)==-1);
        check(h.adjacentId(2)==null);
        h.addOrdered("a","id3","Third",false);
        check(!h.hasOrder()&&h.adjacentId(1)==null);
        h.beginOrder();
        h.addOrdered("a","id1","First",true);
        check(h.adjacentId(-1)==null);
        h.clear();check(!h.hasOrder());
        h.beginOrder();h.addOrdered("a","1","First",true);h.addOrdered("a","2","Second",false);
        final int[] calls={0};h.registerAction("a","2",()->calls[0]++);
        Runnable selected=h.takeAction(1);check(selected!=null);selected.run();check(calls[0]==1&&h.takeAction(1)==null);
        h.registerAction("a","2",()->calls[0]++);h.registerAction("a","2",()->calls[0]++);
        check(h.takeAction(1)==null);h.clear();check(h.takeAction(1)==null);
        System.out.println("NativeHistoryTest: all checks passed");
    }
}
