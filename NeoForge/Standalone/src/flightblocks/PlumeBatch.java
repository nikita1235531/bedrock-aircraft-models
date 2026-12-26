package flightblocks;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import org.lwjgl.opengl.GL11;

/** Draw soft discs in emission order. Terrain still occludes the plume,
 * but the transparent perimeter of a disc cannot mask the next one. */
final class PlumeBatch {
    static BufferBuilder begin(){
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
    }
    static void end(BufferBuilder buffer){
        var mesh=buffer.build();
        if(mesh==null)return;
        var shader=RenderSystem.getShader();
        boolean writing=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean blend=GL11.glIsEnabled(GL11.GL_BLEND);
        boolean cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try{
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            BufferUploader.drawWithShader(mesh);
        }finally{
            RenderSystem.setShader(()->shader);
            RenderSystem.depthMask(writing);
            if(!depth)RenderSystem.disableDepthTest();
            if(cull)RenderSystem.enableCull();
            if(!blend)RenderSystem.disableBlend();
        }
    }
}
