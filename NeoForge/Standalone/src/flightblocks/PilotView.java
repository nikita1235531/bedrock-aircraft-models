package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

final class PilotView extends Screen {
    final Drone drone;
    private float yaw,pitch;
    private int keys,age;
    private boolean external;
    private PilotView(Drone d){
        super(Component.translatable("item.flightblocks.pilot_monitor"));
        drone=d;yaw=d.getYRot();pitch=d.getXRot();
    }
    static void open(int id){
        var mc=Minecraft.getInstance();
        if(mc.level!=null && mc.level.getEntity(id) instanceof Drone d)mc.setScreen(new PilotView(d));
    }
    static boolean isActive(){return Minecraft.getInstance().screen instanceof PilotView;}
    static boolean isViewing(int id){return Minecraft.getInstance().screen instanceof PilotView v && v.drone.getId()==id;}
    static boolean thirdPerson(){return Minecraft.getInstance().screen instanceof PilotView v && v.external;}
    Client.View camera(float f){
        Vec3 pos=drone.lens(f);
        if(external)pos=pos.add(Vec3.directionFromRotation(pitch,yaw).scale(-3)).add(0,.8,0);
        return new Client.View(pos,yaw,pitch,0);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float f){}
    @Override public void tick(){
        var p=minecraft.player;
        if(p==null||drone.isRemoved()||!PilotMonitor.holds(p,drone)||(++age>8&&!drone.pilotedBy(p))){
            onClose();return;
        }
        yaw+=((keys>>7&1)-(keys>>6&1))*3;
        pitch=Mth.clamp(pitch+((keys>>9&1)-(keys>>8&1))*2,-85,85);
        PacketDistributor.sendToServer(new Fleet.Control(drone.getId(),keys&1087,yaw,pitch));
    }
    private int bit(int key,int scan){
        var o=minecraft.options;
        if(key==GLFW.GLFW_KEY_G)return 1024;
        if(o.keyUp.matches(key,scan))return 1;
        if(o.keyDown.matches(key,scan))return 2;
        if(o.keyLeft.matches(key,scan))return 4;
        if(o.keyRight.matches(key,scan))return 8;
        if(o.keyJump.matches(key,scan))return 16;
        if(o.keyShift.matches(key,scan))return 32;
        return switch(key){case GLFW.GLFW_KEY_LEFT->64;case GLFW.GLFW_KEY_RIGHT->128;
            case GLFW.GLFW_KEY_UP->256;case GLFW.GLFW_KEY_DOWN->512;default->0;};
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(minecraft.options.keyTogglePerspective.matches(key,scan)){external=!external;return true;}
        int flag=bit(key,scan);
        keys|=flag;
        return flag!=0||super.keyPressed(key,scan,mods);
    }
    @Override public boolean keyReleased(int key,int scan,int mods){
        keys&=~bit(key,scan);return true;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        yaw+=dx*.32f;pitch=Mth.clamp(pitch+(float)dy*.32f,-85,85);return true;
    }
    @Override public void removed(){
        if(minecraft.getConnection()!=null)PacketDistributor.sendToServer(new Fleet.Control(drone.getId(),-1,0,0));
    }
    @Override public void render(GuiGraphics g,int x,int y,float f){
        g.fill(7,7,137,37,0xc8121314);
        g.drawString(font,drone.getName(),12,12,0xffd2a550);
        g.drawString(font,"Y "+drone.getBlockY()+"   "+(int)drone.distanceTo(minecraft.player)+" m   "+Math.floorMod((int)yaw,360)+"°",12,24,0xffeeeeee);
        g.drawCenteredString(font,Component.translatable("flightblocks.monitor.controls"),width/2,height-18,0xffe9ebec);
        if((keys&1024)!=0&&!drone.model.equals("mavic_3t"))g.renderOutline(width/2-9,height/2-9,19,19,0xffd8564a);
        g.renderOutline(width/2-3,height/2-3,7,7,0x88ffffff);
    }
}
