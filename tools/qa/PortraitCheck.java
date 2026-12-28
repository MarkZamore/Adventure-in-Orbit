import java.util.Arrays;
import java.util.jar.JarFile;
import lanmc.experiment.asm.*;
import lanmc.experiment.asm.tree.*;
import orbit.BackportCompat;

/** Compare the entire HUD class after removing the single frame observation. */
public final class PortraitCheck {
    static byte[] normalize(ClassNode node) {
        var out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        return out.toByteArray();
    }
    public static void main(String[] args) throws Exception {
        String name="com/aurafarm/mod/client/FaceView";
        var field=BackportCompat.class.getDeclaredField("customize");
        field.setAccessible(true);
        field.setBoolean(null,true);
        try(var jar=new JarFile(args[0])){
            byte[] before=jar.getInputStream(jar.getJarEntry(name+".class")).readAllBytes();
            byte[] after=new BackportCompat().transform(null,name,null,null,before);
            var original=new ClassNode();
            new ClassReader(before).accept(original,0);
            var changed=new ClassNode();
            new ClassReader(after).accept(changed,0);
            int probes=0;
            for(var method:changed.methods)if(method.name.equals("draw")){
                var code=method.instructions;
                for(String side:new String[]{"y","h"}){
                    if(!(code.getFirst() instanceof VarInsnNode read) ||
                       read.getOpcode()!=Opcodes.ALOAD || read.var!=4)throw new AssertionError(side);
                    code.remove(read);
                    if(!(code.getFirst() instanceof MethodInsnNode dim) ||
                       !dim.owner.equals("com/aurafarm/mod/client/HudLayout$Box") ||
                       !dim.name.equals(side) || !dim.desc.equals("()I"))throw new AssertionError(side);
                    code.remove(dim);
                }
                if(!(code.getFirst() instanceof MethodInsnNode frame) ||
                   !frame.owner.equals("orbit/SceneBody") || !frame.name.equals("frame") ||
                   !frame.desc.equals("(II)V"))throw new AssertionError("frame");
                code.remove(frame);
                probes++;
            }
            if(probes!=1 || !Arrays.equals(normalize(original),normalize(changed)))
                throw new AssertionError("Native portrait code changed");
            System.out.println("PASS: native FaceView instructions preserved");
        }
    }
}
