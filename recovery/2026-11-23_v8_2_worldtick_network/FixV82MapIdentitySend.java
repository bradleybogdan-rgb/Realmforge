import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
import jdk.internal.org.objectweb.asm.tree.*;
import jdk.internal.org.objectweb.asm.tree.analysis.*;

/** Correct v6-compiled kingdom identity sync send to NeoForge 21.1.264 varargs API. */
public final class FixV82MapIdentitySend implements Opcodes {
    private static final String OWNER="net/neoforged/neoforge/network/PacketDistributor";
    private static final String OLD="(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V";
    private static final String FIX="(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;[Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V";
    public static void main(String[] args) throws Exception {
        if(args.length!=2) throw new IllegalArgumentException("IN_CLASS OUT_CLASS");
        ClassNode cn=new ClassNode(ASM8);
        new ClassReader(Files.readAllBytes(Path.of(args[0]))).accept(cn,0);
        int patches=0;
        for(MethodNode m:cn.methods) {
            for(AbstractInsnNode ins:m.instructions.toArray()) {
                if(!(ins instanceof MethodInsnNode mi) || !mi.owner.equals(OWNER) || !mi.name.equals("sendToPlayer")) continue;
                if (!m.name.equals("sendMapSnapshot") || !mi.desc.equals(OLD) || mi.getOpcode()!=INVOKESTATIC)
                    throw new AssertionError("Unexpected PacketDistributor call "+m.name+" : "+mi.desc);
                InsnList extra=new InsnList();
                extra.add(new InsnNode(ICONST_0));
                extra.add(new TypeInsnNode(ANEWARRAY,"net/minecraft/network/protocol/common/custom/CustomPacketPayload"));
                m.instructions.insertBefore(mi,extra);
                mi.desc=FIX;
                patches++;
            }
        }
        if(patches!=1) throw new AssertionError("Expected 1 sendToPlayer repair, found "+patches);
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cn.accept(writer);
        byte[] result=writer.toByteArray();
        ClassNode verify=new ClassNode(ASM8);
        new ClassReader(result).accept(verify,ClassReader.EXPAND_FRAMES);
        int methods=0;
        for(MethodNode m:verify.methods){new Analyzer<BasicValue>(new BasicVerifier()).analyze(verify.name,m); methods++;}
        Files.createDirectories(Path.of(args[1]).getParent());
        Files.write(Path.of(args[1]),result);
        System.out.println("PASS corrected 1 varargs send; ASM BasicVerifier passed "+methods+" methods");
    }
}
