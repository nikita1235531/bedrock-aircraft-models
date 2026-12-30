package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Sky light for things that fly faster than the world loads. A chunk that has just arrived, or has not arrived yet, has no
 * light of its own and would paint them black.
 */
final class OpenSky {
    static int light(Level level,BlockPos pos){
        if(!level.dimensionType().hasSkyLight())return level.getBrightness(LightLayer.SKY,pos);
        if(!level.hasChunkAt(pos)||pos.getY()>=level.getHeight(Heightmap.Types.MOTION_BLOCKING,pos.getX(),pos.getZ()))return 15;
        return level.getBrightness(LightLayer.SKY,pos);
    }
    static int packed(Level level,BlockPos pos){
        return net.minecraft.client.renderer.LightTexture.pack(level.getBrightness(LightLayer.BLOCK,pos),light(level,pos));
    }
}
