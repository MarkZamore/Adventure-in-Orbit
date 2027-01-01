package orbit;

import com.aurafarm.mod.looks.client.BodyMesh;
import com.aurafarm.mod.looks.client.BodyShape;
import com.aurafarm.mod.looks.client.BodyShape.Part;
import com.aurafarm.mod.skin.client.HeadShape;
import com.aurafarm.mod.skin.client.SkinClient;
import com.fartypoopy.sexmod.client.PlayerSkin;
import com.fartypoopy.sexmod.entity.CompanionEntity;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

/** Fit the live player's meshes into the bind pose. Never edit shared bones or animation tracks. */
public final class SceneBody {
    // Called by FaceView and its own HeadLayer on the render thread.
    private static float portraitY;
    public static void frame(int top,int height){portraitY=top+height*0.725f;}
    public static void align(org.joml.Matrix4f transform,boolean portrait){
        if(portrait && portraitY>0)transform.m31(portraitY);
    }
    private static AbstractClientPlayer player(UUID id) {
        var level=Minecraft.m_91087_().f_91073_;
        return id!=null && level!=null && level.m_46003_(id) instanceof AbstractClientPlayer p ? p : null;
    }
    public static PlayerSkin skin(UUID id,PlayerSkin original){
        var p=player(id);
        if(p==null)return original;
        var texture=SkinClient.texture(p);
        return texture==null?original:new PlayerSkin(texture,PlayerSkin.of(p).model());
    }
    private static Method mesh,texture,draw;
    private static boolean failed;
    private static MultiBufferSource.BufferSource heads;
    private static boolean head(AbstractClientPlayer p,PoseStack pose,int light,int overlay,float alpha){
        pose.m_85836_();
        try{
            pose.m_252880_(0,22f/16,-1);
            pose.m_85841_(-1,-1,1);
            return drawHead(HeadShape.of(p),pose,light,overlay,alpha);
        }finally{pose.m_85849_();}
    }
    public static boolean drawHead(HeadShape shape,PoseStack pose,int light,int overlay,float alpha){
        if(shape==null || failed)return false;
        pose.m_85836_();
        try{
            if(draw==null){
                mesh=HeadShape.class.getDeclaredMethod("mesh");
                texture=HeadShape.class.getDeclaredMethod("texture");
                draw=mesh.getReturnType().getDeclaredMethod("draw",PoseStack.Pose.class,VertexConsumer.class,int.class,int.class,float.class);
                for(Method m:new Method[]{mesh,texture,draw})m.setAccessible(true);
                heads=MultiBufferSource.m_109898_(new BufferBuilder(65536));
            }
            Object geometry=mesh.invoke(shape);
            ResourceLocation tex=(ResourceLocation)texture.invoke(shape);
            if(geometry==null || tex==null)return false;
            pose.m_85841_(1f/16,1f/16,1f/16);
            var type=RenderType.m_110452_(tex);
            draw.invoke(geometry,pose.m_85850_(),heads.m_6299_(type),light,overlay,alpha);
            heads.m_109911_();
            return true;
        }catch(ReflectiveOperationException | RuntimeException e){
            failed=true;
            System.err.println("[Orbit] Cannot draw Aura head: "+e);
            return false;
        }finally{pose.m_85849_();}
    }
    // Snapshot each severing separately. A respawn, new haircut or another
    // player's death should not change the head already being animated.
    private static final WeakHashMap<Entity,HeadShape> dogHeads=new WeakHashMap<>();
    private static final LinkedHashMap<Integer,HeadShape> limbHeads=new LinkedHashMap<>();
    private static boolean reportedLimbHead;
    public static void clearHeads(){
        limbHeads.clear();
        dogHeads.clear();
    }
    public static void captureLimbHead(UUID owner,int id){
        var p=player(owner);
        if(p==null)return;
        var shape=HeadShape.of(p);
        if(shape==null)return;
        limbHeads.put(id,shape);
        if(limbHeads.size()>256)limbHeads.remove(limbHeads.keySet().iterator().next());
    }
    public static List<?> limbHead(List<?> original,UUID owner,int id,PoseStack pose,int light,int overlay,boolean sleeve){
        if(!sleeve && !limbHeads.containsKey(id))captureLimbHead(owner,id);
        var shape=limbHeads.get(id);
        if(shape==null || failed)return original;
        if(!sleeve){
            if(!drawHead(shape,pose,light,overlay,1))return original;
            if(!reportedLimbHead)System.out.println("[Orbit] Limb by Limb Aura head");
            reportedLimbHead=true;
        }
        return List.of();
    }
    private static ModelPart wideRoot,slimRoot;
    private static PlayerModel<AbstractClientPlayer> wideModel,slimModel;
    private static boolean reportedDogBody,reportedDogSkull,reportedDogDuplicate;
    // CommonEvents holds the original dead player until respawn. Suppress only
    // that instance once its replacement torso is actually present on this client.
    // Entity.equals uses the numeric id, which can be reused after respawning.
    private static final ArrayList<WeakReference<AbstractClientPlayer>> replacedBodies=new ArrayList<>();
    public static boolean dogCorpse(LivingEntity entity,Class<? extends Entity> chunk){
        if(!(entity instanceof AbstractClientPlayer p) || !p.m_21224_())return false;
        for(var previous:replacedBodies)if(previous.refersTo(p))return true;
        for(var fragment:p.m_9236_().m_45976_(chunk,p.m_20191_().m_82400_(5))){
            if(fragment.f_19797_>20)continue;
            try{
                if(!Integer.valueOf(31).equals(chunk.getMethod("getMask").invoke(fragment)) ||
                   !Integer.valueOf(3).equals(chunk.getMethod("getSkin").invoke(fragment)) ||
                   !p.m_36316_().getName().equals(chunk.getMethod("getOwner").invoke(fragment)))continue;
            }catch(ReflectiveOperationException ignored){return false;}
            replacedBodies.removeIf(previous->previous.refersTo(null));
            replacedBodies.add(new WeakReference<>(p));
            if(!reportedDogDuplicate)System.out.println("[Orbit] DogSkinwalker duplicate corpse hidden");
            reportedDogDuplicate=true;
            return true;
        }
        return false;
    }
    // The mod stores the victim's profile name rather than their UUID.
    public static void dogPart(ModelPart root,PoseStack pose,VertexConsumer original,int light,int overlay,
                               float r,float g,float b,float a,int skin,int mask,String owner,
                               MultiBufferSource buffers,ModelPart slim,Entity fragment){
        var level=Minecraft.m_91087_().f_91073_;
        if(skin==3 && mask==32 && level!=null){
            var shape=dogHeads.get(fragment);
            if(shape==null)for(var p:level.m_6907_()){
                if(!p.m_36316_().getName().equals(owner))continue;
                shape=HeadShape.of(p);
                if(shape!=null)dogHeads.put(fragment,shape);
                break;
            }
            if(drawHead(shape,pose,light,overlay,a)){
                if(!reportedDogSkull)System.out.println("[Orbit] DogSkinwalker Aura head");
                reportedDogSkull=true;
                return;
            }
        }
        if(skin==3 && mask==31 && level!=null){
            for(var p:level.m_6907_()){
                if(!p.m_36316_().getName().equals(owner))continue;
                var tex=SkinClient.texture(p);
                if(tex==null)break;
                var out=buffers.m_6299_(RenderType.m_110458_(tex));
                if(!BodyMesh.of(p).plain && !p.m_5833_()){
                    // Reuse the mod's baked parts, including their positions and visibility.
                    if(root==slim && root!=slimRoot){
                        slimModel=new PlayerModel<>(root,true);
                        slimRoot=root;
                    }else if(root!=slim && root!=wideRoot){
                        wideModel=new PlayerModel<>(root,false);
                        wideRoot=root;
                    }
                    BodyMesh.skin(root==slim?slimModel:wideModel,p,pose,out,light,overlay,r,g,b,a);
                }else{
                    root.m_104306_(pose,out,light,overlay,r,g,b,a);
                }
                if(!reportedDogBody){
                    System.out.println("[Orbit] DogSkinwalker Aura body");
                    reportedDogBody=true;
                }
                return;
            }
        }
        root.m_104306_(pose,original,light,overlay,r,g,b,a);
    }
    public static boolean render(CompanionEntity owner,PoseStack pose,GeoBone bone,VertexConsumer out,
                                 int light,int overlay,float r,float g,float b,float a){
        if(owner==null || bone.getCubes().isEmpty())return false;
        String name=bone.getName();
        Part part=switch(name){
            case "Torso2" -> Part.TORSO;
            case "leftArmSteve","leftLowerArmSteve","leftArmAlex","leftLowerArmAlex" -> Part.LEFT_ARM;
            case "rightArmSteve","rightLowerArmSteve","rightArmAlex","rightLowerArmAlex" -> Part.RIGHT_ARM;
            case "LeftLeg","shinL2" -> Part.LEFT_LEG;
            case "RightLeg","shinR2" -> Part.RIGHT_LEG;
            default -> null;
        };
        if(part==null && !name.equals("Head2"))return false;
        GeoBone root=bone;
        while(root!=null && !root.getName().equals("steve"))root=root.getParent();
        if(root==null)return false;
        var p=player(owner.scenePartnerId().orElse(null));
        if(p==null || SkinClient.texture(p)==null)return false;
        return drawPart(p,part,name,pose,out,light,overlay,r,g,b,a);
    }
    private static boolean drawPart(AbstractClientPlayer p,Part part,String name,PoseStack pose,VertexConsumer out,
                                    int light,int overlay,float r,float g,float b,float a){
        if(part==null)return head(p,pose,light,overlay,a);
        var shape=BodyMesh.of(p);
        if(shape.plain)return false;
        boolean arm=name.contains("Arm"),lower=name.contains("Lower")||name.startsWith("shin");
        boolean torso=part==Part.TORSO;
        float x=torso?0:arm?(name.startsWith("left")?5:-5):(part==Part.LEFT_LEG?2:-2);
        float y=arm||torso?22:11;
        float cut=arm?6:5;
        // Aura local +Y points down. GeckoLib's X and Y are reversed in the authored bind pose.
        var point=new Vector3f();
        var normal=new Vector3f();
        var frame=pose.m_85850_();
        for(int layer=0;layer<2;layer++){
            boolean outer=layer!=0;
            float[] data=shape.mesh(part,shape.skin(part,outer),outer?0.25f:0);
            for(int j=0;j<data.length;j+=32){
                float min=Float.MAX_VALUE,max=-Float.MAX_VALUE;
                for(int k=j;k<j+32;k+=8){
                    float h=data[k+1]+(arm?2:0);
                    min=Math.min(min,h);
                    max=Math.max(max,h);
                }
                if(!torso && (lower?max<=cut:min>=cut))continue;
                for(int k=j;k<j+32;k+=8){
                    int other=k;
                    float h=data[k+1]+(arm?2:0),blend=0;
                    if(!torso && (lower?h<cut:h>cut)){
                        // Clip the quad at the joint. Preserve UV continuity on both halves.
                        for(int t:new int[]{j+(k-j+8)%32,j+(k-j+24)%32}){
                            float end=data[t+1]+(arm?2:0);
                            if(lower?end>=cut:end<=cut){other=t;blend=(cut-h)/(end-h);break;}
                        }
                        h=cut;
                    }
                    float yy=y-h*11/12;
                    if(!arm && !torso)yy=lower?6-(h-5)*6/7:11-h;
                    point.set(data[k],0,data[k+2]).lerp(normal.set(data[other],0,data[other+2]),blend);
                    point.set((-x-point.x)/16,yy/16,(point.z-16)/16);
                    frame.m_252922_().transformPosition(point);
                    normal.set(-data[k+5],-data[k+6],data[k+7]);
                    frame.m_252943_().transform(normal);
                    out.m_5954_(point.x,point.y,point.z,r,g,b,a,
                        data[k+3]+blend*(data[other+3]-data[k+3]),data[k+4]+blend*(data[other+4]-data[k+4]),
                        overlay,light,normal.x,normal.y,normal.z);
                }
            }
        }
        return true;
    }
}
