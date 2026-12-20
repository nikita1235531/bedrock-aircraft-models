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

@net.neoforged.fml.common.EventBusSubscriber(modid="flightblocks",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class Tactical {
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
    static boolean mapKey(int key,int scan){return bindings.get(74).matches(key,scan);}
    private static final ViewStream stream=new ViewStream();
    private static FlightLink.ViewSample previous,latest;
    private static boolean remote;
    static void watch(Jet j,int id){
        shot=id;
        armed=false;
        cameraSide=(j.systems.ammo[0]&1)==1?-1:1;
        follow=true;
        remote=false;
        previous=latest=null;
        stream.start(id,true,j.level().getGameTime());
        PacketDistributor.sendToServer(new FlightLink.Select(id));
    }
    static void stop(){
        if(stream.active()&&Minecraft.getInstance().getConnection()!=null)
            PacketDistributor.sendToServer(new FlightLink.Select(-1));
        follow=armed=remote=false;
        stream.clear();
        previous=latest=null;
        RemoteView.clear();
    }
    static void sampleCamera(FlightLink.ViewSample frame){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mount==null||mc.level!=mount.level()||!stream.receive(frame.id(),mc.level.getGameTime()))return;
        if(frame.age()<0||frame.kind()>=Weapon.values().length){stop();return;}
        previous=latest==null||latest.pos().distanceToSqr(frame.pos())>1024?frame:latest;
        latest=frame;
        var local=mc.level.getEntity(shot);
        if(!Missile.tracked(local)||local.position().distanceToSqr(frame.pos())>256||mount.distanceToSqr(local)>96*96)
            remote=true;
    }
    public static boolean replaced(int id){return remote&&follow&&shot==id;}
    static void track(Jet j){
        if(follow||armed){stop();return;}
        shot=j.systems.lastShot;
        if(shot>=0&&(Missile.tracked(j.level().getEntity(shot))||
                j.systems.contacts.stream().anyMatch(e->e.id()==shot&&e.own())))watch(j,shot);
        else armed=true;
    }
    private static Vec3 position(float t){return previous.pos().lerp(latest.pos(),t);}
    private static float yaw(float t){return Mth.rotLerp(t,previous.yaw(),latest.yaw());}
    private static float pitch(float t){return Mth.lerp(t,previous.pitch(),latest.pitch());}
    private static float age(float t){return Mth.lerp(t,(float)previous.age(),latest.age());}
    @net.neoforged.bus.api.SubscribeEvent
    public static void drawRemote(net.neoforged.neoforge.client.event.RenderLevelStageEvent event){
        if(!remote||latest==null||event.getStage()!=net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();
        float t=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var offset=position(t).subtract(event.getCamera().getPosition());
        var stack=event.getPoseStack();
        stack.pushPose();
        try{
            stack.translate(offset.x,offset.y,offset.z);
            stack.mulPose(Jet.attitude(yaw(t),pitch(t),0));
            var buffers=mc.renderBuffers().bufferSource();
            StoreRenderer.draw(Weapon.values()[latest.kind()],age(t),stack,buffers,
                net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,BlockPos.containing(position(t))));
            buffers.endBatch();
        }finally{stack.popPose();}
    }
    static boolean obstructs(Jet j){
        var m=j.level().getEntity(shot);
        if(!follow||j!=mount||!Missile.tracked(m))return false;
        if(Missile.store(m)==Weapon.STORM)return false;
        return j.distanceToSqr(m)<14*14;
    }
    static Client.View camera(Jet j,float t){
        var m=j.level().getEntity(shot);
        if(!follow||j!=mount)return null;
        if(!remote&&(!Missile.tracked(m)||!m.isAlive())){
            if(latest==null)return null;
            remote=true;
        }
        var weapon=remote?Weapon.values()[latest.kind()]:Missile.store(m);
        float yaw=remote?yaw(t):Mth.rotLerp(t,m.yRotO,m.getYRot());
        float pitch=(remote?pitch(t):Mth.lerp(t,m.xRotO,m.getXRot()))+10;
        if(weapon==Weapon.STORM){
            float blend=Mth.clamp((remote?age(t):StoreRenderer.age(m,t))/45,0,1);
            yaw+=cameraSide*65*(1-blend*blend*(3-2*blend));
        }else yaw+=32;
        Vec3 pos=(remote?position(t):m.getPosition(t)).subtract(Vec3.directionFromRotation(pitch,yaw).scale(weapon==Weapon.STORM?8:6));
        return new Client.View(pos,yaw,pitch,0);
    }
    static void tick(Minecraft mc,Jet j){
        FlightTerrain.tick(mc,j);
        if(mount!=j){
            FlightMap.forget();
            stop();mount=j;previousLock=-1;alarm=0;shot=-1;
        }
        if(j!=null){
            if(armed&&j.systems.lastShot>=0&&j.systems.lastShot!=shot)watch(j,j.systems.lastShot);
            if(follow&&stream.lost(false,j.level().getGameTime()))stop();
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
                        if(follow){stop();break;}
                        mc.setScreen(key==80?new MapCoordinates(new FlightMap(j),j.systems.target==null?"":Tactical.pos(j.systems.target)):new FlightMap(j));
                    }
                    case 79 -> mc.setScreen(new CabinScreen(j,3));
                    case 91 -> mc.setScreen(new CabinScreen(j,4));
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
        if(follow&&latest!=null){
            var label=Weapon.values()[latest.kind()].label;
            g.drawCenteredString(font,label+"  •  Y "+Mth.floor(latest.pos().y)+"  •  "+Math.round(latest.speed())+" км/ч  •  "+Math.round(latest.distance())+" м",x,12,mint);
            return true;
        }
        if(follow&&Missile.tracked(m)){
            g.drawCenteredString(font,Missile.store(m).label+"  •  Y "+m.getBlockY()+"  [\\]",x,12,mint);
            return true;
        }
        if(mc.screen!=null)return true;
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
            for(int side=0;side<2;side++)for(int i=0;i<3;i++){
                int loss=WingDamage.lost(s.wings,side*3+i);
                if(loss>0){
                    int px=left+(side==0?10-i*4:20+i*4);
                    g.fill(px,21+i,px+4,25,loss>=100?0xff471e27:loss>=50?0xffff594c:0xffffb44d);
                }
            }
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
            g.blit(FlightBlocks.id("textures/overlay/"+weapon.id+".png"),w-118,top+2,36,13,27,5,160,56,300,64);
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