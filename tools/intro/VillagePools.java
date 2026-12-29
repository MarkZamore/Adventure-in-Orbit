package orbit;

import com.aurafarm.mod.village.Building;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** One instance per Lithostitched generation, never shared across worker threads. */
public final class VillagePools {
    private ResourceKey<StructureTemplatePool> street;
    public List<StructurePoolElement> offer(List<StructurePoolElement> vanilla,
            Holder<StructureTemplatePool> pool,List<?> pieces,PoolElementStructurePiece parent,int depth,int max){
        if(depth>=max || vanilla.isEmpty())return vanilla;
        var key=pool.m_203543_().orElse(null);
        if(key==null)return vanilla;
        ResourceLocation id=key.m_135782_();
        if(!Building.streets(id))return vanilla;
        street=key;
        return Building.offer(vanilla,id,pieces,parent,depth);
    }
    public ResourceKey<StructureTemplatePool> resolve(ResourceKey<StructureTemplatePool> key){
        return street!=null && Building.STREETS.equals(key.m_135782_())?street:key;
    }
}
