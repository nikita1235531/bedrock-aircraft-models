package flightblocks;

import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import ru.player.cruisemissiles.client.gui.MapScreen;
import ru.player.cruisemissiles.item.TabletItem;

/** Delegate the full tablet UI to the installed AMW module. */
final class TabletView extends MapScreen {
    private final FlightMap parent;
    private final FlightPlane plane;
    TabletView(FlightMap parent,FlightPlane plane) {
        super(heldTablet());
        this.parent=parent;
        this.plane=plane;
    }
    private static ItemStack heldTablet(){
        var player=net.minecraft.client.Minecraft.getInstance().player;
        if(player!=null)for(var stack:player.getHandSlots())
            if(stack.getItem() instanceof TabletItem)return stack;
        return ItemStack.EMPTY;
    }
    @Override public void tick(){
        if(minecraft.player==null || minecraft.player.getVehicle()!=plane || plane.isRemoved()){
            onClose();
            return;
        }
        super.tick();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(getFocused() instanceof net.minecraft.client.gui.components.EditBox box && box.isFocused())
            return super.keyPressed(key,scan,mods);
        if(key==GLFW.GLFW_KEY_M || FlightMap.KEY.matches(key,scan)){
            super.onClose();
            if(minecraft.player!=null && minecraft.player.getVehicle()==plane)minecraft.setScreen(parent);
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
}
