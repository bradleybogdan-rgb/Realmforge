import java.nio.file.*;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
public class DragonDetectionV14Test {
  private static Map<Double,Integer> count(ClassNode node,String method){
    Map<Double,Integer> counts=new HashMap<>();
    for(MethodNode m:node.methods) if(m.name.equals(method))
      for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext())
        if(n instanceof LdcInsnNode ldc && ldc.cst instanceof Double d)
          counts.merge(d,1,Integer::sum);
    return counts;
  }
  private static ClassNode read(String name) throws Exception {ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(name))).accept(c,0);return c;}
  private static void ok(boolean x,String msg){if(!x)throw new AssertionError(msg);}
  public static void main(String[]a)throws Exception{
    ClassNode old=read(a[0]),now=read(a[1]);
    var oldTick=count(old,"tick");var newTick=count(now,"tick");
    var oldPredicate=count(old,"lambda$tick$0");var newPredicate=count(now,"lambda$tick$0");
    ok(oldTick.getOrDefault(72.,0)==1,"expected original 72 block AABB");
    ok(oldTick.getOrDefault(15876.,0)==2,"expected original 126 block leash in tick");
    ok(oldPredicate.getOrDefault(5184.,0)==1,"expected original 72 block acquisition squared");
    ok(oldPredicate.getOrDefault(15876.,0)==1,"expected original leash in predicate");
    ok(newTick.getOrDefault(128.,0)==1,"new 128 block search AABB");
    ok(newTick.getOrDefault(16384.,0)==2,"new 128 block leash in tick");
    ok(newPredicate.getOrDefault(16384.,0)==2,"new 128 block range and leash in predicate");
    ok(newTick.getOrDefault(72.,0)==0&&newPredicate.getOrDefault(5184.,0)==0,"old detection survived");
    ok(newTick.getOrDefault(65536.,0)==1,"explicit ordered 256 block target handling retained");
    ok(old.fields.size()==now.fields.size()&&old.methods.size()==now.methods.size(),"no member changes");
    System.out.println("PASS: V14 target detection 128 blocks with consistent leash, explicit target still 256, no field/method changes");
  }
}
