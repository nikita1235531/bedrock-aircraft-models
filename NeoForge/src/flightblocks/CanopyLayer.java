package flightblocks;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import java.util.function.Function;

/** One thin, two-sided triangular surface, shared by glass and rain. */
abstract class CanopyLayer extends RenderType {
    private CanopyLayer(){
        super("flightblocks_window",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.TRIANGLES,
                256,false,false,()->{},()->{});
    }
    static final Function<ResourceLocation,RenderType> GLASS=Util.memoize(texture ->
        create("flightblocks_canopy",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.TRIANGLES,
            1<<16,false,false,CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                .setTextureState(new TextureStateShard(texture,false,false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                .setWriteMaskState(COLOR_WRITE).createCompositeState(false)));
}
