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
    static Missile obj;
    static int moving;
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
        ticks++;
        mc.options.hideGui=true;
        if(stage==5&&moving<16){
            obj.setFrame(122+moving++);
            obj.setPos(obj.position().add(0,0,-1.7));
        }
    }
    static void spawn(Minecraft mc,Jet j,Weapon w,int age){
        if(obj!=null)obj.discard();
        obj=new Missile(FlightBlocks.MISSILES.get(w).get(),mc.level,w);
        obj.moveTo(j.getX()+20,178,j.getZ(),180,0);
        obj.setFrame(age);
        mc.level.addEntity(obj);
    }
    @SubscribeEvent public static void frame(RenderFrameEvent.Post e) throws Exception{
        var mc=Minecraft.getInstance();
        if(mc.player==null||!(mc.player.getVehicle() instanceof Jet j)||ticks<200||mc.getOverlay()!=null)return;
        if(++frames<4)return;
        frames=0;
        switch(stage){
            case 0 -> {spawn(mc,j,Weapon.KH69,8);stage++;}
            case 1 -> {snap("01-folded");obj.setFrame(35);stage++;}
            case 2 -> {snap("02-half");obj.setFrame(93);stage++;}
            case 3 -> {snap("03-open");obj.setFrame(121);stage++;}
            case 4 -> {snap("04-ignition");stage++;}
            case 5 -> {
                if(moving<9)return;
                snap("05-wake");
                spawn(mc,j,Weapon.STORM,94);
                stage++;
            }
            case 6 -> {
                snap("06-storm");
                mc.getSingleplayerServer().execute(()->mc.getSingleplayerServer().overworld().setDayTime(18000));
                obj.setFrame(142);
                stage++;
            }
            case 7 -> {
                if(Tracer.nightFactor(mc.level.getTimeOfDay(0))<.9)return;
                snap("07-night");obj.handleEntityEvent((byte)88);obj.discard();stage++;frames=2;
            }
            case 8 -> {snap("08-intercept");mc.stop();stage++;}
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