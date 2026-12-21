package flightblocks;

import static flightblocks.Deck.*;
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
        if(rack&&variant!=FlightBlocks.F16C)slot=jet.systems.selected;
    }
    private Button button(int x,int y,int w,String label,Runnable action){
        return addRenderableWidget(new Deck.Key(x,y,w,17,label,action));
    }
    protected void init(){
        preview=FlightBlocks.types.get(variant).get().create(minecraft.level);
        for(int i=0;i<FlightBlocks.IDS.length;i++){
            int id=i;
            var b=addRenderableWidget(new Deck.Key(6,26+Math.min(19,(height-72)/FlightBlocks.IDS.length)*i,89,Math.min(17,(height-72)/FlightBlocks.IDS.length-1),FlightBlocks.NAMES[i],
                ()->{variant=id;slot=-1;reset();rebuildWidgets();},()->variant==id));
            b.active=!rack||id==variant;
        }
        var set=Weapon.layout(variant);
        int cell=(width-108)/set.length;
        for(int i=0;variant!=FlightBlocks.F16C&&i<set.length;i++){
            int id=i;
            addRenderableWidget(new Deck.Key(102+i*cell,height-51,cell-2,24,name(set[i]),
                ()->{slot=slot==id?-1:id;reset();},()->slot==id));
        }
        if(!rack)button(6,height-23,89,tr("kit"),()->Tactical.send(Avionics.KIT,variant,0,0)).active=minecraft.player.isCreative();
        if(mount!=null){
            button(width-87,5,81,tr("sorties"),()->minecraft.setScreen(new Briefing(mount)));
            button(6,height-45,89,tr("service"),()->minecraft.setScreen(new CabinScreen(mount,2)));
            addRenderableWidget(new Deck.Key(width-92,height-23,84,17,tr("select"),()->{
                if(slot<0||variant!=mount.variant||mount.getFirstPassenger()!=minecraft.player)return;
                Tactical.send(Avionics.SLOT,slot,0,0);onClose();
            }){
                @Override public void renderWidget(GuiGraphics g,int mx,int my,float t){
                    active=slot>=0&&variant==mount.variant&&mount.getFirstPassenger()==minecraft.player;
                    super.renderWidget(g,mx,my,t);
                }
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
        backdrop(g,width,height);
        box(g,5,5,width-10,16,PANEL,LINE);
        box(g,100,24,width-105,height-79,FIELD,LINE);
        int w=width-106,h=height-79;
        int cx=102+w/2,cy=23+h/2;
        for(int x=cx%16+96;x<width;x+=16)g.fill(x,23,x+1,height-56,0x26596f85);
        for(int y=cy%16+22;y<height-56;y+=16)g.fill(100,y,width,y+1,0x26596f85);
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
        text(g,rack?tr("stores"):tr("hangar"),10,9,ACCENT);
        center(g,FlightBlocks.NAMES[variant]+(store==null?"":"   /   "+name(store)+"   ×"+s.ammo[slot]),100,9,w-(mount==null?4:88),WHITE);
        int hintWidth=w-(mount!=null?98:7);
        String hint=tr("rotate");
        center(g,font.width(hint)>hintWidth-4?tr("rotateShort"):hint,101,height-18,hintWidth,CYAN);
        g.enableScissor(101,25,width-6,height-56);
        g.flush();
        var p=g.pose();
        p.pushPose();
        p.translate(cx,cy,160);
        float factor=zoom*Math.min(w/1.35f,h)/(store==null?17:store.cruise()?5:3.5f);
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
        if(variant==FlightBlocks.RAFALE&&store==null)
            center(g,tr("rafale_gun"),103,height-68,w-6,GREY);
        super.render(g,mx,my,t);
    }
}
