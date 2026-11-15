import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

public class PatchEmitter {
 public static void main(String[] args) throws Exception {
   Path in=Path.of(args[0]); Path out=Path.of(args[1]);
   ClassNode cls=new ClassNode(); new ClassReader(Files.readAllBytes(in)).accept(cls,0);
   int patched=0;
   for(MethodNode m:cls.methods){
     if(!m.name.equals("plume") || !m.desc.equals("(Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;FIIIFZZ)V"))continue;
     for(AbstractInsnNode insn=m.instructions.getFirst();insn!=null;insn=insn.getNext()){
       if(insn.getOpcode()!=Opcodes.RETURN) continue;
       InsnList add=new InsnList();
       add.add(new VarInsnNode(Opcodes.ALOAD,0));
       add.add(new VarInsnNode(Opcodes.ALOAD,1));
       add.add(new VarInsnNode(Opcodes.ALOAD,2));
       add.add(new VarInsnNode(Opcodes.FLOAD,3));
       add.add(new VarInsnNode(Opcodes.ILOAD,4));
       add.add(new VarInsnNode(Opcodes.ILOAD,5));
       add.add(new VarInsnNode(Opcodes.ILOAD,6));
       add.add(new VarInsnNode(Opcodes.FLOAD,7));
       add.add(new VarInsnNode(Opcodes.ILOAD,8));
       add.add(new VarInsnNode(Opcodes.ILOAD,9));
       add.add(new MethodInsnNode(Opcodes.INVOKESTATIC,"com/bannerclaim/ascendancy/dragonborn/DragonBreathEmbers","afterPlume",m.desc,false));
       m.instructions.insertBefore(insn, add);
       patched++;
     }
   }
   if(patched!=1)throw new IllegalStateException("expected exactly 1 plume insertion, got "+patched);
   ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);cls.accept(cw);Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
   System.out.println("Patched "+cls.name+" plume() with ember/smoke layer: "+patched+" insertion");
 }
}
