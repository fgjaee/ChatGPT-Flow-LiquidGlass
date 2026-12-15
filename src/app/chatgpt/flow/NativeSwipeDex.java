package app.chatgpt.flow;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Discover the sidebar's native list, row predicate and action registrations from the installed DEX.
 * No global class loading or guessing by class/field names. All reads are bounded and off the UI thread.
 * The 342-family signature and call-graph fingerprints must match uniquely or no adapter is installed.
 */
final class NativeSwipeDex {
    static final String FN0="Lkotlin/jvm/functions/Function0;",FN1="Lkotlin/jvm/functions/Function1;",
            LIST="Ljava/util/List;",SET="Ljava/util/Set;",STR="Ljava/lang/String;",ARRAY="Ljava/util/ArrayList;";
    static final class Ref {
        final String owner,name,result; final String[] params;
        Ref(String owner,String name,String result,String[] params){
            this.owner=owner;this.name=name;this.result=result;this.params=params;
        }
        String key(){return owner+"->"+name+Arrays.toString(params)+result;}
    }
    static final class Member {
        final String owner,name,type;
        Member(String owner,String name,String type){this.owner=owner;this.name=name;this.type=type;}
        String key(){return owner+"->"+name+":"+type;}
    }
    static final class Mapping {
        final Ref history,row,draw,selected,click,dispatcher;
        Member order,currentContext;
        Mapping(Ref history,Ref row,Ref draw,Ref selected,Ref click,Ref dispatcher){
            this.history=history;this.row=row;this.draw=draw;this.selected=selected;this.click=click;this.dispatcher=dispatcher;
        }
        String key(){return history.key()+" "+row.key()+" "+draw.key()+" "+selected.key()+" "+click.key()+" "+dispatcher.key();}
    }
    static Mapping discover(List<File> apks,String state,String context,String paging,String modifier,String composer)throws IOException {
        Map<String,Mapping> found=new LinkedHashMap<>();
        Location stateLocation=null;
        for(File apk:apks)try(ZipFile zip=new ZipFile(apk)){
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();
                if(!entry.getName().matches("classes([0-9]+)?\\.dex"))continue;
                Dex dex=load(zip,entry);
                if(dex.definitions.containsKey(state)){
                    if(stateLocation!=null)throw new IOException("Duplicate sidebar state definition");
                    stateLocation=new Location(apk,entry.getName());
                }
                dex.findHistory(state,context,paging,modifier,composer,found);
            }
        }
        if(found.size()!=1||stateLocation==null)
            throw new IOException("Native history fingerprint matches="+found.size()+"; state="+(stateLocation!=null));
        Mapping m=found.values().iterator().next();
        try(ZipFile zip=new ZipFile(stateLocation.apk)){
            Dex dex=load(zip,zip.getEntry(stateLocation.entry));
            m.order=dex.orderField(state,m.row.params[0]);
        }
        if(m.order==null)throw new IOException("Native ordered-list fingerprint missing or ambiguous");
        return m;
    }
    private static final class Location {
        final File apk; final String entry;
        Location(File a,String e){apk=a;entry=e;}
    }
    private static Dex load(ZipFile zip,ZipEntry entry)throws IOException {
        if(entry==null||entry.getSize()<112||entry.getSize()>128L*1024*1024)throw new IOException("Invalid dex size");
        byte[] bytes=new byte[(int)entry.getSize()];
        try(DataInputStream in=new DataInputStream(zip.getInputStream(entry))){
            in.readFully(bytes);if(in.read()!=-1)throw new IOException("Unexpected dex length");
        }
        return new Dex(bytes);
    }
    static boolean historyShape(String[] p,String state,String context,String paging,String mod,String comp){
        return p.length==18&&p[0].equals(context)&&p[1].equals(state)&&p[2].equals(paging)
                &&p[3].equals(FN1)&&p[5].equals(FN0)&&p[6].equals("F")&&p[7].equals(mod)
                &&p[8].equals(p[9])&&p[11].equals(FN0)&&p[12].equals(FN1)&&p[13].equals(LIST)
                &&p[14].equals(comp)&&ints(p,15);
    }
    static boolean rowShape(String[] p,String ub,String mod,String comp){
        return p.length==14&&p[0].startsWith("L")&&p[1].equals(SET)&&p[2].equals(FN1)&&p[3].equals(FN1)
                &&p[4].equals(STR)&&p[5].equals("Z")&&p[6].equals(mod)&&p[7].equals("Z")
                &&p[8].equals(ub)&&p[10].equals("Z")&&p[11].equals(comp)&&ints(p,12);
    }
    static boolean drawShape(String[] p,String[] row,String mod,String comp){
        return p.length==15&&p[0].equals(row[0])&&p[1].equals(FN0)&&p[2].equals(FN0)&&p[3].equals(mod)
                &&p[4].equals(SET)&&p[5].equals("Z")&&p[6].equals(STR)&&p[8].equals(row[8])
                &&p[9].equals(row[9])&&p[10].equals("Z")&&p[11].equals(comp)&&ints(p,12);
    }
    static boolean clickShape(Ref m,String mod){
        String[] p=m.params;
        return m.owner.equals("Landroidx/compose/foundation/c;")&&m.result.equals(mod)&&p.length==12
                &&p[0].equals(mod)&&p[3].equals("Z")&&p[4].equals(STR)&&p[6].equals(STR)
                &&p[7].equals(FN0)&&p[8].equals(FN0)&&p[9].equals("Z")&&p[10].equals(FN0)&&p[11].equals("I");
    }
    private static boolean ints(String[] p,int from){for(int i=from;i<p.length;i++)if(!p[i].equals("I"))return false;return true;}
    static final class Definition {
        final int method,flags,code;
        Definition(int m,int f,int c){method=m;flags=f;code=c;}
    }
    static final class Instruction {
        final int at,word,op;
        Instruction(int at,int word){this.at=at;this.word=word;op=word&255;}
        boolean invokes(){return op>=0x6e&&op<=0x72||op>=0x74&&op<=0x78;}
        boolean staticCall(){return op==0x71||op==0x77;}
    }
    static final class Dex {
        final byte[] data;
        final int stringCount,stringOff,typeCount,typeOff,protoCount,protoOff,fieldCount,fieldOff,methodCount,methodOff;
        final String[] strings,types;
        final Map<String,Integer> definitions=new HashMap<>();
        Dex(byte[] data)throws IOException{
            this.data=data;
            if(data.length<112||data[0]!='d'||data[1]!='e'||data[2]!='x'||data[3]!='\n'
                    ||u32(32)!=data.length||u32(40)!=0x12345678)throw new IOException("Unsupported dex header");
            stringCount=u32(56);stringOff=u32(60);typeCount=u32(64);typeOff=u32(68);
            protoCount=u32(72);protoOff=u32(76);fieldCount=u32(80);fieldOff=u32(84);
            methodCount=u32(88);methodOff=u32(92);
            table(stringCount,stringOff,4);table(typeCount,typeOff,4);table(protoCount,protoOff,12);
            table(fieldCount,fieldOff,8);table(methodCount,methodOff,8);
            strings=new String[stringCount];types=new String[typeCount];
            int n=u32(96),off=u32(100);table(n,off,32);
            for(int i=0;i<n;i++){int p=off+32*i;definitions.put(type(u32(p)),u32(p+24));}
        }
        void table(int n,int off,int width)throws IOException{
            if(n<0||off<0||(long)off+(long)n*width>data.length)throw new IOException("Invalid dex table");
        }
        int u16(int at)throws IOException{if(at<0||at>data.length-2)throw new IOException("Dex short read");return (data[at]&255)|((data[at+1]&255)<<8);}
        int u32(int at)throws IOException{return u16(at)|(u16(at+2)<<16);}
        int uleb(int[] cursor)throws IOException{
            int v=0;
            for(int shift=0;shift<35;shift+=7){
                int p=cursor[0]++;if(p<0||p>=data.length)throw new IOException("Dex ULEB read");
                int a=data[p]&255;v|=(a&127)<<shift;if((a&128)==0)return v;
            }
            throw new IOException("Invalid dex ULEB");
        }
        String str(int i)throws IOException{
            if(i<0||i>=stringCount)throw new IOException("Invalid string id");
            if(strings[i]!=null)return strings[i];
            int[] p={u32(stringOff+i*4)};uleb(p);int start=p[0],end=start;
            while(end<data.length&&data[end]!=0)end++;
            if(end>=data.length)throw new IOException("Unterminated dex string");
            return strings[i]=new String(data,start,end-start,java.nio.charset.StandardCharsets.UTF_8);
        }
        String type(int i)throws IOException{
            if(i<0||i>=typeCount)throw new IOException("Invalid type id");
            return types[i]!=null?types[i]:(types[i]=str(u32(typeOff+4*i)));
        }
        String result(int proto)throws IOException{return type(u32(protoOff+12*proto+4));}
        String[] params(int proto)throws IOException{
            if(proto<0||proto>=protoCount)throw new IOException("Invalid proto");
            int off=u32(protoOff+12*proto+8);if(off==0)return new String[0];
            int n=u32(off);table(n,off+4,2);if(n>255)throw new IOException("Oversized proto");
            String[] p=new String[n];for(int i=0;i<n;i++)p[i]=type(u16(off+4+2*i));return p;
        }
        Ref method(int index)throws IOException{
            if(index<0||index>=methodCount)throw new IOException("Invalid method id");
            int off=methodOff+8*index,proto=u16(off+2);
            return new Ref(type(u16(off)),str(u32(off+4)),result(proto),params(proto));
        }
        Member field(int index)throws IOException{
            if(index<0||index>=fieldCount)throw new IOException("Invalid field id");
            int off=fieldOff+8*index;return new Member(type(u16(off)),str(u32(off+4)),type(u16(off+2)));
        }
        List<Definition> methods(String owner)throws IOException{
            Integer off=definitions.get(owner);if(off==null||off==0)return Collections.emptyList();
            int[] p={off};
            int sf=uleb(p),inf=uleb(p),direct=uleb(p),virtual=uleb(p);
            if(sf<0||inf<0||direct<0||virtual<0||(long)sf+inf+direct+virtual>1000000L)throw new IOException("Invalid class data");
            for(int i=0;i<sf+inf;i++){uleb(p);uleb(p);}
            List<Definition> out=new ArrayList<>();
            for(int n:new int[]{direct,virtual}){
                int id=0;
                for(int i=0;i<n;i++){id+=uleb(p);int flags=uleb(p),code=uleb(p);out.add(new Definition(id,flags,code));}
            }
            return out;
        }
        List<Instruction> code(Definition d)throws IOException{
            List<Instruction> list=new ArrayList<>();if(d.code==0)return list;
            int n=u32(d.code+12),off=d.code+16;table(n,off,2);
            if(n>1000000)throw new IOException("Oversized method");
            for(int i=0;i<n;){
                int at=off+i*2,w=u16(at),width=width(w,at);
                if(width<=0||width>n-i)throw new IOException("Invalid dex instruction");
                list.add(new Instruction(at,w));i+=width;
            }
            return list;
        }
        int width(int word,int at)throws IOException{
            int op=word&255;
            if(op==0){
                int payload=word>>>8;
                if(payload==0)return 1;
                if(payload==1)return 4+2*u16(at+2);
                if(payload==2)return 2+4*u16(at+2);
                if(payload==3){
                    long units=((long)u16(at+2)*(u32(at+4)&0xffffffffL)+1)/2+4;
                    if(units>Integer.MAX_VALUE)throw new IOException("Invalid fill-array payload");return (int)units;
                }
                throw new IOException("Unknown dex payload");
            }
            if(op==0x18)return 5;
            if(op==0xfa||op==0xfb)return 4;
            if(op==3||op==6||op==9||op==0x14||op==0x17||op==0x1b
                    ||op>=0x24&&op<=0x26||op>=0x2a&&op<=0x2c
                    ||op>=0x6e&&op<=0x72||op>=0x74&&op<=0x78||op==0xfc||op==0xfd)return 3;
            if(op==2||op==5||op==8||op==0x13||op==0x15||op==0x16||op==0x19||op==0x1a||op==0x1c
                    ||op==0x1f||op==0x20||op==0x22||op==0x23||op==0x29||op>=0x2d&&op<=0x3d
                    ||op>=0x44&&op<=0x6d||op>=0x90&&op<=0xaf||op>=0xd0&&op<=0xe2||op>=0xfe)return 2;
            if(op>=0xe3&&op<=0xf9||op>=0x3e&&op<=0x43||op==0x73||op==0x79||op==0x7a)
                throw new IOException("Unsupported dex opcode "+op);
            return 1;
        }
        List<Ref> staticCalls(Definition d)throws IOException{
            Map<String,Ref> out=new LinkedHashMap<>();
            for(Instruction i:code(d))if(i.staticCall()){Ref m=method(u16(i.at+2));out.put(m.key(),m);}
            return new ArrayList<>(out.values());
        }
        Definition defined(List<Definition> methods,Ref ref)throws IOException{
            for(Definition d:methods)if((d.flags&8)!=0&&d.code!=0&&method(d.method).key().equals(ref.key()))return d;
            return null;
        }
        void findHistory(String state,String ctx,String page,String mod,String comp,Map<String,Mapping> found)throws IOException{
            Set<Integer> protos=new HashSet<>();
            for(int p=0;p<protoCount;p++)if(result(p).equals("V")&&historyShape(params(p),state,ctx,page,mod,comp))protos.add(p);
            if(protos.isEmpty())return;
            for(int id=0;id<methodCount;id++){
                int off=methodOff+8*id;if(!protos.contains(u16(off+2)))continue;
                Ref h=method(id);if(!definitions.containsKey(h.owner))continue;
                List<Definition> all=methods(h.owner);if(defined(all,h)==null)continue;
                for(Definition d:all){
                    if((d.flags&8)==0||d.code==0)continue;
                    Ref row=method(d.method);
                    if(!row.result.equals("V")||!rowShape(row.params,h.params[4],mod,comp))continue;
                    Map<String,Ref> selected=new LinkedHashMap<>(),draw=new LinkedHashMap<>();
                    for(Ref call:staticCalls(d)){
                        if(call.result.equals("Z")&&Arrays.equals(call.params,new String[]{row.params[0],STR}))selected.put(call.key(),call);
                        if(call.owner.equals(h.owner)&&call.result.equals("V")&&drawShape(call.params,row.params,mod,comp))draw.put(call.key(),call);
                    }
                    if(selected.size()!=1||draw.size()!=1)continue;
                    Ref g=draw.values().iterator().next();Definition gd=defined(all,g);if(gd==null)continue;
                    Map<String,Ref> clicks=new LinkedHashMap<>();
                    for(Ref call:staticCalls(gd))if(clickShape(call,mod))clicks.put(call.key(),call);
                    if(clicks.size()!=1)continue;
                    Map<String,Ref> callers=new LinkedHashMap<>();
                    for(Definition sd:all){
                        if((sd.flags&8)==0||sd.code==0)continue;
                        Ref sr=method(sd.method);String[] p=sr.params;
                        if(!sr.result.equals("V")||p.length<18||p.length>24||!Arrays.asList(p).contains(ctx)
                                ||!Arrays.asList(p).contains(mod)||!Arrays.asList(p).contains(comp))continue;
                        for(Ref call:staticCalls(sd))if(call.key().equals(row.key()))callers.put(sr.key(),sr);
                    }
                    if(callers.size()!=1)continue;
                    Mapping m=new Mapping(h,row,g,selected.values().iterator().next(),clicks.values().iterator().next(),callers.values().iterator().next());
                    // Optional verified context field: the native capped-history helper
                    // applies the same selection predicate before keeping the active row.
                    try{m.currentContext=currentContextField(all,ctx,m.selected);}
                    catch(IOException ignored){m.currentContext=null;}
                    found.put(m.key(),m);
                }
            }
        }
        Member currentContextField(List<Definition> all,String ctx,Ref selected)throws IOException{
            Map<String,Member> found=new LinkedHashMap<>();
            for(Definition d:all){
                if((d.flags&8)==0||d.code==0)continue;
                Ref h=method(d.method);
                if(!h.result.equals(ARRAY)||!Arrays.equals(h.params,new String[]{LIST,"I",ctx}))continue;
                List<Instruction> ins=code(d);
                for(int i=0;i<ins.size();i++){
                    Instruction call=ins.get(i);
                    if(!call.staticCall()||!method(u16(call.at+2)).key().equals(selected.key()))continue;
                    int arg;
                    if(call.op==0x77){if((call.word>>>8)!=2)continue;arg=u16(call.at+4)+1;}
                    else{if((call.word>>>12)!=2)continue;arg=(u16(call.at+4)>>>4)&15;}
                    // Exact observed pattern: iget-object current; null test;
                    // check-cast row; invoke native (row,current) predicate.
                    for(int j=i-1;j>=Math.max(0,i-4);j--){
                        Instruction p=ins.get(j);
                        if(p.op==0x54){
                            if(((p.word>>>8)&15)!=arg)break;
                            Member f=field(u16(p.at+2));
                            if(f.owner.equals(ctx)&&f.type.equals(STR))found.put(f.key(),f);
                            break;
                        }
                        if(p.op==0x1f&&(p.word>>>8)!=arg)continue;
                        if((p.op==0x38||p.op==0x39)&&(p.word>>>8)==arg)continue;
                        if(p.word==0)continue;
                        break;
                    }
                }
            }
            return found.size()==1?found.values().iterator().next():null;
        }

        Member orderField(String state,String row)throws IOException{
            Map<String,Member> fields=new LinkedHashMap<>();
            for(Definition d:methods(state)){
                if(!method(d.method).name.equals("<init>")||d.code==0)continue;
                List<Instruction> code=code(d);
                for(int i=0;i<code.size();i++){
                    Instruction test=code.get(i);
                    if(test.op!=0x20||!type(u16(test.at+2)).equals(row))continue;
                    int rowReg=(test.word>>>12)&15;
                    for(int j=i+1;j<Math.min(code.size(),i+14);j++){
                        Instruction add=code.get(j);if(!add.invokes())continue;
                        Ref m=method(u16(add.at+2));
                        if(!m.owner.equals(ARRAY)||!m.name.equals("add")||!m.result.equals("Z")
                                ||!Arrays.equals(m.params,new String[]{"Ljava/lang/Object;"}))continue;
                        int reg=u16(add.at+4),listReg,itemReg;
                        if(add.op>=0x74){if((add.word>>>8)!=2)continue;listReg=reg;itemReg=reg+1;}
                        else{if((add.word>>>12)!=2)continue;listReg=reg&15;itemReg=(reg>>>4)&15;}
                        if(itemReg!=rowReg)continue;
                        for(int k=j+1;k<Math.min(code.size(),j+7);k++){
                            Instruction put=code.get(k);
                            if(put.op!=0x5b||((put.word>>>8)&15)!=listReg)continue;
                            Member f=field(u16(put.at+2));
                            if(f.owner.equals(state)&&f.type.equals(ARRAY))fields.put(f.key(),f);
                            break;
                        }
                    }
                }
            }
            return fields.size()==1?fields.values().iterator().next():null;
        }
    }
    private NativeSwipeDex(){}
}
