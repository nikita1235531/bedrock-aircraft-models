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
        if(total>2000)throw new IllegalStateException("no world");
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
                int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,player.getBlockX(),player.getBlockZ());
                j.moveTo(player.getX(),260,player.getZ(),180,0);
                j.systems.refill();j.systems.selected=3;j.systems.gunMode=true;level.setDayTime(6000);
                
                var tag=new net.minecraft.nbt.CompoundTag();
                j.addAdditionalSaveData(tag);
                var copy=new Jet(FlightBlocks.types.get(6).get(),level,6);
                copy.readAdditionalSaveData(tag);
                if(copy.systems.fuel!=j.systems.fuel)throw new IllegalStateException("save");
                System.out.println("VERIFY jet NBT OK");
                j.syncSystems();
                level.addFreshEntity(j);
                player.startRiding(j,true);
                System.out.println("PREVIEW riding "+player.getVehicle());
            });
        }
        if(!(mc.player.getVehicle() instanceof Jet j))return;
        if(++ticks>530||time>225)mc.stop();
    }
    static net.minecraft.world.entity.Entity air,ground;
    static net.minecraft.world.phys.Vec3 startA,startG;
    static int time;
    static Jet dummy;
    static void step(Jet j){
        if(j.variant!=6||j.getFirstPassenger()==null)return;
        var level=(net.minecraft.server.level.ServerLevel)j.level();
        int t=++time-25;
        if(t==-18){
            dummy=new Jet(FlightBlocks.types.get(2).get(),level,2);
            dummy.moveTo(j.getX(),260,j.getZ()-70,180,0);
            level.addFreshEntity(dummy);
        }
        if(t==0){
            j.systems.lock(dummy);
            j.setDeltaMovement(0,0,-3);
            air=Missile.launch(j,1,0,dummy,null);
            ground=Missile.launch(j,3,0,null,j.blockPosition().offset(0,-150,-850));
            if(air!=null)startA=air.position();
            if(ground!=null)startG=ground.position();
            System.out.println("VERIFY launch "+air+" "+ground);
        }
        if(t>=0&&(t<26||t%10==0)){
            var a=air==null?"null":air.position().subtract(startA)+" "+air.isRemoved();
            var g=ground==null?"null":ground.position().subtract(startG)+" "+ground.isRemoved();
            System.out.println("VERIFY trace "+t+" "+a+" "+g);
        }
        if(t==140)System.out.println("VERIFY integrated");
    }
}