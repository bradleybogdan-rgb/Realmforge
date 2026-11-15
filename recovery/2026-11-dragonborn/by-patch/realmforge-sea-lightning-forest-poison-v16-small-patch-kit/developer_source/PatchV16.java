import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Minimal bytecode changes to V15; original V15 targeting, 3x scale and fire visuals remain. */
public class PatchV16 {
 static final String ROOT="com/bannerclaim/ascendancy/dragonborn/";
 static final String KIND=ROOT+"CompanionBreath$Kind";
 static final String FX=ROOT+"DragonBreathEffects";
 static final String PLUME=FX+"$Plume";
 static final String STORM=ROOT+"DragonBreathStormV16";
 static final String BREATH=ROOT+"CompanionBreath";
 static final String COMBAT=ROOT+"DragonCompanionCombat";
 static final String CAST=COMBAT+"$Cast";
 static final String POWER=COMBAT+"$Power";
 static final String DRAGON=ROOT+"DragonCompanion";
 static final String VEC="net/minecraft/world/phys/Vec3";
 static final String SOUND="net/minecraft/sounds/SoundEvent";
 static final String IMPACT="net/minecraft/world/phys/BlockHitResult";
 static final String SPR="net/minecraft/client/particle/SpriteSet";
 static ClassNode read(Path p)throws Exception {ClassNode n=new ClassNode();new ClassReader(Files.readAllBytes(p)).accept(n,0);return n;}
 static void write(ClassNode n,Path p)throws Exception {ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);Files.createDirectories(p.getParent());Files.write(p,w.toByteArray());}
 static void need(boolean b,String what){if(!b)throw new IllegalStateException(what);}
 static void effects(ClassNode n) {
   int fields=0;
   for(FieldNode f:n.fields) if(f.name.equals("sprites")) {need((f.access&Opcodes.ACC_PRIVATE)!=0,"sprites already exposed");f.access &=~Opcodes.ACC_PRIVATE;fields++;}
   need(fields==1,"sprites field");
 }
 static void plume(ClassNode n){
   int patched=0;
   for(MethodNode m:n.methods)for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()) {
     if(i instanceof MethodInsnNode c&&c.owner.equals(SPR)&&c.name.equals("get")) {
       AbstractInsnNode p=i.getPrevious();
       if(p instanceof IntInsnNode op && op.operand==18){op.operand=22;patched++;}
     }
   }
   need(patched>=1,"plume atlas denominator missing");
   System.out.println("Plume atlas denominators updated="+patched);
 }
 static void timing(ClassNode n){
   int patched=0;
   for(MethodNode m:n.methods) if(m.name.equals("lead")){
     LabelNode normal=new LabelNode();InsnList l=new InsnList();
     l.add(new VarInsnNode(Opcodes.ALOAD,2));
     l.add(new FieldInsnNode(Opcodes.GETSTATIC,KIND,"STORM","L"+KIND+";"));
     l.add(new JumpInsnNode(Opcodes.IF_ACMPNE,normal));
     l.add(new InsnNode(Opcodes.ICONST_0));l.add(new InsnNode(Opcodes.IRETURN));
     l.add(normal);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
     m.instructions.insert(l);patched++;
   }
   need(patched==1,"timing lead");
 }
 static void combat(ClassNode n) {
   int sound=0,channel=0,impacts=0,inCone=0,damage=0;
   for(MethodNode m:n.methods) if(m.name.equals("channel") && m.desc.equals("(L"+DRAGON+";Lnet/minecraft/server/level/ServerLevel;J)V")){
     // Channel audio plays at start and occasionally during sustained connection.
     InsnList intro=new InsnList();
     intro.add(new VarInsnNode(Opcodes.ALOAD,1));
     intro.add(new VarInsnNode(Opcodes.LLOAD,3));
     intro.add(new VarInsnNode(Opcodes.ALOAD,0));
     intro.add(new FieldInsnNode(Opcodes.GETFIELD,COMBAT,"cast","L"+CAST+";"));
     intro.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,CAST,"release","()J",false));
     intro.add(new InsnNode(Opcodes.LSUB));
     intro.add(new VarInsnNode(Opcodes.ALOAD,1));
     intro.add(new VarInsnNode(Opcodes.ALOAD,0));
     intro.add(new FieldInsnNode(Opcodes.GETFIELD,COMBAT,"cast","L"+CAST+";"));
     intro.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,CAST,"power","()L"+POWER+";",false));
     intro.add(new MethodInsnNode(Opcodes.INVOKESTATIC,COMBAT,"breathKind","(L"+DRAGON+";L"+POWER+";)L"+KIND+";",false));
     intro.add(new MethodInsnNode(Opcodes.INVOKESTATIC,STORM,"channelSound","(L"+DRAGON+";JL"+KIND+";)V",false));
     m.instructions.insert(intro);channel++;
     for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()) {
       if(i instanceof MethodInsnNode c && c.owner.equals(BREATH)&&c.name.equals("impacts")) {
          m.instructions.insertBefore(i,new VarInsnNode(Opcodes.ALOAD,8));
          c.owner=STORM;c.name="impacts";c.desc="(L"+DRAGON+";L"+VEC+";L"+VEC+";L"+KIND+";)Ljava/util/List;";
          impacts++;
       }
       if(i instanceof MethodInsnNode c && c.owner.equals(BREATH)&&c.name.equals("inCone")) {
          m.instructions.insertBefore(i,new VarInsnNode(Opcodes.ALOAD,8));
          c.owner=STORM;c.name="inBeam";c.desc="(L"+VEC+";L"+VEC+";L"+KIND+";)Z";
          inCone++;
       }
       if(i instanceof MethodInsnNode c && c.owner.equals("net/minecraft/world/entity/LivingEntity")&&c.name.equals("hurt")&&c.desc.endsWith(";F)Z")){
          InsnList l=new InsnList();
          l.add(new VarInsnNode(Opcodes.ALOAD,8));
          l.add(new VarInsnNode(Opcodes.LLOAD,3));
          l.add(new VarInsnNode(Opcodes.ALOAD,0));
          l.add(new FieldInsnNode(Opcodes.GETFIELD,COMBAT,"cast","L"+CAST+";"));
          l.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL,CAST,"release","()J",false));
          l.add(new InsnNode(Opcodes.LSUB));
          l.add(new MethodInsnNode(Opcodes.INVOKESTATIC,STORM,"amplify","(FL"+KIND+";J)F",false));
          m.instructions.insertBefore(i,l);damage++;
       }
       if(i instanceof FieldInsnNode f && f.owner.equals("net/minecraft/sounds/SoundEvents") && f.name.equals("FIRECHARGE_USE")) {
          // ALOAD 8 -> SoundEvent: uses actual lightning strike crack for storm channel pulses.
          m.instructions.insertBefore(i,new VarInsnNode(Opcodes.ALOAD,8));
          m.instructions.set(i,new MethodInsnNode(Opcodes.INVOKESTATIC,STORM,"pulseSound","(L"+KIND+";)L"+SOUND+";",false));sound++;
       }
     }
   }
   need(channel==1 && impacts==1 && inCone==1 && damage==1 && sound==1,
        "channel modifications="+channel+" impacts="+impacts+" cone="+inCone+" damage="+damage+" sound="+sound);
   System.out.println("Combat channel patched for instant narrow beam, ramp, audio, ground shocks");
 }
 public static void main(String[]args)throws Exception{
   need(args.length==2,"input output dirs");Path input=Path.of(args[0]),output=Path.of(args[1]);
   for(String name:new String[]{"DragonBreathEffects","DragonBreathEffects$Plume","DragonBreathV5Timing","DragonCompanionCombat"}){
      ClassNode n=read(input.resolve(ROOT+name+".class"));
      switch(name){case "DragonBreathEffects" -> effects(n);case "DragonBreathEffects$Plume" -> plume(n);case "DragonBreathV5Timing" -> timing(n);case "DragonCompanionCombat" -> combat(n);}
      write(n,output.resolve(ROOT+name+".class"));
   }
 }
}
