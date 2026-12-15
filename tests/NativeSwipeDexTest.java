package app.chatgpt.flow;

import java.io.*;
import java.nio.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/** Synthetic DEX-table/code fixture: validates instruction walking, references and list-field resolution.
 * This deliberately is not a loadable Android class or a claim about any host APK.
 */
final class NativeSwipeDexTest {
    static final String STATE="Lstate;",CTX="Lctx;",PAGE="Lpage;",MOD="Lmod;",COMP="Lcomp;",ROW="Lrow;",
            OWNER="Lrenderer;",CLICK="Landroidx/compose/foundation/c;",UB="Lub;",COLOR="Lcolor;",SCOPE="Lscope;",
            FN0=NativeSwipeDex.FN0,FN1=NativeSwipeDex.FN1,LIST=NativeSwipeDex.LIST,SET=NativeSwipeDex.SET,
            STR=NativeSwipeDex.STR,ARRAY=NativeSwipeDex.ARRAY;
    static void check(boolean b){if(!b)throw new AssertionError();}
    static final class M {
        final String owner,name,result;final String[] args;int[] code;int codeOffset;
        M(String o,String n,String r,String... a){owner=o;name=n;result=r;args=a;}
    }
    static final class Fixture {
        final List<String> strings=new ArrayList<>(),types=new ArrayList<>();
        final List<M> methods=new ArrayList<>();
        final ByteBuffer bytes=ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN);
        int str(String v){int i=strings.indexOf(v);if(i<0){i=strings.size();strings.add(v);}return i;}
        int type(String v){str(v);int i=types.indexOf(v);if(i<0){i=types.size();types.add(v);}return i;}
        int m(String owner,String name,String result,String... args){
            type(owner);str(name);type(result);for(String a:args)type(a);
            methods.add(new M(owner,name,result,args));return methods.size()-1;
        }
        int alloc(int n){int start=bytes.position();bytes.position(start+n);return start;}
        void align(){while((bytes.position()&3)!=0)bytes.put((byte)0);}
        void uleb(int n){do{int v=n&127;n>>>=7;bytes.put((byte)(v|(n==0?0:128)));}while(n!=0);}
        int code(int[] insns){
            align();int p=bytes.position();bytes.putShort((short)32);bytes.putShort((short)0);
            bytes.putShort((short)32);bytes.putShort((short)0);bytes.putInt(0);bytes.putInt(insns.length);
            for(int i:insns)bytes.putShort((short)i);return p;
        }
        int classData(String owner){
            int off=bytes.position(),count=0;
            for(M m:methods)if(m.owner.equals(owner)&&m.code!=null)count++;
            uleb(0);uleb(0);uleb(count);uleb(0);int previous=0;
            for(int i=0;i<methods.size();i++){
                M m=methods.get(i);if(!m.owner.equals(owner)||m.code==null)continue;
                uleb(i-previous);previous=i;uleb(m.name.equals("<init>")?1:9);uleb(m.codeOffset);
            }
            return off;
        }
        byte[] make(boolean conflictingOrder,boolean validClick){
            int hist=m(OWNER,"history","V",CTX,STATE,PAGE,FN1,UB,FN0,"F",MOD,SCOPE,SCOPE,"Lmode;",FN0,FN1,LIST,COMP,"I","I","I");
            int row=m(OWNER,"renderRow","V",ROW,SET,FN1,FN1,STR,"Z",MOD,"Z",UB,COLOR,"Z",COMP,"I","I");
            int draw=m(OWNER,"drawRow","V",ROW,FN0,FN0,MOD,SET,"Z",STR,"Linteraction;",UB,COLOR,"Z",COMP,"I","I","I");
            int dispatch=m(OWNER,"dispatch","V","Litem;",SET,"Z","Z","Z","Z","Z",CTX,FN1,FN1,UB,"Z","Z","Lpaging;",MOD,COLOR,"Z","Z",COMP,"I","I","I");
            int selected=m("Lpredicate;","selected","Z",ROW,STR);
            int click=m(CLICK,"click",MOD,MOD,"Linteraction;","Lindication;","Z",STR,"Lrole;",STR,FN0,FN0,"Z",validClick?FN0:FN1,"I");
            int ctor=m(STATE,"<init>","V");
            int add=m(ARRAY,"add","Z","Ljava/lang/Object;");
            int cap=m(OWNER,"cappedHistory",ARRAY,LIST,"I",CTX);
            type(STATE);type(ARRAY);str("historyOrder");str("differentOrder");str("activeConversation");
            methods.get(cap).code=new int[]{0x4354,2,0x0338,5,0x021f,type(ROW),0x2071,selected,0x0032,0x000a,0x0011};
            methods.get(hist).code=new int[]{0x000e};
            // invoke-static and invoke-static/range refs, with realistic instruction widths.
            methods.get(row).code=new int[]{0x2071,selected,0x0010,0x000a,0x0f77,draw,0,0x000e};
            methods.get(draw).code=new int[]{0x0c77,click,0,0x000c,0x000e};
            methods.get(dispatch).code=new int[]{0x0e77,row,0,0x000e};
            methods.get(ctor).code=conflictingOrder
                    ?new int[]{0x3420,type(ROW),0x206e,add,0x0032,0x000a,0x025b,0,
                        0x3420,type(ROW),0x206e,add,0x0032,0x000a,0x025b,1,0x000e}
                    :new int[]{0x3420,type(ROW),0x206e,add,0x0032,0x000a,0x025b,0,0x000e};
            // Shorty is unused by the parser, but its string ID must be present.
            int shorty=str("V");
            bytes.position(112);
            int strOff=alloc(strings.size()*4),typeOff=alloc(types.size()*4),protoOff=alloc(methods.size()*12),
                    fieldOff=alloc(24),methodOff=alloc(methods.size()*8),classOff=alloc(64);
            for(int i=0;i<strings.size();i++){
                String s=strings.get(i);int p=bytes.position();bytes.putInt(strOff+i*4,p);uleb(s.length());
                bytes.put(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));bytes.put((byte)0);
            }
            for(int i=0;i<types.size();i++)bytes.putInt(typeOff+4*i,strings.indexOf(types.get(i)));
            for(int i=0;i<methods.size();i++){
                M m=methods.get(i);align();int p=bytes.position();
                bytes.putInt(m.args.length);for(String a:m.args)bytes.putShort((short)types.indexOf(a));
                int pr=protoOff+12*i;
                bytes.putInt(pr,shorty);bytes.putInt(pr+4,types.indexOf(m.result));bytes.putInt(pr+8,p);
                int md=methodOff+8*i;
                bytes.putShort(md,(short)types.indexOf(m.owner));bytes.putShort(md+2,(short)i);bytes.putInt(md+4,strings.indexOf(m.name));
            }
            for(int i=0;i<2;i++){
                int f=fieldOff+8*i;bytes.putShort(f,(short)types.indexOf(STATE));bytes.putShort(f+2,(short)types.indexOf(ARRAY));
                bytes.putInt(f+4,strings.indexOf(i==0?"historyOrder":"differentOrder"));
            }
            int cf=fieldOff+16;bytes.putShort(cf,(short)types.indexOf(CTX));bytes.putShort(cf+2,(short)types.indexOf(STR));
            bytes.putInt(cf+4,strings.indexOf("activeConversation"));
            for(M m:methods)if(m.code!=null)m.codeOffset=code(m.code);
            int ownerData=classData(OWNER),stateData=classData(STATE);
            bytes.putInt(classOff,types.indexOf(OWNER));bytes.putInt(classOff+24,ownerData);
            bytes.putInt(classOff+32,types.indexOf(STATE));bytes.putInt(classOff+32+24,stateData);
            int size=bytes.position();
            byte[] magic={'d','e','x',10,'0','3','5',0};for(int i=0;i<8;i++)bytes.put(i,magic[i]);
            bytes.putInt(32,size);bytes.putInt(36,112);bytes.putInt(40,0x12345678);
            int[] header={strings.size(),strOff,types.size(),typeOff,methods.size(),protoOff,3,fieldOff,methods.size(),methodOff,2,classOff};
            for(int i=0;i<header.length;i++)bytes.putInt(56+i*4,header[i]);
            return Arrays.copyOf(bytes.array(),size);
        }
    }
    static NativeSwipeDex.Mapping run(byte[] dex)throws IOException{
        File apk=Files.createTempFile("native-swipe-test-",".apk").toFile();
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(apk))){
                out.putNextEntry(new ZipEntry("classes2.dex"));out.write(dex);out.closeEntry();
            }
            return NativeSwipeDex.discover(Collections.singletonList(apk),STATE,CTX,PAGE,MOD,COMP);
        }finally{Files.deleteIfExists(apk.toPath());}
    }
    public static void main(String[] args)throws Exception{
        NativeSwipeDex.Mapping m=run(new Fixture().make(false,true));
        check(m.history.name.equals("history")&&m.row.name.equals("renderRow")&&m.draw.name.equals("drawRow"));
        check(m.selected.name.equals("selected")&&m.click.name.equals("click")&&m.dispatcher.name.equals("dispatch"));
        check(m.order.name.equals("historyOrder"));
        check(m.currentContext!=null&&m.currentContext.owner.equals(CTX)&&m.currentContext.name.equals("activeConversation"));
        boolean rejected=false;try{run(new Fixture().make(true,true));}catch(IOException e){rejected=true;}check(rejected);
        rejected=false;try{run(new Fixture().make(false,false));}catch(IOException e){rejected=true;}check(rejected);
        rejected=false;try{run(new byte[112]);}catch(IOException e){rejected=true;}check(rejected);
        System.out.println("NativeSwipeDexTest: all checks passed");
    }
}
