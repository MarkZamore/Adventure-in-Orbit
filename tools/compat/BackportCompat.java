package orbit;
import java.lang.instrument.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import lanmc.experiment.asm.*;
import lanmc.experiment.asm.tree.*;

/** Resolve overlapping equipment hooks without changing the author's JARs. */
public final class BackportCompat implements ClassFileTransformer, Opcodes {
    private static boolean pinned(String name,String hash) throws Exception {
        var digest=MessageDigest.getInstance("SHA-256");
        Path path=Path.of("mods", name);
        if(!Files.isRegularFile(path)) return false;
        try(var input=new DigestInputStream(Files.newInputStream(path),digest)){
            input.transferTo(java.io.OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(digest.digest()).equals(hash);
    }
    public static void premain(String args, Instrumentation agent) throws Exception {
        if(pinned("MCB-1.20.1-3.2.2.jar","b5a480e1da3f89dbb98298a4e30e7c4549ae20ead08641d9d2d20cbf27195053")
          && pinned("VanillaBackport-forge-1.20.1-1.2.2.jar","d009a371a86a2d0cd48a64739035213ab24e35ad67e0fa0b7b46550b930bffb5"))
            agent.addTransformer(new BackportCompat());
    }
    public byte[] transform(ClassLoader loader,String name,Class<?> type,ProtectionDomain domain,byte[] data) {
        if ("com/moderncontentbackport/SpearMobsTrigger".equals(name)) {
            ClassNode trigger=new ClassNode();
            new ClassReader(data).accept(trigger,0);
            for(MethodNode m:trigger.methods) if(m.name.equals("<clinit>"))
                for(AbstractInsnNode op:m.instructions)
                    if(op instanceof LdcInsnNode key && "spear_mobs".equals(key.cst))
                        key.cst="moderncontentbackport:spear_mobs";
            ClassWriter out=new ClassWriter(0);
            trigger.accept(out);
            return out.toByteArray();
        }
        if(!"com/moderncontentbackport/CompatMixinPlugin".equals(name))return null;
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node, ClassReader.EXPAND_FRAMES);
        for(MethodNode method:node.methods){
            if(!method.name.equals("shouldApplyMixin") || !method.desc.equals("(Ljava/lang/String;Ljava/lang/String;)Z"))continue;
            InsnList code=new InsnList();
            LabelNode normal=new LabelNode();
            
            code.add(new VarInsnNode(ALOAD,2));
            code.add(new LdcInsnNode("com[.]moderncontentbackport[.]mixin[.]((MobCopper|ZombieSpear|ZombifiedPiglinSpear|PiglinSpear)Equipment|ZombieHorse)Mixin"));
            code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","matches","(Ljava/lang/String;)Z",false));
            code.add(new JumpInsnNode(IFEQ,normal));
            code.add(new InsnNode(ICONST_0));
            code.add(new InsnNode(IRETURN));
            code.add(normal);
            code.add(new FrameNode(F_NEW,3,new Object[]{name,"java/lang/String","java/lang/String"},0,new Object[0]));
            method.instructions.insert(code);
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            System.out.println("[Orbit] Mob equipment delegated to Vanilla Backport");
            return out.toByteArray();
        }
        return null;
    }
}
