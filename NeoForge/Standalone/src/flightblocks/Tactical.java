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
    static final int[][] layouts=new int[FlightBlocks.IDS.length*2][4];
    static { layouts[FlightBlocks.RAFALE*2]=new int[]{7,1,5,0}; };
    static void resetPages(Jet jet){
        System.arraycopy(jet.variant==FlightBlocks.RAFALE?new int[]{7,1,5,0}:new int[4],0,pages(jet),0,4);
    }
    static int[] pages(Jet jet){
        var player=Minecraft.getInstance().player;
        return layouts[jet.variant*2+(player!=null&&player.getVehicle()==jet&&jet.getFirstPassenger()!=player?1:0)];
    }
    private static Jet mount;
    static boolean armed;
    private static int cameraSide=1;
    private static int previousLock=-1,alarm,shot=-1;
    private static final Map<Integer,KeyMapping> bindings=new LinkedHashMap<>();
    static void register(RegisterKeyMappingsEvent e){
        int[] codes={74,80,89,82,84,88,86,77,66,71,90,67,259,75,44,73,85,78,79,91,93,92,342,268,72,260,59,61};
        String[] names={"Карта","Координаты","Подвеска","Р-27 / Meteor / AIM-120C","Р-73 / Р-60 / MICA IR / AIM-9","Захват","Пуск","ЛТЦ","Огнетушитель","Gear","Закрылки","Пушка","Катапультирование","Крыло Су-33","Пуск Х-69",
            "Приборы","Дальность","Север","Настройки","Консоль","Подвески","Камера ракеты","Свободный обзор","Вылеты","Выбрать пушку","Открыть / закрыть кабину","Дипольные отражатели","Сменить тип подвески"};
        for(int i=0;i<codes.length;i++){
            var k=new KeyMapping("Flight Blocks • "+names[i],codes[i],"key.categories.movement");
            bindings.put(codes[i],k);e.register(k);
        }
    }
    static void order(int action){send(action,0,0,0);}
    static void send(int action,int a,int b,int c){
        PacketDistributor.sendToServer(new Order(action,a,b,c));
    }
    static String keyLabel(int key){
        var binding=bindings.get(key);
        int code=binding.getKey().getValue();
        if(binding.getKey().getType()==com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM&&code>=65&&code<=90)
            return Character.toString((char)code);
        return binding.getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
    }
    static boolean looking(){return bindings.get(342).isDown();}
    static boolean flightKey(KeyMapping chat){
        return bindings.get(84).getKey().equals(chat.getKey())||bindings.get(82).getKey().equals(chat.getKey());
    }
    static boolean matches(int binding,int key,int scan){return bindings.get(binding).matches(key,scan);}
    static boolean mapKey(int key,int scan){return bindings.get(74).matches(key,scan);}
    private static final ViewStream stream=new ViewStream();
    private static FlightLink.ViewSample previous,latest;
    private static boolean remote,viaCycle;
    private static MissileFx.Wake remoteTrail;
    static void watch(Jet j,int id){
        viaCycle=false;
        shot=id;
        armed=false;
        cameraSide=(j.systems.ammo[0]&1)==1?-1:1;
        follow=true;
        remote=false;
        previous=latest=null;
        remoteTrail=new MissileFx.Wake();
        stream.start(id,true,j.level().getGameTime());
        PacketDistributor.sendToServer(new FlightLink.Select(id));
    }
    static void stop(){
        if(stream.active()&&Minecraft.getInstance().getConnection()!=null)
            PacketDistributor.sendToServer(new FlightLink.Select(-1));
        follow=armed=remote=viaCycle=false;
        stream.clear();
        previous=latest=null;
        remoteTrail=null;
        RemoteView.clear();
    }
    static void sampleCamera(FlightLink.ViewSample frame){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mount==null||mc.level!=mount.level()||!stream.receive(frame.id(),mc.level.getGameTime()))return;
        if(frame.age()<0||frame.kind()>=Weapon.values().length){stop();return;}
        previous=latest==null||latest.pos().distanceToSqr(frame.pos())>1024?frame:latest;
        latest=frame;
        var local=mc.level.getEntity(shot);
        if(Weapon.values()[frame.kind()].ground()||!Missile.tracked(local)
                ||local.position().distanceToSqr(frame.pos())>256||mount.distanceToSqr(local)>96*96)
            remote=true;
        if(remote&&remoteTrail!=null)
            remoteTrail.sample(Weapon.values()[frame.kind()],frame.age(),frame.lit(),frame.burn(),frame.pos(),frame.yaw(),frame.pitch(),false);
        if(remote)MissileSound.feed(frame.id(),Weapon.values()[frame.kind()],frame.pos(),frame.lit(),frame.burn(),false);
    }
    public static boolean replaced(int id){return remote&&follow&&shot==id;}
    private static int activeMissile(Jet j){
        int id=j.systems.lastShot;
        var local=id>=0?j.level().getEntity(id):null;
        return MissilePerspective.candidate(id,Missile.tracked(local)&&local.isAlive(),j.systems.contacts);
    }
    public static CameraType perspective(CameraType next){
        var mc=Minecraft.getInstance();
        if(mount==null||mc.player==null||mc.player.getVehicle()!=mount||!mount.isAlive())return next;
        var current=mc.options.getCameraType();
        int id=!follow&&current==CameraType.THIRD_PERSON_BACK?activeMissile(mount):-1;
        return switch(MissilePerspective.action(current,follow,viaCycle,id)){
            case VANILLA -> next;
            case WATCH -> {
                watch(mount,id);
                viaCycle=true;
                yield current;
            }
            case ADVANCE -> {stop();yield next;}
            case RETURN -> {stop();yield current;}
        };
    }
    static void track(Jet j){
        if(follow||armed){stop();return;}
        int id=activeMissile(j);
        if(id>=0)watch(j,id);
        else {shot=j.systems.lastShot;armed=true;}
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
            StoreRenderer.flight(Weapon.values()[latest.kind()],age(t),latest.lit()<0?-1:latest.lit()+t,latest.burn(),stack,buffers,
                net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,BlockPos.containing(position(t))));
            buffers.endBatch();
        }finally{stack.popPose();}
    }
    static boolean obstructs(Jet j){
        var m=j.level().getEntity(shot);
        if(!follow||j!=mount||!Missile.tracked(m))return false;
        if(Missile.store(m).ground())return false;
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
        double distance=8;
        if(weapon.ground()){
            float blend=Mth.clamp((remote?age(t):StoreRenderer.age(m,t))/45,0,1);
            yaw+=cameraSide*65*(1-blend*blend*(3-2*blend));
        }else{
            float u=Mth.clamp((remote?age(t):StoreRenderer.age(m,t))/32,0,1);
            float ease=u*u*(3-2*u);
            yaw+=cameraSide*(38-29*ease);
            pitch+=5-8*ease;
            distance=6+2*ease;
        }
        Vec3 pos=(remote?position(t):m.getPosition(t)).subtract(Vec3.directionFromRotation(pitch,yaw).scale(distance));
        return new Client.View(pos,yaw,pitch,0);
    }
    /** TV picture of the Kh-59M: the arrow keys move the aim point while the camera follows the missile. */
    private static void aim(Minecraft mc,Jet j){
        if(!television(j)||mc.screen!=null||!mc.isWindowActive())return;
        long window=mc.getWindow().getWindow();
        int right=(held(window,262)?1:0)-(held(window,263)?1:0),up=(held(window,265)?1:0)-(held(window,264)?1:0);
        if(right!=0||up!=0)send(STEER,right,up,shot);
    }
    private static boolean held(long window,int key){return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window,key);}
    static boolean television(Jet j){
        if(!follow||j==null||j!=mount||j.getFirstPassenger()!=Minecraft.getInstance().player)return false;
        return latest!=null?latest.kind()==Weapon.KH59M.ordinal():j.level().getEntity(shot) instanceof Missile m&&m.weapon==Weapon.KH59M;
    }
    private static int ejectUntil=-1;
    static void tick(Minecraft mc,Jet j){
        FlightTerrain.tick(mc,j);
        if(mount!=j){
            HudTerrain.release(mc);
            FlightMap.forget();
            ejectUntil=-1;
            stop();mount=j;previousLock=-1;alarm=0;shot=-1;
            stopVoice(mc);
            alerts.reset();
            previousFlares=j==null?0:j.systems.flares;
        }
        if(j!=null){
            if(armed&&j.systems.lastShot>=0&&j.systems.lastShot!=shot)watch(j,j.systems.lastShot);
            if(follow&&stream.lost(false,j.level().getGameTime()))stop();
            audio(mc,j);
            aim(mc,j);
        }
        var cannon=bindings.get(67);
        boolean shotRequested=cannon.consumeClick();
        if(j!=null&&mc.player!=null&&j.getFirstPassenger()==mc.player&&mc.screen==null&&!follow
                &&(shotRequested||j.systems.gunMode&&bindings.get(86).isDown()&&mc.isWindowActive()&&j.tickCount%2==0||cannon.isDown()&&mc.isWindowActive()&&j.tickCount%2==0))order(GUN);
        for(var entry:bindings.entrySet()){
            while(entry.getValue().consumeClick()){
                if(mc.screen!=null||mc.player==null)continue;
                if(j==null)continue;
                int key=entry.getKey();
                switch(key){
                    case 74,80 -> {
                        if(follow){stop();break;}
                        mc.setScreen(key==80?new MapCoordinates(new FlightMap(j),j.systems.target==null?"":Tactical.pos(j.systems.target)):new FlightMap(j));
                    }
                    case 268 -> {if(!follow)mc.setScreen(new Briefing(j));}
                    case 79 -> mc.setScreen(new CabinScreen(j,3));
                    case 91 -> mc.setScreen(new CabinScreen(j,4));
                    case 93 -> mc.setScreen(new LoadoutScreen(j));
                    case 44 -> {if(!follow&&j.variant==6)order(BOMB);}
                    case 89,72 -> {if(!follow)send(CYCLE,key==72?-1:0,0,0);}
                    case 82,84 -> {if(!follow)send(QUICK,key,0,0);}
                    case 88 -> {if(!follow)order(AUTO);}
                    case 86 -> {if(!follow)order(FIRE);}
                    case 59 -> order(CHAFF);
                    case 61 -> order(FIT);
                    case 77 -> order(FLARE);
                    case 66 -> order(EXTINGUISH);
                    case 260 -> {if(!follow)order(CANOPY);}
                    case 71 -> {if(!follow)order(GEAR);}
                    case 90 -> {if(!follow)order(FLAPS);}
                    case 259 -> {
                        if(follow){stop();break;}
                        if(j.tickCount<=ejectUntil){
                            ejectUntil=-1;
                            mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(),false);
                            order(EJECT);
                        }else{
                            ejectUntil=j.tickCount+20;
                            mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.translatable("flightblocks.ui.eject",keyLabel(259)),false);
                        }
                    }
                    case 75 -> order(FOLD);
                    case 73 -> analog=!analog;
                    case 85 -> range=FlightScale.next(range);
                    case 78 -> north=!north;
                    case 92 -> track(j);
                }
            }
        }
    }
    static float engineGain(Jet j){
        if(follow)return .08f;
        return j.systems.incoming>0||(!quiet&&JetAudio.radio>0&&alerts.speaking())?.44f:1;
    }
    private static void cue(Minecraft mc,String id,float volume){
        if(!quiet)mc.getSoundManager().play(SimpleSoundInstance.forUI(FlightBlocks.AUDIO.get(id).get(),1,volume));
    }
    private static final FlightAlerts alerts=new FlightAlerts();
    private static int previousFlares;
    private static Loop scan,breath,creak;
    private static SoundInstance voice;
    private static void stopVoice(Minecraft mc){
        if(voice!=null)mc.getSoundManager().stop(voice);
        voice=null;
    }
    private static Loop loop(Minecraft mc,Loop sound,Jet j,String name,float gain,float pitch){
        if(sound!=null&&(sound.jet!=j||sound.isStopped()||
                j.tickCount%40==0&&!mc.getSoundManager().isActive(sound)))sound=null;
        if(sound==null&&gain>.001f){
            sound=new Loop(j,name);
            mc.getSoundManager().play(sound);
        }
        if(sound!=null){sound.gain=gain;sound.tone=pitch;}
        return sound;
    }
    private static void speak(Minecraft mc,Jet j,String event){
        stopVoice(mc);
        if(AirframeAudio.supports(j.variant)){
            boolean urgent=event.endsWith("_threat")||event.endsWith("_pull_up")||event.endsWith("_engine")||event.endsWith("_decoy");
            AirframeAudio.panel(j,urgent?"urgent":"caution",JetAudio.radio*.27f);
        }
        float gain=JetAudio.radio*FlightAlerts.voiceGain(event);
        alerts.reserve(41);
        voice=SimpleSoundInstance.forUI(FlightBlocks.AUDIO.get(event).get(),1,gain);
        mc.getSoundManager().play(voice);
    }
    static void previewVoice(Minecraft mc,Jet jet){
        if(quiet||JetAudio.radio<=0||alerts.speaking()||jet.systems.incoming>0)return;
        speak(mc,jet,FlightAlerts.warning(jet.variant,"pull_up"));
        alerts.reserve(41);
    }
    static void audio(Minecraft mc,Jet j){
        var s=j.systems;
        boolean air=!s.gunMode&&!s.weapon().ground()&&s.ammo[s.selected]>0;
        boolean threat=s.incoming>0;
        if(threat&&!quiet&&j.tickCount%(22-5*s.urgency)==0)cue(mc,"threat_beep",.22f);
        boolean searching=air&&s.locked<0&&!threat&&!quiet&&!follow&&!j.onGround()&&mc.screen==null
            &&s.contacts.stream().anyMatch(Avionics.Echo::selectable);
        scan=loop(mc,scan,j,"seeker_scan",searching?.24f:0,s.seeker.candidate>=0?1.04f+.39f*s.seeker.progress/s.seeker.duration(s.weapon().mode):s.weapon().mode==Weapon.Mode.IR?1f:.79f);
        float strain=FlightAlerts.strain(j.load,!j.onGround()&&!quiet&&!follow&&!j.isInWater());
        float gain=strain*(alerts.speaking()||threat?.33f:1f);
        breath=loop(mc,breath,j,"strain_air",gain*.53f,.91f+strain*.24f);
        creak=loop(mc,creak,j,"strain_hull",gain*.39f,(j.variant<2?1.09f:j.variant<4?.87f:1f)+.12f*strain);
        if(air&&previousLock!=s.locked&&s.locked>=0)cue(mc,"seeker_lock",.36f);
        previousLock=s.locked;
        previousFlares=s.flares;
        String signal=alerts.tick(threat,s.incomingIR>0,s.tracked>0,!j.onGround()&&Math.abs(j.load)>6);
        if((quiet||JetAudio.radio==0)&&voice!=null)stopVoice(mc);
        if(signal!=null&&!quiet){
            signal=FlightAlerts.radio(j.variant,signal);
            if(JetAudio.radio==0)return;
            speak(mc,j,signal);
        }
        if(alarm>0){alarm--;return;}
        if(alerts.speaking()||threat)return;
        String warning=null;
        if(s.engines.fire()||s.hot()||s.fuel<10)
            warning=s.engines.fire()?"engine":s.hot()?"hot":"fuel";
        else if(j.flightVelocity().y<-.5&&!j.onGround()&&j.level().hasChunkAt(j.blockPosition())){
            int height=j.getBlockY()-j.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,j.getBlockX(),j.getBlockZ());
            if(height<36)warning=height<16?"pull_up":j.gear<.1?"too_low_gear":"sink_rate";
        }
        if(warning==null&&j.speed()<95&&!j.onGround()&&j.tickCount>15)warning="speed";
        if(warning==null)return;
        if(!quiet&&JetAudio.radio>0){
            speak(mc,j,FlightAlerts.warning(j.variant,warning));
        }
        alarm=50;
    }
    private static final class Loop extends AbstractTickableSoundInstance{
        final Jet jet;
        float gain,tone=1;
        Loop(Jet j,String name){
            super(FlightBlocks.AUDIO.get(name).get(),SoundSource.NEUTRAL,SoundInstance.createUnseededRandom());
            jet=j;looping=true;relative=true;attenuation=SoundInstance.Attenuation.NONE;volume=.005f;
        }
        @Override public void tick(){
            if(jet!=mount||!jet.isAlive()){stop();return;}
            volume+=(gain-volume)*.22f;
            pitch+=(tone-pitch)*.16f;
            if(gain==0&&volume<.004f)stop();
        }
    }
    static String pos(BlockPos p){return p==null?"—":p.getX()+" "+p.getY()+" "+p.getZ();}
    static void hud(GuiGraphics g,Jet j){
        if(Minecraft.getInstance().screen!=null)return;
        var s=j.systems;
        int strain=(s.stress>>8)&255;
        if(s.blackout()||strain>30)g.fill(0,0,g.guiWidth(),g.guiHeight(),(s.blackout()?255:Math.min(255,(strain-30)*3))<<24);
        if(s.blackout())return;
        if(s.hitFlash>0)g.fill(0,0,g.guiWidth(),g.guiHeight(),s.hitFlash*4<<24|0x900000);
        if(follow&&latest!=null){
            FlightHud.camera(g,Weapon.values()[latest.kind()],Mth.floor(latest.pos().y),Math.round(latest.speed()),Math.round(latest.distance()));
            return;
        }
        var m=j.level().getEntity(shot);
        if(follow&&Missile.tracked(m)){
            FlightHud.camera(g,Missile.store(m),m.getBlockY(),-1,0);
            return;
        }
        FlightHud.draw(g,j);
    }
}
