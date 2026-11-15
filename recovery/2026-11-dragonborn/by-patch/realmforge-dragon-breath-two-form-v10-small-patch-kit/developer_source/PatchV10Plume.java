import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Patch only the existing V9 client Plume; do not recompile its gameplay logic. */
public class PatchV10Plume {
 static final String PLUME="com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects$Plume";
 static final String FX="com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects";
 static final String HELPER="com/bannerclaim/ascendancy/dragonborn/DragonBreathV10Sprites";
 static final String SPRITES="net/minecraft/client/particle/SpriteSet";
 static final String TEXTURE="net/minecraft/client/renderer/texture/TextureAtlasSprite";
 static final String VEC="net/minecraft/world/phys/Vec3";
 static final String CAM="net/minecraft/client/Camera";
 static final String PARTICLE="net/minecraft/client/particle/Particle";

 public static void main(String[] args)throws Exception {
  if(args.length!=2)throw new IllegalArgumentException("inputClass outputClass");
  ClassNode node=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(node,0);
  if(!node.name.equals(PLUME))throw new IllegalStateException("Not the V9 Plume class");
  int spriteChanges=0, transitions=0;
  for(MethodNode m:node.methods){
   if(m.name.equals("<init>")){
    for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
     if(n instanceof MethodInsnNode invoke && invoke.owner.equals(SPRITES) && invoke.name.equals("get") && invoke.desc.equals("(II)L"+TEXTURE+";")){
      // The old call already left SpriteSet, index, denominator on the stack.
      InsnList load=new InsnList();
      load.add(new VarInsnNode(Opcodes.ALOAD,3)); // velocity
      load.add(new VarInsnNode(Opcodes.FLOAD,4)); // size
      load.add(new VarInsnNode(Opcodes.ILOAD,5)); // life
      load.add(new VarInsnNode(Opcodes.ILOAD,6)); // first color
      load.add(new VarInsnNode(Opcodes.ILOAD,9)); // luminous
      load.add(new VarInsnNode(Opcodes.ILOAD,10)); // fire
      m.instructions.insertBefore(invoke, load);
      invoke.setOpcode(Opcodes.INVOKESTATIC);
      invoke.owner=HELPER;
      invoke.name="select";
      invoke.desc="(L"+SPRITES+";IIL"+VEC+";FIIZZ)L"+TEXTURE+";";
      invoke.itf=false;
      spriteChanges++;
     }
    }
   }
   if(m.name.equals("tick") && m.desc.equals("()V")){
    for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
     if(n instanceof MethodInsnNode invoke && invoke.name.equals("updateAppearance") && invoke.owner.equals(PLUME)){
      // A minority of elongated jets become curling breakup ribbons in late flight.
      // Trigger once (age 16), never on the lingering ground-fire particles.
      InsnList l=new InsnList();LabelNode done=new LabelNode();
      l.add(new VarInsnNode(Opcodes.ALOAD,0));
      l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"age","I"));
      l.add(new IntInsnNode(Opcodes.BIPUSH,16));
      l.add(new JumpInsnNode(Opcodes.IF_ICMPNE,done));
      l.add(new VarInsnNode(Opcodes.ALOAD,0));
      l.add(new FieldInsnNode(Opcodes.GETFIELD,PLUME,"flame","Z"));
      l.add(new JumpInsnNode(Opcodes.IFEQ,done));
      l.add(new VarInsnNode(Opcodes.ALOAD,0));
      l.add(new FieldInsnNode(Opcodes.GETFIELD,PLUME,"baseSpeed","F"));
      l.add(new LdcInsnNode(1.4f));
      l.add(new InsnNode(Opcodes.FCMPL));
      l.add(new JumpInsnNode(Opcodes.IFLE,done));
      // Approximately 1/3 of particles break up; remaining 2/3 keep lancing.
      l.add(new VarInsnNode(Opcodes.ALOAD,0));
      l.add(new FieldInsnNode(Opcodes.GETFIELD,PLUME,"flickerPhase","F"));
      l.add(new LdcInsnNode(11.0f));
      l.add(new InsnNode(Opcodes.FMUL));
      l.add(new InsnNode(Opcodes.F2I));
      l.add(new InsnNode(Opcodes.ICONST_3));
      l.add(new InsnNode(Opcodes.IREM));
      l.add(new JumpInsnNode(Opcodes.IFNE,done));
      l.add(new VarInsnNode(Opcodes.ALOAD,0));
      l.add(new FieldInsnNode(Opcodes.GETSTATIC,FX,"sprites","L"+SPRITES+";"));
      l.add(new IntInsnNode(Opcodes.BIPUSH,8));
      l.add(new IntInsnNode(Opcodes.BIPUSH,12));
      l.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE,SPRITES,"get","(II)L"+TEXTURE+";",true));
      l.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,PLUME,"setSprite","(L"+TEXTURE+";)V",false));
      l.add(done);
      l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
      AbstractInsnNode receiver = invoke.getPrevious();
      while(receiver instanceof LineNumberNode || receiver instanceof LabelNode || receiver instanceof FrameNode) receiver = receiver.getPrevious();
      if(!(receiver instanceof VarInsnNode v) || v.getOpcode()!=Opcodes.ALOAD || v.var!=0)
          throw new IllegalStateException("Unexpected updateAppearance receiver in V9 tick");
      m.instructions.insertBefore(receiver,l);
      transitions++;
      break;
     }
    }
   }
  }
  if(spriteChanges!=1||transitions!=1)throw new IllegalStateException("Sprite selector patch count " +spriteChanges+" transitions "+transitions);
  if(node.methods.stream().anyMatch(m->m.name.equals("render") && m.desc.equals("(Lcom/mojang/blaze3d/vertex/VertexConsumer;L"+CAM+";F)V")))
    throw new IllegalStateException("V9 Plume already has render override");
  MethodNode r=new MethodNode(Opcodes.ACC_PUBLIC,"render","(Lcom/mojang/blaze3d/vertex/VertexConsumer;L"+CAM+";F)V",null,null);
  InsnList l=r.instructions;
  LabelNode skip=new LabelNode();
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PLUME,"flame","Z"));
  l.add(new JumpInsnNode(Opcodes.IFEQ,skip));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PLUME,"baseSpeed","F"));
  l.add(new LdcInsnNode(1.4f));
  l.add(new InsnNode(Opcodes.FCMPL));
  l.add(new JumpInsnNode(Opcodes.IFLE,skip));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"xd","D"));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"yd","D"));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"zd","D"));
  l.add(new VarInsnNode(Opcodes.ALOAD,2));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"roll","F"));
  l.add(new MethodInsnNode(Opcodes.INVOKESTATIC,HELPER,"projectedRoll","(DDDL"+CAM+";F)F",false));
  l.add(new FieldInsnNode(Opcodes.PUTFIELD,PARTICLE,"roll","F"));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new FieldInsnNode(Opcodes.GETFIELD,PARTICLE,"roll","F"));
  l.add(new FieldInsnNode(Opcodes.PUTFIELD,PARTICLE,"oRoll","F"));
  l.add(skip);
  l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
  l.add(new VarInsnNode(Opcodes.ALOAD,0));
  l.add(new VarInsnNode(Opcodes.ALOAD,1));
  l.add(new VarInsnNode(Opcodes.ALOAD,2));
  l.add(new VarInsnNode(Opcodes.FLOAD,3));
  l.add(new MethodInsnNode(Opcodes.INVOKESPECIAL,"net/minecraft/client/particle/TextureSheetParticle","render","(Lcom/mojang/blaze3d/vertex/VertexConsumer;L"+CAM+";F)V",false));
  l.add(new InsnNode(Opcodes.RETURN));
  node.methods.add(r);
  ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);
  node.accept(w);
  Path dest=Path.of(args[1]);Files.createDirectories(dest.getParent());Files.write(dest,w.toByteArray());
  System.out.println("V10 patched V9 Plume: 1 atlas redirect; 1 late break-up; 1 camera-aligned render override");
 }
}
