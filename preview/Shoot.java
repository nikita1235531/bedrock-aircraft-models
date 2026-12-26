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
                var j=new Jet(FlightBlocks.types.get(2).get(),level,2);
                int y=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,player.getBlockX(),player.getBlockZ());
                j.moveTo(player.getX(),y+2,player.getZ(),180,0);
                j.systems.refill();j.systems.selected=3;j.systems.gunMode=true;level.setDayTime(6000);
                
                var tag=new net.minecraft.nbt.CompoundTag();
                j.addAdditionalSaveData(tag);
                var copy=new Jet(FlightBlocks.types.get(2).get(),level,2);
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
        ticks++;
        

        if(ticks==36)mc.setScreen(new LoadoutScreen(j));
        if(ticks==65)mc.setScreen(new FlightMap(j));
        if(ticks==98){
            mc.setScreen(null);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            started=System.nanoTime();
        }
        if(ticks==119){
            for(var w:Weapon.values())if(w!=Weapon.KAB500){
                var m=new Missile(FlightBlocks.MISSILES.get(w).get(),mc.level,w);
                m.moveTo(j.getX()+w.ordinal()%6-3,j.getY()+3,j.getZ()-4-w.ordinal()/6,180,0);
                m.setFrame(MissileVisual.ignition(w)+1);
                mc.level.addEntity(m);
            }
            CombatParticles.muzzle(j);
            BlastCloud.add(new FlightLink.Burst(j.position().add(3,3,-7),3,false));
        }
        if(ticks==195){
            System.out.println("VERIFY integrated client Su24 loadout map 23 missiles FPS "+frames*1e9/(System.nanoTime()-started));
            mc.stop();
        }
    }
    static long started;
    @SubscribeEvent public static void frame(RenderFrameEvent.Post e){if(started!=0)frames++;}
}