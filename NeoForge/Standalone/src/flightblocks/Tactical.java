package flightblocks;

import static flightblocks.Avionics.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.*;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

final class Tactical {
    static boolean follow,north,analog,night,quiet;
    static int range=512;
    static final int[][] layouts=new int[14][4];
    static int[] pages(Jet jet){
        var player=Minecraft.getInstance().player;
        return layouts[jet.variant*2+(player!=null&&player.getVehicle()==jet&&jet.getFirstPassenger()!=player?1:0)];
    }
    private static Jet mount;
    static boolean armed;
    private static int cameraSide=1;
    private static int previousLock=-1,alarm,shot=-1;
    private static Engine engine;
    private static final Map<Integer,KeyMapping> bindings=new LinkedHashMap<>();
    static void register(RegisterKeyMappingsEvent e){
        int[] codes={74,80,89,82,86,77,75,72,73,85,78,79,91,93,92};
        String[] names={"Карта","Координаты","Подвеска","Захват","Пуск","ЛТЦ","Крыло Су-33","Ангар",
            "Приборы","Дальность","Север","Настройки","Консоль","Подвески","Камера ракеты"};
        for(int i=0;i<codes.length;i++){
            var k=new KeyMapping("Flight Blocks • "+names[i],codes[i],"key.categories.movement");
            bindings.put(codes[i],k);e.register(k);
        }
    }
    static void order(int action){send(action,0,0,0);}
    static void send(int action,int a,int b,int c){
        PacketDistributor.sendToServer(new Order(action,a,b,c));
    }
    static void track(Jet j){
        if(follow||armed){follow=armed=false;return;}
        shot=j.systems.lastShot;
        follow=shot>=0&&Missile.tracked(j.level().getEntity(shot));
        if(!follow)armed=true;
        else cameraSide=(j.systems.ammo[0]&1)==1?-1:1;
    }
    static boolean obstructs(Jet j){
        var m=j.level().getEntity(shot);
        if(!follow||j!=mount||!Missile.tracked(m))return false;
        if(Missile.store(m)==Weapon.STORM)return false;
        return j.distanceToSqr(m)<14*14;
    }
    static Client.View camera(Jet j,float t){
        var m=j.level().getEntity(shot);
        if(!follow||!Missile.tracked(m)||!m.isAlive())return null;
        float yaw=Mth.rotLerp(t,m.yRotO,m.getYRot()),pitch=Mth.lerp(t,m.xRotO,m.getXRot())+10;
        if(Missile.store(m)==Weapon.STORM){
            float blend=Mth.clamp(StoreRenderer.age(m,t)/45,0,1);
            yaw+=cameraSide*65*(1-blend*blend*(3-2*blend));
        }
        else yaw+=32;
        Vec3 pos=m.getPosition(t).subtract(Vec3.directionFromRotation(pitch,yaw).scale(Missile.store(m)==Weapon.STORM?8:6));
        return new Client.View(pos,yaw,pitch,0);
    }
    static void tick(Minecraft mc,Jet j){
        FlightTerrain.tick(mc,j);
        if(mount!=j){
            mount=j;follow=armed=false;previousLock=-1;alarm=0;shot=-1;
        }
        if(j!=null){
            if(armed&&j.systems.lastShot!=shot&&Missile.tracked(j.level().getEntity(j.systems.lastShot))){
                shot=j.systems.lastShot;armed=false;follow=true;
                cameraSide=(j.systems.ammo[0]&1)==1?-1:1;
            }
            if(follow&&camera(j,1)==null){
                follow=false;
                if(j.systems.contacts.stream().anyMatch(e->e.id()==shot&&e.own()))
                    mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("Камера вне обзора • J для карты"),true);
            }
            audio(mc,j);
        }
        for(var entry:bindings.entrySet()){
            while(entry.getValue().consumeClick()){
                if(mc.screen!=null||mc.player==null)continue;
                if(entry.getKey()==72){mc.setScreen(new Hangar(j,false));continue;}
                if(j==null)continue;
                int key=entry.getKey();
                switch(key){
                    case 74,80 -> {
                        if(follow){follow=false;break;}
                        mc.setScreen(new FlightMap(j,key==80?1:0));
                    }
                    case 79 -> mc.setScreen(new FlightMap(j,3));
                    case 91 -> mc.setScreen(new FlightMap(j,4));
                    case 93 -> mc.setScreen(new Hangar(j,true));
                    case 89 -> order(CYCLE);
                    case 82 -> order(AUTO);
                    case 86 -> {if(!follow)order(FIRE);}
                    case 77 -> order(FLARE);
                    case 75 -> order(FOLD);
                    case 73 -> analog=!analog;
                    case 85 -> range=range==1024?128:range*2;
                    case 78 -> north=!north;
                    case 92 -> track(j);
                }
            }
        }
    }
    private static String series(Jet j){return j.variant<2?"mig_29":j.variant<4?"su_24m":"su_33";}
    private static void cue(Minecraft mc,String id){
        if(!quiet)mc.getSoundManager().play(SimpleSoundInstance.forUI(FlightBlocks.AUDIO.get(id).get(),1,.55f));
    }
    static void audio(Minecraft mc,Jet j){
        var s=j.systems;
        if(j.power>.01f&&(engine==null||engine.isStopped()||engine.jet!=j)){
            engine=new Engine(j);mc.getSoundManager().play(engine);
            cue(mc,series(j)+"_start");
        }
        if(previousLock!=s.locked&&s.locked>=0)cue(mc,"su_33_lock");
        previousLock=s.locked;
        if(alarm>0){alarm--;return;}
        if(s.incoming>0)cue(mc,"su_33_incoming");
        else if(s.hot()||s.fuel<10)cue(mc,series(j)+"_chime");
        else if(j.flightVelocity().y<-.5&&!j.onGround()&&j.level().hasChunkAt(j.blockPosition())){
            int height=j.getBlockY()-j.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,j.getBlockX(),j.getBlockZ());
            if(height>=36)return;
            cue(mc,series(j)+(height<16?"_pull_up":j.gear<.1?"_too_low_gear":"_sink_rate"));
        }else return;
        alarm=50;
    }
    static final class Engine extends AbstractTickableSoundInstance{
        final Jet jet;
        Engine(Jet j){
            super(FlightBlocks.AUDIO.get(series(j)+"_engine").get(),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            jet=j;looping=true;relative=true;attenuation=SoundInstance.Attenuation.NONE;tick();
        }
        public void tick(){
            if(jet!=mount||!jet.isAlive()||jet.power<=.01f){stop();return;}
            volume=follow?.025f:.08f+.23f*jet.power;pitch=.72f+.47f*jet.power;
        }
    }
    static String pos(BlockPos p){return p==null?"—":p.getX()+" "+p.getY()+" "+p.getZ();}
    static boolean hud(GuiGraphics g,Jet j){
        var mc=Minecraft.getInstance();
        var font=mc.font;
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2,y=h/2,mint=0xff91f9db,orange=0xffffbf63,red=0xffff6760;
        var s=j.systems;
        var m=j.level().getEntity(shot);
        if(follow&&Missile.tracked(m)){
            g.drawCenteredString(font,Missile.store(m).label+"  •  Y "+m.getBlockY()+"  [\\]",x,12,mint);
            return true;
        }
        if(mc.screen instanceof FlightMap||mc.screen instanceof Hangar)return true;
        if(armed)g.drawCenteredString(font,"КАМЕРА • ОЖИДАНИЕ",x,50,mint);
        int strain=(s.stress>>8)&255;
        if(s.blackout()||strain>30)g.fill(0,0,w,h,(s.blackout()?255:(strain-30)*3)<<24);
        if(s.blackout())return true;
        if(s.hitFlash>0)g.fill(0,0,w,h,s.hitFlash*4<<24|0x900000);
        g.fill(7,66,118,89,0x8610202b);g.fill(7,66,9,89,mint);
        g.drawString(font,"FUEL "+Math.round(s.fuel)+"%   "+s.heat()+"°",14,67,s.hot()||s.fuel<15?orange:mint);
        int color=s.hull<35?red:s.hull<80?orange:mint;
        g.drawString(font,"HP "+Math.round(s.hull)+"%   ЛТЦ "+s.flares,14,78,color);
        float heading=Mth.positiveModulo(j.getYRot()+180,360f);
        if(w>=418){
            int left=124;
            DamageState.diagram((a,b,c,d,shade)->g.fill(left+a,7+b,left+a+c,7+b+d,shade),s.hull/100,0);
            for(int part=0;part<3;part++){
                int a=left+(part==0?4:part==1?24:13);
                int b=part==2?34:23;
                g.fill(a,b,a+7,b+2,DamageState.tint(s.health(part)/100f));
            }
            for(int d=(int)heading-22;d<=heading+22;d++)if(d%5==0){
                int px=x+Math.round((d-heading)*2.5f);
                if(Math.abs(px-x)<16)continue;
                g.fill(px,8,px+1,d%10==0?14:11,mint);
                if(d%10==0)g.drawCenteredString(font,""+Math.floorMod(d,360),px,16,mint);
            }
            g.fill(x-13,6,x+14,18,0xb011242e);g.drawCenteredString(font,""+(Math.round(heading)%360),x,8,-1);
        }
        String warning=s.incoming>0?"РАКЕТА  [M]":s.hot()?"ПЕРЕГРЕВ":s.fuel<10?"ТОПЛИВО":"";
        if(!warning.isEmpty())g.drawCenteredString(font,warning,x,29,red);
        for(int i=0;i<s.slots.length;i++){
            Weapon weapon=s.slots[i];
            int top=7+i*18;
            g.fill(w-122,top,w-6,top+17,i==s.selected?0xd31b3544:0x74091219);
            if(i==s.selected)g.fill(w-122,top,w-120,top+17,mint);
            g.blit(FlightBlocks.id("textures/overlay/"+weapon.id+".png"),w-118,top+3,36,10,27,6,160,39,300,64);
            g.drawString(font,weapon.label,w-78,top+5,i==s.selected?-1:0xff9aaab0);
            g.drawString(font,""+s.ammo[i],w-15,top+5,s.ammo[i]>0?mint:red);
        }
        if(s.waypoint!=null)g.drawString(font,"◆ "+pos(s.waypoint)+"  "+(int)j.position().distanceTo(s.waypoint.getCenter())+" м",9,h-31,orange);
        if(s.weapon()==Weapon.STORM)g.drawString(font,"J  "+pos(s.target),9,h-18,mint);
        else if(s.locked<0)g.drawString(font,"J Карта   R Захват",9,h-18,mint);
        else for(var e:s.contacts)if(e.id()==s.locked){
            g.drawString(font,e.label()+"  "+(int)j.position().distanceTo(new Vec3(e.x(),e.y(),e.z()))+" м",9,h-18,orange);
            double bearing=Math.toDegrees(Math.atan2(j.getX()-e.x(),e.z()-j.getZ()));
            int dx=(int)Math.clamp(Mth.wrapDegrees(bearing-j.getYRot())*2,-w*.31,w*.31);
            g.drawCenteredString(font,"▼",x+dx,72,orange);
        }
        return false;
    }
}