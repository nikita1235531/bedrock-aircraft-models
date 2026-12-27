package flightblocks;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;

final class FleetSound extends AbstractTickableSoundInstance {
    private static final Map<Entity,Voice> playing=new IdentityHashMap<>();
    private final Entity source;
    private float target;

    private FleetSound(Entity e,String cue){
        super(FlightBlocks.AUDIO.get("fleet_"+cue).get(),SoundSource.NEUTRAL,RandomSource.create());
        source=e;
        looping=true;
        volume=.001f;
        x=e.getX();y=e.getY();z=e.getZ();
    }
    static void clear(){
        playing.values().forEach(Voice::close);
        playing.clear();
        StationSound.clear();
    }
    private static void one(Minecraft mc,Vec3 at,String key,float gain){
        mc.level.playLocalSound(at.x,at.y,at.z,FlightBlocks.AUDIO.get("fleet_"+key).get(),
            SoundSource.NEUTRAL,gain,1,false);
    }
    static void impact(Minecraft mc,FlightLink.Burst burst){
        var at=burst.center();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        double distance=at.distanceTo(eye);
        if(distance>72)return;
        String suffix=FleetAudio.range(distance);
        one(mc,at,(burst.air()?"intercept":burst.power()>=4?"heavy":"burst")+suffix,.58f);
        if(!burst.air())one(mc,at,"debris"+suffix,.26f);
        var pos=BlockPos.containing(eye);
        var level=mc.level;
        String room=!level.canSeeSky(pos)?"inside":"open";
        if(room.equals("open")){
            for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                var block=level.getBlockState(pos.relative(dir,4));
                if(block.is(net.minecraft.tags.BlockTags.LEAVES)||block.is(net.minecraft.tags.BlockTags.LOGS)){
                    room="forest";break;
                }
                if(block.isSolid())room="urban";
            }
        }
        one(mc,at,room,.19f);
    }

    private static class Voice {
        final Entity e;
        final boolean projectile;
        final String profile;
        final Map<String,FleetSound> layers=new HashMap<>();
        boolean passed;
        double previous=Double.MAX_VALUE;
        float speed;

        Voice(Entity source){
            e=source;
            projectile=e instanceof Missile||e instanceof VehicleRound||e instanceof Kab500;
            profile=projectile?e instanceof VehicleRound?"shell":e instanceof Missile m&&m.weapon.cruise()?"cruise":"rocket":FleetAudio.profile(e);
        }
        void close(){layers.values().forEach(FleetSound::stop);}
        void layer(Minecraft mc,String key,float volume,float pitch){
            if(volume<=.003f)return;
            var s=layers.computeIfAbsent(key,k->{
                var instance=new FleetSound(e,k);
                mc.getSoundManager().play(instance);
                return instance;
            });
            s.target=volume;
            s.pitch+=(pitch-s.pitch)*.14f;
        }
        void update(Minecraft mc,double d){
            layers.values().removeIf(s->s.isStopped()||!mc.getSoundManager().isActive(s));
            layers.values().forEach(s->s.target=0);
            if(projectile){
                if(!passed&&previous<d&&previous<17){
                    passed=true;
                    one(mc,e.position(),e instanceof Kab500?"whistle":profile.equals("cruise")?"approach":"flyby",.5f);
                }
                layer(mc,profile,.27f,d<previous?1.06f:.88f);
                previous=d;
                return;
            }
            boolean inside=(mc.player.getVehicle()==e&&mc.options.getCameraType().isFirstPerson())
                ||PilotView.isViewing(e.getId())&&!PilotView.thirdPerson();
            float far=(float)Math.clamp((d-11)/21,0,1);
            double move=e.position().distanceTo(new Vec3(e.xo,e.yo,e.zo));
            speed+=.16f*((float)Math.min(1,move*(e instanceof Vehicle v&&!v.rotor()?4:1.55))-speed);
            float gain=inside?.31f:.54f;
            float near=(1-far)*gain;
            layer(mc,profile+"_idle",near*(1-speed)*.68f,.95f+speed*.16f);
            layer(mc,profile+"_drive",near*speed,.86f+speed*.26f);
            layer(mc,FleetAudio.state(profile,"far"),far*gain*(.56f+.44f*speed),.9f+speed*.16f);
            String ground=profile.equals("truck")||profile.equals("field")?"wheel":"track";
            layer(mc,e instanceof Vehicle v&&!v.rotor()?ground:"air",speed*near*.44f,.67f+speed*.51f);
        }
    }
    static void update(Minecraft mc){
        if(mc.level==null||mc.player==null){clear();return;}
        if(mc.isPaused())return;
        StationSound.maintain(mc);
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        playing.entrySet().removeIf(pair->{
            var e=pair.getKey();
            if(e.level()==mc.level&&e.isAlive()&&e.position().distanceToSqr(eye)<52*52&&active(e))return false;
            pair.getValue().close();
            return true;
        });
        if(mc.player.tickCount%3==0)for(var e:mc.level.entitiesForRendering()){
            if(playing.size()>=16)break;
            if(active(e)&&e.isAlive()&&!e.isSilent()&&e.position().distanceToSqr(eye)<48*48)
                playing.computeIfAbsent(e,Voice::new);
        }
        playing.forEach((e,voice)->voice.update(mc,e.position().distanceTo(eye)));
    }
    private static boolean active(Entity e){
        return e instanceof Drone d?d.running():e instanceof Vehicle v?v.isVehicle()||v.armed():
            e instanceof VehicleRound||e instanceof Missile||e instanceof Kab500;
    }
    @Override public void tick(){
        if(source.isRemoved()){stop();return;}
        x=source.getX();y=source.getY();z=source.getZ();
        volume+=(target-volume)*.19f;
        if(target==0&&volume<.001f)stop();
    }
}