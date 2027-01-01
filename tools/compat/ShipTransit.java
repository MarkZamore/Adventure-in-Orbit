package orbit;

import java.util.*;
import java.util.function.Consumer;
import java.lang.reflect.*;

/** Per integrated server. The agent cannot link directly against Forge's game class loader. */
public final class ShipTransit implements Consumer<Object> {
    private static final String VS="org.valkyrienskies.", MC="net.minecraft.", IP="qouteall.imm_ptl.core.";
    private ClassLoader loader;
    private Class<?> server,level,world,utils,fleet,ship,vessel,transform,vec,vector,pos,portal,entity,player,helm,box;
    private final Map<Long,Object> previous=new HashMap<>();
    private final Map<Long,String> dimensions=new HashMap<>();
    private final Map<Long,Integer> cooldown=new HashMap<>();
    private final Map<Object,Object> seating=new HashMap<>();
    private int tick;
    private boolean failed;
    private Class<?> type(String name)throws Exception{return Class.forName(name,false,loader);}
    private void bind(Object s)throws Exception{
        loader=s.getClass().getClassLoader();
        server=type(MC+"server.MinecraftServer");
        level=type(MC+"server.level.ServerLevel");
        world=type(MC+"world.level.Level");
        entity=type(MC+"world.entity.Entity");
        player=type(MC+"world.entity.player.Player");
        pos=type(MC+"core.BlockPos");
        box=type(MC+"world.phys.AABB");
        vec=type(MC+"world.phys.Vec3");
        vector=type("org.joml.Vector3dc");
        utils=type(VS+"mod.common.VSGameUtilsKt");
        fleet=type(VS+"core.internal.world.VsiServerShipWorld");
        ship=type(VS+"core.api.ships.Ship");
        vessel=type(VS+"core.api.ships.ServerShip");
        transform=type(VS+"core.api.ships.properties.ShipTransform");
        helm=type(VS+"eureka.blockentity.ShipHelmBlockEntity");
        portal=type(IP+"portal.nether_portal.NetherPortalEntity");
    }
    private double axis(Object v,int i)throws Exception{
        return vec.getField(new String[]{"f_82479_","f_82480_","f_82481_"}[i]).getDouble(v);
    }
    private Object point(double x,double y,double z)throws Exception{
        return vec.getConstructor(double.class,double.class,double.class).newInstance(x,y,z);
    }
    private Object xyz(Object v)throws Exception{
        return type("org.joml.Vector3d").getConstructor(double.class,double.class,double.class)
            .newInstance(axis(v,0),axis(v,1),axis(v,2));
    }
    private Object at(int x,int y,int z)throws Exception{
        return pos.getConstructor(int.class,int.class,int.class).newInstance(x,y,z);
    }
    private double bound(Object bounds,String method)throws Exception{
        return ((Number)bounds.getClass().getMethod(method).invoke(bounds)).doubleValue();
    }
    private Object findHelm(Object src,Object dst,Object craft)throws Exception{
        Object area=ship.getMethod("getShipAABB").invoke(craft);
        if(area==null)return null;
        int x=(int)bound(area,"minX"),y=(int)bound(area,"minY"),z=(int)bound(area,"minZ");
        int X=(int)bound(area,"maxX"),Y=(int)bound(area,"maxY"),Z=(int)bound(area,"maxZ");
        if(y<(int)level.getMethod("m_141937_").invoke(dst)||Y>=(int)level.getMethod("m_151558_").invoke(dst))return null;
        if((long)(X-x+1)*(Y-y+1)*(Z-z+1)>65536)return null;
        Method lookup=level.getMethod("m_7702_",pos);
        Object result=null;
        for(int i=x;i<=X;i++)for(int j=y;j<=Y;j++)for(int k=z;k<=Z;k++){
            Object b=at(i,j,k);
            if(helm.isInstance(lookup.invoke(src,b))){
                if(result!=null)return null;
                result=b;
            }
        }
        return result;
    }
    private void check(Object s,Object ships,Object craft,long id)throws Exception{
        String dim=(String)ship.getMethod("getChunkClaimDimension").invoke(craft);
        Object pose=ship.getMethod("getTransform").invoke(craft);
        Object v=transform.getMethod("getPositionInWorld").invoke(pose);
        Object now=point((double)vector.getMethod("x").invoke(v),(double)vector.getMethod("y").invoke(v),(double)vector.getMethod("z").invoke(v));
        Object old=previous.put(id,now);
        if(!dim.equals(dimensions.put(id,dim))||old==null||cooldown.getOrDefault(id,0)>tick)return;
        if((boolean)vessel.getMethod("isStatic").invoke(craft))return;
        double dist=(double)vec.getMethod("m_82557_",vec).invoke(now,old);
        if(dist<1e-12||dist>64)return;
        Object src=utils.getMethod("getLevelFromDimensionId",server,String.class).invoke(null,s,dim);
        Object range=box.getConstructor(vec,vec).newInstance(old,now);
        range=box.getMethod("m_82400_",double.class).invoke(range,1.);
        var nearby=(List<?>)level.getMethod("m_45976_",Class.class,box).invoke(src,portal,range);
        for(Object gate:nearby){
            Object hit=portal.getMethod("rayTrace",vec,vec).invoke(gate,old,now);
            if(hit!=null)System.out.println("[Orbit] Crossing "+id+" "+hit+" "+gate);
            if(hit==null||!(boolean)portal.getMethod("isTeleportable").invoke(gate)
                    ||portal.getField("specificPlayerId").get(gate)!=null||portal.getField("scaling").getDouble(gate)!=1.
                    ||portal.getMethod("getRotation").invoke(gate)!=null)continue;
            Object dst=portal.getMethod("getDestWorld").invoke(gate);
            if(dst==null||dst==src)continue;
            Object bounds=ship.getMethod("getWorldAABB").invoke(craft);
            Object normal=portal.getMethod("getContentDirection").invoke(gate);
            int forward=Math.abs(axis(normal,0))>.999?0:2;
            if(Math.abs(axis(normal,forward))<.999)continue;
            double[] radius=new double[3];
            for(int i=0;i<3;i++){
                String k="XYZ".substring(i,i+1);
                radius[i]=Math.max(axis(now,i)-bound(bounds,"min"+k),bound(bounds,"max"+k)-axis(now,i));
            }
            if(radius[forward]>32)continue;
            boolean fits=true;
            for(int h:new int[]{-1,1})for(int w:new int[]{-1,1}){
                Object corner=point(axis(hit,0)+(forward==2?w*radius[0]:0),axis(hit,1)+h*radius[1],axis(hit,2)+(forward==0?w*radius[2]:0));
                if(!(boolean)portal.getMethod("isPointInPortalProjection",vec).invoke(gate,corner))fits=false;
            }
            if(!fits){System.out.println("[Orbit] Portal too narrow "+bounds);continue;}
            Object exit=portal.getMethod("transformPoint",vec).invoke(gate,hit);
            double gap=radius[forward]+0.8;
            double x=axis(exit,0)+gap*axis(normal,0),y=axis(exit,1),z=axis(exit,2)+gap*axis(normal,2);
            Object target=point(x,y,z);
            Object helmPos=findHelm(src,dst,craft);
            if(helmPos==null){System.out.println("[Orbit] Helm not found or ambiguous "+id);continue;}
            Method air=level.getMethod("m_46859_",pos);
            for(int i=(int)Math.floor(x-radius[0]);i<=x+radius[0];i++)
            for(int j=(int)Math.floor(y-radius[1]);j<=y+radius[1]+1;j++)
            for(int k=(int)Math.floor(z-radius[2]);k<=z+radius[2];k++)
                if(!(boolean)air.invoke(dst,at(i,j,k))){
                    System.out.println("[Orbit] Ship exit obstructed "+at(i,j,k));return;
                }
            List<Object> riders=new ArrayList<>();
            Class<?> control=type(VS+"eureka.ship.EurekaShipControl");
            Object state=vessel.getMethod("getAttachment",Class.class).invoke(craft,control);
            Object captain=state==null?null:control.getMethod("getSeatedPlayer").invoke(state);
            for(Object p:(List<?>)level.getMethod("m_6907_").invoke(src)){
                Object mount=utils.getMethod("getShipMountedTo",entity).invoke(null,p);
                if(mount==null ? (p!=captain||entity.getMethod("m_20202_").invoke(p)==null) : !ship.getMethod("getId").invoke(mount).equals(id))continue;
                if(!(boolean)portal.getMethod("canTeleportEntity",entity).invoke(gate,p))return;
                riders.add(p);
            }
            String key=(String)utils.getMethod("getDimensionId",world).invoke(null,dst);
            Object data=type(VS+"core.impl.game.ShipTeleportDataImpl")
                .getConstructor(vector,type("org.joml.Quaterniondc"),vector,vector,String.class,Double.class,vector)
                .newInstance(xyz(target),transform.getMethod("getShipToWorldRotation").invoke(pose),
                    ship.getMethod("getVelocity").invoke(craft),ship.getMethod("getAngularVelocity").invoke(craft),key,null,null);
            for(Object p:riders)entity.getMethod("m_8127_").invoke(p);
            fleet.getMethod("teleportShip",vessel,type(VS+"core.internal.ShipTeleportData")).invoke(ships,craft,data);
            cooldown.put(id,tick+20);
            for(Object p:riders){
                type(IP+"api.PortalAPI").getMethod("teleportEntity",entity,level,vec).invoke(null,p,dst,point(x,y+1,z));
                seating.put(p,helmPos);
            }
            System.out.println("[Orbit] Ship "+id+" -> "+key+" at "+target+" helm "+helmPos+" riders "+riders.size());
            return;
        }
    }
    @Override public void accept(Object s){
        if(failed)return;
        try{
            if(loader==null){bind(s);System.out.println("[Orbit] Ship transit ready");}
            tick++;
            for(var entry:seating.entrySet()){
                Object p=entry.getKey();
                Object dst=entity.getMethod("m_9236_").invoke(p);
                Object h=level.getMethod("m_7702_",pos).invoke(dst,entry.getValue());
                boolean seated=helm.isInstance(h)&&(boolean)helm.getMethod("sit",player,boolean.class).invoke(h,p,true);
                System.out.println("[Orbit] Reboarded "+seated);
            }
            seating.clear();
            Object ships=utils.getMethod("getShipObjectWorld",server).invoke(null,s);
            if(ships==null)return;
            Set<Long> seen=new HashSet<>();
            for(Object craft:new ArrayList<>((Collection<?>)fleet.getMethod("getLoadedShips").invoke(ships))){
                long id=(long)ship.getMethod("getId").invoke(craft);
                seen.add(id);
                if(!previous.containsKey(id))System.out.println("[Orbit] Tracking vessel "+id);
                check(s,ships,craft,id);
            }
            previous.keySet().retainAll(seen);
            dimensions.keySet().retainAll(seen);
            cooldown.keySet().retainAll(seen);
        }catch(Exception|LinkageError e){
            failed=true;
            System.err.println("[Orbit] Ship transit disabled");
            e.printStackTrace();
        }
    }
}
