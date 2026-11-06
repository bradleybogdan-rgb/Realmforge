package com.bannerclaim;
import java.util.*;
public final class FormationGeometryTest{
 static void test(boolean okay,String message){if(!okay)throw new AssertionError(message);}
 public static void main(String[] args){
   String[] types={"square","shield_wall","wedge","pike_hedge","loose_order","schiltron","volley_line","box","split","battery"};
   int count=0;
   for(String form:types)for(int n=1;n<=200;n++)for(int columns=1;columns<=Math.min(50,n);columns++){
      int rows=(n+columns-1)/columns;
      var b=RegimentFormationGeometry.bounds(form,columns,rows,n);
      test(b.minAcross()<=b.maxAcross() && b.minDepth()<=b.maxDepth(),"bounds incorrect "+form);
      for(int i=0;i<n;i++){
         var xy=RegimentFormationGeometry.slotOffset(form,i,i/columns,columns,rows,n);
         test(xy[0]>=b.minAcross()-1e-9&&xy[0]<=b.maxAcross()+1e-9,"across overflow");
         test(xy[1]>=b.minDepth()-1e-9&&xy[1]<=b.maxDepth()+1e-9,"depth overflow");
         test(Double.isFinite(xy[0])&&Double.isFinite(xy[1]),"nonfinite slot");
      }
      count++;
   }
   var wedge=RegimentFormationGeometry.slotOffset("wedge",0,0,10,5,50);
   var wedgeLast=RegimentFormationGeometry.slotOffset("wedge",48,4,10,5,50);
   test(wedge[1]<wedgeLast[1],"wedge apex not at front");
   // Fifty-person wedge should have a full, symmetric trailing rank,
   // never the one isolated soldier produced by 1+3+...+13+1.
   java.util.TreeMap<Integer,java.util.List<Double>> ranks=new java.util.TreeMap<>();
   for(int i=0;i<50;i++){
       var slot=RegimentFormationGeometry.slotOffset("wedge",i,i/8,8,7,50);
       ranks.computeIfAbsent((int)Math.round(slot[1]*1000),k->new java.util.ArrayList<>()).add(slot[0]);
   }
   test(ranks.size()==7,"50-soldier wedge has unexpected rank count");
   var back=ranks.lastEntry().getValue();
   test(back.size()==14,"50-soldier wedge has isolated rear soldier: "+back.size());
   double total=0;for(double x:back)total+=x;
   test(Math.abs(total)<1e-8,"rear wedge rank is asymmetric");
   // Box must have a clear inner center; Split must leave a gap.
   for(String t:new String[]{"box","split"}){
       double minDist=Double.MAX_VALUE;
       for(int i=0;i<50;i++){
           var slot=RegimentFormationGeometry.slotOffset(t,i,i/8,8,7,50);
           minDist=Math.min(minDist,t.equals("split")?Math.abs(slot[0]):Math.hypot(slot[0],slot[1]));
       }
       test(minDist>1.0,t+" formation center not clear");
   }
   var gun=RegimentFormationGeometry.slotOffset("battery",0,0,2,4,8);
   var engineer=RegimentFormationGeometry.slotOffset("battery",1,0,2,4,8);
   test(gun[0]==engineer[0],"engineer not assigned alongside gun");
   System.out.println("PASS "+count+" layouts: ten formation geometries, bounded slots, wedge apex and gun pairs");
 }
}
