package orbit;

import com.aurafarm.mod.skin.Skins;
import com.aurafarm.mod.skin.Skins.Look;
import com.aurafarm.mod.skin.client.HeadShape;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.joml.Quaternionf;

/** Keep an immutable appearance on the skull profile, never on the login profile. */
public final class AuraSkulls {
    private static final String KEY="orbit_aura_v1";
    private static boolean warned;
    private static String list(Set<String> ids){return String.join(",",new TreeSet<>(ids));}
    private static Set<String> ids(String text){return text.isEmpty()?Set.of():Set.of(text.split(","));}

    public static GameProfile snapshot(Player player){
        GameProfile profile=player.m_36316_();
        Look l=Skins.look(player);
        if(l==null)return profile;
        GameProfile copy=new GameProfile(profile.getId(),profile.getName());
        copy.getProperties().putAll("textures",profile.getProperties().get("textures"));
        String text=l.face()+":"+l.tone()+":"+l.hair()+":"+l.muscles()+":"+l.cut()+":"+l.traits()+":"+
                l.naturalHair()+":"+list(l.done())+":"+list(l.botched());
        copy.getProperties().put(KEY,new Property(KEY,text));
        return copy;
    }

    private static Look saved(GameProfile profile){
        for(Property prop:profile.getProperties().get(KEY)){
            String text=prop.getValue();
            if(text==null || text.length()>512)return null;
            String[] v=text.split(":",-1);
            if(v.length!=9)return null;
            try{
                return new Look(Integer.parseInt(v[0]),Integer.parseInt(v[1]),Integer.parseInt(v[2]),
                        Integer.parseInt(v[3]),ids(v[7]),ids(v[8]),Integer.parseInt(v[4]),
                        Integer.parseInt(v[5]),Integer.parseInt(v[6]));
            }catch(IllegalArgumentException invalid){return null;}
        }
        return null;
    }

    private static GameProfile online(GameProfile profile){
        var server=ServerLifecycleHooks.getCurrentServer();
        if(server==null || !server.m_18695_() || server.m_6846_()==null)return null;
        var list=server.m_6846_();
        Player p=profile.getId()!=null ? list.m_11259_(profile.getId()) :
                profile.getName()==null ? null : list.m_11255_(profile.getName());
        if(p==null)return null;
        GameProfile result=snapshot(p);
        return result.getProperties().containsKey(KEY)?result:null;
    }

    // Preserve a saved look even if vanilla's asynchronous profile lookup would
    // replace the entire profile because an offline player has no textures.
    public static boolean resolve(GameProfile profile,Consumer<GameProfile> callback){
        if(profile==null)return false;
        GameProfile result=saved(profile)!=null ? profile : online(profile);
        if(result==null)return false;
        callback.accept(result);
        return true;
    }

    public static void decorate(CompoundTag tag){
        if(!tag.m_128425_("SkullOwner",10))return;
        var owner=tag.m_128469_("SkullOwner");
        GameProfile profile=NbtUtils.m_129228_(owner);
        if(profile==null || saved(profile)!=null)return;
        GameProfile current=online(profile);
        if(current!=null)NbtUtils.m_129230_(owner,current);
    }

    private static Look appearance(GameProfile profile){
        Look look=saved(profile);
        if(look!=null)return look;
        var level=Minecraft.m_91087_().f_91073_;
        if(level!=null)for(var player:level.m_6907_()){
            if(profile.getId()!=null ? profile.getId().equals(player.m_20148_()) :
                    player.m_36316_().getName().equalsIgnoreCase(profile.getName()))return Skins.look(player);
        }
        return null;
    }

    private static final ThreadLocal<GameProfile> pending=new ThreadLocal<>();
    private static boolean drawn;
    public static void select(SkullBlock.Type kind,GameProfile profile){
        if(kind==SkullBlock.Types.PLAYER && profile!=null)pending.set(profile);
        else pending.remove();
    }

    public static boolean draw(Direction wall,float yaw,PoseStack pose,int light){
        GameProfile profile=pending.get();
        if(profile!=null){
            pending.remove();
            pose.m_85836_();
            try{
                Look look=appearance(profile);
                if(look!=null){
                    if(wall==null)pose.m_252880_(.5f,0,.5f);
                    else pose.m_252880_(.5f-wall.m_122429_()*.25f,.25f,.5f-wall.m_122431_()*.25f);
                    pose.m_85841_(-1,-1,1);
                    pose.m_252781_(new Quaternionf().rotationY((float)Math.toRadians(yaw)));
                    if(SceneBody.drawHead(HeadShape.of(look,null),pose,light,OverlayTexture.f_118083_,1)){
                        if(!drawn){drawn=true;System.out.println("[Orbit] Aura skull drawn, snapshot="+profile.getProperties().containsKey(KEY));}
                        return true;
                    }
                }
            }catch(RuntimeException invalid){
                if(!warned){warned=true;System.err.println("[Orbit] Skull fallback "+invalid);}
            }finally{pose.m_85849_();}
        }
        return false;
    }
}
