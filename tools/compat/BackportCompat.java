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
    private static boolean vsPortalFrustum, soundSnapshot, dog, siren, catastrophe, previewMarker, limbFrames, directMenu, libIPN, steve;
    private static void pose(InsnList list,String action){
        String owner="com/mojang/blaze3d/vertex/PoseStack";
        list.add(new VarInsnNode(ALOAD,1));
        list.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/client/gui/GuiGraphics","m_280168_","()L"+owner+";",false));
        if(action.equals("m_252880_")){
            list.add(new InsnNode(FCONST_0));
            list.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","minimapOffset","()I",false));
            list.add(new InsnNode(I2F));
            list.add(new InsnNode(FCONST_0));
            list.add(new MethodInsnNode(INVOKEVIRTUAL,owner,action,"(FFF)V",false));
        }else list.add(new MethodInsnNode(INVOKEVIRTUAL,owner,action,"()V",false));
    }
    private static void screenSize(InsnList code,String owner,int axis){
        code.add(new VarInsnNode(ALOAD,0));
        code.add(new FieldInsnNode(GETFIELD,owner,axis==0?"f_96543_":"f_96544_","I"));
    }
    // Match Better Vanilla's centered cover geometry in both blits, including after a resize.
    private static void cover(MethodNode m,MethodInsnNode blit,String owner){
        InsnList code=new InsnList();
        for(int i=0;i<10;i++)code.add(new InsnNode(POP));
        int base=m.maxLocals;
        m.maxLocals+=2;
        for(int axis=0;axis<2;axis++){
            screenSize(code,owner,axis);
            screenSize(code,owner,1-axis);
            code.add(new LdcInsnNode(axis==0?16:9));
            code.add(new InsnNode(IMUL));
            code.add(new LdcInsnNode(axis==0?9:16));
            code.add(new InsnNode(IDIV));
            code.add(new MethodInsnNode(INVOKESTATIC,"java/lang/Math","max","(II)I",false));
            code.add(new VarInsnNode(ISTORE,base+axis));
            screenSize(code,owner,axis);
            code.add(new VarInsnNode(ILOAD,base+axis));
            code.add(new InsnNode(ISUB));
            code.add(new InsnNode(ICONST_2));
            code.add(new InsnNode(IDIV));
        }
        code.add(new VarInsnNode(ILOAD,base));
        code.add(new VarInsnNode(ILOAD,base+1));
        code.add(new InsnNode(FCONST_0));
        code.add(new InsnNode(FCONST_0));
        for(int i:new int[]{1280,720,1280,720})code.add(new LdcInsnNode(i));
        m.instructions.insertBefore(blit,code);
    }
    public static void premain(String args, Instrumentation agent) throws Exception {
        // Forge exposes the server read deadline, but the client still uses a literal.
        System.getProperties().putIfAbsent("forge.readTimeout","60");
        Path icons=Path.of(BackportCompat.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if(Files.isRegularFile(icons)){
            System.setProperty("lanminecraft.window.icons",icons.toString());
            System.out.println("[Orbit] Window icons ready");
        }
        litho=pinned("lithostitched-forge-1.20.1-1.4.12.jar","9a35a29c05b4318f90ee71b084c8c3a55c9a755b8643262c54288257f7b62adc");
        tonHud=pinned("TON-618-Addition-1.1.3-Forge-1.20.1.jar","40c91c1a93b30bb7a031fc4083f07552fbad1b1368eb35785adcd1b8d20f38e8");
        wand=pinned("godwand-forge-1.20.1-1.12.1.jar","74f9ff97b1876300b06739784d528bd8ae79f1ffd4442d4d239823fea26206c8");
        rimu=pinned("rimulib-1.4.6-forge.jar","1fea5ab45efe019f72f812ea08249b209c718fdd67fe211bcaedac035472765e");
        rings=pinned("tenrings-forge-1.20.1-0.18.0.jar","f5434c9dc4e2853550929d9ef4a7d5bf33485c1e28793760da22386f0ee350ae");
        flux=pinned("AppliedFlux-1.20-1.3.7-forge.jar","7673b0e44ee5f247fe224c09b8178f500a01a96e7d07baa77a4a5a110462eaea");
        party=pinned("mrbeast_rus.jar","74b6cd45d6530643a5cc9fd7f0e352671eed862cb45aa6344dbf69246875bac6");
        emf=pinned("entity_model_features-3.3.17-1.20.1-forge.jar","fbd8bd6035b1773d03d284f183c53c3342fc3a8e18603c455fc15c62d93dafe3");
        libIPN=pinned("libIPN-forge-1.20-4.0.2.jar","cb96fa15eddc74c243677f7f5b6e3ecaa87bb33f4854ae0353646f304058add6");
        steve=pinned("grotesque_steve-1.4.2-forge-1.20.1.jar","7edde5b1506a69a725412769525ba16122b1dd4c38e35f3edc5c015eef3a6f63");
        silentPrompt=pinned("videointro-forge-1.20.1-1.0.1-orbit.jar","e4b6f2012c670bc1b32bce93fdb6c77dc8f44bbbe323ae48eb1cebb3eb32df15");
        vsPortalFrustum=pinned("immersive-portals-3.0.7-all.jar","deb233d1e530e5e208ba6f3529a3b90ad071a06a2dc8d7ea60f14b0d67912efc")
                && pinned("valkyrienskies-120-2.4.11.jar","f99f24de62015451a047f90484cf9d25970cac350105b581c22b2d5247ebfd53");
        dog=pinned("DogSkinwalker-1.0.2.jar","95090cdb54ac242f52bd17f38da98ee393be5ee141384c1d9afc63531a3b42bf");
        siren=pinned("siren_head-1.20.1-2.1.6 (1).jar","1c029fa20827a3e304bc6c2829f11ede21990ca7ce8fc198bc3b7c7394bda83c");
        catastrophe=pinned("Catastrophe-Mod-1.20.1-Forge-2.3.2.jar","15a07f3ccba195b0fcbf69b41c943a5cd7e1328826f124200aa6093a00e48dca");
        previewMarker=pinned("ronova-forge-1.13.1-mc1.20.1.jar","d614af6b9414f822475a73cf1b44e1321f4b9b612c55e442de4d8f4d0f58bc60");
        limbFrames=pinned("limbbylimb-0.4.2-1.20.1-neoforge.jar","f1887967aec98f3350067b436f121ab54023e73eb46e6c328078fea16bce7ed0");
        soundSnapshot=vsPortalFrustum && pinned("sound-physics-remastered-forge-1.20.1-1.5.1.jar","1d7a0d4cdbdee61532dd23ddbc2833292e945d8ec2d20f3271af86b02b0fc108");
        customize=pinned("AuraFarm-1.0.0-alpha.jar","16f986f32d95a94fce50e74fc7b524fb6194b580e5470e57631da328cb9ab7b7");
        directMenu = pinned("NeoJenny-forge-1.20.1.jar","c3ce891d048d6f218bafde82cc1b7216b8f115b275a195a093061ec4260d3607");
        if(pinned("tiny_takeover_backport-forge-1.20.1-1.8.4.jar","6490334c82861e89ddce6ef8261f026718efa0089230a94052b1ff6dcf3e705b")
          && pinned("MCB-1.20.1-3.2.2.jar","b5a480e1da3f89dbb98298a4e30e7c4549ae20ead08641d9d2d20cbf27195053")
          && pinned("VanillaBackport-forge-1.20.1-1.2.2.jar","d009a371a86a2d0cd48a64739035213ab24e35ad67e0fa0b7b46550b930bffb5"))
            agent.addTransformer(new BackportCompat());
    }
    private static final String MCB="com/moderncontentbackport/";
    private static final String TYPES=MCB+"ModEntities";
    private static final java.util.Set<String> mounts=java.util.Set.of(
            "camel_husk","parched","nautilus","zombie_nautilus");

    private static final String ITEMS=MCB+"ModItems";
    private static final java.util.Set<String> mountItems=java.util.Set.of(
            "camel_husk_spawn_egg","parched_spawn_egg","nautilus_spawn_egg","zombie_nautilus_spawn_egg",
            "copper_nautilus_armor","iron_nautilus_armor","golden_nautilus_armor",
            "diamond_nautilus_armor","netherite_nautilus_armor");

    // Both mods register the same four minecraft: keys. Keep VB's factories and let
    // MCB reference the canonical types, eggs and armor via Forge registry handles.
    private static byte[] sharedTypes(String name,byte[] data){
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node,0);
        int changes=0;
        boolean items=name.equals(ITEMS);
        for(MethodNode m:node.methods){
            if((items || name.equals(TYPES)) && m.name.equals("<clinit>")){
                for(AbstractInsnNode op:m.instructions.toArray()){
                    if(!(op instanceof LdcInsnNode key) || !(items?mountItems:mounts).contains(key.cst))continue;
                    if(!(op.getPrevious() instanceof FieldInsnNode field) || !field.name.equals(items?"ITEMS":"ENTITIES")
                            || !(op.getNext() instanceof InvokeDynamicInsnNode factory)
                            || !(factory.getNext() instanceof MethodInsnNode call) || !call.name.equals("register"))continue;
                    String loc="net/minecraft/resources/ResourceLocation";
                    String forge="net/minecraftforge/registries/";
                    InsnList lookup=new InsnList();
                    lookup.add(new TypeInsnNode(NEW,loc));
                    lookup.add(new InsnNode(DUP));
                    lookup.add(new LdcInsnNode("minecraft:"+key.cst));
                    lookup.add(new MethodInsnNode(INVOKESPECIAL,loc,"<init>","(Ljava/lang/String;)V",false));
                    lookup.add(new FieldInsnNode(GETSTATIC,forge+"ForgeRegistries",items?"ITEMS":"ENTITY_TYPES","L"+forge+"IForgeRegistry;"));
                    lookup.add(new MethodInsnNode(INVOKESTATIC,forge+"RegistryObject","create",
                            "(L"+loc+";L"+forge+"IForgeRegistry;)L"+forge+"RegistryObject;",false));
                    m.instructions.insertBefore(field,lookup);
                    for(AbstractInsnNode n:new AbstractInsnNode[]{field,key,factory,call})m.instructions.remove(n);
                    changes++;
                }
            }
            String target=switch(m.name){
                case "registerAttributes" -> "put";
                case "registerSpawnPlacement" -> "register";
                case "registerRenderers" -> "registerEntityRenderer";
                default -> null;
            };
            if(target==null)continue;
            // Skip only the standalone event calls for shared types. In particular,
            // never bind an MCB renderer or attribute set to a VB entity.
            for(AbstractInsnNode op:m.instructions.toArray()){
                if(!(op instanceof FieldInsnNode field) || !field.owner.equals(TYPES)
                        || !mounts.contains(field.name.toLowerCase(java.util.Locale.ROOT)))continue;
                AbstractInsnNode first=op.getPrevious(),end=op;
                if(!(first instanceof VarInsnNode arg) || arg.var!=0 || arg.getOpcode()!=ALOAD)return null;
                while(end!=null && end.getOpcode()>=0 &&
                        !(end instanceof MethodInsnNode call && call.name.equals(target)
                          && call.owner.startsWith("net/minecraftforge/")))end=end.getNext();
                if(end==null || end.getOpcode()<0)return null;
                while(first!=end){
                    AbstractInsnNode next=first.getNext();
                    m.instructions.remove(first);
                    first=next;
                }
                m.instructions.remove(end);
                changes++;
            }
        }
        if(changes!=(items?9:name.equals(MCB+"ModEvents")?6:4))return null;
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        System.out.println("[Orbit] Shared entities: "+name+" changes="+changes);
        return out.toByteArray();
    }
    private static boolean party,emf,litho,flux,rings,rimu,wand,tonHud;
    private static final String STORY="com/manolitodev/senorbestia/story/", S="L"+STORY+"Story;",
        P="Lnet/minecraft/server/level/ServerPlayer;", L="Lnet/minecraft/server/level/ServerLevel;";
    private static MethodInsnNode team(String name,String desc){
        return new MethodInsnNode(INVOKESTATIC,"orbit/StoryParty",name,desc,false);
    }
    private static InsnList contribution(String action,int player){
        InsnList code=new InsnList();
        code.add(new VarInsnNode(ALOAD,0));
        code.add(new VarInsnNode(ALOAD,player));
        code.add(new LdcInsnNode(action));
        code.add(team("contribution","("+S+P+"Ljava/lang/String;)V"));
        return code;
    }
    private static byte[] gameHooks(String name,byte[] data){
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node,0);
        for(MethodNode m:node.methods){
            var ins=m.instructions;
            if(name.endsWith("/EMFConfig")){
                if(m.name.equals("isModelDisabled") && m.desc.equals("(Ljava/lang/String;)Z"))
                    for(var op:ins.toArray())if(op.getOpcode()==IRETURN){
                        InsnList test=new InsnList();
                        test.add(new VarInsnNode(ALOAD,1));
                        test.add(new LdcInsnNode("(minecraft:)?player(_slim)?(_(inner|outer)_armor)?"));
                        test.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","matches","(Ljava/lang/String;)Z",false));
                        test.add(new InsnNode(IOR));
                        ins.insertBefore(op,test);
                    }
                continue;
            }
            if(name.endsWith("/ClientPacketListener")){
                if(m.name.equals("m_7992_") || m.name.equals("m_5682_"))
                    for(var op:ins.toArray())if(op.getOpcode()==RETURN)
                        ins.insertBefore(op,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData",
                            m.name.equals("m_7992_")?"waitForTerrain":"positionArrived","()V",false));
                continue;
            }
            if(name.endsWith("/Eventos")){
                if(m.name.equals("muerte")){
                    ins.insert(team("boss",m.desc));
                    ins.insert(new VarInsnNode(ALOAD,0));
                }
                if(m.name.equals("comer") || m.name.equals("despertar"))
                    for(var op:ins.toArray())if(op instanceof MethodInsnNode call && call.name.equals("esJugador"))
                        ins.set(op,team("member","("+S+"Ljava/util/UUID;)Z"));
                continue;
            }
            if(m.name.equals("tick")){
                ins.insert(team("choose","("+S+L+")V"));
                ins.insert(new VarInsnNode(ALOAD,1));
                ins.insert(new VarInsnNode(ALOAD,0));
            }
            if(m.name.equals("comio") || m.name.equals("responder") || m.name.equals("desperto")){
                var accept=new LabelNode();
                var guard=new InsnList();
                boolean wake=m.name.equals("desperto");
                if(!wake)guard.add(new VarInsnNode(ALOAD,0));
                guard.add(new VarInsnNode(ALOAD,1));
                guard.add(wake?team("participant","("+P+")Z"):team(m.name.equals("comio")?"canEat":"answer","("+S+P+")Z"));
                guard.add(new JumpInsnNode(IFNE,accept));
                guard.add(new InsnNode(RETURN));
                guard.add(accept);
                guard.add(new FrameNode(F_SAME,0,null,0,null));
                ins.insert(guard);
            }
            if(m.name.equals("empezarNota"))ins.insert(contribution(m.name,2));
            for(var op:ins.toArray()){
                if(op instanceof FieldInsnNode field && op.getOpcode()==PUTFIELD &&
                   (m.name.equals("comio") && field.name.equals("comidos")
                    || m.name.equals("abrirCofre") && field.name.equals("encontrados")
                    || m.name.equals("leyoNota") && field.name.equals("notaLeida")))
                    ins.insert(op,contribution(m.name,m.name.equals("comio")?1:2));
                if(op instanceof MethodInsnNode call){
                    if(m.name.equals("desperto") && (call.name.equals("llegarMadrugada") || call.name.equals("amanecer")))
                        ins.insertBefore(op,contribution(m.name,1));
                    if(call.owner.equals("com/manolitodev/senorbestia/net/Net") && call.name.equals("a")
                        && !m.name.equals("hudEspera") && !m.name.equals("reset"))
                        ins.set(op,team("share",call.desc));
                }
            }
        }
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        System.out.println("[Orbit] Gameplay hooks "+name);
        return writer.toByteArray();
    }
    // Lithostitched redirects vanilla village generation away from JigsawPlacement.
    // Apply both original Aura hooks to its per-structure candidate generator.
    private static byte[] villagePools(String name,byte[] data){
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node,0);
        String field="orbit$roads",helper="orbit/VillagePools",desc="L"+helper+";",key="Lnet/minecraft/resources/ResourceKey;";
        node.fields.add(new FieldNode(ACC_PRIVATE|ACC_FINAL,field,desc,null,null));
        int hooks=0;
        for(var method:node.methods){
            var ins=method.instructions;
            for(var op:ins.toArray()){
                if(method.name.equals("<init>") && op.getOpcode()==RETURN){
                    var init=new InsnList();
                    init.add(new VarInsnNode(ALOAD,0));
                    init.add(new TypeInsnNode(NEW,helper));
                    init.add(new InsnNode(DUP));
                    init.add(new MethodInsnNode(INVOKESPECIAL,helper,"<init>","()V",false));
                    init.add(new FieldInsnNode(PUTFIELD,name,field,desc));
                    ins.insertBefore(op,init);
                    hooks++;
                }
                if(!(op instanceof MethodInsnNode call) || !call.owner.equals(name))continue;
                boolean offer=method.name.equals("findAndTestChildCandidates") && call.name.equals("getPoolElements");
                if(!offer && !call.name.equals("getPoolKey"))continue;
                var patch=new InsnList();
                patch.add(new VarInsnNode(ALOAD,0));
                patch.add(new FieldInsnNode(GETFIELD,name,field,desc));
                patch.add(new InsnNode(SWAP));
                if(offer){
                    patch.add(new VarInsnNode(ALOAD,1));
                    patch.add(new VarInsnNode(ALOAD,0));
                    patch.add(new FieldInsnNode(GETFIELD,name,"piecesToPlace","Ljava/util/List;"));
                    patch.add(new VarInsnNode(ALOAD,3));
                    patch.add(new VarInsnNode(ILOAD,7));
                    patch.add(new VarInsnNode(ALOAD,0));
                    patch.add(new FieldInsnNode(GETFIELD,name,"maxSize","I"));
                    patch.add(new MethodInsnNode(INVOKEVIRTUAL,helper,"offer","(Ljava/util/List;Lnet/minecraft/core/Holder;Ljava/util/List;Lnet/minecraft/world/level/levelgen/structure/PoolElementStructurePiece;II)Ljava/util/List;",false));
                }else patch.add(new MethodInsnNode(INVOKEVIRTUAL,helper,"resolve","("+key+")"+key,false));
                ins.insert(op,patch);
                hooks++;
            }
        }
        if(hooks!=4)return null;
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        System.out.println("[Orbit] Aura Farm village hooks on Lithostitched");
        return writer.toByteArray();
    }
    // Empty REELS defers button activation to mouseReleased. Per-frame cleanup
    // must not run resetSwipe() when there is no player to release.
    private static byte[] phoneButtons(String name,byte[] data){
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node,0);
        int changed=0;
        for(MethodNode m:node.methods)if(m.name.equals("drawPage")){
            for(var op:m.instructions.toArray()){
                if(!(op instanceof MethodInsnNode call) || !call.owner.equals(name)
                    || !call.name.equals("releaseClip") || !call.desc.equals("()V"))continue;
                if(!(op.getPrevious() instanceof VarInsnNode self) || self.getOpcode()!=ALOAD || self.var!=0
                    || !(self.getPrevious() instanceof JumpInsnNode branch) || branch.getOpcode()!=IFNE
                    || branch.label!=op.getNext())throw new IllegalStateException("Unexpected phone draw guard");
                InsnList guard=new InsnList();
                guard.add(new VarInsnNode(ALOAD,0));
                guard.add(new FieldInsnNode(GETFIELD,name,"player","Lcom/aurafarm/mod/recording/client/PhoneReel;"));
                guard.add(new JumpInsnNode(IFNULL,branch.label));
                m.instructions.insertBefore(self,guard);
                changed++;
            }
        }
        if(changed!=1)throw new IllegalStateException("Phone draw hooks: "+changed);
        ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        System.out.println("[Orbit] Aura Farm empty reel button guard");
        return writer.toByteArray();
    }
    private static final String RINGS="dev/tenrings/RingsClient", CAST="dev/tenrings/TenRings$Cast";
    private static MethodInsnNode watching(){
        return new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","viewingCast","()Z",false);
    }
    private static byte[] ringsFilm(String name,byte[] data){
        ClassNode node=new ClassNode();
        new ClassReader(data).accept(node,0);
        int changes=0;
        for(MethodNode m:node.methods){
            InsnList code=m.instructions;
            if(m.name.equals("cinema") && name.endsWith("/PlayerCast")){
                // Do not reuse the last actor mesh when a distant caster is untracked.
                InsnList clear=new InsnList();
                clear.add(new VarInsnNode(ALOAD,1));
                clear.add(new InsnNode(ICONST_0));
                clear.add(new InsnNode(ACONST_NULL));
                clear.add(new InsnNode(ICONST_0));
                clear.add(new MethodInsnNode(INVOKEVIRTUAL,"dev/tenrings/Stage","actor","(I[FI)V",false));
                code.insert(clear);
            }
            if(m.name.equals("render") && name.equals(RINGS)){
                LabelNode draw=new LabelNode();
                InsnList gate=new InsnList();
                gate.add(new VarInsnNode(ALOAD,0));
                gate.add(new FieldInsnNode(GETSTATIC,RINGS,"cinema","Z"));
                gate.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","deferFilm",
                        "(Lnet/minecraftforge/client/event/RenderLevelStageEvent;Z)Z",false));
                gate.add(new JumpInsnNode(IFEQ,draw));
                gate.add(new InsnNode(RETURN));
                gate.add(draw);
                gate.add(new FrameNode(F_SAME,0,null,0,null));
                code.insert(gate);
                changes++;
            }
            if(m.name.equals("dismiss")){
                LabelNode local=new LabelNode();
                InsnList gate=new InsnList();
                gate.add(watching());
                gate.add(new JumpInsnNode(IFEQ,local));
                gate.add(new MethodInsnNode(INVOKESTATIC,RINGS,"leave","()V",false));
                gate.add(new InsnNode(RETURN));
                gate.add(local);
                gate.add(new FrameNode(F_SAME,0,null,0,null));
                code.insert(gate);
                changes++;
            }
            for(AbstractInsnNode n:code.toArray()){
                // The final local-player branch selects the film, after the mod's
                // normal preview, near-viewer, duplicate and cancellation filters.
                if(m.name.equals("receive") && n instanceof VarInsnNode v && v.var==2 && v.getOpcode()==ILOAD
                        && n.getNext().getOpcode()==IFEQ && n.getNext().getNext() instanceof IntInsnNode sharp && sharp.operand==1920){
                    InsnList select=new InsnList();
                    select.add(new FieldInsnNode(GETSTATIC,RINGS,"own","L"+RINGS+"$Show;"));
                    select.add(new VarInsnNode(ALOAD,0));
                    select.add(new MethodInsnNode(INVOKEVIRTUAL,CAST,"owner","()Ljava/util/UUID;",false));
                    select.add(new VarInsnNode(ALOAD,0));
                    select.add(new MethodInsnNode(INVOKEVIRTUAL,CAST,"burst","()Z",false));
                    select.add(new FieldInsnNode(GETSTATIC,"dev/tenrings/TenRings","SHOW_FILM","Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;"));
                    select.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraftforge/common/ForgeConfigSpec$BooleanValue","get","()Ljava/lang/Object;",false));
                    select.add(new TypeInsnNode(CHECKCAST,"java/lang/Boolean"));
                    select.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/Boolean","booleanValue","()Z",false));
                    select.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","selectFilm","(ZLjava/lang/Object;Ljava/util/UUID;ZZ)Z",false));
                    code.insert(n,select);
                    changes++;
                }
                // Keep the remote clock and authoritative burst packet even in film mode.
                if(m.name.equals("render") && n instanceof JumpInsnNode branch && n.getOpcode()==IF_ACMPNE
                        && n.getPrevious() instanceof FieldInsnNode f && f.name.equals("own")
                        && f.getPrevious() instanceof VarInsnNode show && show.var==10){
                    code.insert(n,new JumpInsnNode(IFNE,branch.label));
                    code.insert(n,watching());
                    changes++;
                }
                if(m.name.equals("cinema")){
                    if(n instanceof FieldInsnNode f && f.name.equals("f_91074_")){
                        code.set(n,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","filmActor",
                            "(Lnet/minecraft/client/Minecraft;)Lnet/minecraft/client/player/AbstractClientPlayer;",false));
                        changes++;
                    }
                    if(n instanceof FrameNode frame && frame.local!=null)
                        java.util.Collections.replaceAll(frame.local,"net/minecraft/client/player/LocalPlayer","net/minecraft/client/player/AbstractClientPlayer");
                }
            }
        }
        System.out.println("[Orbit] Film hooks "+name+" "+changes);
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        return out.toByteArray();
    }
    private static byte[] auraSkulls(String name,byte[] bytes){
        String renderer="net/minecraft/client/renderer/blockentity/SkullBlockRenderer";
        String entity="net/minecraft/world/level/block/entity/SkullBlockEntity";
        String helper="orbit/AuraSkulls";
        if(!name.equals(renderer) && !name.equals(entity) &&
                !name.equals("net/minecraft/world/item/PlayerHeadItem"))return null;
        ClassNode node=new ClassNode();
        new ClassReader(bytes).accept(node,0);
        boolean changed=false;
        for(MethodNode m:node.methods){
            if(name.equals(entity) && m.name.equals("m_155738_") &&
                    m.desc.equals("(Lcom/mojang/authlib/GameProfile;Ljava/util/function/Consumer;)V")){
                LabelNode vanilla=new LabelNode();
                InsnList code=new InsnList();
                code.add(new VarInsnNode(ALOAD,0));
                code.add(new VarInsnNode(ALOAD,1));
                code.add(new MethodInsnNode(INVOKESTATIC,helper,"resolve",
                        "(Lcom/mojang/authlib/GameProfile;Ljava/util/function/Consumer;)Z",false));
                code.add(new JumpInsnNode(IFEQ,vanilla));
                code.add(new InsnNode(RETURN));
                code.add(vanilla);
                code.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(code);
                changed=true;
            }
            if(name.endsWith("/PlayerHeadItem") && m.name.equals("m_142312_") &&
                    m.desc.equals("(Lnet/minecraft/nbt/CompoundTag;)V")){
                InsnList code=new InsnList();
                code.add(new VarInsnNode(ALOAD,1));
                code.add(new MethodInsnNode(INVOKESTATIC,helper,"decorate",m.desc,false));
                m.instructions.insert(code);
                changed=true;
            }
            // Forge and renderer mixins can insert instructions between the owner
            // load and render type selection. Hook the two shared static methods
            // directly, independent of local variable slots and call-site layout.
            if(name.equals(renderer) && (m.access & ACC_STATIC)!=0){
                if(m.name.equals("m_112523_") && m.desc.startsWith("(Lnet/minecraft/world/level/block/SkullBlock$Type;Lcom/mojang/authlib/GameProfile;)")){
                    InsnList code=new InsnList();
                    code.add(new VarInsnNode(ALOAD,0));
                    code.add(new VarInsnNode(ALOAD,1));
                    code.add(new MethodInsnNode(INVOKESTATIC,helper,"select",
                            "(Lnet/minecraft/world/level/block/SkullBlock$Type;Lcom/mojang/authlib/GameProfile;)V",false));
                    m.instructions.insert(code);
                    changed=true;
                }
                if(m.name.equals("m_173663_") && m.desc.startsWith("(Lnet/minecraft/core/Direction;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I")){
                    LabelNode vanilla=new LabelNode();
                    InsnList code=new InsnList();
                    code.add(new VarInsnNode(ALOAD,0));
                    code.add(new VarInsnNode(FLOAD,1));
                    code.add(new VarInsnNode(ALOAD,3));
                    code.add(new VarInsnNode(ILOAD,5));
                    code.add(new MethodInsnNode(INVOKESTATIC,helper,"draw",
                            "(Lnet/minecraft/core/Direction;FLcom/mojang/blaze3d/vertex/PoseStack;I)Z",false));
                    code.add(new JumpInsnNode(IFEQ,vanilla));
                    code.add(new InsnNode(RETURN));
                    code.add(vanilla);
                    code.add(new FrameNode(F_SAME,0,null,0,null));
                    m.instructions.insert(code);
                    changed=true;
                }
            }
        }
        if(changed && name.equals(renderer))System.out.println("[Orbit] Aura skull renderer installed");
        if(!changed)return null;
        ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        return out.toByteArray();
    }
    // Immersive Portals already replaces the unbounded frustum loop.
    // Drop only the redundant VS injection, keeping the remaining VS hooks.
    public static void portalFrustumMixin(Object node) throws ReflectiveOperationException {
        if(!"org/valkyrienskies/mod/mixin/feature/fix_frustum_dead_loop/MixinFrustum".equals(
                node.getClass().getField("name").get(node)))return;
        var methods=((java.util.List<?>)node.getClass().getField("methods").get(node)).iterator();
        while(methods.hasNext()){
            Object m=methods.next();
            if("checkIfItsExceeded".equals(m.getClass().getField("name").get(m)))methods.remove();
        }
    }
    public byte[] transform(ClassLoader loader,String name,Class<?> type,ProtectionDomain domain,byte[] data) {
        if(name==null)return null;
        if(vsPortalFrustum && name.equals("org/valkyrienskies/core/impl/shadow/EO$e")){
            // VS 2.4.11 PacketShipDataCreate. IP can track both ends concurrently.
            // Unload the old representation before VS adds the same ID in a new dimension.
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            String api="org/valkyrienskies/core/api/ships/";
            String impl="org/valkyrienskies/core/impl/game/ships/";
            String client=impl+"ShipObjectClientWorld", incoming=impl+"ShipDataCommon";
            for(MethodNode m:node.methods)if(m.name.equals("invokeSuspend"))
            for(var op:m.instructions.toArray())if(op instanceof MethodInsnNode call && call.name.equals("getAllShips")){
                LabelNode done=new LabelNode();
                InsnList code=new InsnList();
                code.add(new InsnNode(DUP));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,client,"getLoadedShips","()L"+api+"QueryableShipData;",false));
                code.add(new VarInsnNode(ALOAD,2));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,incoming,"getId","()J",false));
                code.add(new MethodInsnNode(INVOKEINTERFACE,api+"QueryableShipData","getById","(J)L"+api+"Ship;",true));
                code.add(new VarInsnNode(ASTORE,3));
                code.add(new VarInsnNode(ALOAD,3));
                code.add(new JumpInsnNode(IFNULL,done));
                code.add(new VarInsnNode(ALOAD,3));
                code.add(new MethodInsnNode(INVOKEINTERFACE,api+"Ship","getChunkClaimDimension","()Ljava/lang/String;",true));
                code.add(new VarInsnNode(ALOAD,2));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,incoming,"getChunkClaimDimension","()Ljava/lang/String;",false));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","equals","(Ljava/lang/Object;)Z",false));
                code.add(new JumpInsnNode(IFNE,done));
                code.add(new InsnNode(DUP));
                code.add(new VarInsnNode(ALOAD,2));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,incoming,"getId","()J",false));
                code.add(new MethodInsnNode(INVOKEVIRTUAL,client,"removeShip","(J)V",false));
                code.add(done);
                m.instructions.insertBefore(op,code);
                // Both views also announce the same new ship. Acknowledge a repeated
                // ID in this dimension without cancelling the rest of the create batch.
                JumpInsnNode duplicate=null;
                for(var after=op.getNext();after!=null;after=after.getNext()){
                    if(after instanceof JumpInsnNode branch && branch.getOpcode()==IFNONNULL && duplicate==null)
                        duplicate=branch;
                    if(after instanceof MethodInsnNode add && add.owner.equals(client) && add.name.equals("addShip")){
                        if(duplicate==null || !(after.getNext() instanceof JumpInsnNode next) || next.getOpcode()!=GOTO)
                            throw new IllegalStateException("Unexpected VS create loop");
                        duplicate.label=next.label;
                        break;
                    }
                }
            }
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_FRAMES);
            node.accept(writer);
            return writer.toByteArray();
        }
        if(vsPortalFrustum && name.equals("org/valkyrienskies/core/impl/game/ships/ShipObjectClientWorld")){
            // Removal can arrive both from the unloaded tracking area and from the VS dimension change.
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            String api="org/valkyrienskies/core/api/ships/";
            for(MethodNode m:node.methods)if(m.name.equals("removeShip")&&m.desc.equals("(J)V")){
                LabelNode present=new LabelNode();
                InsnList guard=new InsnList();
                guard.add(new VarInsnNode(ALOAD,0));
                guard.add(new MethodInsnNode(INVOKEVIRTUAL,name,"getLoadedShips","()L"+api+"QueryableShipData;",false));
                guard.add(new VarInsnNode(LLOAD,1));
                guard.add(new MethodInsnNode(INVOKEINTERFACE,api+"QueryableShipData","getById","(J)L"+api+"Ship;",true));
                guard.add(new JumpInsnNode(IFNONNULL,present));
                guard.add(new InsnNode(RETURN));
                guard.add(present);
                guard.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(guard);
            }
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        if(vsPortalFrustum && (name.equals("net/minecraft/server/MinecraftServer") ||
            name.equals("org/valkyrienskies/mod/common/ValkyrienSkiesMod"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            int edits=0;
            if(name.endsWith("MinecraftServer")){
                String desc="Ljava/util/function/Consumer;";
                node.fields.add(new FieldNode(ACC_PRIVATE,"orbitTransit",desc,null,null));
                for(MethodNode m:node.methods){
                    if(m.name.equals("<init>"))for(var op:m.instructions.toArray())if(op.getOpcode()==RETURN){
                        InsnList code=new InsnList();
                        code.add(new VarInsnNode(ALOAD,0));
                        code.add(new MethodInsnNode(INVOKESTATIC,"java/lang/ClassLoader","getSystemClassLoader","()Ljava/lang/ClassLoader;",false));
                        code.add(new LdcInsnNode("orbit.ShipTransit"));
                        code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/ClassLoader","loadClass","(Ljava/lang/String;)Ljava/lang/Class;",false));
                        code.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/Class","newInstance","()Ljava/lang/Object;",false));
                        code.add(new TypeInsnNode(CHECKCAST,"java/util/function/Consumer"));
                        code.add(new FieldInsnNode(PUTFIELD,name,"orbitTransit",desc));
                        m.instructions.insertBefore(op,code);
                    }
                    if(m.name.equals("m_5703_") && m.desc.equals("(Ljava/util/function/BooleanSupplier;)V"))
                    for(var op:m.instructions.toArray())if(op.getOpcode()==RETURN){
                        InsnList code=new InsnList();
                        code.add(new VarInsnNode(ALOAD,0));
                        code.add(new FieldInsnNode(GETFIELD,name,"orbitTransit",desc));
                        code.add(new VarInsnNode(ALOAD,0));
                        code.add(new MethodInsnNode(INVOKEINTERFACE,"java/util/function/Consumer","accept","(Ljava/lang/Object;)V",true));
                        m.instructions.insertBefore(op,code);
                        edits++;
                    }
                }
            }else{
                // IP owns its dimension-specific chunk maps. VS's private cache only exists with vanilla tracking.
                for(MethodNode m:node.methods)for(var op:m.instructions.toArray())
                if(op instanceof TypeInsnNode cast && cast.getOpcode()==CHECKCAST && cast.desc.endsWith("/ClientChunkCacheDuck")){
                    for(var prev=op.getPrevious();prev!=null;prev=prev.getPrevious())
                    if(prev instanceof JumpInsnNode jump && jump.getOpcode()==IFNULL){
                        InsnList code=new InsnList();
                        code.add(new VarInsnNode(ALOAD,1));
                        code.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/client/multiplayer/ClientLevel","m_7726_","()Lnet/minecraft/client/multiplayer/ClientChunkCache;",false));
                        code.add(new TypeInsnNode(INSTANCEOF,cast.desc));
                        code.add(new JumpInsnNode(IFEQ,jump.label));
                        m.instructions.insert(jump,code);
                        edits++;
                        break;
                    }
                }
            }
            if(edits!=1)throw new IllegalStateException(name+" ship hook count "+edits);
            System.out.println("[Orbit] Ship transit "+name);
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        if(customize){
            byte[] skulls=auraSkulls(name,data);
            if(skulls!=null)return skulls;
        }
        if(soundSnapshot && name.equals("com/sonicether/soundphysics/SoundPhysics")){
            // Portal world creation can precede the first audio snapshot. Use
            // Sound Physics' own no-level branch until the clone is available.
            ClassNode sound=new ClassNode();
            new ClassReader(data).accept(sound,0);
            String slot="orbit$audioSnapshot", local="java/lang/ThreadLocal", field="Ljava/lang/ThreadLocal;";
            String proxy="com/sonicether/soundphysics/world/ClientLevelProxy";
            // Keep one immutable view for the whole calculation. The portal can
            // unload a dimension between the initial check and a later raycast.
            sound.fields.add(new FieldNode(ACC_PRIVATE|ACC_STATIC|ACC_FINAL,slot,field,null,null));
            for(MethodNode method:sound.methods){
                InsnList enter=new InsnList();
                if(method.name.equals("<clinit>")){
                    enter.add(new TypeInsnNode(NEW,local));
                    enter.add(new InsnNode(DUP));
                    enter.add(new MethodInsnNode(INVOKESPECIAL,local,"<init>","()V",false));
                    enter.add(new FieldInsnNode(PUTSTATIC,name,slot,field));
                }else if(method.name.equals("getLevelProxy")){
                    LabelNode normal=new LabelNode();
                    enter.add(new FieldInsnNode(GETSTATIC,name,slot,field));
                    enter.add(new MethodInsnNode(INVOKEVIRTUAL,local,"get","()Ljava/lang/Object;",false));
                    enter.add(new InsnNode(DUP));
                    enter.add(new JumpInsnNode(IFNULL,normal));
                    enter.add(new TypeInsnNode(CHECKCAST,proxy));
                    enter.add(new InsnNode(ARETURN));
                    enter.add(normal);
                    enter.add(new FrameNode(F_SAME1,0,null,1,new Object[]{"java/lang/Object"}));
                    enter.add(new InsnNode(POP));
                }
                method.instructions.insert(enter);
            }
            for(MethodNode m:sound.methods)if(m.name.equals("evaluateEnvironment")){
                int guards=0;
                for(var ins:m.instructions.toArray())if(ins instanceof JumpInsnNode jump &&
                        jump.getOpcode()==IFNULL && ++guards==2){
                    InsnList probe=new InsnList();
                    probe.add(new MethodInsnNode(INVOKESTATIC,name,"getLevelProxy",
                            "()Lcom/sonicether/soundphysics/world/ClientLevelProxy;",false));
                    probe.add(new InsnNode(DUP));
                    probe.add(new FieldInsnNode(GETSTATIC,name,slot,field));
                    probe.add(new InsnNode(SWAP));
                    probe.add(new MethodInsnNode(INVOKEVIRTUAL,local,"set","(Ljava/lang/Object;)V",false));
                    probe.add(new JumpInsnNode(IFNULL,jump.label));
                    m.instructions.insert(ins,probe);
                    LabelNode start=new LabelNode(),end=new LabelNode();
                    m.instructions.insert(start);
                    m.instructions.add(end);
                    m.instructions.add(new FrameNode(F_FULL,0,null,1,new Object[]{"java/lang/Throwable"}));
                    m.instructions.add(new InsnNode(ATHROW));
                    m.tryCatchBlocks.add(new TryCatchBlockNode(start,end,end,null));
                    for(var exit:m.instructions.toArray())if(exit.getOpcode()==ARETURN || exit.getOpcode()==ATHROW){
                        m.instructions.insertBefore(exit,new FieldInsnNode(GETSTATIC,name,slot,field));
                        m.instructions.insertBefore(exit,new MethodInsnNode(INVOKEVIRTUAL,local,"remove","()V",false));
                    }
                    ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    sound.accept(writer);
                    System.out.println("[Orbit] Sound snapshot guard");
                    return writer.toByteArray();
                }
            }
        }
        if(vsPortalFrustum && name.equals("org/spongepowered/asm/mixin/transformer/MixinInfo")){
            ClassNode info=new ClassNode();
            new ClassReader(data).accept(info,0);
            // Mixin is in the boot module layer, isolated from the agent loader.
            var helpers=new ClassNode();
            try(var in=BackportCompat.class.getResourceAsStream("BackportCompat.class")){
                new ClassReader(in.readAllBytes()).accept(helpers,0);
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            info.methods.add(helpers.methods.stream().filter(x->x.name.equals("portalFrustumMixin")).findFirst().orElseThrow());
            for(MethodNode m:info.methods)if(m.name.equals("loadMixinClass"))
                for(var op:m.instructions.toArray())if(op.getOpcode()==ARETURN){
                    m.instructions.insertBefore(op,new InsnNode(DUP));
                    m.instructions.insertBefore(op,new MethodInsnNode(INVOKESTATIC,name,"portalFrustumMixin","(Ljava/lang/Object;)V",false));
                }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            info.accept(out);
            return out.toByteArray();
        }
        if(customize && limbFrames && name.equals("fr/limbbylimb/client/gore/Decapitations")){
            ClassNode heads=new ClassNode();
            new ClassReader(data).accept(heads,0);
            for(MethodNode m:heads.methods){
                if(m.name.equals("clear"))m.instructions.insert(new MethodInsnNode(INVOKESTATIC,
                        "orbit/SceneBody","clearHeads","()V",false));
                if(m.name.equals("onTorn"))for(var op:m.instructions.toArray())
                    if(op instanceof MethodInsnNode call && call.name.equals("<init>") && call.owner.equals(name+"$Severed")){
                        InsnList snapshot=new InsnList();
                        snapshot.add(new InsnNode(DUP));
                        snapshot.add(new FieldInsnNode(GETFIELD,call.owner,"id","I"));
                        snapshot.add(new VarInsnNode(ALOAD,0));
                        snapshot.add(new InsnNode(SWAP));
                        snapshot.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","captureLimbHead","(Ljava/util/UUID;I)V",false));
                        m.instructions.insert(op,snapshot);
                    }
            }
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            heads.accept(writer);
            return writer.toByteArray();
        }
        if(customize && limbFrames && name.equals("fr/limbbylimb/client/gore/HeadRenderer")){
            String gore="fr/limbbylimb/client/gore/";
            ClassNode renderer=new ClassNode();
            new ClassReader(data).accept(renderer,0);
            int edits=0;
            // Keep the existing placement, rotation, armor and wound layers.
            for(MethodNode m:renderer.methods)if(m.name.equals("draw"))
                for(var op:m.instructions.toArray())if(op instanceof MethodInsnNode call &&
                        call.owner.equals(gore+"TornMesh") && call.name.equals("quads") &&
                        op.getPrevious() instanceof FieldInsnNode layer &&
                        (layer.name.equals("SKIN") || layer.name.equals("SLEEVE"))){
                    InsnList args=new InsnList();
                    args.add(new VarInsnNode(ALOAD,7));
                    args.add(new MethodInsnNode(INVOKEVIRTUAL,gore+"Decapitations$DrawnHead","owner","()Ljava/util/UUID;",false));
                    args.add(new VarInsnNode(ALOAD,7));
                    args.add(new MethodInsnNode(INVOKEVIRTUAL,gore+"Decapitations$DrawnHead","id","()I",false));
                    args.add(new VarInsnNode(ALOAD,1));
                    args.add(new VarInsnNode(ILOAD,13));
                    args.add(new VarInsnNode(ILOAD,5));
                    args.add(new InsnNode(layer.name.equals("SLEEVE")?ICONST_1:ICONST_0));
                    args.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","limbHead",
                            "(Ljava/util/List;Ljava/util/UUID;ILcom/mojang/blaze3d/vertex/PoseStack;IIZ)Ljava/util/List;",false));
                    m.instructions.insert(op,args);
                    edits++;
                }
            if(edits!=2)return null;
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            renderer.accept(writer);
            System.out.println("[Orbit] Limb by Limb Aura head hooks installed");
            return writer.toByteArray();
        }
        if(customize && dog && name.equals("com/ved/skeletonsfeardogs/client/ClientEvents$ForgeBus")){
            ClassNode bus=new ClassNode();
            new ClassReader(data).accept(bus,0);
            String event="net/minecraftforge/client/event/RenderLivingEvent$Pre";
            for(MethodNode m:bus.methods)if(m.name.equals("onPre") && m.desc.equals("(L"+event+";)V")){
                InsnList guard=new InsnList();
                LabelNode normal=new LabelNode();
                guard.add(new VarInsnNode(ALOAD,0));
                guard.add(new MethodInsnNode(INVOKEVIRTUAL,event,"getEntity","()Lnet/minecraft/world/entity/LivingEntity;",false));
                guard.add(new LdcInsnNode(Type.getObjectType("com/ved/skeletonsfeardogs/BoneChunkEntity")));
                guard.add(new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","dogCorpse",
                        "(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/Class;)Z",false));
                guard.add(new JumpInsnNode(IFEQ,normal));
                guard.add(new VarInsnNode(ALOAD,0));
                guard.add(new InsnNode(ICONST_1));
                guard.add(new MethodInsnNode(INVOKEVIRTUAL,event,"setCanceled","(Z)V",false));
                guard.add(new InsnNode(RETURN));
                guard.add(normal);
                guard.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(guard);
                ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                bus.accept(writer);
                return writer.toByteArray();
            }
        }
        if(customize && dog && name.equals("com/ved/skeletonsfeardogs/client/BoneChunkRenderer")){
            String chunk="com/ved/skeletonsfeardogs/BoneChunkEntity";
            String part="Lnet/minecraft/client/model/geom/ModelPart;";
            ClassNode renderer=new ClassNode();
            new ClassReader(data).accept(renderer,0);
            for(MethodNode m:renderer.methods)if(m.name.equals("render") && m.desc.startsWith("(L"+chunk+";"))
                for(var op:m.instructions.toArray())if(op instanceof MethodInsnNode call &&
                        call.name.equals("m_104306_") && call.owner.equals("net/minecraft/client/model/geom/ModelPart")){
                    // Leave the animal animation, physics and fragment pose intact.
                    InsnList args=new InsnList();
                    for(String getter:new String[]{"getSkin","getMask","getOwner"}){
                        args.add(new VarInsnNode(ALOAD,1));
                        args.add(new MethodInsnNode(INVOKEVIRTUAL,chunk,getter,
                                getter.equals("getOwner")?"()Ljava/lang/String;":"()I",false));
                    }
                    args.add(new VarInsnNode(ALOAD,5));
                    args.add(new VarInsnNode(ALOAD,0));
                    args.add(new FieldInsnNode(GETFIELD,name,"pSlim",part));
                    args.add(new VarInsnNode(ALOAD,1));
                    m.instructions.insertBefore(call,args);
                    String desc="("+part+call.desc.substring(1,call.desc.indexOf(')'))+
                            "IILjava/lang/String;Lnet/minecraft/client/renderer/MultiBufferSource;"+part+"Lnet/minecraft/world/entity/Entity;)V";
                    m.instructions.set(call,new MethodInsnNode(INVOKESTATIC,"orbit/SceneBody","dogPart",desc,false));
                    ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    renderer.accept(writer);
                    System.out.println("[Orbit] DogSkinwalker Aura fragments installed");
                    return writer.toByteArray();
                }
        }
        // 2.1.6 only looks within +/-35 x/z and +/-6 y. The stock exclusion
        // radius rejects every candidate. Keep custom radii and ritual spawns.
        if(siren && (name.equals("net/sph/sirenhead/config/ServerConfig") ||
                     name.equals("net/sph/sirenhead/util/Utils"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            boolean edited=false, legacy=false;
            for(MethodNode m:node.methods)for(var op:m.instructions.toArray()){
                if(m.name.equals("<clinit>") && op instanceof LdcInsnNode key &&
                        "spawn_distance".equals(key.cst) && op.getNext() instanceof IntInsnNode value &&
                        value.getOpcode()==SIPUSH && value.operand==128){
                    value.operand=24;
                    edited=true;
                }
                if(m.name.equals("trySpawnMob") && op instanceof FieldInsnNode field &&
                        field.getOpcode()==GETSTATIC && field.name.equals("SPAWN_DISTANCE")){
                    var conversion=op.getNext().getNext().getNext().getNext();
                    if(conversion.getOpcode()!=I2D)return null;
                    m.instructions.insertBefore(conversion,new MethodInsnNode(INVOKESTATIC,name,
                            "orbit$spawnDistance","(I)I",false));
                    edited=legacy=true;
                }
            }
            if(!edited)return null;
            if(legacy){
                // Existing saves already have 128 in serverconfig. Never rewrite them.
                MethodNode helper=new MethodNode(ACC_PRIVATE|ACC_STATIC|ACC_SYNTHETIC,
                        "orbit$spawnDistance","(I)I",null,null);
                Label keep=new Label();
                helper.visitVarInsn(ILOAD,0);
                helper.visitIntInsn(SIPUSH,128);
                helper.visitJumpInsn(IF_ICMPNE,keep);
                helper.visitIntInsn(BIPUSH,24);
                helper.visitInsn(IRETURN);
                helper.visitLabel(keep);
                helper.visitFrame(F_SAME,0,null,0,null);
                helper.visitVarInsn(ILOAD,0);
                helper.visitInsn(IRETURN);
                node.methods.add(helper);
            }
            ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(writer);
            return writer.toByteArray();
        }
        // Catastrophe builds its own two PlayerRenderers outside Forge's skin map.
        // Aura replaces the vanilla head on those too, but its AddLayers event
        // only installs the replacement on the standard wide and slim renderers.
        if(customize && catastrophe && name.equals("galaxia/client/puppet/PuppetPlayerRenderer")){
            ClassNode renderer=new ClassNode();
            new ClassReader(data).accept(renderer,0);
            for(MethodNode m:renderer.methods)if(m.name.equals("<init>") &&
                    m.desc.equals("(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;Z)V")){
                for(var op:m.instructions.toArray())if(op.getOpcode()==RETURN){
                    String head="com/aurafarm/mod/skin/client/HeadLayer";
                    InsnList layer=new InsnList();
                    layer.add(new VarInsnNode(ALOAD,0));
                    layer.add(new TypeInsnNode(NEW,head));
                    layer.add(new InsnNode(DUP));
                    layer.add(new VarInsnNode(ALOAD,0));
                    layer.add(new MethodInsnNode(INVOKESPECIAL,head,"<init>",
                            "(Lnet/minecraft/client/renderer/entity/RenderLayerParent;)V",false));
                    layer.add(new MethodInsnNode(INVOKEVIRTUAL,name,"m_115326_",
                            "(Lnet/minecraft/client/renderer/entity/layers/RenderLayer;)Z",false));
                    layer.add(new InsnNode(POP));
                    m.instructions.insertBefore(op,layer);
                }
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                renderer.accept(out);
                System.out.println("[Orbit] Catastrophe puppet uses Aura Farm head layer");
                return out.toByteArray();
            }
        }
        if(catastrophe && (name.equals("galaxia/ability/AbilityManager") || name.equals("galaxia/client/ClientHooks"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            int edits=0;
            for(MethodNode m:node.methods){
                InsnList ins=m.instructions;
                if(m.name.equals("startCinematic") && m.desc.equals("(IDDDJIIF)V")){
                    LabelNode play=new LabelNode();
                    InsnList check=new InsnList();
                    check.add(new VarInsnNode(ILOAD,9));
                    check.add(new VarInsnNode(LLOAD,7));
                    check.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","watchGalaxy","(IJ)Z",false));
                    check.add(new JumpInsnNode(IFNE,play));
                    check.add(new InsnNode(RETURN));
                    check.add(play);
                    check.add(new FrameNode(F_SAME,0,null,0,null));
                    ins.insert(check);
                    edits++;
                }
                if(m.name.equals("startInvocation") && m.desc.equals("(IIIDDDJFFI)V")){
                    InsnList cancel=new InsnList();
                    for(int i=0;i<3;i++)cancel.add(new VarInsnNode(ILOAD,i));
                    cancel.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","endGalaxy","(III)V",false));
                    ins.insert(cancel);
                    edits++;
                }
                for(var op:ins.toArray())if(op instanceof MethodInsnNode call){
                    if(m.name.equals("startInvocation") && call.owner.equals("galaxia/client/invocation/InvocationObservers") && call.name.equals("start")){
                        call.owner="orbit/OrbitData";
                        call.name="observeGalaxy";
                        edits++;
                    }
                    if(m.name.equals("stopCinematic") && call.owner.equals("galaxia/client/cinematic/CinematicManager") && call.name.equals("stop")){
                        call.owner="orbit/OrbitData";
                        call.name="stopOwnedGalaxy";
                        edits++;
                    }
                    if(!call.owner.equals("galaxia/network/ModNetwork") || !call.name.equals("sendToPlayer"))continue;
                    String tracking="(Ljava/lang/Object;Lnet/minecraft/world/entity/Entity;)V";
                    if(m.name.equals("sendStartCinematic")){
                        call.name="sendToTrackingAndSelf";
                        call.desc=tracking;
                        edits++;
                    }
                    if(m.name.equals("sendStop")){
                        // The stock stop has no actor ID. Keep it private and send
                        // a tagged cancellation to observers via the existing codec.
                        InsnList signal=new InsnList();
                        signal.add(new InsnNode(ICONST_M1));
                        signal.add(new VarInsnNode(ALOAD,0));
                        signal.add(new MethodInsnNode(INVOKEVIRTUAL,"net/minecraft/server/level/ServerPlayer","m_19879_","()I",false));
                        signal.add(new MethodInsnNode(INVOKESTATIC,"galaxia/network/InvocationPacket","cancel","(II)Lgalaxia/network/InvocationPacket;",false));
                        signal.add(new VarInsnNode(ALOAD,0));
                        signal.add(new MethodInsnNode(INVOKESTATIC,call.owner,"sendToTrackingAndSelf",tracking,false));
                        ins.insert(call,signal);
                        edits++;
                    }
                }
            }
            if(edits!=(name.endsWith("ClientHooks")?4:2))return null;
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            System.out.println("[Orbit] Catastrophe cooperative camera "+name+" "+edits);
            return out.toByteArray();
        }

        if(name.equals("net/minecraft/server/network/ServerGamePacketListenerImpl")){
            ClassNode listener=new ClassNode();
            new ClassReader(data).accept(listener,0);
            for(MethodNode m:listener.methods)if(m.name.equals("m_9933_") && m.desc.equals("()V"))
                for(var op:m.instructions.toArray())if(op instanceof LdcInsnNode n && Long.valueOf(15000L).equals(n.cst)
                        && op.getNext().getOpcode()==LCMP && op.getPrevious().getOpcode()==LSUB){
                    // Vanilla shares the threshold between sending and timing out.
                    // Only extend an outstanding request: 15 s + pending * 30 s.
                    var extra=new InsnList();
                    extra.add(new VarInsnNode(ALOAD,0));
                    extra.add(new FieldInsnNode(GETFIELD,name,"f_9748_","Z"));
                    extra.add(new InsnNode(I2L));
                    extra.add(new LdcInsnNode(30000L));
                    extra.add(new InsnNode(LMUL));
                    extra.add(new InsnNode(LADD));
                    m.instructions.insert(op,extra);
                    ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    listener.accept(out);
                    System.out.println("[Orbit] Keepalive interval 15s, reply deadline 45s");
                    return out.toByteArray();
                }
        }
        if(name.equals("net/minecraft/network/Connection$1")){
            ClassNode channel=new ClassNode();
            new ClassReader(data).accept(channel,0);
            for(MethodNode m:channel.methods)for(var op:m.instructions.toArray())
                if(op instanceof MethodInsnNode call && call.owner.equals("io/netty/handler/timeout/ReadTimeoutHandler")
                        && call.name.equals("<init>") && call.desc.equals("(I)V")
                        && op.getPrevious() instanceof IntInsnNode seconds && seconds.operand==30){
                    seconds.operand=60;
                    ClassWriter out=new ClassWriter(0);
                    channel.accept(out);
                    System.out.println("[Orbit] Client read deadline 60s");
                    return out.toByteArray();
                }
        }
        // Restore Tiny Takeover's folded arms pivot before Limb by Limb chooses
        // folded or separate arms. Never touch the adult model or limb visibility.
        if(limbFrames && name.equals("fr/limbbylimb/client/mob/mc1/MobModels")){
            ClassNode models=new ClassNode();
            new ClassReader(data).accept(models,0);
            String baby="com/evandev/tiny_takeover_backport/client/model/BabyVillagerModel";
            String part="net/minecraft/client/model/geom/ModelPart";
            for(MethodNode m:models.methods)if(m.name.equals("draw") && m.desc.startsWith("(Lnet/minecraft/client/model/EntityModel;")){
                LabelNode done=new LabelNode();
                InsnList pose=new InsnList();
                pose.add(new VarInsnNode(ALOAD,0));
                pose.add(new TypeInsnNode(INSTANCEOF,baby));
                pose.add(new JumpInsnNode(IFEQ,done));
                pose.add(new VarInsnNode(ALOAD,0));
                pose.add(new TypeInsnNode(CHECKCAST,baby));
                pose.add(new MethodInsnNode(INVOKEVIRTUAL,baby,"m_142109_","()L"+part+";",false));
                pose.add(new LdcInsnNode("arms"));
                pose.add(new MethodInsnNode(INVOKEVIRTUAL,part,"m_171324_","(Ljava/lang/String;)L"+part+";",false));
                pose.add(new MethodInsnNode(INVOKEVIRTUAL,part,"m_233569_","()V",false));
                pose.add(done);
                pose.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(pose);
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                models.accept(out);
                System.out.println("[Orbit] Baby villager arm pivot restored");
                return out.toByteArray();
            }
        }
        // Vanilla makes the helmet visible again when selecting the armor slot.
        // Keep chest/legs/boots and all preview and remote-player passes intact.
        if(customize && limbFrames && name.equals("net/minecraft/client/renderer/entity/layers/HumanoidArmorLayer")){
            ClassNode armor=new ClassNode();
            new ClassReader(data).accept(armor,0);
            for(MethodNode m:armor.methods)if(m.name.equals("m_117118_") &&
                    m.desc.equals("(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V")){
                InsnList guard=new InsnList();
                LabelNode draw=new LabelNode();
                guard.add(new VarInsnNode(ALOAD,4));
                guard.add(new FieldInsnNode(GETSTATIC,"net/minecraft/world/entity/EquipmentSlot","HEAD","Lnet/minecraft/world/entity/EquipmentSlot;"));
                guard.add(new JumpInsnNode(IF_ACMPNE,draw));
                guard.add(new VarInsnNode(ALOAD,3));
                guard.add(new InsnNode(ICONST_0));
                guard.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","hideOwnHead","(Lnet/minecraft/world/entity/Entity;Z)Z",false));
                guard.add(new JumpInsnNode(IFEQ,draw));
                guard.add(new InsnNode(RETURN));
                guard.add(draw);
                guard.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(guard);
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                armor.accept(out);
                System.out.println("[Orbit] First-person helmet guard installed");
                return out.toByteArray();
            }
        }
        // Ronova brackets InventoryScreen.renderEntityInInventory with inGui.
        // A GUI preview must not inherit the world's body offset or hidden bones.
        // Only mask the new EntityFrame's copy, leaving the world flag untouched.
        if(limbFrames && previewMarker && name.equals("fr/limbbylimb/client/render/mc1/EntityFrame")){
            ClassNode frame=new ClassNode();
            new ClassReader(data).accept(frame,0);
            for(MethodNode m:frame.methods)if(m.name.equals("begin"))
                for(var op:m.instructions.toArray())if(op instanceof FieldInsnNode field &&
                        field.getOpcode()==GETSTATIC && field.owner.equals(name) && field.name.equals("inLevel") &&
                        field.desc.equals("Z") && op.getNext() instanceof FieldInsnNode store &&
                        store.getOpcode()==PUTFIELD && store.name.equals("drawnInLevel")){
                    var mask=new InsnList();
                    mask.add(new FieldInsnNode(GETSTATIC,"dev/mian/ronova/client/look/LookKey","inGui","Z"));
                    mask.add(new InsnNode(ICONST_1));
                    mask.add(new InsnNode(IXOR));
                    mask.add(new InsnNode(IAND));
                    m.instructions.insert(op,mask);
                    var writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    frame.accept(writer);
                    System.out.println("[Orbit] Inventory preview isolated from first-person body");
                    return writer.toByteArray();
                }
        }
        if(tonHud && rimu && name.equals("dev/adamko/ton618addition/client/HudRescue")){
            // RimuLib 1.4.6 needs the same GuiGraphics and partial tick as render().
            ClassNode hud=new ClassNode();
            new ClassReader(data).accept(hud,0);
            for(MethodNode m:hud.methods)if(m.name.equals("rescue") && (m.access&ACC_STATIC)!=0 &&
                    m.desc.equals("(Lnet/minecraft/client/gui/GuiGraphics;F)V"))
                for(var op:m.instructions.toArray())if(op instanceof MethodInsnNode call &&
                        call.getOpcode()==INVOKESTATIC && call.name.equals("beforeHud") && call.desc.equals("()V") &&
                        call.owner.equals("cyou/rimuru/rimulib/mc1201/client/magic/WhiteSpace")){
                    m.instructions.insertBefore(call,new VarInsnNode(ALOAD,0));
                    m.instructions.insertBefore(call,new VarInsnNode(FLOAD,1));
                    call.desc=m.desc;
                    ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    hud.accept(writer);
                    System.out.println("[Orbit] TON 618 Addition HUD adapted to RimuLib 1.4.6");
                    return writer.toByteArray();
                }
        }
        if(wand && (name.equals("net/godwand/client/GodWandPostFxManager") ||
                name.equals("net/godwand/client/AtomicPostFx") || name.equals("net/godwand/client/DominionPostFx"))){
            ClassNode fx=new ClassNode();
            new ClassReader(data).accept(fx,0);
            // God Wand 1.12.1 selects a separate scaled bloom chain for types 3/4.
            // Its final pass returns black on the pack framebuffer. Keep the same
            // godwand_impact shader, matrices and uniforms via the full-size chain.
            if(name.endsWith("/GodWandPostFxManager")){
                for(MethodNode m:fx.methods)if(m.name.equals("renderFrame"))
                    for(var op:m.instructions.toArray())if(op instanceof VarInsnNode store &&
                            store.getOpcode()==ISTORE && store.var==8){
                        var useImpact=new InsnList();
                        useImpact.add(new InsnNode(POP));
                        useImpact.add(new InsnNode(ICONST_0));
                        m.instructions.insertBefore(store,useImpact);
                    }
            }
            for(MethodNode m:fx.methods)if(m.name.equals("renderAfterWorld") && m.desc.equals("()V")){
                InsnList gate=new InsnList();
                var paint=new LabelNode();
                gate.add(new InsnNode(name.endsWith("AtomicPostFx")?ICONST_2:name.endsWith("DominionPostFx")?ICONST_4:ICONST_1));
                gate.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","deferWand","(I)Z",false));
                gate.add(new JumpInsnNode(IFEQ,paint));
                gate.add(new InsnNode(RETURN));
                gate.add(paint);
                gate.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(gate);
                ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                fx.accept(writer);
                System.out.println("[Orbit] Wand composite hook "+name);
                return writer.toByteArray();
            }
        }
        if(rimu && name.equals("cyou/rimuru/rimulib/mc1201/client/render/PostFx")){
            ClassNode fx=new ClassNode();
            new ClassReader(data).accept(fx,0);
            for(MethodNode m:fx.methods)if(m.name.equals("render") && m.desc.equals("(Lnet/minecraft/client/Camera;F)V")){
                InsnList gate=new InsnList();
                var paint=new LabelNode();
                gate.add(new VarInsnNode(ALOAD,0));
                gate.add(new VarInsnNode(FLOAD,1));
                gate.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","deferSpell",
                        "(Lnet/minecraft/client/Camera;F)Z",false));
                gate.add(new JumpInsnNode(IFEQ,paint));
                gate.add(new InsnNode(RETURN));
                gate.add(paint);
                gate.add(new FrameNode(F_SAME,0,null,0,null));
                m.instructions.insert(gate);
                ClassWriter writer=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                fx.accept(writer);
                System.out.println("[Orbit] Spell composite hook installed");
                return writer.toByteArray();
            }
        }
        // RimuLib already owns this switch. Set the fallback only, so an explicit
        // local preference (including false) always takes precedence.
        if(rimu && name.equals("cyou/rimuru/rimulib/mc1201/client/cinematic/CutsceneDirector")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods)if(m.name.equals("load"))
                for(var op:m.instructions.toArray())if(op instanceof LdcInsnNode k &&
                    "cutscenes.everyone".equals(k.cst) && k.getNext().getOpcode()==ICONST_0){
                    m.instructions.set(k.getNext(),new InsnNode(ICONST_1));
                    ClassWriter writer=new ClassWriter(0);
                    node.accept(writer);
                    System.out.println("[Orbit] RimuLib shared films by default");
                    return writer.toByteArray();
                }
        }
        if(rings && (name.equals(RINGS) || name.equals("dev/tenrings/PlayerCast")))return ringsFilm(name,data);
        // Gate the render call, not ToastComponent.add, to preserve the queue.
        if(silentPrompt && name.equals("net/minecraft/client/renderer/GameRenderer")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods)for(var op:m.instructions.toArray()){
                if(op instanceof MethodInsnNode call && call.getOpcode()==INVOKEVIRTUAL &&
                        call.owner.equals("net/minecraft/client/gui/components/toasts/ToastComponent") &&
                        call.name.equals("m_94920_") && call.desc.equals("(Lnet/minecraft/client/gui/GuiGraphics;)V")){
                    m.instructions.set(op,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","drawToasts",
                            "(L"+call.owner+";"+call.desc.substring(1),false));
                    ClassWriter writer=new ClassWriter(0);
                    node.accept(writer);
                    System.out.println("[Orbit] Loading overlay toast guard installed");
                    return writer.toByteArray();
                }
            }
        }
        // libIPN encodes mouse buttons as button - 100. An unbound key (-1)
        // otherwise becomes an out-of-range GLFW mouse button (99).
        if(libIPN && name.equals("org/anti_ad/mc/common/input/GlobalInputHandler")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods)if(m.name.equals("isKeyDown") && m.desc.equals("(IJ)Z")){
                for(var op:m.instructions.toArray())if(op instanceof IincInsnNode inc && inc.incr==100){
                    for(var after=op.getNext();after!=null;after=after.getNext()){
                        if(after instanceof JumpInsnNode branch && branch.getOpcode()==IFLT){
                            InsnList guard=new InsnList();
                            guard.add(new VarInsnNode(ILOAD,inc.var));
                            guard.add(new IntInsnNode(BIPUSH,7)); // GLFW_MOUSE_BUTTON_LAST
                            guard.add(new JumpInsnNode(IF_ICMPGT,branch.label));
                            m.instructions.insert(after,guard);
                            ClassWriter writer=new ClassWriter(0);
                            node.accept(writer);
                            System.out.println("[Orbit] Validated IPN mouse range");
                            return writer.toByteArray();
                        }
                    }
                }
            }
        }
        if(steve && name.equals("net/mde/grotesquesteve/procedures/SteveResetProcedure")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods)if(m.name.equals("findEntityInWorldRange")){
                for(var op:m.instructions.toArray())if(op instanceof MethodInsnNode call &&
                        call.name.equals("m_6443_") && call.owner.equals("net/minecraft/world/level/LevelAccessor")){
                    m.instructions.set(op,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","loadedInBox",
                            "(L"+call.owner+";"+call.desc.substring(1),false));
                    ClassWriter writer=new ClassWriter(0);
                    node.accept(writer);
                    System.out.println("[Orbit] Steve reset uses loaded entities");
                    return writer.toByteArray();
                }
            }
        }
        if(customize && name.equals("com/aurafarm/mod/phone/PhoneScreen"))
            return phoneButtons(name,data);
        if(customize && litho && name.equals("dev/worldgen/lithostitched/worldgen/structure/AlternateJigsawGenerator$StructurePoolGenerator"))
            return villagePools(name,data);
        if(party && (name.equals(STORY+"Story") || name.equals(STORY+"Eventos"))
          || customize && emf && name.equals("traben/entity_model_features/config/EMFConfig")
          || name.equals("net/minecraft/client/multiplayer/ClientPacketListener"))
            return gameHooks(name,data);
        if(name.equals(TYPES) || name.equals(ITEMS) || name.equals(MCB+"ModEvents") || name.equals(MCB+"client/ClientEvents"))
            return sharedTypes(name,data);
        // JEI can request cell tooltips before Forge fires the common config event.
        // Start with the mod's own default. The normal config callback replaces it.
        if(flux && name.equals("com/glodblock/github/appflux/config/AFConfig")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods)if(m.name.equals("<clinit>")){
                InsnList init=new InsnList();
                init.add(new LdcInsnNode(4194304));
                init.add(new FieldInsnNode(PUTSTATIC,name,"fluxPerByte","I"));
                m.instructions.insert(init);
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            return out.toByteArray();
        }
        if(customize && party && name.equals("com/manolitodev/senorbestia/client/Hud")){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods){
                if(m.name.equals("render")){
                    InsnList reset=new InsnList();
                    reset.add(new InsnNode(FCONST_0));
                    reset.add(new InsnNode(FCONST_0));
                    reset.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","measureRightHud","(FF)V",false));
                    m.instructions.insert(reset);
                }
                if(!m.name.equals("dineroTarjeta") || !m.desc.endsWith(";IFJFF)V"))continue;
                // Both mission branches pass the next available Y in slot 5.
                // The cash card returns early when hidden, otherwise stores its height in slot 11.
                InsnList top=new InsnList();
                top.add(new VarInsnNode(FLOAD,5));
                top.add(new InsnNode(FCONST_0));
                top.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","measureRightHud","(FF)V",false));
                m.instructions.insert(top);
                for(AbstractInsnNode n:m.instructions.toArray()){
                    if(n instanceof VarInsnNode v && v.var==11 && v.getOpcode()==FSTORE){
                        InsnList bottom=new InsnList();
                        bottom.add(new VarInsnNode(FLOAD,5));
                        bottom.add(new VarInsnNode(FLOAD,11));
                        bottom.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","measureRightHud","(FF)V",false));
                        m.instructions.insert(n,bottom);
                    }
                }
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            node.accept(out);
            return out.toByteArray();
        }
        if(customize && (name.equals("com/aurafarm/mod/client/HudLayout$Frame") || name.equals("com/aurafarm/mod/client/Hud"))){
            ClassNode node=new ClassNode();
            new ClassReader(data).accept(node,0);
            for(MethodNode m:node.methods){
                InsnList code=m.instructions;
                for(AbstractInsnNode n:code.toArray()){
                    if(m.name.equals("<init>") && n instanceof FieldInsnNode field && field.getOpcode()==PUTFIELD
                        && (field.name.equals("rightY") || field.name.equals("leftY")))
                        if(field.name.equals("rightY"))code.set(n.getPrevious(),new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","rightHudTop","()I",false));
                        else{
                            code.insertBefore(n,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","minimapOffset","()I",false));
                            code.insertBefore(n,new InsnNode(IADD));
                        }
                    if(!m.name.equals("core"))continue;
                    if(n instanceof VarInsnNode v && v.var==1 && v.getOpcode()==ASTORE){
                        InsnList begin=new InsnList();
                        pose(begin,"m_85836_");
                        pose(begin,"m_252880_");
                        code.insert(n,begin);
                    }
                    if(n instanceof MethodInsnNode call && call.name.equals("leftFrom")){
                        code.insertBefore(n,new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","minimapOffset","()I",false));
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
                if(login && n instanceof MethodInsnNode hint && hint.owner.equals("net/minecraft/world/entity/player/Player")
                        && hint.name.equals("m_5661_") && hint.desc.equals("(Lnet/minecraft/network/chat/Component;Z)V")){
                    // Only the startup action bar in GrotesqueMessageProcedure. Keep both key handlers.
                    m.instructions.insertBefore(n,new InsnNode(POP2));
                    m.instructions.set(n,new InsnNode(POP));
                    hooks++;
                    changed=true;
                }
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
        if(silentPrompt && ("net/minecraft/client/sounds/SoundEngine".equals(name)
                || "net/minecraft/client/sounds/MusicManager".equals(name))){
            ClassNode audio=new ClassNode();
            new ClassReader(data).accept(audio,0);
            for(MethodNode m:audio.methods){
                if(m.name.equals("m_235257_") && m.desc.equals("(FLnet/minecraft/sounds/SoundSource;)F")){
                    for(AbstractInsnNode op:m.instructions.toArray())if(op.getOpcode()==FRETURN){
                        m.instructions.insertBefore(op,new VarInsnNode(ALOAD,2));
                        m.instructions.insertBefore(op,new MethodInsnNode(INVOKESTATIC,"orbit/MenuLoop","music",m.desc,false));
                    }
                }else if(m.name.equals("m_120183_") && m.desc.equals("()V")){
                    m.instructions.insert(new MethodInsnNode(INVOKESTATIC,"orbit/MenuLoop","tick","()V",false));
                }else continue;
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                audio.accept(out);
                return out.toByteArray();
            }
        }
        if(silentPrompt && "net/minecraft/client/gui/screens/TitleScreen".equals(name)){
            // The opaque panorama overlay is frame 161, including its logo and credits.
            // Keep the native widget pass and input handling, without a second fade.
            ClassNode title=new ClassNode();
            new ClassReader(data).accept(title,0);
            for(MethodNode m:title.methods) if(m.name.equals("m_7856_")){
                for(AbstractInsnNode op:m.instructions.toArray()){
                    if(op.getOpcode()==IADD && op.getPrevious() instanceof IntInsnNode offset && offset.operand==48){
                        // At small GUI scales the vanilla fixed offset can run into the logo.
                        InsnList top=new InsnList();
                        screenSize(top,name,1);
                        top.add(new LdcInsnNode(35));
                        top.add(new InsnNode(IMUL));
                        top.add(new LdcInsnNode(100));
                        top.add(new InsnNode(IDIV));
                        top.add(new MethodInsnNode(INVOKESTATIC,"java/lang/Math","max","(II)I",false));
                        m.instructions.insert(op,top);
                    }
                    if(op instanceof MethodInsnNode init && init.owner.endsWith("/PlainTextButton")
                            && init.name.equals("<init>") && op.getNext() instanceof MethodInsnNode add
                            && add.name.equals("m_142416_") && add.getNext().getOpcode()==POP){
                        // Skip registration of the redundant credit link and its hitbox.
                        m.instructions.set(add,new InsnNode(POP));
                    }
                }
            }
            int logo=0,splash=0,panorama=0,fade=0,background=0,widgets=0;
            for(MethodNode m:title.methods) if(m.name.equals("m_88315_")){
                for(AbstractInsnNode op:m.instructions.toArray()){
                    if(op instanceof FieldInsnNode image && image.getOpcode()==GETSTATIC && image.name.equals("f_96718_"))
                        m.instructions.insert(op,new MethodInsnNode(INVOKESTATIC,"orbit/MenuLoop","frame","("+image.desc+")"+image.desc,false));
                    if(op instanceof FieldInsnNode field && field.getOpcode()==GETFIELD &&
                            field.name.equals("f_96714_") && field.desc.equals("Z")){
                        m.instructions.insertBefore(op,new InsnNode(POP));
                        m.instructions.set(op,new InsnNode(ICONST_0));
                        fade++;
                    }
                    if(!(op instanceof MethodInsnNode call))continue;
                    // Wither Storm redirects the same panorama draw into a TitleScreen method.
                    if(call.owner.equals(name) && call.name.endsWith("render_overridePanorama")
                            && call.desc.equals("(Lnet/minecraft/client/renderer/PanoramaRenderer;FF)V")){
                        panorama++;
                    } else switch(call.owner+"."+call.name+call.desc){
                        case "net/minecraft/client/gui/components/LogoRenderer.m_280037_(Lnet/minecraft/client/gui/GuiGraphics;IF)V" -> logo++;
                        case "net/minecraft/client/gui/components/SplashRenderer.m_280672_(Lnet/minecraft/client/gui/GuiGraphics;ILnet/minecraft/client/gui/Font;I)V" -> splash++;
                        case "net/minecraft/client/renderer/PanoramaRenderer.m_110003_(FF)V" -> panorama++;
                        case "net/minecraftforge/internal/BrandingControl.forEachLine(ZZLjava/util/function/BiConsumer;)V",
                             "net/minecraftforge/internal/BrandingControl.forEachAboveCopyrightLine(Ljava/util/function/BiConsumer;)V" -> {}
                        default -> {
                            if(call.name.equals("m_280411_")){cover(m,call,name);background++;}
                            if(call.owner.equals("net/minecraft/client/gui/screens/Screen") && call.name.equals("m_88315_"))widgets++;
                            continue;
                        }
                    }
                    for(Type arg:Type.getArgumentTypes(call.desc))
                        m.instructions.insertBefore(op,new InsnNode(arg.getSize()==2?POP2:POP));
                    if(call.getOpcode()==INVOKESTATIC)m.instructions.remove(op);
                    else m.instructions.set(op,new InsnNode(POP));
                }
            }
            System.out.println("[Orbit] Title hooks "+logo+" "+splash+" "+panorama+" "+fade+" "+background+" "+widgets);
            if(logo!=1 || splash!=1 || panorama!=1 || fade!=4 || background!=1 || widgets!=1)return null;
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            title.accept(out);
            System.out.println("[Orbit] Intro title backdrop: single logo, native widgets");
            return out.toByteArray();
        }
        if(silentPrompt && "ru/lovashik0/videointro/VideoIntroScreen".equals(name)){
            ClassNode intro=new ClassNode();
            new ClassReader(data).accept(intro,0);
            // A fast startup can finish before the first vanilla track. The player otherwise
            // only restarts music it previously stopped, leaving the menu silent at random.
            for(MethodNode m:intro.methods) if(m.name.equals("m_7861_"))
                for(AbstractInsnNode op:m.instructions.toArray())
                    if(op instanceof FieldInsnNode flag && flag.getOpcode()==GETFIELD
                            && flag.name.equals("vanillaMusicSuppressed")){
                        m.instructions.insertBefore(op,new InsnNode(POP));
                        m.instructions.set(op,new InsnNode(ICONST_1));
                    }
            // The player starts the menu track before TitleScreen draws its first frame.
            for(MethodNode m:intro.methods)
                for(AbstractInsnNode op:m.instructions.toArray())
                    if(op instanceof MethodInsnNode call && call.owner.equals("net/minecraft/client/sounds/MusicManager")
                            && call.name.equals("m_120184_"))
                        m.instructions.insertBefore(op,new MethodInsnNode(INVOKESTATIC,"orbit/MenuLoop","beginFade","()V",false));
            for(MethodNode m:intro.methods) if(m.name.equals("drawVideo"))
                for(AbstractInsnNode op:m.instructions.toArray())
                    if(op instanceof MethodInsnNode call && call.name.equals("m_280411_"))cover(m,call,name);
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
        if(customize && "com/aurafarm/mod/edit/client/EditClient".equals(name)){
            ClassNode client=new ClassNode();
            new ClassReader(data).accept(client,0);
            for(MethodNode m:client.methods){
                if(m.name.equals("start") && m.desc.equals("(Lcom/aurafarm/mod/edit/Edits$Start;)V")){
                    InsnList gate=new InsnList();
                    LabelNode play=new LabelNode();
                    gate.add(new VarInsnNode(ALOAD,0));
                    gate.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","queueEdit",
                            "(Lcom/aurafarm/mod/edit/Edits$Start;)Z",false));
                    gate.add(new JumpInsnNode(IFEQ,play));
                    gate.add(new InsnNode(RETURN));
                    gate.add(play);
                    gate.add(new FrameNode(F_SAME,0,null,0,null));
                    m.instructions.insert(gate);
                }
                if(m.name.equals("cut") && m.desc.equals("(Z)V"))
                    m.instructions.insert(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","cancelEdits","()V",false));
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            client.accept(out);
            return out.toByteArray();
        }
        // Aura's edit runs after Camera.setup. Use its no-frame branch while a
        // spell controls the camera, retaining the reset at the start of angles.
        if(customize && "com/aurafarm/mod/edit/client/EditCamera".equals(name)){
            ClassNode camera=new ClassNode();
            new ClassReader(data).accept(camera,0);
            int changes=0;
            for(MethodNode m:camera.methods)if(m.name.equals("angles") || m.name.equals("fov")){
                for(var op:m.instructions.toArray())if(op instanceof JumpInsnNode skip && op.getOpcode()==IFNULL){
                    InsnList guard=new InsnList();
                    guard.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","sceneBusy","()Z",false));
                    guard.add(new JumpInsnNode(IFNE,skip.label));
                    m.instructions.insert(op,guard);
                    changes++;
                    break;
                }
            }
            if(changes==2){
                ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                camera.accept(out);
                System.out.println("[Orbit] Spell camera priority installed");
                return out.toByteArray();
            }
        }
        if(customize && limbFrames && "com/aurafarm/mod/drip/client/Wear".equals(name)){
            // Skip only HEAD mesh parts, using the original loop continuation.
            // Leave the vanilla helmet overlay and every other bone alone.
            ClassNode wear=new ClassNode();
            new ClassReader(data).accept(wear,0);
            for(MethodNode m:wear.methods)if(m.name.equals("draw")){
                LabelNode next=null;
                for(var op:m.instructions.toArray())if(op instanceof LabelNode label){
                    var real=op.getNext();
                    while(real!=null && real.getOpcode()<0)real=real.getNext();
                    if(real instanceof IincInsnNode inc && inc.var==24 && inc.incr==1)next=label;
                }
                if(next==null)continue;
                for(var op:m.instructions.toArray())if(op instanceof VarInsnNode store &&
                        store.getOpcode()==ASTORE && store.var==25 && op.getPrevious().getOpcode()==AALOAD){
                    InsnList guard=new InsnList();
                    guard.add(new VarInsnNode(ALOAD,4));
                    guard.add(new VarInsnNode(ALOAD,25));
                    guard.add(new FieldInsnNode(GETFIELD,"com/aurafarm/mod/drip/client/WearMesh$Part",
                            "bone","Lcom/aurafarm/mod/drip/client/WearMesh$Bone;"));
                    guard.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","hideOwnGear",
                            "(Lnet/minecraft/world/entity/Entity;Ljava/lang/Object;)Z",false));
                    guard.add(new JumpInsnNode(IFNE,next));
                    m.instructions.insert(op,guard);
                    ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
                    wear.accept(out);
                    System.out.println("[Orbit] Aura wear frame guard installed");
                    return out.toByteArray();
                }
            }
        }
        if(customize && "com/aurafarm/mod/skin/client/HeadLayer".equals(name)){
            ClassNode layer=new ClassNode();
            new ClassReader(data).accept(layer,0);
            for(MethodNode method:layer.methods)if(method.name.equals("render"))
                for(AbstractInsnNode op:method.instructions.toArray())
                    if(op instanceof MethodInsnNode call && call.name.equals("seen") && call.desc.endsWith("Lorg/joml/Matrix4f;)V")){
                        if(limbFrames){
                            LabelNode draw=new LabelNode();
                            InsnList guard=new InsnList();
                            guard.add(new VarInsnNode(ALOAD,4));
                            guard.add(new VarInsnNode(ALOAD,0));
                            guard.add(new FieldInsnNode(GETFIELD,name,"portrait","Z"));
                            guard.add(new MethodInsnNode(INVOKESTATIC,"orbit/OrbitData","hideOwnHead",
                                    "(Lnet/minecraft/world/entity/Entity;Z)Z",false));
                            guard.add(new JumpInsnNode(IFEQ,draw));
                            guard.add(new InsnNode(RETURN));
                            guard.add(draw);
                            guard.add(new FrameNode(F_SAME,0,null,0,null));
                            method.instructions.insert(guard);
                        }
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
            // Read the frame only. Keep every native pose, stride and reaction calculation.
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
            }
            ClassWriter out=new ClassWriter(ClassWriter.COMPUTE_MAXS);
            view.accept(out);
            System.out.println("[Orbit] Aura Farm portrait frame captured");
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
            code.add(new LdcInsnNode("com[.]moderncontentbackport[.]mixin[.]((MobCopper|ZombieSpear|ZombifiedPiglinSpear|PiglinSpear)Equipment|HuskCaravan|DrownedNautilusJockey|ZombieHorse|SquidBaby|SquidRendererBaby|GlowSquidRendererBaby)Mixin"));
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
