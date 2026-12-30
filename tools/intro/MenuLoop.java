package orbit;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;

/** One displayed frame and at most one asynchronous decode. All GPU work stays on the render thread. */
public final class MenuLoop {
    private static final ResourceLocation ID=new ResourceLocation("orbitdata","menu_loop");
    private static DynamicTexture texture;
    private static CompletableFuture<NativeImage> pending;
    private static long start,lastDraw,requested=-1;
    private static int shown;
    private static boolean failed;
    private static volatile float gain=1f;
    private static volatile long musicStart;
    private static long lastStep;
    private static boolean wrapped,reported;

    private static void decode(long index){
        requested=index;
        pending=CompletableFuture.supplyAsync(()->{
            String file="/orbit/loop/"+(index%238+1)+".jpg";
            try(var input=MenuLoop.class.getResourceAsStream(file)){
                if(input==null)throw new java.io.IOException(file);
                return NativeImage.m_85058_(input);
            }catch(Exception ex){throw new IllegalStateException(file,ex);}
        });
    }
    public static ResourceLocation frame(ResourceLocation fallback){
        if(failed)return fallback;
        long now=System.nanoTime();
        lastDraw=now;
        fade(now);
        if(start==0){start=now;decode(0);}
        long index=(now-start)/40_000_000L;
        // The first visible menu draw must already use a loop frame.
        // All later decodes overlap rendering of the previous frame.
        if(pending!=null && (texture==null || pending.isDone()) && index>=requested){
            try{
                NativeImage next=pending.join();
                pending=null;
                if(texture==null){
                    texture=new DynamicTexture(next);
                    Minecraft.m_91087_().m_91097_().m_118495_(ID,texture);
                }else{
                    texture.m_117988_(next);
                    texture.m_117985_();
                }
                if(++shown==1 || shown==2 || shown==20)System.out.println("[Orbit] Menu loop uploads="+shown+" frame="+(requested%238+1));
                if(requested>=238 && !wrapped){
                    wrapped=true;
                    System.out.println("[Orbit] Menu loop wrapped after "+shown+" uploads");
                }
                decode(Math.max(index,requested+1));
            }catch(RuntimeException ex){
                failed=true;
                System.err.println("[Orbit] Menu loop unavailable: "+ex);
                return fallback;
            }
        }
        return texture==null?fallback:ID;
    }
    public static void beginFade(){
        gain=0.001f;
        musicStart=System.nanoTime();
        System.out.println("[Orbit] Music fade started");
    }
    public static float music(float volume,SoundSource source){
        if(source!=SoundSource.MUSIC || volume<=0)return volume;
        if(musicStart!=0 && System.nanoTime()-musicStart>=3_000_000_000L){
            if(!reported){
                reported=true;
                System.out.println("[Orbit] Music mixer restored volume="+volume);
            }
            return volume;
        }
        return volume*gain;
    }
    public static void tick(){
        long now=System.nanoTime();
        if(lastDraw!=0 && now-lastDraw>2_000_000_000L && Minecraft.m_91087_().f_91073_!=null){
            if(texture!=null)Minecraft.m_91087_().m_91097_().m_118513_(ID);
            if(pending!=null)pending.thenAccept(NativeImage::close);
            texture=null;pending=null;lastDraw=start=0;
        }
        fade(now);
    }
    private static void fade(long now){
        if(musicStart==0 || (lastStep!=0 && now-lastStep<35_000_000L))return;
        lastStep=now;
        float t=Math.min(1f,Math.max(0f,(now-musicStart)/3_000_000_000f));
        gain=Math.max(0.001f,t*t*(3f-2f*t));
        Minecraft.m_91087_().m_91106_().m_120358_(SoundSource.MUSIC,gain);
        if(t>=1){
            musicStart=0;
            System.out.println("[Orbit] Music level restored; gain="+gain);
        }
    }
}
