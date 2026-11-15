import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

public class PatchV5Binary {
 private static final String PKG="com/bannerclaim/ascendancy/dragonborn/";
 private static final String COMBAT=PKG+"DragonCompanionCombat";
 private static final String CAST=COMBAT+"$Cast";
 private static final String POWER=COMBAT+"$Power";
 private static final String KIND=PKG+"CompanionBreath$Kind";
 private static final String DRAGON=PKG+"DragonCompanion";
 private static final String VEC="net/minecraft/world/phys/Vec3";
 private static final String KIND_SIG="L"+KIND+";";
 private static final String BREATHKIND="(L"+DRAGON+";L"+POWER+";)"+KIND_SIG;
 private static final String EXTEND="(JL"+DRAGON+";L"+VEC+";"+KIND_SIG+")J";
 private static InsnList kindOnStack() {
    InsnList code=new InsnList();
    code.add(new VarInsnNode(Opcodes.ALOAD,1));
    code.add(new VarInsnNode(Opcodes.ALOAD,0));
    code.add(new FieldInsnNode(Opcodes.GETFIELD,COMBAT,"aim","L"+VEC+";"));
    code.add(new VarInsnNode(Opcodes.ALOAD,1));
    code.add(new VarInsnNode(Opcodes.ALOAD,0));
    code.add(new FieldInsnNode(Opcodes.GETFIELD,COMBAT,"cast","L"+CAST+";"));
    code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,CAST,"power","()L"+POWER+";",false));
    code.add(new MethodInsnNode(Opcodes.INVOKESTATIC,COMBAT,"breathKind",BREATHKIND,false));
    return code;
 }
 private static void combat(Path in, Path out) throws Exception {
    ClassNode cls=new ClassNode();new ClassReader(Files.readAllBytes(in)).accept(cls,0);
    int end=0,pulse=0;
    for(MethodNode m:cls.methods){
      if(m.name.equals("release") && m.desc.equals("(L"+DRAGON+";Lnet/minecraft/server/level/ServerLevel;J)V")){
        for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
          if(n instanceof FieldInsnNode f && f.getOpcode()==Opcodes.PUTFIELD && f.owner.equals(COMBAT) && f.name.equals("breathEnds")){
            InsnList add=kindOnStack();
            add.add(new MethodInsnNode(Opcodes.INVOKESTATIC,PKG+"DragonBreathV5Timing","extendEnd",EXTEND,false));
            m.instructions.insertBefore(n,add);end++;
          }
        }
      }
      if(m.name.equals("channel") && m.desc.equals("(L"+DRAGON+";Lnet/minecraft/server/level/ServerLevel;J)V")){
        for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
           if(n.getOpcode()!=Opcodes.LSUB || !(n.getNext() instanceof LdcInsnNode next) || !Long.valueOf(12L).equals(next.cst))continue;
           InsnList add=kindOnStack();
           add.add(new MethodInsnNode(Opcodes.INVOKESTATIC,PKG+"DragonBreathV5Timing","pulseAge",EXTEND,false));
           m.instructions.insert(n,add);pulse++;
        }
      }
    }
    if(end!=1||pulse!=1)throw new IllegalStateException("Combat sites count end="+end+" pulse="+pulse);
    ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);cls.accept(cw);
    Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
    System.out.println("Patched combat: 1 fire-only end extension and 1 fire-only channel pulse delay.");
 }
 private static void effects(Path in,Path out) throws Exception {
    ClassNode cls=new ClassNode();new ClassReader(Files.readAllBytes(in)).accept(cls,0);
    int flow=0,impact=0,access=0;
    for(MethodNode m:cls.methods){
      if(m.name.equals("emit") && m.desc.equals("(L"+DRAGON+";"+KIND_SIG+"L"+VEC+";IZ)V")){
        for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
           if(n instanceof MethodInsnNode call && call.owner.equals(PKG+"DragonBreathFlowV4") && call.name.equals("emit")){
              call.owner=PKG+"DragonBreathFlowV5";flow++;
           }
           if(n instanceof MethodInsnNode call && call.owner.equals(PKG+"DragonBreathEffects") && call.name.equals("spill")){
              m.instructions.insertBefore(call,new VarInsnNode(Opcodes.ILOAD,3));
              call.owner=PKG+"DragonBreathV5Impact";call.name="spillOnArrival";
              call.desc="(L"+DRAGON+";Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/BlockHitResult;L"+VEC+";L"+PKG+"DragonBreathEffects$Palette;"+KIND_SIG+"ZI)V";
              impact++;
           }
        }
      }
      if(m.name.equals("spill") && m.desc.equals("(L"+DRAGON+";Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/world/phys/BlockHitResult;L"+VEC+";L"+PKG+"DragonBreathEffects$Palette;"+KIND_SIG+"Z)V")){
         m.access &= ~Opcodes.ACC_PRIVATE;access++;
      }
    }
    if(flow!=1 || impact!=1 || access!=1)throw new IllegalStateException("Effects sites count flow="+flow+" impact="+impact+" access="+access);
    ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_MAXS);cls.accept(cw);Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
    System.out.println("Patched V5 client: 1 enhanced flame flow and 1 gated ground spill, package-level spill bridge.");
 }
 public static void main(String[] args) throws Exception {
    Path base=Path.of(args[0]),out=Path.of(args[1]);
    combat(base.resolve(PKG+"DragonCompanionCombat.class"),out.resolve(PKG+"DragonCompanionCombat.class"));
    effects(base.resolve(PKG+"DragonBreathEffects.class"),out.resolve(PKG+"DragonBreathEffects.class"));
 }
}
