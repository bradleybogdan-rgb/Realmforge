import java.nio.file.*;
import java.util.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

public class PatchV19 implements Opcodes {
 static final String P="com/bannerclaim/ascendancy/dragonborn/";
 static final String V="net/minecraft/world/phys/Vec3";
 static final String CX="net/minecraft/client/Camera";
 static final String CE="com/mojang/blaze3d/vertex/VertexConsumer";
 static final String A="net/minecraft/client/particle/SpriteSet";
 static final String B=P+"DragonBreathLightningV16$Bolt";
 static final String R=P+"DragonBreathLightningV16$Residue";
 static final String D=P+"DragonLightningV19Visual";
 static final String DS=P+"DragonSounds";
 static final String S="net/minecraft/sounds/SoundEvent";
 static final String KIND=P+"CompanionBreath$Kind";
 static final String AUDIO=P+"DragonStormGroundAudioV19";
 static final String JAR_CL=P+"DragonBreathLightningV16";
 static ClassNode load(Path root,String name)throws Exception {
  ClassReader r=new ClassReader(Files.readAllBytes(root.resolve(name+".class")));
  ClassNode c=new ClassNode(ASM8);r.accept(c,ClassReader.EXPAND_FRAMES);return c;
 }
 static void save(Path root,ClassNode c)throws Exception {
  ClassWriter w=new ClassWriter(0); c.accept(w);
  Path dst=root.resolve(c.name+".class");Files.createDirectories(dst.getParent());Files.write(dst,w.toByteArray());
 }
 static MethodNode method(ClassNode c,String name){for(MethodNode m:c.methods)if(m.name.equals(name))return m;throw new RuntimeException("missing "+c.name+"."+name);}
 static void clear(MethodNode m) {m.instructions.clear();m.tryCatchBlocks.clear();if(m.localVariables!=null)m.localVariables.clear();}
 static InsnList callGetField(InsnList i,int slot,String owner,String name,String desc){i.add(new VarInsnNode(ALOAD,slot));i.add(new FieldInsnNode(GETFIELD,owner,name,desc));return i;}
 static void patchBolt(Path src,Path out)throws Exception {
  ClassNode c=load(src,B);MethodNode m=method(c,"render");clear(m);
  InsnList in=m.instructions;
  in.add(new VarInsnNode(ALOAD,1));in.add(new VarInsnNode(ALOAD,2));
  callGetField(in,0,B,"source","L"+V+";");
  callGetField(in,0,B,"target","L"+V+";");
  callGetField(in,0,B,"power","D");
  callGetField(in,0,B,"channelTicks","I");
  callGetField(in,0,B,"atlas","L"+A+";");
  callGetField(in,0,B,"seed","J");
  callGetField(in,0,B,"level","Lnet/minecraft/client/multiplayer/ClientLevel;");
  in.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/client/multiplayer/ClientLevel","getGameTime","()J",false));
  in.add(new MethodInsnNode(INVOKESTATIC,D,"renderBolt","(L"+CE+";L"+CX+";L"+V+";L"+V+";DIL"+A+";JJ)V",false));
  in.add(new InsnNode(RETURN));m.maxStack=14;m.maxLocals=4;
  save(out,c);
 }
 static void patchResidue(Path src,Path out)throws Exception {
  ClassNode c=load(src,R);MethodNode m=method(c,"render");clear(m);
  InsnList in=m.instructions;
  LabelNode ground=new LabelNode();
  in.add(new VarInsnNode(ALOAD,0));in.add(new FieldInsnNode(GETFIELD,R,"ground","Z"));in.add(new JumpInsnNode(IFNE,ground));
  in.add(new VarInsnNode(ALOAD,0));in.add(new VarInsnNode(ALOAD,1));in.add(new VarInsnNode(ALOAD,2));in.add(new VarInsnNode(FLOAD,3));
  in.add(new MethodInsnNode(INVOKESPECIAL,"net/minecraft/client/particle/TextureSheetParticle","render","(L"+CE+";L"+CX+";F)V",false));
  in.add(new InsnNode(RETURN));in.add(ground);in.add(new FrameNode(F_SAME,0,null,0,null));
  in.add(new VarInsnNode(ALOAD,1));in.add(new VarInsnNode(ALOAD,2));
  in.add(new TypeInsnNode(NEW,V));in.add(new InsnNode(DUP));
  callGetField(in,0,R,"x","D");callGetField(in,0,R,"y","D");callGetField(in,0,R,"z","D");
  in.add(new MethodInsnNode(INVOKESPECIAL,V,"<init>","(DDD)V",false));
  in.add(new FieldInsnNode(GETSTATIC,P+"DragonBreathEffects","sprites","L"+A+";"));
  callGetField(in,0,R,"strength","F");callGetField(in,0,R,"alpha","F");
  callGetField(in,0,R,"age","I");callGetField(in,0,R,"lifetime","I");
  in.add(new MethodInsnNode(INVOKESTATIC,D,"renderGround","(L"+CE+";L"+CX+";L"+V+";L"+A+";FFII)V",false));
  in.add(new InsnNode(RETURN));m.maxStack=13;m.maxLocals=4;
  // Wide render bounds for electric arcs extending several blocks from a small particle center.
  MethodNode box=new MethodNode(ACC_PUBLIC,"getRenderBoundingBox","(F)Lnet/minecraft/world/phys/AABB;",null,null);
  InsnList bb=box.instructions;
  bb.add(new TypeInsnNode(NEW,"net/minecraft/world/phys/AABB"));bb.add(new InsnNode(DUP));
  for(int side=0;side<2;side++){
   bb.add(new TypeInsnNode(NEW,V));bb.add(new InsnNode(DUP));
   for(int k=0;k<3;k++) {
    String f=k==0?"x":k==1?"y":"z";
    callGetField(bb,0,R,f,"D");
    bb.add(new LdcInsnNode(k==1?(side==0?-1.0:2.0):(side==0?-6.0:6.0)));
    bb.add(new InsnNode(DADD));
   }
   bb.add(new MethodInsnNode(INVOKESPECIAL,V,"<init>","(DDD)V",false));
  }
  bb.add(new MethodInsnNode(INVOKESPECIAL,"net/minecraft/world/phys/AABB","<init>","(L"+V+";L"+V+";)V",false));
  bb.add(new InsnNode(ARETURN));box.maxStack=12;box.maxLocals=2;
  c.methods.add(box);save(out,c);
 }
 static void patchHazards(Path src,Path out)throws Exception {
  ClassNode c=load(src,P+"DragonBreathHazards");MethodNode m=method(c,"tick");
  MethodInsnNode send=null;
  for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext())if(i instanceof MethodInsnNode x && x.name.equals("sendParticles")){send=x;break;}
  if(send==null)throw new RuntimeException("sendParticles not found");
  AbstractInsnNode prev=send.getPrevious();int steps=0;IntInsnNode count=null;
  while(prev!=null && steps++<14){if(prev instanceof IntInsnNode x && x.getOpcode()==BIPUSH && x.operand==6){count=x;break;}prev=prev.getPrevious();}
  if(count==null)throw new RuntimeException("packet particle count not found");
  InsnList args=new InsnList();args.add(new VarInsnNode(ALOAD,8));
  args.add(new MethodInsnNode(INVOKEVIRTUAL,P+"DragonBreathHazards$Patch","kind","()L"+KIND+";",false));
  args.add(new MethodInsnNode(INVOKESTATIC,AUDIO,"particleCount","(L"+KIND+";)I",false));
  m.instructions.insertBefore(count,args);m.instructions.remove(count);
  AbstractInsnNode pop=send.getNext();if(pop.getOpcode()!=POP)throw new RuntimeException("expected send pop");
  InsnList call=new InsnList();call.add(new VarInsnNode(ALOAD,2));call.add(new VarInsnNode(ALOAD,9));
  call.add(new VarInsnNode(ALOAD,8));call.add(new MethodInsnNode(INVOKEVIRTUAL,P+"DragonBreathHazards$Patch","kind","()L"+KIND+";",false));
  call.add(new VarInsnNode(LLOAD,3));
  call.add(new MethodInsnNode(INVOKESTATIC,AUDIO,"onPatch","(Lnet/minecraft/server/level/ServerLevel;L"+V+";L"+KIND+";J)V",false));
  m.instructions.insert(pop,call);m.maxStack+=5;save(out,c);
 }
 static void patchSounds(Path src,Path out)throws Exception {
  ClassNode c=load(src,DS);
  c.fields.add(new FieldNode(ACC_STATIC|ACC_FINAL,"STORM_THUNDER","L"+S+";",null,null));
  c.fields.add(new FieldNode(ACC_STATIC|ACC_FINAL,"GROUND_ELECTROCUTE","L"+S+";",null,null));
  MethodNode init=method(c,"<clinit>");AbstractInsnNode end=init.instructions.getLast();
  while(end!=null && end.getOpcode()!=RETURN)end=end.getPrevious();
  InsnList add=new InsnList();
  for(String name:new String[]{"storm_thunder","ground_electrocute"}) {
   add.add(new LdcInsnNode(name));add.add(new MethodInsnNode(INVOKESTATIC,DS,"event","(Ljava/lang/String;)L"+S+";",false));
   add.add(new FieldInsnNode(PUTSTATIC,DS,name.equals("storm_thunder")?"STORM_THUNDER":"GROUND_ELECTROCUTE","L"+S+";"));
  }
  init.instructions.insertBefore(end,add);
  MethodNode lm=method(c,"lambda$register$0");
  AbstractInsnNode at=lm.instructions.getFirst();
  while(at!=null && !(at instanceof IntInsnNode z && z.operand==8))at=at.getNext();
  if(at==null)throw new RuntimeException("register array length changed");
  ((IntInsnNode)at).operand=10;
  AbstractInsnNode store=at;
  while(store!=null && !(store instanceof VarInsnNode v && v.getOpcode()==ASTORE && v.var==1))store=store.getNext();
  if(store==null)throw new RuntimeException("register array store missing");
  InsnList addFields=new InsnList();
  for(int idx=8;idx<=9;idx++){
   addFields.add(new InsnNode(DUP));addFields.add(new IntInsnNode(BIPUSH,idx));
   addFields.add(new FieldInsnNode(GETSTATIC,DS,idx==8?"STORM_THUNDER":"GROUND_ELECTROCUTE","L"+S+";"));
   addFields.add(new InsnNode(AASTORE));
  }
  lm.instructions.insertBefore(store,addFields);lm.maxStack+=2;save(out,c);
 }
 static void patchStorm(Path src,Path out)throws Exception {
  ClassNode c=load(src,P+"DragonBreathStormV16");
  int th=0,el=0;
  for(MethodNode m:c.methods){
   if(!(m.name.equals("channelSound")||m.name.equals("pulseSound")))continue;
   for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()){
    if(i instanceof FieldInsnNode f && f.getOpcode()==GETSTATIC && f.owner.equals("net/minecraft/sounds/SoundEvents")){
     if(f.name.equals("LIGHTNING_BOLT_THUNDER")){f.owner=DS;f.name="STORM_THUNDER";th++;}
     else if(f.name.equals("LIGHTNING_BOLT_IMPACT")){f.owner=DS;f.name="GROUND_ELECTROCUTE";el++;}
    }
    if(m.name.equals("channelSound") && i instanceof LdcInsnNode l && l.cst.equals(8L))l.cst=10000L;
   }
  }
  if(th!=1||el!=2)throw new RuntimeException("unexpected storm sounds count "+th+"/"+el);
  save(out,c);
 }
 static void patchTrunk(Path src,Path out)throws Exception {
  ClassNode c=load(src,JAR_CL);MethodNode m=method(c,"pulseVisibleTrunk");int changed=0;
  for(AbstractInsnNode i=m.instructions.getFirst();i!=null;i=i.getNext()) if(i instanceof LdcInsnNode l){
   Object v=l.cst;
   if(v.equals(.52d)){l.cst=1.8d;changed++;}
   if(v.equals(.56f)){l.cst=.19f;changed++;}
   if(v.equals(.38f)){l.cst=.08f;changed++;}
   if(v.equals(.24f)){l.cst=.12f;changed++;}
   if(v.equals(.27f)){l.cst=.04f;changed++;}
  }
  if(changed!=5)throw new RuntimeException("trunk constants count "+changed);
  save(out,c);
 }
 public static void main(String[] args)throws Exception {
  Path src=Paths.get(args[0]),out=Paths.get(args[1]);
  patchBolt(src,out);patchResidue(src,out);patchHazards(src,out);patchSounds(src,out);patchStorm(src,out);patchTrunk(src,out);
  System.out.println("Patched 6 classes: bolt, residue, hazards, sound registry, storm sound router, trunk fallback");
 }
}
