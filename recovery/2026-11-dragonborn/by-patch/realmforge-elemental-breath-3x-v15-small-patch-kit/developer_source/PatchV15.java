import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Minimal bytecode patch applied to the V14 JAR; no changes to damage or combat. */
public class PatchV15 {
 static final String ROOT="com/bannerclaim/ascendancy/dragonborn/";
 static final String EFFECTS=ROOT+"DragonBreathEffects";
 static final String PLUME=EFFECTS+"$Plume";
 static final String KIND=ROOT+"CompanionBreath$Kind";
 static final String LIGHT=ROOT+"DragonBreathLightBridge";
 static final String VECL="Lnet/minecraft/world/phys/Vec3;";
 static final String SPR="net/minecraft/client/particle/SpriteSet";
 static final String SELECTOR=ROOT+"DragonBreathV10Sprites";
 static final String ELEMENTAL=ROOT+"DragonBreathElementalV15";
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static ClassNode read(Path p)throws Exception {ClassNode n=new ClassNode(); new ClassReader(Files.readAllBytes(p)).accept(n,0);return n;}
 static void write(ClassNode n,Path p)throws Exception {ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);Files.createDirectories(p.getParent());Files.write(p,w.toByteArray());}
 static AbstractInsnNode prevCode(AbstractInsnNode n){do{n=n.getPrevious();}while(n!=null&&(n instanceof LabelNode||n instanceof LineNumberNode||n instanceof FrameNode));return n;}
 static boolean val(AbstractInsnNode n,float a){return n instanceof LdcInsnNode ldc && ldc.cst instanceof Float f && f.floatValue()==a;}

 static void companion(ClassNode n){
  check(n.name.equals(ROOT+"DragonCompanion"),"wrong companion");
  int dims=0,step=0;
  for(MethodNode m:n.methods){
   if(m.name.equals("getDefaultDimensions")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
      if(!(i instanceof LdcInsnNode ld) || !(ld.cst instanceof Float f))continue;
      float orig=f.floatValue(),target=orig;
      if(orig==1.1f)target=1.65f; else if(orig==1.3f)target=1.95f;
      else if(orig==1.56f)target=2.34f; else if(orig==1.8f)target=2.7f;
      else if(orig==1.82f)target=2.73f; else if(orig==2.2f)target=3.3f;
      else if(orig==2.7f)target=4.05f; else if(orig==3.0f)target=4.5f;
      if(target!=orig){ld.cst=target;dims++;}
    }
   }
   if(m.name.equals("attributes")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
      if(i instanceof LdcInsnNode ld && ld.cst instanceof Double d && d.doubleValue()==2.0){ld.cst=3.0;step++;}
    }
   }
  }
  check(dims==8&&step==1,"size scaling anchors dimensions="+dims+" step="+step);
  System.out.println("DragonCompanion: 8 stage dimensions 2x->3x + step height");
 }
 static void entities(ClassNode n){
  check(n.name.equals(ROOT+"DragonEntities"),"wrong entities");int changes=0;
  for(MethodNode m:n.methods)if(m.name.equals("lambda$static$1")){
   for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
    if(i instanceof LdcInsnNode ld&&ld.cst instanceof Float f){
     if(f.floatValue()==2.7f){ld.cst=4.05f;changes++;}
     if(f.floatValue()==3.0f){ld.cst=4.5f;changes++;}
    }
   }
  }
  check(changes==2,"entity dimensions "+changes);System.out.println("DragonEntities: spawn AABB 4.05x4.50");
 }
 static void renderer(ClassNode n){
  check(n.name.equals(ROOT+"DragonVisuals$CompanionRenderer"),"wrong renderer");int shadow=0,render=0;
  for(MethodNode m:n.methods){
   if(m.name.equals("<init>"))for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
    if(val(i,1.26f)){((LdcInsnNode)i).cst=1.89f;shadow++;}
   }
   if(m.name.equals("render")&&m.desc.startsWith("(L"+ROOT+"DragonCompanion;")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
     if(!(i instanceof MethodInsnNode call)&&false)continue;
     if(i instanceof MethodInsnNode call&&call.name.equals("scale")&&call.owner.equals("com/mojang/blaze3d/vertex/PoseStack")){
      AbstractInsnNode c=prevCode(i),b=prevCode(c),a=prevCode(b);
      if(a!=null&&b!=null&&c!=null&&a.getOpcode()==Opcodes.FCONST_2&&b.getOpcode()==Opcodes.FCONST_2&&c.getOpcode()==Opcodes.FCONST_2){
       m.instructions.set(a,new LdcInsnNode(3f));m.instructions.set(b,new LdcInsnNode(3f));m.instructions.set(c,new LdcInsnNode(3f));render++;
      }
     }
    }
   }
  }
  check(shadow==1&&render==1,"renderer shadow="+shadow+" pose triples="+render);System.out.println("Renderer: 3x all paths and shadow");
 }
 static void effects(ClassNode n){
  check(n.name.equals(EFFECTS),"wrong effects");int callCount=0;
  for(MethodNode m:n.methods)if(m.name.equals("emit")&&m.desc.startsWith("(L"+ROOT+"DragonCompanion;")){
   for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
    if(i instanceof MethodInsnNode call&&call.getOpcode()==Opcodes.INVOKESTATIC&&call.owner.equals(ROOT+"DragonBreathFlowV5")&&call.name.equals("emit")){
     AbstractInsnNode first=i;
     for(int k=0;k<6;k++)first=prevCode(first);
     check(first instanceof VarInsnNode v&&v.getOpcode()==Opcodes.ALOAD&&v.var==0,"effect injection anchor");
     LabelNode variant=new LabelNode(), normal=new LabelNode();
     InsnList l=new InsnList();
     l.add(new VarInsnNode(Opcodes.ALOAD,1));l.add(new FieldInsnNode(Opcodes.GETSTATIC,KIND,"POISON","L"+KIND+";"));l.add(new JumpInsnNode(Opcodes.IF_ACMPEQ,variant));
     l.add(new VarInsnNode(Opcodes.ALOAD,1));l.add(new FieldInsnNode(Opcodes.GETSTATIC,KIND,"STORM","L"+KIND+";"));l.add(new JumpInsnNode(Opcodes.IF_ACMPNE,normal));
     l.add(variant);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
     l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new VarInsnNode(Opcodes.ALOAD,5));l.add(new VarInsnNode(Opcodes.ALOAD,2));l.add(new VarInsnNode(Opcodes.ILOAD,3));l.add(new VarInsnNode(Opcodes.ILOAD,4));l.add(new VarInsnNode(Opcodes.ALOAD,1));
     String desc="(L"+ROOT+"DragonCompanion;Lnet/minecraft/client/multiplayer/ClientLevel;"+VECL+"IZL"+KIND+";)V";
     l.add(new MethodInsnNode(Opcodes.INVOKESTATIC,ELEMENTAL,"emit",desc,false));
     l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new VarInsnNode(Opcodes.ALOAD,5));l.add(new VarInsnNode(Opcodes.ALOAD,2));l.add(new VarInsnNode(Opcodes.ILOAD,3));l.add(new VarInsnNode(Opcodes.ALOAD,1));
     l.add(new MethodInsnNode(Opcodes.INVOKESTATIC,LIGHT,"onBreath","(L"+ROOT+"DragonCompanion;Lnet/minecraft/client/multiplayer/ClientLevel;"+VECL+"IL"+KIND+";)V",false));
     l.add(new InsnNode(Opcodes.RETURN));
     l.add(normal);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
     m.instructions.insertBefore(first,l);callCount++;break;
    }
   }
  }
  check(callCount==1,"effects emit hooks="+callCount);System.out.println("FX: variant emitters only; fire path unchanged");
 }
 static void bridge(ClassNode n){
  check(n.name.equals(LIGHT),"wrong light bridge");int changes=0;
  for(MethodNode m:n.methods)if(m.name.equals("onBreath")){
   for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
    if(i instanceof FieldInsnNode f&&f.getOpcode()==Opcodes.GETSTATIC&&f.owner.equals(KIND)&&f.name.equals("FIRE")){
     AbstractInsnNode p=prevCode(i),next=i.getNext();
     check(p instanceof VarInsnNode v&&v.getOpcode()==Opcodes.ALOAD&&v.var==4,"bridge kind predecessor");
     check(next instanceof JumpInsnNode j&&j.getOpcode()==Opcodes.IF_ACMPNE,"bridge kind successor");
     m.instructions.remove(p);m.instructions.remove(next);m.instructions.remove(i);changes++;break;
    }
   }
  }
  check(changes==1,"light check removal count="+changes);System.out.println("Lighting: optional bridge handles all breath kinds");
 }
 static void timing(ClassNode n){
  check(n.name.equals(ROOT+"DragonBreathV5Timing"),"wrong timing class");int lead=0,pulse=0;
  for(MethodNode m:n.methods){
   if(m.name.equals("lead") || m.name.equals("pulseAge")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
     if(i instanceof FieldInsnNode f&&f.getOpcode()==Opcodes.GETSTATIC&&f.owner.equals(KIND)&&f.name.equals("FIRE")){
      AbstractInsnNode p=prevCode(i),next=i.getNext();
      check(p instanceof VarInsnNode v&&v.getOpcode()==Opcodes.ALOAD,"timing kind predecessor");
      check(next instanceof JumpInsnNode j,"timing kind successor");
      m.instructions.remove(p);m.instructions.remove(i);
      if(m.name.equals("lead")){
       check(next.getOpcode()==Opcodes.IF_ACMPNE,"lead condition");m.instructions.remove(next);lead++;
      }else{
       check(next.getOpcode()==Opcodes.IF_ACMPEQ,"pulse condition");
       AbstractInsnNode after=next.getNext();while(after instanceof LineNumberNode||after instanceof LabelNode||after instanceof FrameNode) after=after.getNext();
       check(after.getOpcode()==Opcodes.LLOAD,"pulse early-return load");
       AbstractInsnNode ret=after.getNext();while(ret instanceof LineNumberNode||ret instanceof LabelNode||ret instanceof FrameNode)ret=ret.getNext();
       check(ret.getOpcode()==Opcodes.LRETURN,"pulse early-return return");
       m.instructions.remove(next);m.instructions.remove(after);m.instructions.remove(ret);pulse++;
      }
      break;
     }
    }
   }
  }
  check(lead==1&&pulse==1,"timing hooks lead="+lead+" pulse="+pulse);
  System.out.println("Timing: water/gas now share fire travel-delay cadence");
 }
 static void plume(ClassNode n){
  check(n.name.equals(PLUME),"wrong plume");int atlas=0,physics=0,orientation=0;
  for(MethodNode m:n.methods){
   if(m.name.equals("tick")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
     if(i instanceof MethodInsnNode f&&f.owner.equals(SPR)&&f.name.equals("get")){
       AbstractInsnNode p=prevCode(i);
       check(p instanceof IntInsnNode n2 && n2.operand==12,"old atlas denominator");
       ((IntInsnNode)p).operand=18;atlas++;
     }
    }
   }
   if(m.name.equals("<init>")){
    for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
      if(i instanceof MethodInsnNode call&&call.name.equals("setSize")&&call.desc.equals("(FF)V")){
       // Insert before ALOAD 0, LDC .12, LDC .12, setSize.
       AbstractInsnNode first=prevCode(prevCode(prevCode(i)));
       check(first instanceof VarInsnNode v&&v.var==0,"plume init injection receiver");
       LabelNode other=new LabelNode(), done=new LabelNode();InsnList l=new InsnList();
       l.add(new VarInsnNode(Opcodes.ILOAD,5));l.add(new IntInsnNode(Opcodes.BIPUSH,61));l.add(new JumpInsnNode(Opcodes.IF_ICMPLT,done));
       l.add(new VarInsnNode(Opcodes.ILOAD,5));l.add(new IntInsnNode(Opcodes.BIPUSH,73));l.add(new JumpInsnNode(Opcodes.IF_ICMPGT,done));
       l.add(new VarInsnNode(Opcodes.ILOAD,5));l.add(new IntInsnNode(Opcodes.BIPUSH,70));l.add(new JumpInsnNode(Opcodes.IF_ICMPGE,other));
       l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new LdcInsnNode(.026f));l.add(new FieldInsnNode(Opcodes.PUTFIELD,"net/minecraft/client/particle/Particle","gravity","F"));
       l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new LdcInsnNode(.972f));l.add(new FieldInsnNode(Opcodes.PUTFIELD,"net/minecraft/client/particle/Particle","friction","F"));l.add(new JumpInsnNode(Opcodes.GOTO,done));
       l.add(other);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
       l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new LdcInsnNode(-.012f));l.add(new FieldInsnNode(Opcodes.PUTFIELD,"net/minecraft/client/particle/Particle","gravity","F"));
       l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new LdcInsnNode(.955f));l.add(new FieldInsnNode(Opcodes.PUTFIELD,"net/minecraft/client/particle/Particle","friction","F"));
       l.add(done);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
       m.instructions.insertBefore(first,l);physics++;break;
      }
    }
   }
   if(m.name.equals("render")&&m.desc.endsWith(";F)V")){
     for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
       if(i instanceof FieldInsnNode f&&f.owner.equals(PLUME)&&f.name.equals("flame")){
         AbstractInsnNode n1=i.getNext();check(n1 instanceof JumpInsnNode j&&j.getOpcode()==Opcodes.IFEQ,"render flame branch");
         LabelNode target=((JumpInsnNode)n1).label, aligned=new LabelNode();
         InsnList l=new InsnList();
         l.add(new VarInsnNode(Opcodes.ALOAD,0));l.add(new FieldInsnNode(Opcodes.GETFIELD,"net/minecraft/client/particle/Particle","lifetime","I"));
         l.add(new IntInsnNode(Opcodes.BIPUSH,61));
         l.add(new JumpInsnNode(Opcodes.IF_ICMPNE,target));
         l.add(aligned);l.add(new FrameNode(Opcodes.F_SAME,0,null,0,null));
         ((JumpInsnNode)n1).setOpcode(Opcodes.IFNE);((JumpInsnNode)n1).label=aligned;
         m.instructions.insert(n1,l);orientation++;break;
       }
     }
   }
  }
  check(atlas==1&&physics==1&&orientation==1,"plume atlas="+atlas+" physics="+physics+" rotate="+orientation);
  System.out.println("Plume: water/gas physics, horizontal water jet, 19 texture atlas");
 }
 public static void main(String[]args)throws Exception{
  check(args.length==2,"inputDir outputDir");Path input=Path.of(args[0]),output=Path.of(args[1]);
  for(String s:new String[]{"DragonCompanion","DragonEntities","DragonVisuals$CompanionRenderer","DragonBreathEffects","DragonBreathLightBridge","DragonBreathV5Timing","DragonBreathEffects$Plume"}){
   Path src=input.resolve(ROOT+s+".class"),dst=output.resolve(ROOT+s+".class");ClassNode n=read(src);
   switch(s){case "DragonCompanion" -> companion(n);case "DragonEntities" -> entities(n);case "DragonVisuals$CompanionRenderer" -> renderer(n);case "DragonBreathEffects" -> effects(n);case "DragonBreathLightBridge" -> bridge(n);case "DragonBreathV5Timing" -> timing(n);case "DragonBreathEffects$Plume" -> plume(n);}
   write(n,dst);
  }
 }
}
