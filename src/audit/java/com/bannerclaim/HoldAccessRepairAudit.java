package com.bannerclaim;
import java.util.*;
import java.nio.file.*;

public final class HoldAccessRepairAudit {
    static final byte OPEN=1,SOLID=2,DOOR=48;
    private static int checks;
    private static void require(boolean v,String m){checks++;if(!v)throw new AssertionError(m);}
    private static int at(int x,int y,int z,int w,int d){return (y*d+z)*w+x;}
    private static void arch(){
        int w=14,d=12,h=9;byte[] a=new byte[w*d*h],m=new byte[a.length];Arrays.fill(a,OPEN);
        for(int z=0;z<d;z++)for(int x=0;x<w;x++)for(int y:new int[]{1,4})a[at(x,y,z,w,d)]=SOLID;
        for(int z=0;z<d;z++)for(int y=2;y<=3;y++)a[at(6,y,z,w,d)]=SOLID;
        for(int y=2;y<=3;y++){a[at(9,y,5,w,d)]=DOOR;m[at(6,y,5,w,d)]=HoldAccessRepair.ARCH;}
        byte[] original=a.clone();var r=HoldAccessRepair.repair(a,m,w,h,d,3,2,5,0);
        require(r.doorsBefore()==0&&r.doorsAfter()==1&&r.arches()==1,"internal arch repair");
        require(r.edits().size()==2&&a[at(6,4,5,w,d)]==SOLID&&a[at(6,1,5,w,d)]==SOLID,"retain floor and lintel");
        byte[] blocked=original.clone();var fail=HoldAccessRepair.repair(blocked,new byte[blocked.length],w,h,d,3,2,5,0);
        require(fail.edits().isEmpty()&&Arrays.equals(blocked,original),"reserved partition remains intact");
    }
    private static void ladder(){
        int w=14,d=12,h=12;byte[] a=new byte[w*d*h],m=new byte[a.length];Arrays.fill(a,OPEN);
        for(int z=0;z<d;z++)for(int x=0;x<w;x++){a[at(x,0,z,w,d)]=SOLID;a[at(x,5,z,w,d)]=SOLID;}
        for(int y=1;y<=6;y++){
            a[at(7,y,5,w,d)]=SOLID;m[at(7,y,5,w,d)]=HoldAccessRepair.BACK;
            int i=at(6,y,5,w,d);m[i]=(byte)(HoldAccessRepair.SHAFT|(y==5?HoldAccessRepair.CUT:HoldAccessRepair.AIR));
        }
        for(int y=6;y<=7;y++)a[at(4,y,5,w,d)]=DOOR;
        var r=HoldAccessRepair.repair(a,m,w,h,d,3,1,5,0);
        require(r.doorsBefore()==0&&r.doorsAfter()==1&&r.ladders()==1,"supported ladder repair");
        for(var e:r.edits())require(e.kind()==HoldAccessRepair.Kind.LADDER_W,"correct backing direction");
        var infantry=HoldNavigationPlan.scan(a,w,h,d,3,1,5,0,false);
        require(!infantry.reached().get(at(4,6,5,w,d)),"ladder not infantry route");
    }
    public static void main(String[] args)throws Exception{
        arch();ladder();System.out.println("Hold access repair synthetic audit passed: "+checks+" checks");
        if(args.length>0)try(var paths=Files.list(Path.of(args[0]))){
            for(Path file:paths.filter(x->x.toString().endsWith(".nav")).sorted().toList()){
                int[] v=Arrays.stream(file.getFileName().toString().replace(".nav","").split("_")).skip(1).mapToInt(Integer::parseInt).toArray();
                byte[] a=Files.readAllBytes(file),m=Files.readAllBytes(Path.of(file+".mask"));
                byte[] b=a.clone(),n=m.clone();var r=HoldAccessRepair.repair(a,m,v[0],v[1],v[2],v[3],v[4],v[5],v[6]);
                require(r.equals(HoldAccessRepair.repair(b,n,v[0],v[1],v[2],v[3],v[4],v[5],v[6]))&&Arrays.equals(a,b),"deterministic repairs");
                require(r.doorsAfter()>=r.doorsBefore()&&r.upperAfter()>=r.upperBefore(),"monotonic access");
                System.out.println(file.getFileName()+": "+r);
            }
        }
    }
}
