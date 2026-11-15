import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
public class PatchHazards {
 public static void main(String[] args) throws Exception {
  ClassNode cn=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(cn,0);
  int tenCount=0,modified=0;
  for(MethodNode m:cn.methods) if(m.name.equals("tick")&&m.desc.equals("(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/server/level/ServerLevel;J)V")){
    for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
     if(n instanceof LdcInsnNode ldc && Long.valueOf(10L).equals(ldc.cst)){
       tenCount++;if(tenCount==1){ldc.cst=5L;modified++;}
     }
    }
  }
  if(tenCount!=2 || modified!=1)throw new IllegalStateException("unexpected patch cadence: two 10L gates required, found "+tenCount);
  ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);cn.accept(cw);Path out=Path.of(args[1]);Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
  System.out.println("Ground fire visual emission now every 5 ticks; combat damage remains every 10 ticks.");
 }
}
