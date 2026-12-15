package app.chatgpt.flow;
import java.util.*;

final class NativeSwipeSessionTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(ChatNavigation.sidebarVisible(false,1)); // main-window close navigation menu
        check(ChatNavigation.sidebarVisible(true,0)); // attached sidebar
        check(!ChatNavigation.sidebarVisible(false,0));
        check(!ChatNavigation.sidebarVisible(false,2));
        check(ChatNavigation.drawerRecovery(true,false,0)==ChatNavigation.RECOVERY_WAIT);
        check(ChatNavigation.drawerRecovery(true,true,4)==ChatNavigation.RECOVERY_WAIT);
        check(ChatNavigation.drawerRecovery(false,false,4)==ChatNavigation.RECOVERY_WAIT);
        check(ChatNavigation.drawerRecovery(false,true,4)==ChatNavigation.RECOVERY_REOPEN);
        check(ChatNavigation.drawerRecovery(true,false,10)==ChatNavigation.RECOVERY_STOP);
        check(ChatNavigation.drawerRecovery(false,false,10)==ChatNavigation.RECOVERY_STOP);
        NativeSwipeSession s=new NativeSwipeSession();
        Object a=new String("same"),b=new String("same"),c=new Object(),callback=new Object();
        List<Object> order=Arrays.asList(a,b,c);
        final int[] count={0};
        s.order(Collections.emptyList());check(!s.hasObservation());
        s.order(order);check(s.hasObservation());
        check(s.current(a,"active",o->o==b));
        s.action(c,callback,()->count[0]++);
        s.order(order);
        s.action(c,callback,()->count[0]++);
        Runnable r=s.take(1);check(r!=null);r.run();check(count[0]==1&&s.take(1)==null);
        s.clear();s.order(order);check(s.current(a,"active",o->o==b));
        s.action(c,new Object(),()->count[0]++);s.action(c,new Object(),()->count[0]++);
        check(s.take(1)==null);
        s.clear();s.order(order);check(s.current(c,"active",o->o==b));
        s.action(a,callback,()->count[0]++);check(s.take(-1)!=null);
        s.clear();s.order(order);check(!s.current(a,"ambiguous",o->o==a||o==b));check(s.take(1)==null);
        s.clear();s.order(order);check(s.current(a,"active",o->o==b));
        s.action(c,callback,()->count[0]++);s.order(Arrays.asList(b,a,c));check(s.take(1)==null);
        s.clear();s.order(order);check(s.current(c,"active",o->o==b));
        check(!s.current(c,"changed",o->o==a));check(s.take(1)==null);
        s.clear();s.order(Arrays.asList(a,a,c));check(!s.contains(a));
        s.clear();s.order(order);check(s.current(a,"active",o->o==a));check(s.take(-1)==null);
        s.clear();check(s.take(1)==null);
        // Copied render models need not be identical to objects in C0.
        final class Model {final String id,alias;Model(String id,String alias){this.id=id;this.alias=alias;}}
        Model first=new Model("first","alias-first"),second=new Model("second","alias-second"),
                third=new Model("third","alias-third"),copy=new Model("third","alias-third");
        java.util.function.BiPredicate<Object,String> identity=(o,key)->o instanceof Model&&
                (((Model)o).id.equals(key)||((Model)o).alias.equals(key));
        s.clear();s.order(Arrays.asList(first,second,third));
        Object canonical=s.observeRow(copy,"second",Arrays.asList("title","third","alias-third"),identity);
        check(canonical==third);s.action(canonical,callback,()->count[0]++);check(s.take(1)!=null);
        s.clear();s.order(Arrays.asList(first,second,third));
        check(s.observeRow(new Model("outside","outside"),"second",Collections.singletonList("outside"),identity)==null);
        check(s.observeRow(copy,null,Collections.singletonList("third"),identity)==third);
        s.clear();s.order(Arrays.asList(first,second,third));
        check(s.observeRow(copy,null,Collections.singletonList("third"),identity)==null);
        check(s.reason(1).equals("native current conversation ID absent"));
        check(s.observeCurrent("second",o->identity.test(o,"second")));
        check(s.observeRow(copy,null,Collections.singletonList("third"),identity)==third);
        s.clear();s.order(Arrays.asList(first,second,third));
        Model conflicting=new Model("first","third");
        check(s.observeRow(conflicting,"second",Arrays.asList("first","third"),identity)==null);
        s.clear();s.order(Arrays.asList(first,second,third));
        check(s.observeRow(copy,"outside",Collections.singletonList("third"),identity)==null);
        check(s.reason(1).equals("active conversation not in native history"));
        String ctx="Lctx;",state="Lstate;",paging="Lpage;",mod="Lmod;",comp="Lcomp;";
        String[] history={ctx,state,paging,NativeSwipeDex.FN1,"Lub;",NativeSwipeDex.FN0,"F",mod,
            "Lscope;","Lscope;","Lmode;",NativeSwipeDex.FN0,NativeSwipeDex.FN1,NativeSwipeDex.LIST,comp,"I","I","I"};
        check(NativeSwipeDex.historyShape(history,state,ctx,paging,mod,comp));
        history[1]="Lwrong;";check(!NativeSwipeDex.historyShape(history,state,ctx,paging,mod,comp));
        String[] row={"Lrow;",NativeSwipeDex.SET,NativeSwipeDex.FN1,NativeSwipeDex.FN1,NativeSwipeDex.STR,"Z",mod,"Z","Lub;","Lcolor;","Z",comp,"I","I"};
        check(NativeSwipeDex.rowShape(row,"Lub;",mod,comp));
        row[4]="I";check(!NativeSwipeDex.rowShape(row,"Lub;",mod,comp));
        System.out.println("NativeSwipeSessionTest: all checks passed");
    }
}
