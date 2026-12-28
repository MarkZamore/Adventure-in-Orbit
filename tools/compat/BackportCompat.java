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
    private static boolean customize, silentPrompt;
    private static byte[] appearance(byte[] bytes) {
        ClassNode node=new ClassNode();
        new ClassReader(bytes).accept(node,ClassReader.EXPAND_FRAMES);
        for (MethodNode method:node.methods) {
            InsnList code=method.instructions;
            boolean render=method.name.equals("m_88315_");
            boolean init=method.name.equals("m_7856_");
            boolean choiceRows=false;
            for (AbstractInsnNode op:code.toArray()) {
                if(op instanceof IntInsnNode n && init && n.getOpcode()==SIPUSH){
                    if(n.operand==500)n.operand=232;
                    if(n.operand==306)n.operand=134;
                    if(n.operand==156)n.operand=200;
                }
                if(op instanceof LdcInsnNode key && key.cst instanceof String text && text.startsWith("aurafarm.looks.genes.")){
                    String label=switch(text.substring(text.lastIndexOf('.')+1)) {
                        case "title" -> "Appearance";
                        case "subtitle" -> "Choose your skin tone and hair color";
                        case "random" -> "Done";
                        case "hair" -> "Hair";
                        case "tone" -> "Skin";
                        default -> null;
                    };
                    if(label!=null && key.getNext() instanceof LdcInsnNode fallback){
                        key.cst="orbit.appearance."+text.substring(text.lastIndexOf('.')+1);
                        fallback.cst=label;
                    }
                }
                if((init||render) && op instanceof FieldInsnNode field && field.name.equals("CHOICES")){
                    // Use the existing final button as the sole submit action.
                    code.insertBefore(field,new InsnNode(ICONST_0));
                    code.set(field,new TypeInsnNode(ANEWARRAY,"com/aurafarm/mod/looks/Rating$Genes"));
                    choiceRows=true;
                }
                if(render && choiceRows && op instanceof JumpInsnNode jump && jump.getOpcode()==IF_ICMPGT){
                    jump.setOpcode(IF_ICMPGE);
                    choiceRows=false;
                }
            }
            if(method.name.equals("pick") && method.desc.equals("(I)V")){
                code.insert(new VarInsnNode(ISTORE,1));
                code.insert(new InsnNode(ICONST_4));
            }
            if(method.name.equals("pick") && method.desc.equals("(Lnet/minecraft/server/level/ServerPlayer;III)V")){
                // The server assigns CHOICES[4] = SUB3 only before the initial selection.
                InsnList first=new InsnList();
                LabelNode keep=new LabelNode();
                first.add(new VarInsnNode(ALOAD,0));
                first.add(new MethodInsnNode(INVOKESTATIC,node.name,"chosen","(Lnet/minecraft/world/entity/player/Player;)Z",false));
                first.add(new JumpInsnNode(IFNE,keep));
                first.add(new InsnNode(ICONST_4));
                first.add(new VarInsnNode(ISTORE,1));
                first.add(keep);
                first.add(new FrameNode(F_NEW,4,new Object[]{"net/minecraft/server/level/ServerPlayer",INTEGER,INTEGER,INTEGER},0,null));
                code.insert(first);
            }
        }
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        System.out.println("[Orbit] Appearance preset applied to "+node.name);
        return out.toByteArray();
    }
    private static boolean directMenu, steve;
    private static void pose(InsnList list,String action){
        String owner="com/mojang/blaze3d/vertex/PoseStack";
        list.add(new VarInsnNode(ALOAD,1));
        list.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/client/gui/GuiGraphics","m_280168_","()L"+owner+";",false));
        if(action.equals("m_252880_")){
            list.add(new InsnNode(FCONST_0));
            list.add(new LdcInsnNode(90f));
            list.add(new InsnNode(FCONST_0));
            list.add(new MethodInsnNode(INVOKEVIRTUAL,owner,action,"(FFF)V",false));
        }else list.add(new MethodInsnNode(INVOKEVIRTUAL,owner,action,"()V",false));
    }
    public static void premain(String args, Instrumentation agent) throws Exception {
        steve=pinned("grotesque_steve-1.4.2-forge-1.20.1.jar","7edde5b1506a69a725412769525ba16122b1dd4c38e35f3edc5c015eef3a6f63");
        silentPrompt=pinned("videointro-forge-1.20.1-1.0.1-orbit.jar","e4b6f2012c670bc1b32bce93fdb6c77dc8f44bbbe323ae48eb1cebb3eb32df15");
        customize=pinned("AuraFarm-1.0.0-alpha.jar","16f986f32d95a94fce50e74fc7b524fb6194b580e5470e57631da328cb9ab7b7");
        directMenu = pinned("NeoJenny-forge-1.20.1.jar","c3ce891d048d6f218bafde82cc1b7216b8f115b275a195a093061ec4260d3607");
        if(pinned("tiny_takeover_backport-forge-1.20.1-1.8.4.jar","6490334c82861e89ddce6ef8261f026718efa0089230a94052b1ff6dcf3e705b")
          && pinned("MCB-1.20.1-3.2.2.jar","b5a480e1da3f89dbb98298a4e30e7c4549ae20ead08641d9d2d20cbf27195053")
          && pinned("VanillaBackport-forge-1.20.1-1.2.2.jar","d009a371a86a2d0cd48a64739035213ab24e35ad67e0fa0b7b46550b930bffb5"))
            agent.addTransformer(new BackportCompat());
    }
    public byte[] transform(ClassLoader loader,String name,Class<?> type,ProtectionDomain domain,byte[] data) {
        if(name==null)return null;
        if(customize && (name.equals("com/aurafarm/mod/client/HudLayout$Frame") || name.equals("com/aurafarm/mod/client/Hud"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods){
                InsnList code=m.instructions;
                for(AbstractInsnNode n:code.toArray()){
                    if(m.name.equals("<init>") && n instanceof FieldInsnNode field && field.getOpcode()==PUTFIELD
                        && (field.name.equals("rightY") || field.name.equals("leftY")))
                        code.set(n.getPrevious(),new IntInsnNode(BIPUSH,field.name.equals("rightY")?72:96));
                    if(!m.name.equals("core"))continue;
                    if(n instanceof VarInsnNode v && v.var==1 && v.getOpcode()==ASTORE){
                        InsnList begin=new InsnList();
                        pose(begin,"m_85836_");
                        pose(begin,"m_252880_");
                        code.insert(n,begin);
                    }
                    if(n instanceof MethodInsnNode call && call.name.equals("leftFrom")){
                        code.insertBefore(n,new IntInsnNode(BIPUSH,90));
                        code.insertBefore(n,new InsnNode(IADD));
                        InsnList end=new InsnList();
                        pose(end,"m_85849_");
                        code.insert(n,end);
                    }
                }
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            System.out.println("[Orbit] HUD spacing "+name);
            return out.toByteArray();
        }
        if((directMenu && name.startsWith("com/fartypoopy/sexmod/") && !name.contains("AgeGateScreen$Gate"))
                || (steve && name.startsWith("net/mde/grotesquesteve/"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            boolean changed=false;
            boolean model=customize && name.equals("com/fartypoopy/sexmod/client/CompanionRenderer");
            boolean login=name.equals("net/mde/grotesquesteve/procedures/GrotesqueMessageProcedure");
            int hooks=0;
            for(MethodNode m:node.methods)for(AbstractInsnNode n:m.instructions.toArray()){
                if(login && n instanceof MethodInsnNode sound && sound.owner.equals("net/minecraft/world/level/Level")
                       && (sound.name.equals("m_5594_") || sound.name.equals("m_7785_"))){
                    var args=Type.getArgumentTypes(sound.desc);
                    for(int i=args.length-1;i>=0;i--)
                        m.instructions.insertBefore(n,new InsnNode(args[i].getSize()==2?POP2:POP));
                    m.instructions.set(n,new InsnNode(POP));
                    hooks++;
                    changed=true;
                }
                if(model && m.name.equals("partnerSkin") && n.getOpcode()==ARETURN){
                    String skin="Lcom/fartypoopy/sexmod/client/PlayerSkin;";
                    m.instructions.insertBefore(n,new VarInsnNode(ALOAD,3));
                    m.instructions.insertBefore(n,new InsnNode(SWAP));
                    m.instructions.insertBefore(n,new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","skin","(Ljava/util/UUID;"+skin+")"+skin,false));
                    hooks++;
                    changed=true;
                }
                if(model && m.name.equals("renderCubesOfBone") && n instanceof FieldInsnNode f && f.name.equals("hidingFormHead")
                        && n.getNext() instanceof JumpInsnNode branch){
                    // After upstream visibility checks, before the default cube pass. Children still recurse.
                    var at=branch.label.getNext();
                    while(at!=null && at.getOpcode()<0)at=at.getNext();
                    InsnList parts=new InsnList();
                    parts.add(new VarInsnNode(ALOAD,0));
                    String entity="Lcom/fartypoopy/sexmod/entity/CompanionEntity;";
                    parts.add(new FieldInsnNode(GETFIELD,node.name,"shadeEntity",entity));
                    for(int i=1;i<=9;i++)parts.add(new VarInsnNode(i<=3?ALOAD:i<=5?ILOAD:FLOAD,i));
                    String desc="("+entity+m.desc.substring(1,m.desc.length()-1)+"Z";
                    parts.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","render",desc,false));
                    LabelNode fallback=new LabelNode();
                    parts.add(new JumpInsnNode(IFEQ,fallback));
                    parts.add(new InsnNode(RETURN));
                    parts.add(fallback);
                    parts.add(new FrameNode(F_SAME,0,null,0,null));
                    m.instructions.insertBefore(at,parts);
                    hooks++;
                    changed=true;
                }
                if(n instanceof MethodInsnNode call && call.owner.equals("net/minecraft/network/chat/Component")
                        && call.name.equals("m_237113_") && call.desc.equals("(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;")){
                    call.owner="orbit/OrbitData";
                    call.name="phrase";
                    call.itf=false;
                    changed=true;
                }
            }
            if(model || login)System.out.println("[Orbit] "+name+" hooks="+hooks);
            if(!changed)return null;
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            return out.toByteArray();
        }
        if(silentPrompt && "ru/lovashik0/videointro/VideoIntroScreen".equals(name)){
            ClassNode intro=new ClassNode();
            new ClassReader(data).accept(intro,0);
            for(MethodNode m:intro.methods) if(m.name.equals("skipButtonVisible") && m.desc.equals("()Z")){
                // Hide the button and its hit area. SPACE is handled independently.
                m.instructions.clear();
                m.localVariables=null;
                m.tryCatchBlocks.clear();
                m.instructions.add(new InsnNode(ICONST_0));
                m.instructions.add(new InsnNode(IRETURN));
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                intro.accept(out);
                System.out.println("[Orbit] Skip prompt hidden");
                return out.toByteArray();
            }
        }
        if(customize && "com/aurafarm/mod/skin/client/HeadLayer".equals(name)){
            ClassNode layer=new ClassNode();
            new ClassReader(data).accept(layer,0);
            for(MethodNode method:layer.methods)if(method.name.equals("render"))
                for(AbstractInsnNode op:method.instructions.toArray())
                    if(op instanceof MethodInsnNode call && call.name.equals("seen") && call.desc.endsWith("Lorg/joml/Matrix4f;)V")){
                        InsnList align=new InsnList();
                        align.add(new InsnNode(DUP));
                        align.add(new VarInsnNode(ALOAD,0));
                        align.add(new FieldInsnNode(GETFIELD,name,"portrait","Z"));
                        align.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","align","(Lorg/joml/Matrix4f;Z)V",false));
                        method.instructions.insertBefore(op,align);
                        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                        layer.accept(out);
                        System.out.println("[Orbit] HUD portrait anchored");
                        return out.toByteArray();
                    }
        }
        if(customize && "com/aurafarm/mod/client/FaceView".equals(name)){
            // Only the HUD portrait. Remove the added idle, walk and recoil rotations
            // from the non-dancing pose, without changing the player model in-world.
            ClassNode view=new ClassNode();
            new ClassReader(data).accept(view,0);
            for(MethodNode draw:view.methods) if(draw.name.equals("draw")){
                InsnList anchor=new InsnList();
                for(String axis:new String[]{"y","h"}){
                    anchor.add(new VarInsnNode(ALOAD,4));
                    anchor.add(new MethodInsnNode(INVOKEVIRTUAL,"com/aurafarm/mod/client/HudLayout$Box",axis,"()I",false));
                }
                anchor.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","frame","(II)V",false));
                draw.instructions.insert(anchor);
                int rotations=0;
                for(AbstractInsnNode op:draw.instructions.toArray()){
                    if(op instanceof MethodInsnNode call && call.name.equals("m_171327_") &&
                            call.owner.equals("net/minecraft/client/model/geom/ModelPart") && ++rotations==2){
                        InsnList stable=new InsnList();
                        stable.add(new InsnNode(POP2));
                        stable.add(new InsnNode(POP));
                        for(int i=0;i<3;i++)stable.add(new InsnNode(FCONST_0));
                        draw.instructions.insertBefore(op,stable);
                    }
                    if(op instanceof MethodInsnNode stride && stride.owner.equals("com/aurafarm/mod/anim/client/PlayerStride")
                            && stride.name.equals("apply") && stride.desc.endsWith(";FF)V")){
                        draw.instructions.insertBefore(op,new InsnNode(POP2));
                        draw.instructions.set(op,new InsnNode(POP2));
                    }
                    if(op instanceof LdcInsnNode k && k.cst instanceof Float v && (v==0.01f || v==0.005f))k.cst=0f;
                }
                if(rotations<2)return null;
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            view.accept(out);
            System.out.println("[Orbit] Static Aura Farm portrait pose");
            return out.toByteArray();
        }
        if(customize && ("com/aurafarm/mod/looks/Rating".equals(name)
                || "com/aurafarm/mod/looks/client/GenesScreen".equals(name)))return appearance(data);
        // Only the initial title screen substitution, never change a saved refusal.
        if (directMenu && "com/fartypoopy/sexmod/client/AgeGateScreen$Gate".equals(name)) {
            ClassNode gate = new ClassNode();
            new ClassReader(data).accept(gate,0);
            for (MethodNode m : gate.methods) if (m.name.equals("onScreenOpening")) {
                for (AbstractInsnNode op : m.instructions.toArray())
                    if (op instanceof FieldInsnNode field && field.getOpcode()==GETSTATIC
                        && field.name.equals("DONT_ASK_AGAIN") && field.getNext() instanceof MethodInsnNode check
                        && check.name.equals("exists") && check.getNext() instanceof JumpInsnNode jump
                        && jump.getOpcode()==IFNE && jump.label.getNext()!=null) {
                        // Reuse the normal return path after the locked case has run.
                        m.instructions.set(field,new InsnNode(ICONST_1));
                        m.instructions.remove(check);
                        ClassWriter writer = new ClassWriter(0);
                        gate.accept(writer);
                        System.out.println("[Orbit] Direct title menu");
                        return writer.toByteArray();
                    }
            }
            return null;
        }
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
            code.add(new LdcInsnNode("com[.]moderncontentbackport[.]mixin[.]((MobCopper|ZombieSpear|ZombifiedPiglinSpear|PiglinSpear)Equipment|ZombieHorse|SquidBaby|SquidRendererBaby|GlowSquidRendererBaby)Mixin"));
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
