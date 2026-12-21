package flightblocks;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import static flightblocks.Sortie.*;

/** Bound to one pilot and one plane. No world tickets or persistent bot entities. */
final class FlightMission {
    final Sortie run=new Sortie();
    private UUID pilot;
    private Jet opponent,wingLeader;
    private UUID captain;
    private int contactId(){return opponent==null?-1:opponent.getId();}
    private int delay,notice,retry;
    private static final String XP="flightblocks.sortie_xp";

    private static CompoundTag career(ServerPlayer p){
        var data=p.getPersistentData();
        if(!data.contains(Player.PERSISTED_NBT_TAG))data.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }
    void request(ServerPlayer p,int id){
        if(!p.getUUID().equals(pilot))return;
        if(id==0){stop();return;}
        if(delay>0||run.phase!=IDLE)return;
        if(id==-1&&p.getVehicle() instanceof Jet jet){
            join(p,jet);
            return;
        }
        if(!run.start(id))return;
        retry=0;
    }
    private void join(ServerPlayer pilot,Jet jet){
        double closest=512*512;
        if(pilot.getTeam()!=null)for(var candidate:pilot.serverLevel().getEntitiesOfClass(Jet.class,jet.getBoundingBox().inflate(512))){
            if(candidate==jet||!candidate.isAlive()||!(candidate.getFirstPassenger() instanceof ServerPlayer other)
                ||other.getTeam()!=pilot.getTeam())continue;
            var flight=candidate.systems.mission;
            if(flight.wingLeader!=null||!flight.run.joinable()||!other.getUUID().equals(flight.pilot))continue;
            double distance=jet.distanceToSqr(candidate);
            if(distance>closest)continue;
            if(flight.run.phase==FLYING&&jet.onGround())continue;
            closest=distance;wingLeader=candidate;captain=other.getUUID();
        }
        if(wingLeader==null){
            pilot.displayClientMessage(net.minecraft.network.chat.Component.translatable("flightblocks.ui.no_flight"),true);
            return;
        }
        run.mirror(wingLeader.systems.mission.run);
    }
    private void follow(Jet jet,ServerPlayer pilot){
        var flight=wingLeader.systems.mission;
        if(!wingLeader.isAlive()||jet.level()!=wingLeader.level()||jet.distanceToSqr(wingLeader)>1024*1024
            ||!(wingLeader.getFirstPassenger() instanceof ServerPlayer other)||!other.getUUID().equals(captain)
            ||pilot.getTeam()==null||pilot.getTeam()!=other.getTeam()||flight.wingLeader!=null
            ||flight.run.phase==IDLE||flight.run.mode!=run.mode
            ||(!flight.run.joinable()&&(jet.onGround()||jet.isInWater()))){
            run.fail();
        }else run.mirror(flight.run);
    }
    private void clearOpponent(){
        if(opponent!=null&&opponent.isAlive())opponent.discard();
        opponent=null;
    }
    private void stop(){
        clearOpponent();
        if(run.busy())delay=80;
        wingLeader=null;captain=null;notice=0;run.cancel();
    }
    void destroyed(Jet target){
        if(target!=opponent||run.phase!=FLYING)return;
        opponent=null;
        if(run.mode==BREAKAWAY)run.phase=WON;
        else run.down();
        retry=45;
    }
    void practiceHit(Jet source){
        if(source==opponent&&run.mode==BREAKAWAY)run.fail();
    }
    void tick(Jet leader){
        if(delay>0)delay--;
        if(!(leader.getFirstPassenger() instanceof ServerPlayer p)){
            if(pilot!=null){stop();pilot=null;run.xp=0;}
            return;
        }
        if(!p.getUUID().equals(pilot)){
            stop();pilot=p.getUUID();
            run.xp=Math.max(0,career(p).getInt(XP));
        }
        if(run.phase==IDLE)return;
        if(notice>0){if(--notice==0)stop();return;}
        if(wingLeader!=null)follow(leader,p);
        else advance(leader,p);
        if(run.phase==WON||run.phase==LOST){
            clearOpponent();
            if(run.settle())career(p).putInt(XP,run.xp);
            notice=100;
        }
    }
    private void advance(Jet leader,ServerPlayer p){
        if(run.phase==FLYING&&(leader.onGround()||leader.isInWater()))run.fail();
        if(run.phase==READY&&(leader.onGround()||leader.isInWater()||leader.speed()<110))return;
        if(opponent!=null&&!opponent.isAlive())run.fail();
        if(run.busy()&&opponent==null&&--retry<=0){
            int variant=run.mode==BREAKAWAY?5:run.kills==0?0:run.kills==1?4:5;
            opponent=TrainingBot.partner(p,leader,run.mode==BREAKAWAY,variant);
            if(opponent!=null)run.launch();
            else retry=40;
        }
        run.tick();
    }
    void write(CompoundTag t){
        t.putInt("sortie",run.mode);t.putInt("phase",run.phase);
        t.putInt("kills",run.kills);t.putInt("remain",run.secondsLeft);
        t.putInt("career",run.xp);t.putInt("opponent",wingLeader==null?contactId():wingLeader.systems.mission.contactId());
        t.putInt("sortieDelay",(delay+19)/20);t.putBoolean("wingman",wingLeader!=null);
    }
    int contact=-1,waitSeconds;
    boolean wingman;
    void read(CompoundTag t){
        waitSeconds=t.getInt("sortieDelay");wingman=t.getBoolean("wingman");
        run.mode=t.getInt("sortie");run.phase=t.getInt("phase");
        run.kills=t.getInt("kills");run.secondsLeft=t.getInt("remain");
        run.xp=t.getInt("career");contact=t.getInt("opponent");
    }
}
