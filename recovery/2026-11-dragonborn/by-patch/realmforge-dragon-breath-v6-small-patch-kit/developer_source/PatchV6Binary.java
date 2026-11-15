import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
/** Replace the V5 client emitter with V6 without touching impacts, combat or damage. */
public final class PatchV6Binary {
    private static final String FX="com/bannerclaim/ascendancy/dragonborn/DragonBreathEffects";
    private static final String V5="com/bannerclaim/ascendancy/dragonborn/DragonBreathFlowV5";
    private static final String V6="com/bannerclaim/ascendancy/dragonborn/DragonBreathFlowV6";
    public static void main(String[] a) throws Exception {
        ClassNode cn=new ClassNode(); new ClassReader(Files.readAllBytes(Path.of(a[0]))).accept(cn,0);
        int count=0;
        for(MethodNode m: cn.methods) if(m.name.equals("emit")) {
            for(AbstractInsnNode ins=m.instructions.getFirst();ins!=null;ins=ins.getNext()) {
                if(ins instanceof MethodInsnNode call && call.getOpcode()==Opcodes.INVOKESTATIC && call.owner.equals(V5) && call.name.equals("emit")) {
                    call.owner=V6; count++;
                }
            }
        }
        if(count!=1)throw new IllegalStateException("Expected exactly one V5 emitter call; got "+count);
        ClassWriter w=new ClassWriter(ClassWriter.COMPUTE_MAXS); cn.accept(w);
        Path out=Path.of(a[1]);Files.createDirectories(out.getParent());Files.write(out,w.toByteArray());
        System.out.println("V6: replaced exactly one client-only flow helper; impact and gameplay intact");
    }
}
