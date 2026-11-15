import java.nio.file.*;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Scope-limited Realmforge V13 DragonWarOrders targeting patch. */
public final class PatchDragonDetection {
  private static final String OWNER="com/bannerclaim/ascendancy/dragonborn/DragonWarOrders";
  private static final double ACQUIRE_OLD=72.0, ACQUIRE_NEW=128.0;
  private static final double SQ_OLD=5184.0, SQ_NEW=16384.0;
  private static final double LEASH_OLD=15876.0, LEASH_NEW=16384.0;
  public static void main(String[] args) throws Exception {
    if(args.length!=2) throw new IllegalArgumentException("input.class output.class");
    ClassNode node=new ClassNode();
    new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(node,0);
    if(!OWNER.equals(node.name)) throw new IllegalStateException("wrong class");
    int acquire=0, dist=0, leash=0;
    for(MethodNode m:node.methods) {
      boolean isTick=m.name.equals("tick") && m.desc.equals("(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/server/level/ServerLevel;)Z");
      boolean isPredicate=m.name.equals("lambda$tick$0") && m.desc.equals("(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;)Z");
      if(!isTick && !isPredicate) continue;
      for(AbstractInsnNode instruction=m.instructions.getFirst();instruction!=null;instruction=instruction.getNext()) {
        if(!(instruction instanceof LdcInsnNode ldc) || !(ldc.cst instanceof Double old)) continue;
        if(isTick && old.equals(ACQUIRE_OLD)) {ldc.cst=ACQUIRE_NEW;acquire++;}
        else if(isPredicate && old.equals(SQ_OLD)) {ldc.cst=SQ_NEW;dist++;}
        else if(old.equals(LEASH_OLD)) {ldc.cst=LEASH_NEW;leash++;}
      }
    }
    if(acquire!=1 || dist!=1 || leash!=3) throw new IllegalStateException("unexpected detection anchors: AABB="+acquire+" rangeSquared="+dist+" leash="+leash);
    ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
    node.accept(writer);
    Path out=Path.of(args[1]);Files.createDirectories(out.getParent());Files.write(out,writer.toByteArray());
    System.out.println("PASS: hunt acquisition 72->128 blocks, squared 5184->16384, leash squared 15876->16384 at 3 sites");
  }
}
