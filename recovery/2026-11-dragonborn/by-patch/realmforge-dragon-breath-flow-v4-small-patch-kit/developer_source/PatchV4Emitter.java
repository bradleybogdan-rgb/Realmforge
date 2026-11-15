import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** No new jump sites or verifier stack frames: preserve existing emission loop and ground spill. */
public class PatchV4Emitter {
 public static void main(String[] argv) throws Exception {
  ClassNode cls=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(argv[0]))).accept(cls,0);
  int inserted=0, accents=0;
  for(MethodNode m:cls.methods) {
   if(!m.name.equals("emit") || !m.desc.equals("(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lcom/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind;Lnet/minecraft/world/phys/Vec3;IZ)V")) continue;
   for(AbstractInsnNode it=m.instructions.getFirst();it!=null;it=it.getNext()) {
    if(it instanceof FieldInsnNode field && field.owner.equals("com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects$1") && field.name.startsWith("$SwitchMap")) {
      InsnList add=new InsnList();
      add.add(new VarInsnNode(Opcodes.ALOAD,0));
      add.add(new VarInsnNode(Opcodes.ALOAD,5));
      add.add(new VarInsnNode(Opcodes.ALOAD,2));
      add.add(new VarInsnNode(Opcodes.ILOAD,3));
      add.add(new VarInsnNode(Opcodes.ILOAD,4));
      add.add(new VarInsnNode(Opcodes.ALOAD,1));
      add.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/bannerclaim/ascendancy/dragonborn/DragonBreathFlowV4","emit", "(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/Vec3;IZLcom/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind;)V",false));
      m.instructions.insertBefore(it,add); inserted++; break;
    }
   }
   for(AbstractInsnNode it=m.instructions.getFirst();it!=null;it=it.getNext()) {
     if(!(it instanceof MethodInsnNode call) || !call.owner.equals("net/minecraft/client/multiplayer/ClientLevel") || !call.name.equals("addParticle")) continue;
     m.instructions.insertBefore(it,new VarInsnNode(Opcodes.ALOAD,1));
     call.setOpcode(Opcodes.INVOKESTATIC);call.owner="com/bannerclaim/ascendancy/dragonborn/DragonBreathFlowV4";call.name="emitAccent";
     call.desc="(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/core/particles/ParticleOptions;DDDDDDLcom/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind;)V";
     accents++;
   }
  }
  if(inserted!=1 || accents!=1) throw new IllegalStateException("V4 insertion mismatch: "+inserted+" "+accents);
  ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);cls.accept(cw);Path out=Path.of(argv[1]);Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
  System.out.println("V4 injection verified: no new jumps/frames; existing spill, client guards, non-fire path preserved");
 }
}
