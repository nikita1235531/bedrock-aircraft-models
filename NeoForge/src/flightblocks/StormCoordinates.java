package flightblocks;

import com.atsuishio.superbwarfare.client.screens.MissilePosInputScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/** Reuse the SBW fields and background. Commit all three fields together. */
@EventBusSubscriber(modid="flightblocks", value=Dist.CLIENT)
public final class StormCoordinates extends MissilePosInputScreen {
    private final FlightPlane plane;
    private boolean error,awaitingHeight;

    private StormCoordinates(FlightPlane plane) { this.plane = plane; }

    @SubscribeEvent public static void opening(ScreenEvent.Opening event) {
        var player = Minecraft.getInstance().player;
        if (event.getNewScreen() != null && event.getNewScreen().getClass() == MissilePosInputScreen.class
                && player != null && player.getVehicle() instanceof FlightPlane plane && plane.stormSelected(player)) {
            event.setNewScreen(new StormCoordinates(plane));
        }
    }

    @Override protected void init() {
        String[] old = posX == null ? null : new String[]{posX.getValue(), posY.getValue(), posZ.getValue()};
        super.init();
        super.tick();
        MapPin pin=FlightMap.currentPin(plane);
        if(old==null && pin!=null){
            awaitingHeight=pin.y()==null;
            old=new String[]{""+pin.x(),pin.y()==null?"":pin.y().toString(),""+pin.z()};
        }
        if (old != null) {
            posX.setValue(old[0]); posY.setValue(old[1]); posZ.setValue(old[2]);
        }
        children().stream().filter(AbstractButton.class::isInstance).findFirst().ifPresent(this::removeWidget);
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> save())
            .bounds((width-48)/2, (height-75)/2+53, 48, 17).build());
        setInitialFocus(posX);
    }

    @Override public void tick(){
        super.tick();
        if(!awaitingHeight)return;
        var pin=FlightMap.currentPin(plane);
        if(pin==null || !posY.getValue().isBlank() || !posX.getValue().equals(""+pin.x())
                || !posZ.getValue().equals(""+pin.z()))awaitingHeight=false;
        else if(pin.y()!=null){
            posY.setValue(pin.y().toString());
            awaitingHeight=false;
        }
    }

    private void save() {
        if (minecraft.player == null || minecraft.player.getVehicle() != plane || !plane.stormSelected(minecraft.player)) {
            onClose();
            return;
        }
        try {
            var p = MapPin.fields(posX.getValue(), posY.getValue(), posZ.getValue());
            BlockPos block = new BlockPos(p.x(), p.y()==null?0:p.y(), p.z());
            if (!plane.level().getWorldBorder().isWithinBounds(block) || p.y()!=null && plane.level().isOutsideBuildHeight(block)) {
                error = true;
                return;
            }
            FlightMap.savePin(plane, p, p.y()==null?null:block);
            minecraft.player.displayClientMessage(Component.translatable(p.y()==null?"flightblocks.map.wait_height":"flightblocks.map.pin_coordinates",p.coordinates()),true);
            onClose();
        } catch (IllegalArgumentException ex) { error = true; }
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        super.render(g,x,y,partial);
        if (error) g.drawCenteredString(font,Component.translatable("flightblocks.storm.bad_xyz"),
            width/2, height/2+43, 0xffff8888);
    }
}
