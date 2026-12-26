package flightblocks;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Short-lived soot on surviving top faces, without changing block data. */
final class GroundMarks {
    private record Spot(BlockPos pos,long born,int opacity){}
    private static final ArrayDeque<Spot> spots=new ArrayDeque<>();
    private static java.lang.ref.WeakReference<ClientLevel> world=new java.lang.ref.WeakReference<>(null);

    static void add(ClientLevel level,Vec3 at,double size){
        if(PresentationOptions.quality==1)return;
        if(world.get()!=level){spots.clear();world=new java.lang.ref.WeakReference<>(level);}
        var origin=BlockPos.containing(at);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            double fade=1-Math.hypot(x,z)/(3.6*size);
            if(fade<=0)continue;
            for(int y=1;y>=-6;y--){
                var p=origin.offset(x,y,z);
                if(!level.hasChunkAt(p))break;
                if(level.getBlockState(p).isAir())continue;
                if(level.getBlockState(p).isFaceSturdy(level,p,Direction.UP)){
                    if(spots.size()>=256)spots.removeFirst();
                    spots.addLast(new Spot(p,level.getGameTime(),(int)(fade*165)));
                }
                break;
            }
        }
    }

    static void draw(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(spots.isEmpty()||mc.level==null||world.get()!=mc.level)return;
        long now=mc.level.getGameTime();
        while(!spots.isEmpty()&&now-spots.getFirst().born>=600)spots.removeFirst();
        if(spots.isEmpty())return;
        var eye=event.getCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var type=RenderType.debugQuads();
        var out=buffers.getBuffer(type);
        var m=event.getPoseStack().last().pose();
        for(var s:spots){
            var p=s.pos;
            if(!p.closerToCenterThan(eye,80)||!mc.level.hasChunkAt(p)
                    ||!mc.level.getBlockState(p).isFaceSturdy(mc.level,p,Direction.UP))continue;
            int c=((int)(s.opacity*Math.clamp((600-now+s.born)/200f,0f,1f))<<24)|0x231914;
            float x=(float)(p.getX()-eye.x),y=(float)(p.getY()+1.006-eye.y),z=(float)(p.getZ()-eye.z);
            out.addVertex(m,x,y,z).setColor(c);
            out.addVertex(m,x,y,z+1).setColor(c);
            out.addVertex(m,x+1,y,z+1).setColor(c);
            out.addVertex(m,x+1,y,z).setColor(c);
        }
        buffers.endBatch(type);
    }
}
