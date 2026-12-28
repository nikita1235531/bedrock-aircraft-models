package flightblocks;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/**
 * Missile audio. The listener hears each round where it was when the sound left it, with the
 * pitch shift of both motions. Close and distant recordings cross-fade with range.
 */
final class MissileSound {
    /** Blocks per tick. Real air carries sound at 340 m/s, one block is a metre. */
    static final double SPEED=17;
    private static final double RANGE=620;
    private static final int HISTORY=48;
    private static final Map<Integer,Voice> voices=new HashMap<>();
    private static Vec3 ear,earMotion=Vec3.ZERO;
    private static int crack;

    /** Classical Doppler shift. Both speeds are positive while the distance shrinks. */
    static float doppler(double source,double listener){
        double s=Math.clamp(source,-14.,14.),l=Math.clamp(listener,-14.,14.);
        return (float)Math.clamp((SPEED+l)/(SPEED-s),.5,2.);
    }
    static float near(double d){return (float)(1/(1+Math.pow(d/34,2.1)));}
    static float far(double d){
        double rise=Math.clamp((d-14)/60,0,1);
        return (float)(rise*Math.pow(Math.max(0,1-d/RANGE),1.7)*.85);
    }
    static int delay(double distance){return (int)Math.round(distance/SPEED);}

    static String motor(Weapon w){return w==Weapon.M9317?"missile_motor_heavy":w==Weapon.E57E6?"missile_motor_dart":"missile_motor";}
    static String start(Weapon w){
        return w==Weapon.M9317?"missile_ignite_heavy":w==Weapon.E57E6?"missile_ignite_dart":MotorStyle.of(w).turbojet()?"missile_spool":"missile_ignite";
    }
    /** Small motors burn higher, large ones lower. */
    static float tone(Weapon w){
        return switch(w){
            case R60 -> 1.20f; case AIM9 -> 1.12f; case AIM9X -> 1.10f; case R73 -> 1.06f;
            case MICA,MICA_EM -> 1.03f; case AIM120C -> 1f; case AIM120D -> .98f; case RAVEN -> 1.02f;
            case R77 -> .97f; case R771 -> .95f; case METEOR -> .90f; case R27,R27ET -> .92f; case R27ER -> .85f;
            case AGM65 -> 1.04f; case KH25 -> .94f; case KH29 -> .86f; case KH31 -> .80f;
            case STORM -> .95f; case SCALP -> .97f; case KH59M -> .86f; case KH69 -> 1.05f;
            default -> 1f;
        };
    }

    static void clear(){
        voices.values().forEach(Voice::close);
        voices.clear();
        ear=null;
    }

    static final class Voice {
        final Weapon weapon;
        private final Vec3[] path=new Vec3[HISTORY];
        private final int[] motor=new int[HISTORY];
        private int head=-1,filled,ended=-1;
        private boolean lit,approached,passed;
        private float clear=1,transmission=1;
        private final Map<String,Layer> layers=new HashMap<>();
        long touched;

        Voice(Weapon weapon){this.weapon=weapon;}
        void push(Vec3 pos,int phase){
            head=(head+1)%HISTORY;
            path[head]=pos;motor[head]=phase;
            filled=Math.min(HISTORY,filled+1);
        }
        private int index(int back){return Math.floorMod(head-Math.min(back,filled-1),HISTORY);}
        void close(){layers.values().forEach(Layer::cut);layers.clear();}

        /** False once the last sound has reached the listener. */
        boolean update(Minecraft mc,boolean alive){
            if(!alive)ended++;
            // Look back for the moment whose sound arrives now.
            int lag=0;
            for(int i=0;i<4;i++)lag=Math.min(HISTORY-2,delay(path[index(Math.max(0,lag-Math.max(0,ended)))].distanceTo(ear)));
            if(ended>=0&&ended>=lag+1){layers.values().forEach(l->l.target=0);return ended<lag+8;}
            int back=Math.clamp(lag-Math.max(0,ended),0,filled-1);
            Vec3 at=path[index(back)],before=path[index(back+1)];
            int phase=motor[index(back)];
            Vec3 delta=ear.subtract(at);
            double d=Math.max(.5,delta.length());
            Vec3 motion=at.subtract(before),dir=delta.scale(1/d);
            if(motion.lengthSqr()>400)motion=Vec3.ZERO;
            double closing=motion.dot(dir),listening=-earMotion.dot(dir),speed=motion.length();
            boolean external=net.neoforged.fml.ModList.get().isLoaded("doppler");
            float pitch=external?1:doppler(closing,listening);
            obstruct(mc,at,d);
            float gain=transmission*(muffled(mc)?.42f:1);
            boolean soft=MotorStyle.of(weapon).turbojet();
            if(phase>=0&&!lit){
                lit=true;
                if(phase<4){
                    float k=soft?.75f:1;
                    cue(start(weapon),at,near(d*.7)*k*gain,Math.clamp(pitch*(weapon.station()?1:tone(weapon)),.8f,1.25f),0);
                    if(!soft)cue("missile_ignite_far",at,far(d)*1.2f*gain,1,0);
                }
            }
            // Motor phase codes: before ignition -1, burning 0, coasting 1, steady jet 2.
            // A turbojet never sounds like a rocket: while the smoke of its starter lasts it is already running up.
            float burn=phase==0&&!soft?1:0,jet=soft&&phase>=0||phase==2?1:0;
            pitch*=tone(weapon);
            layer(mc,motor(weapon),at,burn*near(d)*gain,pitch);
            layer(mc,"missile_motor_far",at,burn*far(d)*gain,pitch*.98f);
            layer(mc,"missile_jet",at,jet*near(d*.9)*.85f*gain,pitch);
            layer(mc,"missile_jet_far",at,jet*far(d)*.62f*gain,pitch);
            float air=(float)Math.clamp((speed-1.5)/6,0,1);
            layer(mc,"missile_air",at,air*near(d*1.5)*(phase==1?.9f:.35f)*gain,Math.clamp(pitch*(.8f+.3f*air),.5f,2f));
            if(closing>1.5&&d<150)approached=true;
            if(approached&&!passed&&closing<=0){
                passed=true;
                if(d<48&&speed>4&&crack==0){
                    crack=6;
                    cue("missile_pass",at,(float)Math.pow(1-d/48,1.2)*gain,speed>7?1.08f:.9f,0);
                }
            }
            return true;
        }
        private void obstruct(Minecraft mc,Vec3 at,double d){
            if((head&3)==0){
                var block=net.minecraft.core.BlockPos.containing(at);
                clear=1;
                if(d>4&&d<180&&mc.level.hasChunkAt(block)&&mc.level.clip(new ClipContext(ear,at,ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,mc.player)).getType()==HitResult.Type.BLOCK)clear=.45f;
            }
            transmission+=(clear-transmission)*.25f;
        }
        private void layer(Minecraft mc,String id,Vec3 at,float gain,float pitch){
            var l=layers.get(id);
            if(l!=null&&(l.isStopped()||!mc.getSoundManager().isActive(l)&&l.age>4)){layers.remove(id);l=null;}
            if(l==null){
                if(gain<.004f)return;
                l=new Layer(id,at,pitch);
                layers.put(id,l);
                mc.getSoundManager().play(l);
            }
            l.follow(at,gain,pitch);
        }
    }

    private static final class Layer extends AbstractTickableSoundInstance {
        float target;
        private float tune;
        int age;
        Layer(String id,Vec3 at,float pitch){
            super(net.minecraft.sounds.SoundEvent.createVariableRangeEvent(FlightBlocks.id(id)),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            looping=true;
            // Range is part of the mix. Keep the position for panning only.
            attenuation=Attenuation.NONE;
            volume=.001f;
            this.pitch=tune=pitch;
            x=at.x;y=at.y;z=at.z;
        }
        @Override public boolean canStartSilent(){return true;}
        void follow(Vec3 at,float gain,float pitch){x=at.x;y=at.y;z=at.z;target=gain;tune=pitch;}
        void cut(){stop();}
        @Override public void tick(){
            age++;
            volume+=(target-volume)*(target>volume?.55f:.28f);
            pitch+=(tune-pitch)*.45f;
            if(target==0&&volume<.002f)stop();
        }
    }

    private static boolean muffled(Minecraft mc){
        return mc.player!=null&&mc.player.getVehicle() instanceof Jet&&mc.options.getCameraType().isFirstPerson()&&!Tactical.follow;
    }
    private static void cue(String id,Vec3 at,float volume,float pitch,int delay){
        if(volume<.006f)return;
        var sound=new SimpleSoundInstance(FlightBlocks.id(id),SoundSource.NEUTRAL,Math.min(1,volume),pitch,
            SoundInstance.createUnseededRandom(),false,0,SoundInstance.Attenuation.NONE,at.x,at.y,at.z,false);
        var manager=Minecraft.getInstance().getSoundManager();
        if(delay>0)manager.playDelayed(sound,delay);
        else manager.play(sound);
    }

    static void feed(int id,Weapon weapon,Vec3 pos,int lit,int burn,boolean lost){
        var mc=Minecraft.getInstance();
        if(mc.level==null||weapon==Weapon.KAB500)return;
        var voice=voices.get(id);
        if(voice==null){
            if(voices.size()>=14||mc.gameRenderer.getMainCamera().getPosition().distanceTo(pos)>RANGE)return;
            voices.put(id,voice=new Voice(weapon));
        }
        long now=mc.level.getGameTime();
        if(voice.touched==now&&voice.filled>0)return;
        voice.touched=now;
        int phase=lit<0?-1:lit<burn&&!MissileProfile.of(weapon).jet()?0:MissileVisual.sustained(weapon)&&!lost?2:1;
        voice.push(pos,phase);
    }

    static void tick(Minecraft mc){
        if(mc.level==null||mc.player==null){clear();return;}
        if(mc.isPaused())return;
        Vec3 now=mc.gameRenderer.getMainCamera().getPosition();
        earMotion=ear==null||now.distanceToSqr(ear)>400?Vec3.ZERO:earMotion.lerp(now.subtract(ear),.6);
        ear=now;
        if(crack>0)crack--;
        for(Entity e:mc.level.entitiesForRendering())
            if(e instanceof Missile m&&!Tactical.replaced(m.getId()))feed(m.getId(),m.weapon,m.position(),m.lit(),m.burn(),m.lost());
        long time=mc.level.getGameTime();
        voices.values().removeIf(v->{
            if(v.filled>0&&v.update(mc,time-v.touched<=2))return false;
            v.close();
            return true;
        });
    }

    /** One salvo, heard by everyone around at the speed of sound. */
    static void flares(Vec3 at){
        var mc=Minecraft.getInstance();
        double d=at.distanceTo(mc.gameRenderer.getMainCamera().getPosition());
        if(d<220)cue("missile_flare",at,(float)Math.pow(1-d/220,1.6)*(muffled(mc)?.55f:.9f),.95f+mc.level.random.nextFloat()*.1f,delay(d));
    }
    static void blast(FlightLink.Burst b){
        var mc=Minecraft.getInstance();
        Vec3 eye=mc.gameRenderer.getMainCamera().getPosition(),at=b.center();
        double d=at.distanceTo(eye);
        if(d>MissileBlast.RANGE)return;
        int wait=delay(d);
        float power=(float)Math.clamp(b.power()/5,.35,1.25)*(muffled(mc)?.5f:1);
        boolean air=b.kind()==MissileBlast.AIR||b.kind()==MissileBlast.INTERCEPT;
        float tone=(float)Math.clamp(1.16-b.power()*.045,.78,1.12)+(mc.level.random.nextFloat()-.5f)*.07f;
        float close=(float)Math.pow(Math.max(0,1-d/110),1.3),mid=(float)(Math.clamp((d-22)/50,0,1)*Math.pow(Math.max(0,1-d/360),1.2));
        float remote=(float)(Math.clamp((d-90)/140,0,1)*Math.pow(Math.max(0,1-d/MissileBlast.RANGE),1.1));
        cue(air?"missile_burst":"missile_blast",at,close*power,tone,wait);
        cue(air?"missile_burst_far":"missile_blast_mid",at,mid*power*(air?.8f:1),tone,wait);
        cue("missile_blast_far",at,remote*power*(air?.45f:.9f),tone,wait);
        if(!air)cue("missile_debris",at,close*power*.7f,1,wait+7);
        // The rumble returns from the land once more.
        if(!air&&d<420)cue("missile_blast_far",at,.30f*(float)Math.pow(1-d/420,.8)*power,.84f,wait+14+mc.level.random.nextInt(8));
    }
}
