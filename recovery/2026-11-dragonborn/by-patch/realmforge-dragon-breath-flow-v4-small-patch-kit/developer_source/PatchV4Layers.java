import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
/** Keep old main beam from double-rendering on top of velocity-driven V4. */
public class PatchV4Layers {
 public static void main(String[] a) throws Exception {
 ClassNode cn=new ClassNode();new ClassReader(Files.readAllBytes(Path.of(a[0]))).accept(cn,0);int count=0;
 for(MethodNode m:cn.methods){if(!m.name.equals("emitFlow"))continue;
  LabelNode cont=new LabelNode();InsnList ins=new InsnList();
  ins.add(new VarInsnNode(Opcodes.ALOAD,11));
  ins.add(new FieldInsnNode(Opcodes.GETSTATIC,"com/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind","FIRE","Lcom/bannerclaim/ascendancy/dragonborn/CompanionBreath$Kind;"));
  ins.add(new JumpInsnNode(Opcodes.IF_ACMPNE,cont));
  ins.add(new InsnNode(Opcodes.RETURN));ins.add(cont);
  m.instructions.insert(ins);count++;}
 if(count!=1)throw new IllegalStateException("No target flow method");
 ClassWriter cw=new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
   @Override protected String getCommonSuperClass(String a,String b){return "java/lang/Object";}
 };cn.accept(cw);Path out=Path.of(a[1]);Files.createDirectories(out.getParent());Files.write(out,cw.toByteArray());
 System.out.println("V4 old fire flow disabled; frost and lightning passthrough preserved");
 }
}
