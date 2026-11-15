import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;

/** Targeted patch of V16 DragonSounds registry + noisy vanilla combat sound calls. */
public class PatchV17Sounds {
 static final String ROOT="com/bannerclaim/ascendancy/dragonborn/";
 static final String SOUNDS=ROOT+"DragonSounds";
 static final String COMBAT=ROOT+"DragonCompanionCombat";
 static final String EVENT="net/minecraft/sounds/SoundEvent";
 static void check(boolean b,String message) {if(!b)throw new IllegalStateException(message);}
 static ClassNode read(Path file) throws Exception {ClassNode c=new ClassNode();new ClassReader(Files.readAllBytes(file)).accept(c,0);return c;}
 static void save(ClassNode c,Path path)throws Exception {ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);Files.createDirectories(path.getParent());Files.write(path,w.toByteArray());}
 static void sounds(ClassNode c){
  c.fields.add(new FieldNode(Opcodes.ACC_STATIC | Opcodes.ACC_FINAL, "POISON", "L"+EVENT+";",null,null));
  int init=0, size=0, array=0;
  for(MethodNode m:c.methods){
    if(m.name.equals("<clinit>")){
       InsnList ins=new InsnList();ins.add(new LdcInsnNode("poison_exhale"));
       ins.add(new MethodInsnNode(Opcodes.INVOKESTATIC,SOUNDS,"event","(Ljava/lang/String;)L"+EVENT+";",false));
       ins.add(new FieldInsnNode(Opcodes.PUTSTATIC,SOUNDS,"POISON","L"+EVENT+";"));
       for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()) if(n.getOpcode()==Opcodes.RETURN){m.instructions.insertBefore(n,ins);init++;break;}
    }
    if(m.name.equals("lambda$register$0")){
       for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
         if(n instanceof IntInsnNode k && k.operand==7 && k.getOpcode()==Opcodes.BIPUSH){k.operand=8;size++;break;}
       }
       for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
         if(n.getOpcode()==Opcodes.ASTORE && n instanceof VarInsnNode k && k.var==1) {
           InsnList ins=new InsnList();ins.add(new InsnNode(Opcodes.DUP));ins.add(new IntInsnNode(Opcodes.BIPUSH,7));
           ins.add(new FieldInsnNode(Opcodes.GETSTATIC,SOUNDS,"POISON","L"+EVENT+";"));ins.add(new InsnNode(Opcodes.AASTORE));
           m.instructions.insertBefore(n,ins);array++;break;
         }
       }
    }
  }
  check(init==1 && size==1 && array==1,"sound registry modifications: " +init+"/"+size+"/"+array);
 }
 static void combat(ClassNode c) {
    int rawBreath=0,startRoar=0,pulseGain=0;
    for(MethodNode m:c.methods){
      if(m.name.equals("launch") || m.name.equals("start")) {
        for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()) {
          if(n instanceof FieldInsnNode f && f.owner.equals("net/minecraft/sounds/SoundEvents")){
            if(m.name.equals("launch") && f.name.equals("FIRECHARGE_USE")){
              f.owner=SOUNDS;f.name="BREATH";f.desc="L"+EVENT+";";rawBreath++;
            } else if(m.name.equals("start") && f.name.equals("BLAZE_AMBIENT")){
              f.owner=SOUNDS;f.name="CALL";f.desc="L"+EVENT+";";startRoar++;
              // The vanilla attack windup uses an unnaturally high 1.45 pitch.
              AbstractInsnNode next=n.getNext();
              while(next != null && !(next instanceof LdcInsnNode ldc && ldc.cst instanceof Float && ((Float)ldc.cst)>1.4f)) next=next.getNext();
              if(next instanceof LdcInsnNode ldc) ldc.cst=.77f;
              AbstractInsnNode vol = n.getNext();
              if(vol instanceof LdcInsnNode ldc && ldc.cst instanceof Float && Math.abs(((Float)ldc.cst)-0.55f)<0.001f) ldc.cst=1.8f;
            }
          }
        }
      }
    }
    // Avoid layering 3.8-second sustained breath clips at full volume every damage pulse.
    for(MethodNode m:c.methods) if(m.name.equals("channel")){
      for(AbstractInsnNode n=m.instructions.getFirst();n!=null;n=n.getNext()){
        if(n instanceof MethodInsnNode mc && mc.name.equals("pulseSound") && mc.owner.endsWith("DragonBreathStormV16")) {
          AbstractInsnNode nxt=n.getNext();
          while(nxt!=null && !(nxt instanceof LdcInsnNode ldc && ldc.cst instanceof Float))nxt=nxt.getNext();
          if(nxt instanceof LdcInsnNode ldc && ((Float)ldc.cst)>.45f && ((Float)ldc.cst)<.55f){ldc.cst=.16f;pulseGain++;}
        }
      }
    }
    check(rawBreath==1 && startRoar==1 && pulseGain==1,"combat sounds: breath="+rawBreath+" start="+startRoar+" pulse="+pulseGain);
 }
 public static void main(String[] args)throws Exception {
   if(args.length!=2)throw new IllegalArgumentException("input classes path, output path");
   Path in=Path.of(args[0]),out=Path.of(args[1]);
   ClassNode so=read(in.resolve(SOUNDS+".class"));sounds(so);save(so,out.resolve(SOUNDS+".class"));
   ClassNode c=read(in.resolve(COMBAT+".class"));combat(c);save(c,out.resolve(COMBAT+".class"));
   System.out.println("V17 sound registration and dragon combat audio patches passed");
 }
}
