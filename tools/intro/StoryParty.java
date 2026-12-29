package orbit;

import com.manolitodev.senorbestia.story.Story;
import com.manolitodev.senorbestia.net.Net;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.lang.reflect.Field;
import java.util.UUID;

/** The original overworld SavedData remains the sole source of balances, phase and speaker. */
public final class StoryParty {
    private static Field field(String key){
        try{
            Field f=Story.class.getDeclaredField(key);
            f.setAccessible(true);
            return f;
        }catch(ReflectiveOperationException e){throw new IllegalStateException(key,e);}
    }
    private static final Field owner=field("jugador"),mx=field("mx"),mz=field("mz"),
        talked=field("llegoHablo"),asked=field("preguntaAbierta"),
        ate=field("comidos"),found=field("encontrados"),below=field("bajo"),segment=field("tramo");

    public static boolean participant(ServerPlayer p){
        return p!=null && !p.m_5833_() && p.m_6084_() && p.m_284548_()==p.m_284548_().m_7654_().m_129783_();
    }
    public static void select(Story story,ServerPlayer player) throws IllegalAccessException {
        if(!participant(player) || story.esJugador(player.m_20148_()))return;
        owner.set(story,player.m_20148_());
        story.m_77762_();
    }
    // Only the player who earned the dialogue may reply. HUD and money are team-wide.
    public static boolean answer(Story story,ServerPlayer p){
        return participant(p) && story.esJugador(p.m_20148_());
    }
    public static void share(ServerPlayer speaker,Object message){
        if(!(message instanceof Net.Pregunta)){
            for(ServerPlayer p:speaker.m_284548_().m_7654_().m_6846_().m_11314_())if(!p.m_5833_())Net.a(p,message);
        }else Net.a(speaker,message);
    }
    public static void contribution(Story story,ServerPlayer p,String action) throws IllegalAccessException {
        if(!participant(p))return;
        switch(action){
            case "comio" -> { if(ate.getInt(story)==100)select(story,p); }
            case "abrirCofre" -> { if(found.getInt(story)==5)select(story,p); }
            case "leyoNota","empezarNota","desperto" -> select(story,p);
        }
    }
    public static boolean canEat(Story story,ServerPlayer p) throws IllegalAccessException {
        return participant(p) && story.fase==29 && ate.getInt(story)<100;
    }
    public static boolean member(Story s,UUID id){
        return s.fase==29 || s.fase==12 || s.fase==21 || s.esJugador(id);
    }
    public static void boss(net.minecraftforge.event.entity.living.LivingDeathEvent event) throws IllegalAccessException {
        if(event.getSource().m_7639_() instanceof ServerPlayer p && participant(p)){
            Story story=Story.of(p.m_284548_());
            if(story.fase==39 && event.getEntity()==story.dinero(p.m_284548_())) select(story,p);
        }
    }
    // Called once per server tick before Story chooses its actor, never once per player.
    public static void choose(Story s,ServerLevel level) throws IllegalAccessException {
        if(s.fase==0 || s.fase==42)return;
        var id=(UUID)owner.get(s);
        ServerPlayer active=id==null?null:level.m_7654_().m_6846_().m_11259_(id);
        if(s.fase==14 || s.fase==23 || s.fase==40)return;
        if(active==null || active.m_5833_() || active.m_284548_()!=level){
            for(ServerPlayer p:level.m_6907_())if(participant(p)){
                select(s,p);
                if(asked.getBoolean(s)){
                    String question=switch(s.fase){
                        case 6 -> "Ты на меня подписан?";
                        case 27 -> "Что ты ответишь?";
                        default -> "Продашь Шарика?";
                    };
                    Net.a(p,s.fase==27?new Net.Pregunta(question,"НИЧЕГО","ЧТО ЭТО?"):new Net.Pregunta(question,"ДА","НЕТ"));
                }
                break;
            }
        }
        if(asked.getBoolean(s))return;
        if(s.fase!=2 && s.fase!=5 && s.fase!=10 && s.fase!=11 && s.fase!=18 && s.fase!=19 && s.fase!=20)return;
        if(s.fase==11 && talked.getBoolean(s))return;
        for(ServerPlayer p:level.m_6907_()){
            if(!participant(p))continue;
            boolean done=false;
            if(s.fase==10){
                done=Math.hypot(p.m_20185_()-mx.getInt(s)-0.5,p.m_20189_()-mz.getInt(s)-0.5)<=143;
            }else if(s.fase==2 || s.fase==5 || s.fase==11){
                var actor=s.bestia(level);
                done=actor!=null && actor.m_20280_(p)<(s.fase==2?81:49);
            }else{
                var m=s.mansionActual(level);
                if(m==null || !m.lista)return;
                double[] l=m.aLocal(p.m_20185_(),p.m_20189_());
                double y=p.m_20186_()-m.gy,x=l[0],z=l[1];
                if(s.fase==18){
                    done=(!below.getBoolean(s) && y< -1.2 && x> -13 && x< -6 && z> -23 && z< -13)
                        || (y<=-6 && x> -2 && x<19 && z> -61.3 && z< -57.7);
                }else if(s.fase==19 && segment.getInt(s)==1){
                    done=y< -5 && ((x<1.5 && x> -24 && Math.abs(z+75.5)<3.5)
                        || (Math.abs(x+20.5)<3.5 && z< -77 && z> -99) || (x< -18 && Math.abs(z+96.5)<4));
                }else if(s.fase==20)done=y> -2 && m.enCasa(p.m_20183_());
            }
            if(done){select(s,p);break;}
        }
    }
}
