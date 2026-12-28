package orbit;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import world.borya.fabric.BoryaRuntime;

/** Fill an unset language only, on the authoritative server, per companion owner. */
@Mod.EventBusSubscriber(modid="orbitdata")
public final class BoryaDefaults {
    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event){
        if(event.phase!=TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.f_19797_%5!=0)return;
        var runtime=BoryaRuntime.of(player.f_8924_);
        var owned=runtime.store.owned(player.m_20148_());
        if(owned.isEmpty())return;
        String lang="ru";
        for(var cat:owned){
            String set=cat.memory.get("ui.lang");
            if(set!=null && !set.isBlank()){lang=set;break;}
        }
        boolean changed=false;
        for(var cat:owned){
            if(cat.memory.getOrDefault("ui.lang","").isBlank()){
                cat.memory.put("ui.lang",lang);
                changed=true;
            }
        }
        if(changed){
            runtime.store.dirty=true;
            runtime.send(player);
            System.out.println("[Orbit] Borya language set to "+lang);
        }
    }
}
