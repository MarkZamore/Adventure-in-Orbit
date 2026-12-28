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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;
import java.lang.reflect.Method;
import java.util.UUID;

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
        HeadShape shape=HeadShape.of(p);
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
            pose.m_252880_(0,22f/16,-1);
            pose.m_85841_(-1f/16,-1f/16,1f/16);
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
