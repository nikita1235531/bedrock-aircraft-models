package flightblocks;

import static flightblocks.Deck.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

final class MapCoordinates extends Screen {
    private final FlightMap map;
    private final String initial;
    private EditBox coordinates;
    private Component error;

    MapCoordinates(FlightMap map, String initial) {
        super(Component.translatable("flightblocks.map.coordinates"));
        this.map = map;
        this.initial = initial;
    }

    @Override protected void init() {
        String value = coordinates == null ? initial : coordinates.getValue();
        int fieldWidth = Math.min(256, width - 32);
        int x = (width - fieldWidth) / 2;
        int y = height / 2;
        coordinates = new EditBox(font, x, y - 10, fieldWidth, 20, title);
        coordinates.setMaxLength(48);
        coordinates.setValue(value);
        coordinates.setHint(Component.literal(tr("input")));
        coordinates.setTextColor(WHITE);
        coordinates.setResponder(text -> error = null);
        addRenderableWidget(coordinates);
        addRenderableWidget(new Deck.Key(x,y+34,fieldWidth,20,Component.translatable("flightblocks.map.save_pin").getString(),this::save));
        setInitialFocus(coordinates);
    }

    private void save() {
        try {
            MapPin pin = MapPin.parse(coordinates.getValue());
            if (!map.setCoordinatePin(pin)) throw new IllegalArgumentException();
            onClose();
        } catch (IllegalArgumentException ex) {
            error = Component.translatable("flightblocks.map.bad_coordinates");
        }
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        backdrop(graphics,width,height);
        int w=coordinates.getWidth()+20;
        box(graphics,(width-w)/2,height/2-54,w,118,PANEL,LINE);
        center(graphics,title.getString(),(width-w)/2,height/2-43,w,ACCENT);
        center(graphics,tr("auto"),(width-w)/2,height/2-27,w,CYAN);
        center(graphics,error==null?tr("input"):error.getString(),(width-w)/2,height/2+17,w-4,error==null?GREY:RED);
        super.render(graphics, x, y, partial);
    }

    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}

    @Override public void onClose() {
        if (minecraft.player != null && map.isOpenFor(minecraft.player.getVehicle())) {
            minecraft.setScreen(map);
        } else {
            minecraft.setScreen(null);
        }
    }

    @Override public boolean isPauseScreen() {
        return false;
    }
}
