package flightblocks;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Client-only previews. Never add these entities to the level. */
final class Hangar extends Screen {
    final Jet mount;
    final boolean rack;
    int variant,slot=-1;
    Jet preview;
    float yaw=47,pitch=23,zoom=1;
    boolean spin=true;
    Hangar(Jet jet,boolean rack){
        super(Component.literal("Flight Blocks"));
        mount=jet;this.rack=rack;
        variant=jet==null?0:jet.variant;
        if(rack)slot=jet.systems.selected;
    }
    private Button button(int x,int y,int w,String label,Runnable action){
        return addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,17).build());
    }
    protected void init(){
        preview=FlightBlocks.types.get(variant).get().create(minecraft.level);
        for(int i=0;i<FlightBlocks.IDS.length;i++){
            int id=i;
            var b=button(6,26+19*i,89,FlightBlocks.NAMES[i],()->{variant=id;slot=-1;reset();rebuildWidgets();});
            b.active=!rack||id==variant;
        }
        var set=Weapon.layout(variant);
        int cell=(width-108)/set.length;
        for(int i=0;i<set.length;i++){
            int id=i;
            button(102+i*cell,height-45,cell-2,set[i].label,()->{slot=id;reset();});
        }
        if(!rack)button(6,height-23,89,"Комплект",()->Tactical.send(Avionics.KIT,variant,0,0)).active=minecraft.player.isCreative();
        if(mount!=null){
            button(6,height-45,89,"Сервис",()->minecraft.setScreen(new CabinScreen(mount,2)));
            button(width-92,height-23,84,"Выбрать",()->{
                if(slot<0||variant!=mount.variant)return;
                Tactical.send(Avionics.SLOT,slot,0,0);onClose();
            });
        }
    }
    void reset(){yaw=47;pitch=23;zoom=1;spin=true;}
    public boolean isPauseScreen(){return false;}
    public void tick(){
        if(mount!=null&&minecraft.player.getVehicle()!=mount)onClose();
    }
    public boolean mouseClicked(double x,double y,int button){
        if(super.mouseClicked(x,y,button))return true;
        if(button==1)reset();else spin=false;
        return true;
    }
    public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(b!=0)return false;
        spin=false;yaw+=dx;pitch=Mth.clamp(pitch+(float)dy,-90,90);return true;
    }
    public boolean mouseScrolled(double x,double y,double dx,double dy){
        zoom=Math.clamp(zoom+(float)dy*.12f,.4f,3f);return true;
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
    public void render(GuiGraphics g,int mx,int my,float t){
        g.fill(0,0,width,height,0xff0f1b28);
        int w=width-102,h=height-70;
        int cx=102+w/2,cy=23+h/2;
        for(int x=cx%16+96;x<width;x+=16)g.fill(x,23,x+1,height-47,0xff1a2e3e);
        for(int y=cy%16+22;y<height-47;y+=16)g.fill(100,y,width,y+1,0xff1a2e3e);
        var s=mount!=null&&variant==mount.variant?mount.systems:preview.systems;
        // A preview of the mounted aircraft must show its remaining stores.
        if(s!=preview.systems){
            System.arraycopy(s.ammo,0,preview.systems.ammo,0,s.ammo.length);
            System.arraycopy(s.racks,0,preview.systems.racks,0,s.racks.length);
            preview.systems.modules=s.modules;
            preview.systems.wings=s.wings;
            preview.systems.fold=preview.systems.oldFold=s.fold;
        }
        Weapon store=slot<0?null:s.slots[slot];
        g.drawString(font,rack?"ПОДВЕСКИ":"АНГАР",9,9,CabinScreen.MINT);
        g.drawCenteredString(font,FlightBlocks.NAMES[variant]+(store==null?"":"   /   "+store.label+"   ×"+s.ammo[slot]),cx,9,-1);
        g.drawCenteredString(font,"ЛКМ поворот  •  ПКМ сброс",cx-(mount!=null?40:0),height-17,CabinScreen.DIM);
        g.enableScissor(100,22,width,height-47);
        g.flush();
        var p=g.pose();
        p.pushPose();
        p.translate(cx,cy,160);
        float factor=zoom*Math.min(w/1.35f,h)/(store==null?17:store==Weapon.STORM?5:3.5f);
        p.scale(factor,-factor,factor);
        p.mulPose(Axis.XP.rotationDegrees(pitch));
        p.mulPose(Axis.YP.rotationDegrees(yaw+(spin?(minecraft.player.tickCount+t)*.62f:0)));
        if(store==null){
            p.translate(0,-Jet.AXIS,0);
            minecraft.getEntityRenderDispatcher().getRenderer(preview).render(preview,0,1,p,g.bufferSource(),LightTexture.FULL_BRIGHT);
        }else StoreRenderer.draw(store,0,p,g.bufferSource(),LightTexture.FULL_BRIGHT);
        g.flush();
        p.popPose();
        g.disableScissor();
        super.render(g,mx,my,t);
    }
}