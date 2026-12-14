package app.chatgpt.flow;

final class NativeReadGateTest {
    static void check(boolean v){if(!v)throw new AssertionError();}
    public static void main(String[] args){
        NativeReadGate g=new NativeReadGate();
        g.observe("chatA","old",false,1);
        check(g.ready("chatA","old",2)==0);
        g.observe("chatA","new",true,3);
        g.observe("chatA","old",false,4);
        g.observe("chatA","new",false,5);
        long t=g.ready("chatA","new",5);
        check(t!=0&&g.consume("chatA","new",t));
        check(!g.consume("chatA","new",t));
        g.observe("chatA","new",true,6);
        check(g.ready("chatA","new",7)==0);
        g.observe("chatA","manual",true,8);
        t=g.ready("chatA","manual",9);g.manual("chatA","manual");
        check(!g.consume("chatA","manual",t));
        g.observe("chatA","switch",true,10);t=g.ready("chatA","switch",11);
        g.observe("chatB","oldB",false,12);check(!g.consume("chatA","switch",t));
        g.observe("chatB","amb1",true,13);g.observe("chatB","amb2",true,14);
        check(g.ready("chatB","amb1",15)==0&&g.ready("chatB","amb2",15)==0);
        g.reset();g.observe("chatC","timeout",true,16);
        check(g.ready("chatC","timeout",16+NativeReadGate.MAX_PENDING_MS+1)==0);
        g.observe("chatC","paused",true,17);t=g.ready("chatC","paused",18);g.reset();
        check(!g.consume("chatC","paused",t));
        check(NativeReadGate.successfulStatus("FINISHED_SUCCESSFULLY"));
        check(NativeReadGate.successfulStatus("FinishedSuccessfully"));
        check(!NativeReadGate.successfulStatus("FAILED")&&!NativeReadGate.successfulStatus(null));
        System.out.println("NativeReadGateTest: all checks passed");
    }
}
