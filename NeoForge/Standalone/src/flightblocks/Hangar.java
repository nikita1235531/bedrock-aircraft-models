package flightblocks;

import static flightblocks.Deck.*;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The preview stays client-side. Only explicit commands can edit the pilot's parked jet. */
final class Hangar extends Screen {
    final Jet mount;
    final boolean rack;
    int variant,slot=-1,paint,view;
    Jet preview;
    float yaw=47,pitch=23,zoom=1;
    boolean spin=true,inspect;
    private Button coat,apply,select;
    private final Button[] stations=new Button[4];

    Hangar(Jet jet,boolean rack){
        super(Component.literal("Flight Blocks"));
        mount=jet;this.rack=rack;
        variant=jet==null?0:jet.variant;
        paint=jet==null?0:jet.systems.paint;
        if(rack&&variant!=FlightBlocks.F16C)slot=jet.systems.selected;
    }
    private boolean mounted(){return mount!=null&&mount.variant==variant;}
    private boolean pilot(){return mounted()&&mount.getFirstPassenger()==minecraft.player;}
    private boolean parked(){return pilot()&&mount.onGround()&&mount.speed()<=2&&mount.power<=.01f;}
    private Button button(int x,int y,int w,String label,Runnable action){
        return addRenderableWidget(new Deck.Key(x,y,w,17,label,action));
    }
    private void switchTo(int id){
        if(variant==id)return;
        variant=id;slot=-1;inspect=false;
        paint=mounted()?mount.systems.paint:0;
        reset();rebuildWidgets();
    }
    private void toggle(int n){
        if(slot<0)return;
        var s=preview.systems;
        int bit=1<<n;
        if(!Weapon.validStation(variant,slot,n,s.wings))return;
        if(mounted()){
            if(parked())Tactical.send(Avionics.STATION,slot,n,(s.racks[slot]&bit)==0?1:0);
        }else{
            s.racks[slot]^=bit;
            s.ammo[slot]=Integer.bitCount(s.racks[slot]);
        }
        if(inspect){inspect=false;reset();}
    }
    protected void init(){
        preview=FlightBlocks.types.get(variant).get().create(minecraft.level);
        int row=Math.min(19,(height-72)/FlightBlocks.IDS.length);
        for(int i=0;i<FlightBlocks.IDS.length;i++){
            int id=i;
            var b=addRenderableWidget(new Deck.Key(6,26+row*i,89,Math.min(17,row-1),FlightBlocks.NAMES[i],
                ()->switchTo(id),()->variant==id));
            b.active=!rack||id==variant;
        }
        var set=Weapon.layout(variant);
        int cell=(width-108)/set.length;
        for(int i=0;variant!=FlightBlocks.F16C&&i<set.length;i++){
            int id=i;
            addRenderableWidget(new Deck.Key(102+i*cell,height-51,cell-2,24,name(set[i]),()->{
                if(slot==id){inspect=!inspect;reset();}
                else{if(inspect)reset();inspect=false;slot=id;}
            },()->slot==id){
                @Override public void renderWidget(GuiGraphics g,int mx,int my,float t){
                    var s=preview.systems;
                    control(g,getX(),getY(),getWidth(),getHeight(),"",slot==id,isHoveredOrFocused(),true);
                    String label=name(set[id])+" ×"+s.ammo[id];
                    if(font.width(label)>getWidth()-6)label=set[id].shortName()+" ×"+s.ammo[id];
                    center(g,label,getX(),getY()+4,getWidth(),slot==id?ACCENT:WHITE);
                    int n=Weapon.capacity(variant,id),step=(getWidth()-12)/n;
                    for(int k=0;k<n;k++)g.fill(getX()+6+k*step,getY()+17,getX()+4+(k+1)*step,getY()+20,
                        (s.racks[id]&(1<<k))!=0?ACCENT:SOFT);
                }
            });
        }
        coat=button(105,28,72,"",()->{
            paint=(paint+1)%Livery.COUNT;
            if(inspect){inspect=false;reset();}
        });
        apply=button(180,28,62,tr("apply"),()->{
            if(parked())Tactical.send(Avionics.PAINT,paint,0,0);
        });
        button(width-64,28,54,tr("bayView"),()->{
            view=(view+1)%4;spin=view==0;zoom=1;
            yaw=switch(view){case 1->90;case 2,3->0;default->47;};
            pitch=switch(view){case 1->0;case 2->90;case 3->4;default->23;};
        });
        for(int i=0;i<4;i++){
            int n=i;
            stations[n]=addRenderableWidget(new Deck.Key(105+i*29,height-76,27,17,"",()->toggle(n),
                ()->slot>=0&&(preview.systems.racks[slot]&(1<<n))!=0));
        }
        if(!rack)button(6,height-23,89,tr("kit"),()->Tactical.send(Avionics.KIT,variant,0,0)).active=minecraft.player.isCreative();
        if(mount!=null){
            button(width-87,5,81,tr("sorties"),()->minecraft.setScreen(new Briefing(mount)));
            button(6,height-45,89,tr("service"),()->minecraft.setScreen(new CabinScreen(mount,2)));
            select=button(width-92,height-23,84,tr("select"),()->{
                if(slot>=0&&pilot()){Tactical.send(Avionics.SLOT,slot,0,0);onClose();}
            });
        }
        updateControls();
    }
    private void updateControls(){
        var s=preview.systems;
        if(mounted()){
            var actual=mount.systems;
            System.arraycopy(actual.ammo,0,s.ammo,0,s.ammo.length);
            System.arraycopy(actual.racks,0,s.racks,0,s.racks.length);
            s.modules=actual.modules;s.wings=actual.wings;
            s.damage.previewTail(actual.damage.tailState());
            s.damage.marks=actual.damage.marks;
            s.fold=s.oldFold=actual.fold;
        }
        s.paint=paint;
        coat.setMessage(Component.literal(tr("paint"+paint)));
        apply.visible=mounted();
        apply.active=parked()&&paint!=mount.systems.paint;
        if(select!=null)select.active=slot>=0&&pilot();
        for(int i=0;i<stations.length;i++){
            var b=stations[i];
            b.visible=slot>=0&&i<Weapon.capacity(variant,slot);
            if(!b.visible)continue;
            b.active=Weapon.validStation(variant,slot,i,s.wings)&&(!mounted()||parked()&&!mount.systems.folding&&s.fold<=.01f);
            b.setMessage(Component.literal((i%2==0?"L":"R")+(1+i/2)+((s.racks[slot]&(1<<i))!=0?"−":"+")));
        }
    }
    void reset(){yaw=47;pitch=23;zoom=1;spin=true;view=0;}
    public boolean isPauseScreen(){return false;}
    public void tick(){
        if(mount!=null&&minecraft.player.getVehicle()!=mount)onClose();
        if(spin)yaw=(yaw+.62f)%360;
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
        updateControls();
        backdrop(g,width,height);
        int w=width-106,h=height-79,cx=102+w/2,cy=24+h/2;
        box(g,5,5,width-10,16,PANEL,LINE);
        box(g,100,24,width-105,h,FIELD,LINE);
        int horizon=cy+h/6;
        g.fillGradient(101,25,width-6,horizon,0xff0c1924,0xff324d5c);
        g.fillGradient(101,horizon,width-6,height-56,0xff1d3340,0xff0a131c);
        g.enableScissor(101,25,width-6,height-56);
        for(int i=-4;i<=4;i++){
            int x=cx+i*w/8;
            g.fill(x,25,x+2,horizon,0x3503080c);
            if(Math.abs(i)<4)g.fill(x-w/32,horizon-4,x+w/32,horizon-3,0x977fe8ff);
        }
        for(int y=1;y<height-56-horizon;y+=3+y/3)g.fill(101,horizon+y,width-6,horizon+y+1,0x245d97a6);
        for(int y=-9;y<=9;y++){
            int r=(int)(w*.31*Math.sqrt(1-y*y/81.));
            g.fill(cx-r,horizon+12+y,cx+r,horizon+13+y,0x50060b11);
        }
        Weapon store=inspect&&slot>=0?preview.systems.slots[slot]:null;
        g.flush();
        var p=g.pose();
        p.pushPose();
        p.translate(cx,cy,160);
        float span=variant==FlightBlocks.F16C?16:variant<2?19:variant<4?25:variant==7?16:23;
        float factor=zoom*Math.min(w/1.18f,h)/(store==null?span:store.cruise()?5:3.5f);
        p.scale(factor,-factor,factor);
        p.mulPose(Axis.XP.rotationDegrees(pitch));
        p.mulPose(Axis.YP.rotationDegrees(yaw+(spin?t*.62f:0)));
        if(store==null){
            p.translate(0,-Jet.AXIS,0);
            minecraft.getEntityRenderDispatcher().getRenderer(preview).render(preview,0,1,p,g.bufferSource(),LightTexture.FULL_BRIGHT);
        }else StoreRenderer.draw(store,0,p,g.bufferSource(),LightTexture.FULL_BRIGHT);
        g.flush();
        p.popPose();
        g.disableScissor();
        // Keep controls above the depth of a zoomed-in 3D model.
        p.pushPose();p.translate(0,0,500);
        text(g,rack?tr("stores"):tr("hangar"),10,9,ACCENT);
        center(g,FlightBlocks.NAMES[variant]+(store==null?"":" / "+name(store)),100,9,w-(mount==null?4:88),WHITE);
        String status=mounted()?(parked()?tr("parked"):tr("lockedBay")):tr("preview");
        int info=slot<0?105:105+Weapon.capacity(variant,slot)*29;
        center(g,status,info,height-71,width-info-7,parked()?ACCENT:GOLD);
        if(variant==FlightBlocks.RAFALE&&store==null&&height>=240)
            center(g,tr("rafale_gun"),103,height-88,w-6,GREY);
        String hint=tr(slot<0?"rotate":inspect?"backJet":"inspect");
        int hintWidth=w-(mount!=null?98:7);
        center(g,font.width(hint)>hintWidth-4?tr("rotateShort"):hint,101,height-18,hintWidth,CYAN);
        super.render(g,mx,my,t);
        p.popPose();
    }
}
