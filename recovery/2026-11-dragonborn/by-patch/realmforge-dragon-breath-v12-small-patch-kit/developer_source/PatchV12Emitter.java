import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Patch only the client emission path in Realmforge V11; preserve the original V5 emitter and gameplay. */
public final class PatchV12Emitter {
 static final String FX="com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects";
 static final String V5="com/bannerclaim/ascendancy/dragonborn/DragonBreathFlowV5";
 static final String V12="com/bannerclaim/ascendancy/dragonborn/DragonBreathV12Continuity";
 static final String DESC="(Lcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/Vec3;IZLcom/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind;)V";
 public static void main(String[] args) throws Exception {
   if(args.length!=2)throw new IllegalArgumentException("input output");
   ClassNode cls=new ClassNode();
   new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(cls,0);
   if(!FX.equals(cls.name))throw new IllegalArgumentException("Expected DragonBreathEffects");
   int changes=0;
   for(MethodNode method:cls.methods)if("emit".equals(method.name)) {
     for(AbstractInsnNode n=method.instructions.getFirst();n!=null;n=n.getNext()) {
       if(n instanceof MethodInsnNode call && call.getOpcode()==Opcodes.INVOKESTATIC && V5.equals(call.owner) && "emit".equals(call.name) && DESC.equals(call.desc)) {
         InsnList extra=new InsnList();
         extra.add(new VarInsnNode(Opcodes.ALOAD,0)); // dragon
         extra.add(new VarInsnNode(Opcodes.ALOAD,5)); // verified ClientLevel
         extra.add(new VarInsnNode(Opcodes.ALOAD,2)); // aim
         extra.add(new VarInsnNode(Opcodes.ILOAD,3)); // ticks
         extra.add(new VarInsnNode(Opcodes.ILOAD,4)); // trained
         extra.add(new VarInsnNode(Opcodes.ALOAD,1)); // kind
         extra.add(new MethodInsnNode(Opcodes.INVOKESTATIC,V12,"emit",DESC,false));
         method.instructions.insert(n,extra);
         changes++;
       }
     }
   }
   if(changes!=1)throw new IllegalStateException("Expected one V5 emitter site, found "+changes);
   ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
   cls.accept(w);
   Path out=Path.of(args[1]);Files.createDirectories(out.getParent()); Files.write(out,w.toByteArray());
   System.out.println("PASS: injected continuity after V5 emitter without editing damage/lighting calls");
 }
}
