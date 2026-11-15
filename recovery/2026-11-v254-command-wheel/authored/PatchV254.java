import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.tree.analysis.*;
/** Realmforge V25.4 incremental NeoForge 1.21.1 bytecode patch on last runtime-render-fixed JAR. */
public final class PatchV254 implements Opcodes {
 static final String S="com/bannerclaim/UnifiedWheelScreen", L="com/bannerclaim/V251WheelLayout", TC="com/bannerclaim/V254TargetsClient", TS="com/bannerclaim/V254TargetRules", P="com/bannerclaim/PatrolManager$Patrol", N="net/minecraft/nbt/CompoundTag";
 static ClassNode parse(byte[] b){ClassNode n=new ClassNode();new ClassReader(b).accept(n,0);return n;}
 static byte[] out(ClassNode n){ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);n.accept(w);return w.toByteArray();}
 static MethodNode m(ClassNode n,String name){return n.methods.stream().filter(x->x.name.equals(name)).findFirst().orElseThrow(()->new IllegalStateException(n.name+"."+name));}
 static void patchWheel(ClassNode n){
   // Five, not six, universal selections; all specialized outer buttons are untouched.
   MethodNode cl=m(n,"<clinit>");InsnList ls=new InsnList();
   String[][] groups={{"Guard","Stay","Follow","Hunt","Targets"},{"guard","stay","follow","hunt","v254_targets"}};
   for(int group=0;group<2;group++){
     ls.add(new InsnNode(ICONST_5));ls.add(new TypeInsnNode(ANEWARRAY,"java/lang/String"));
     for(int i=0;i<5;i++){ls.add(new InsnNode(DUP));ls.add(new InsnNode(ICONST_0+i));ls.add(new LdcInsnNode(groups[group][i]));ls.add(new InsnNode(AASTORE));}
     ls.add(new FieldInsnNode(PUTSTATIC,S,group==0?"UNIVERSAL":"UNIVERSAL_ACTIONS","[Ljava/lang/String;"));
   }
   ls.add(new InsnNode(RETURN));cl.instructions.clear();cl.tryCatchBlocks.clear();cl.localVariables=null;cl.instructions.add(ls);
   MethodNode rebuild=m(n,"rebuild");int loop=0,layout=0;
   for(AbstractInsnNode i=rebuild.instructions.getFirst();i!=null;){AbstractInsnNode next=i.getNext();
     if(i instanceof IntInsnNode count && count.operand==6 && count.getOpcode()==BIPUSH && loop==0){rebuild.instructions.set(i,new InsnNode(ICONST_5));loop++;}
     if(i instanceof MethodInsnNode call &&call.owner.equals("java/util/List")&&call.name.equals("copyOf") && layout++==0){
       InsnList hook=new InsnList();
       hook.add(new VarInsnNode(ALOAD,1));hook.add(new VarInsnNode(ALOAD,0));hook.add(new FieldInsnNode(GETFIELD,S,"specific","Lnet/minecraft/world/entity/Entity;"));
       hook.add(new VarInsnNode(ALOAD,0));hook.add(new FieldInsnNode(GETFIELD,S,"page","Ljava/lang/String;"));
       hook.add(new MethodInsnNode(INVOKESTATIC,TC,"addNameToWheel","(Ljava/util/List;Lnet/minecraft/world/entity/Entity;Ljava/lang/String;)V",false));
       // List.copyOf expects its input on the operand stack; static helper uses separate args.
       rebuild.instructions.insertBefore(i,hook);
     }
     i=next;
   }
   // see patcher comment: the list is already on the operand stack, hook calls static using its own temporary args.
   if(loop!=1||layout<1)throw new IllegalStateException("rebuild hook count "+loop+" "+layout);
   MethodNode choose=m(n,"choose");boolean added=false;
   for(AbstractInsnNode i=choose.instructions.getFirst();i!=null;i=i.getNext()){
     if(i instanceof VarInsnNode a && a.getOpcode()==ASTORE && a.var==3){
       // The first ASTORE 3 in this method is the action field.  Escape before the old submenu switch.
       InsnList hook=new InsnList();LabelNode cont=new LabelNode();
       hook.add(new LdcInsnNode("v254_targets"));hook.add(new VarInsnNode(ALOAD,3));
       hook.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","equals","(Ljava/lang/Object;)Z",false));
       hook.add(new JumpInsnNode(IFEQ,cont));
       hook.add(new VarInsnNode(ALOAD,0));hook.add(new FieldInsnNode(GETFIELD,S,"specific","Lnet/minecraft/world/entity/Entity;"));
       hook.add(new MethodInsnNode(INVOKESTATIC,TC,"next","(Lnet/minecraft/world/entity/Entity;)V",false));
       hook.add(new InsnNode(ICONST_1));hook.add(new InsnNode(IRETURN));hook.add(cont);hook.add(new FrameNode(F_SAME,0,null,0,null));
       choose.instructions.insert(i,hook);added=true;break;
     }
   }
   if(!added)throw new IllegalStateException("No wheel action variable found");
 }
 static void patchWheelText(ClassNode n){
   MethodNode heading=m(n,"heading");int count=0;
   for(AbstractInsnNode i=heading.instructions.getFirst();i!=null;i=i.getNext())if(i instanceof LdcInsnNode c &&c.cst instanceof Float f && f.floatValue()==142f){c.cst=101f;count++;}
   if(count<2)throw new IllegalStateException("No center heading bounds: "+count);
 }
 static void patchPayload(ClassNode n){int count=0;
   for(MethodNode met:n.methods)if(met.name.startsWith("lambda$static"))for(AbstractInsnNode i=met.instructions.getFirst();i!=null;){AbstractInsnNode next=i.getNext();
       if(i instanceof IntInsnNode v &&v.getOpcode()==BIPUSH && v.operand==24){met.instructions.set(i,new IntInsnNode(SIPUSH,192));count++;}i=next;
   }
   if(count!=2)throw new IllegalStateException("Expected read/write limits: "+count);
   MethodNode h=m(n,"handle");InsnList ls=new InsnList();LabelNode go=new LabelNode();
   ls.add(new VarInsnNode(ALOAD,0));ls.add(new VarInsnNode(ALOAD,1));ls.add(new MethodInsnNode(INVOKESTATIC,TS,"handle","(Lnet/minecraft/server/level/ServerPlayer;Lcom/bannerclaim/RegimentCommandPayload;)Z",false));
   ls.add(new JumpInsnNode(IFEQ,go));ls.add(new InsnNode(RETURN));ls.add(go);ls.add(new FrameNode(F_SAME,0,null,0,null));h.instructions.insert(ls);
 }
 static void patchPatrolClass(ClassNode n){n.fields.add(new FieldNode(ACC_PUBLIC,"v254TargetMode","Ljava/lang/String;",null,null));n.fields.add(new FieldNode(ACC_PUBLIC,"v254TargetRules","L"+N+";",null,null));}
 static void patchPatrolState(ClassNode n){
   int load=0,save=0;
   for(AbstractInsnNode i=m(n,"load").instructions.getFirst();i!=null;i=i.getNext())if(i instanceof MethodInsnNode call && call.owner.equals("com/bannerclaim/V25RouteModes")&&call.name.equals("load")){
      InsnList ins=new InsnList();ins.add(new VarInsnNode(ALOAD,6));ins.add(new VarInsnNode(ALOAD,5));ins.add(new MethodInsnNode(INVOKESTATIC,TS,"load","(L"+P+";L"+N+";)V",false));m(n,"load").instructions.insert(i,ins);load++;
   }
   for(AbstractInsnNode i=m(n,"save").instructions.getFirst();i!=null;i=i.getNext())if(i instanceof MethodInsnNode call && call.owner.equals("com/bannerclaim/V25RouteModes")&&call.name.equals("save")){
      InsnList ins=new InsnList();ins.add(new VarInsnNode(ALOAD,5));ins.add(new VarInsnNode(ALOAD,6));ins.add(new MethodInsnNode(INVOKESTATIC,TS,"save","(L"+P+";L"+N+";)V",false));m(n,"save").instructions.insert(i,ins);save++;
   }
   if(load!=1||save!=1)throw new IllegalStateException("State persistence hooks load="+load+" save="+save);
 }
 static void patchPatrolManager(ClassNode n){
   MethodNode state=m(n,"state");state.access=(state.access&~ACC_PRIVATE); // package-private for V254 server-authoritative lookup
 }
 static void patchRegimentAI(ClassNode n){
   MethodNode nearby=m(n,"nearbyEnemy");int count=0;
   for(AbstractInsnNode i=nearby.instructions.getFirst();i!=null;i=i.getNext())if(i instanceof VarInsnNode var && var.getOpcode()==ISTORE &&var.var==7){
     InsnList ls=new InsnList();ls.add(new VarInsnNode(ALOAD,0));ls.add(new VarInsnNode(ALOAD,6));ls.add(new MethodInsnNode(INVOKESTATIC,TS,"regimentGate","(ZLnet/minecraft/world/entity/Mob;Lnet/minecraft/world/entity/LivingEntity;)Z",false));
     nearby.instructions.insertBefore(i,ls);count++;
   }
   if(count!=1)throw new IllegalStateException("Regiment target filter count="+count);
 }
 static void patchDragon(ClassNode n){
   MethodNode mt=m(n,"targetAllowed");int returns=0;
   for(AbstractInsnNode i=mt.instructions.getFirst();i!=null;i=i.getNext())if(i.getOpcode()==IRETURN){
     InsnList ls=new InsnList();ls.add(new VarInsnNode(ALOAD,0));ls.add(new VarInsnNode(ALOAD,1));
     ls.add(new MethodInsnNode(INVOKESTATIC,TS,"dragonGate","(ZLcom/bannerclaim/ascendancy/dragonborn/DragonCompanion;Lnet/minecraft/world/entity/LivingEntity;)Z",false));
     mt.instructions.insertBefore(i,ls);returns++;
   }
   if(returns<5)throw new IllegalStateException("Dragon target returns="+returns);
 }
 static void patchFollowerTick(ClassNode n){MethodNode tick=m(n,"tick");InsnList ls=new InsnList();ls.add(new VarInsnNode(ALOAD,0));ls.add(new MethodInsnNode(INVOKESTATIC,TS,"tick","(Lnet/neoforged/neoforge/event/tick/ServerTickEvent$Post;)V",false));tick.instructions.insert(ls);}
 static void patchMarker(ClassNode n){
   MethodNode line=m(n,"line");line.access=(line.access&~ACC_PRIVATE);  // small start ring reuses existing shader-safe line renderer
   MethodNode world=m(n,"world");int count=0;
   // Existing preview renderer stores first route endpoint into local #15. Immediately add a distinct small starting cross at the original position.
   for(AbstractInsnNode i=world.instructions.getFirst();i!=null;i=i.getNext()){
     if(!(i instanceof VarInsnNode v &&v.getOpcode()==ASTORE &&v.var==15))continue;
     AbstractInsnNode p=i.getPrevious();while(p!=null &&p.getOpcode()<0)p=p.getPrevious();
     if(!(p instanceof TypeInsnNode cast &&cast.getOpcode()==CHECKCAST && cast.desc.equals("net/minecraft/core/BlockPos")))continue;
     // First cast/ASTORE 15 inside route drawing, not unrelated atlas/actor data.
     if(count++>0)break;
     InsnList ls=new InsnList();LabelNode next=new LabelNode();
     ls.add(new FieldInsnNode(GETSTATIC,n.name,"patrolStartPoints","Ljava/util/Map;"));
     ls.add(new VarInsnNode(ALOAD,8));ls.add(new MethodInsnNode(INVOKEVIRTUAL,"com/bannerclaim/RegimentSyncPayload$Entry","id","()Ljava/util/UUID;",false));
     ls.add(new MethodInsnNode(INVOKEINTERFACE,"java/util/Map","get","(Ljava/lang/Object;)Ljava/lang/Object;",true));
     ls.add(new TypeInsnNode(CHECKCAST,"net/minecraft/core/BlockPos"));ls.add(new InsnNode(DUP));ls.add(new JumpInsnNode(IFNULL,next));
     // On stack the original starting BlockPos, followed by a helper which returns it unchanged.
     ls.add(new VarInsnNode(ALOAD,13));ls.add(new VarInsnNode(ALOAD,14));
     ls.add(new MethodInsnNode(INVOKESTATIC,"com/bannerclaim/V254PatrolMarker","draw","(Lnet/minecraft/core/BlockPos;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V",false));
     LabelNode skip=new LabelNode();ls.add(new JumpInsnNode(GOTO,skip));
     ls.add(next);ls.add(new FrameNode(F_SAME1,0,null,1,new Object[]{"net/minecraft/core/BlockPos"}));ls.add(new InsnNode(POP));
     ls.add(skip);ls.add(new FrameNode(F_SAME,0,null,0,null));
     world.instructions.insert(i,ls);
   }
   if(count==0)throw new IllegalStateException("world starting point anchor missing");
 }
 public static void main(String[] args)throws Exception {
   Path jar=Path.of(args[0]),out=Path.of(args[1]);Files.createDirectories(out);
   Map<String,java.util.function.Consumer<ClassNode>> patches=new LinkedHashMap<>();
   patches.put(S,PatchV254::patchWheel);patches.put("com/bannerclaim/V25WheelText",PatchV254::patchWheelText);
   patches.put("com/bannerclaim/RegimentCommandPayload",PatchV254::patchPayload);
   patches.put(P,PatchV254::patchPatrolClass);patches.put("com/bannerclaim/PatrolManager$State",PatchV254::patchPatrolState);
   patches.put("com/bannerclaim/PatrolManager",PatchV254::patchPatrolManager);
   patches.put("com/bannerclaim/MobUnitBridge",PatchV254::patchRegimentAI);
   patches.put("com/bannerclaim/ascendancy/dragonborn/DragonGameplayV21",PatchV254::patchDragon);
   patches.put("com/bannerclaim/UnifiedWheelServer",PatchV254::patchFollowerTick);
   // Screen marker hook on world preview uses existing first-waypoint location.
   patches.put("com/bannerclaim/RegimentLabClient",PatchV254::patchMarker);
   try(ZipFile z=new ZipFile(jar.toFile())){
     for(var entry:patches.entrySet()){
       byte[] bytes=z.getInputStream(z.getEntry(entry.getKey()+".class")).readAllBytes();ClassNode n=parse(bytes);
       entry.getValue().accept(n);
       for(MethodNode mt:n.methods)if((mt.access&(ACC_ABSTRACT|ACC_NATIVE))==0)new Analyzer<BasicValue>(new BasicInterpreter()).analyze(n.name,mt);
       Path output=out.resolve(entry.getKey()+".class");Files.createDirectories(output.getParent());Files.write(output,out(n));
       System.out.println("PATCH "+entry.getKey()+" "+output.toFile().length());
     }
   }
 }
}
