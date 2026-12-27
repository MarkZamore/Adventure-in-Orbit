package orbit;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

/** Once per client launch. The standard loading overlay is never replaced. */
@Mod("orbitintro")
public final class OrbitIntro {
    private long start;
    private boolean done;

    public OrbitIntro() {
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
            MinecraftForge.EVENT_BUS.addListener(this::draw);
            MinecraftForge.EVENT_BUS.addListener(this::key);
            MinecraftForge.EVENT_BUS.addListener(this::click);
        }
    }

    private boolean active(ScreenEvent event) {
        return !done && event.getScreen() instanceof TitleScreen && Minecraft.m_91087_().m_91265_() == null;
    }

    private void key(ScreenEvent.KeyPressed.Pre event) {
        if (start != 0 && active(event)) { done = true; event.setCanceled(true); }
    }

    private void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (start != 0 && active(event)) { done = true; event.setCanceled(true); }
    }

    private void draw(ScreenEvent.Render.Pre event) {
        if (!active(event)) return;
        if (start == 0) {
            start = System.nanoTime();
            System.out.println("[Orbit] Intro started after loading");
        }
        double t = (System.nanoTime()-start)*1e-9;
        if (t >= 3.8) {
            done = true;
            System.out.println("[Orbit] Intro finished");
            return;
        }
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        int w = event.getScreen().f_96543_, h = event.getScreen().f_96544_;
        g.m_280024_(0, 0, w, h, 0xff080f26, 0xff385a91);
        for (int i=1; i<=110; i++) {
            int x = Math.floorMod(i*137+i*i*41-(int)(t*(1+i%5)), Math.max(1,w));
            int y = Math.floorMod(i*31+i*i*7, Math.max(1,h));
            int a = (int)(170+75*Math.sin(i*1.3+t*2));
            g.m_280509_(x,y,x+1,y+1,(a<<24)|0xc9eaff);
        }
        int cx=w/2, cy=(int)(h*(0.30-0.015*t)), radius=Math.max(14,h/10);
        for(int y=-radius;y<=radius;y+=2) {
            int r=(int)Math.sqrt(radius*radius-y*y);
            g.m_280509_(cx-r,cy+y,cx+r,cy+y+2,y < -radius/2 ? 0xffffdfaa : y<0 ? 0xfffca475 : 0xffdb6470);
        }
        for(int i=0;i<92;i++){
            double angle = i*Math.PI/46+t*0.42;
            int x = cx+(int)(radius*1.85*Math.cos(angle));
            int y = cy+(int)(radius*(0.33*Math.sin(angle)-0.46*Math.cos(angle)));
            if(Math.sin(angle)>0 || (x-cx)*(x-cx)+(y-cy)*(y-cy)>radius*radius)
                g.m_280509_(x,y,x+2,y+1,0xfffae3bd);
        }
        for(int layer=0;layer<3;layer++){
            for(int x=0;x<w;x+=3){
                double v=(x+t*(layer+1)*5)*0.031;
                int y=(int)(h*(.76+layer*.086+.05*Math.sin(v+layer)+.022*Math.cos(v*2.8)));
                g.m_280509_(x,y,x+3,h,layer==0 ? 0xff25365e : layer==1 ? 0xff142544 : 0xff0a162c);
            }
        }
        var font = Minecraft.m_91087_().f_91062_;
        g.m_280137_(font, "A D V E N T U R E   I N   O R B I T", cx, h/2, 0xfffff3da);
        g.m_280137_(font, "Esc  ·  Пропустить", cx, h-19, 0xffabc9e4);
        int fade=(int)(255*Math.max(0,Math.max(1-t*2.7,(t-3.45)/.35)));
        if(fade>0) g.m_280509_(0,0,w,h,(fade<<24)|0x081022);
    }
}
