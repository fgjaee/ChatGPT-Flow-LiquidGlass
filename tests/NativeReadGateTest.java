package app.chatgpt.flow;

final class NativeReadGateTest {
    private static void check(boolean v){if(!v)throw new AssertionError();}
    private enum Status { PENDING, FINISHED_SUCCESSFULLY, FAILED }
    private enum Unknown { A,B,C }
    private enum Conflict { FINISHED_SUCCESSFULLY, FinishedSuccessfully }
    public static void main(String[] args){
        NativeReadGate g=new NativeReadGate();
        g.observe("a","old",false,1);check(g.ready("a","old",2)==0);
        g.observe("a","new",true,3);check(g.ready("a","new",4)==0);
        g.observe("a","old",false,4);
        g.observe("a","new",false,5);long t=g.ready("a","new",5);
        check(t!=0&&g.consume("a","new",t,5));check(!g.consume("a","new",t,5));
        g.observe("a","new",true,6);check(g.ready("a","new",7)==0);
        g.observe("a","missed",true,8);g.observe("a","missed",false,9);
        g.observe("a","next",true,10);g.observe("a","next",false,11);
        t=g.ready("a","next",11);check(t!=0&&g.consume("a","next",t,11));
        g.observe("a","manual",true,12);g.observe("a","manual",false,13);
        t=g.ready("a","manual",13);g.manual("a","manual");check(!g.consume("a","manual",t,14));
        g.observe("a","switch",true,15);g.observe("a","switch",false,16);
        t=g.ready("a","switch",16);g.observe("b","old",false,17);check(!g.consume("a","switch",t,17));
        g.observe("b","x",true,18);g.observe("b","y",true,19);
        g.observe("b","x",false,20);g.observe("b","y",false,21);
        check(g.ready("b","x",21)==0&&g.ready("b","y",21)==0);
        g.reset();g.observe("c","timeout",true,22);g.observe("c","timeout",false,22+NativeReadGate.MAX_PENDING_MS+1);
        check(g.ready("c","timeout",22+NativeReadGate.MAX_PENDING_MS+1)==0);
        g.observe("d","late",true,1);g.observe("d","late",false,2);t=g.ready("d","late",2);
        check(!g.consume("d","late",t,2+NativeReadGate.MAX_READY_MS+1));
        g.observe("d","pause",true,3);g.observe("d","pause",false,4);t=g.ready("d","pause",4);
        g.reset();check(!g.consume("d","pause",t,5));
        g.observe("e","reopened",true,1);g.observe("e","reopened",false,2);t=g.ready("e","reopened",2);
        g.observe("e","reopened",true,3);check(!g.consume("e","reopened",t,3));
        check(NativeCompletionStatus.resolve(Status.class)==Status.FINISHED_SUCCESSFULLY);
        check(NativeCompletionStatus.resolve(Unknown.class)==null);
        check(NativeCompletionStatus.resolve(Conflict.class)==null);
        check(NativeReadGate.successfulStatus("finished_successfully"));
        check(!NativeReadGate.successfulStatus("FAILED")&&!NativeReadGate.successfulStatus(null));
        System.out.println("NativeReadGateTest: all checks passed");
    }
}
