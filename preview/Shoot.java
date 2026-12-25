package flightblocks;
import java.io.File;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
@EventBusSubscriber(modid="flightblocks",value=Dist.CLIENT)
public class Shoot {
    static boolean opened,spawned;
    static int ticks,frames,stage,total;
    static volatile boolean wide=true,second;
    static volatile int angle=180;
    @SubscribeEvent public static void tick(ClientTickEvent.Post e) throws Exception {
        var mc=Minecraft.getInstance();
        if(++total%150==0)System.out.println("PREVIEW state "+mc.screen+" "+mc.getOverlay()+" "+mc.level);
        if(total>2200){snap("90-state");mc.stop();return;}
        if(!opened && mc.screen instanceof TitleScreen && mc.getOverlay()==null){
            opened=true;
            System.out.println("PREVIEW world");
            var flows=mc.createWorldOpenFlows();
            var settings=new LevelSettings("Capture",GameType.CREATIVE,false,net.minecraft.world.Difficulty.PEACEFUL,true,new GameRules(),WorldDataConfiguration.DEFAULT);
            for(var method:flows.getClass().getMethods()){
                if(!method.getName().equals("createFreshLevel"))continue;
                System.out.println(method);
                java.util.function.Function<RegistryAccess,net.minecraft.world.level.levelgen.WorldDimensions> dims=WorldPresets::createNormalWorldDimensions;
                Object[] args=new Object[method.getParameterCount()];
                int i=0;
                for(var type:method.getParameterTypes()){
                    args[i++]=type==String.class?"Capture":type==LevelSettings.class?settings:type==WorldOptions.class?new WorldOptions(20250612L,false,false):
                        type==java.util.function.Function.class?dims:type==Runnable.class?(Runnable)mc::stop:type==boolean.class?false:new TitleScreen();
                }
                method.invoke(flows,args);break;
            }
        }
        if(mc.player==null || mc.level==null || mc.getSingleplayerServer()==null)return;
        if(!spawned && mc.screen==null && mc.player.tickCount>35){
            spawned=true;
            var server=mc.getSingleplayerServer();
            var id=mc.player.getUUID();
            server.execute(()->{
                var player=server.getPlayerList().getPlayer(id);
                var level=player.serverLevel();
                var j=new Jet(FlightBlocks.types.get(6).get(),level,6);
                j.moveTo(player.getX(),180,player.getZ(),180,0);
                j.systems.refill();j.systems.selected=3;j.systems.gunMode=true;level.setDayTime(6000);
                
                j.syncSystems();
                level.addFreshEntity(j);
                player.startRiding(j,true);
                System.out.println("PREVIEW riding "+player.getVehicle());
            });
        }
        if(!(mc.player.getVehicle() instanceof Jet j))return;
        if(ticks==245)mc.getSingleplayerServer().execute(()->mc.getSingleplayerServer().overworld().setDayTime(18000));
        second=ticks>=245;
        if(ticks>110){
            var muzzle=j.position().add(Jet.transform(Cannon.muzzle(6),j.rotation(1)));
            if(ticks%2==0) CombatParticles.muzzle(j);
            var point=muzzle.add(0,0,-12);
            Tracer.add(new Avionics.Trace(point,point.add(0,0,-18),true,ticks%4==0));
            if(ticks%40==0&&!second)j.handleEntityEvent(Jet.FLARE_BURST);
        }
        if(++ticks%100==0)System.out.println("PREVIEW tick "+ticks+" "+stage+" "+mc.screen+" "+j.getYRot()+" "+j.systems.target);
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post e) throws Exception{
        var mc=Minecraft.getInstance();
        if(mc.player==null || !(mc.player.getVehicle() instanceof Jet j) || ticks<169 || mc.getOverlay()!=null)return;
        if(stage==0 || stage==1&&ticks>210 || stage==2&&ticks>315 || stage==3&&ticks>353){
            System.out.println("PREVIEW night "+Tracer.nightFactor(mc.level.getTimeOfDay(0)));
            snap((stage+1)+"-test");
            if(++stage==4)mc.stop();
        }
    }
    static void snap(String name)throws Exception{
        var mc=Minecraft.getInstance();
        try(var img=Screenshot.takeScreenshot(mc.getMainRenderTarget())){
            img.writeToFile(new File(System.getenv("OUT"),name+".png"));
        }
        System.out.println("PREVIEW captured "+name);
    }
}