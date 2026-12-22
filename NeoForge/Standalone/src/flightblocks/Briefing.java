package flightblocks;

import static flightblocks.Deck.*;
import static flightblocks.Sortie.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Flight board shared by the loadout screen and the cockpit. */
final class Briefing extends Screen {
    private final Jet jet;
    private final Sortie run;
    private int chosen=INTERCEPT,shown=-1,cooldown;
    Briefing(Jet j){
        super(Component.translatable("flightblocks.ui.sorties"));
        jet=j;run=j.systems.mission.run;
        if(run.mode!=0)chosen=run.mode;
    }
    private int left(){return (width-302)/2;}
    private int top(){return (height-214)/2;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=jet){onClose();return;}
        if(shown!=run.phase||cooldown!=jet.systems.mission.waitSeconds)rebuildWidgets();
    }
    @Override protected void init(){
        int x=left(),y=top();
        if(run.busy())chosen=run.mode;
        shown=run.phase;cooldown=jet.systems.mission.waitSeconds;
        for(int i=1;i<=3;i++){
            int id=i;
            addRenderableWidget(new Key(x+10,y+51+(id-1)*27,109,23,"0"+id+"   "+tr("op"+id),
                ()->chosen=id,()->chosen==id)).active=!run.busy();
        }
        boolean pilot=jet.getFirstPassenger()==minecraft.player;
        addRenderableWidget(new Key(x+10,y+180,109,23,tr(run.busy()?"stores":"join"),()->{
            if(run.busy())minecraft.setScreen(new LoadoutScreen(jet));
            else {Tactical.send(Avionics.SORTIE,-1,0,0);onClose();}
        })).active=run.busy()||pilot&&run.phase==IDLE&&cooldown==0;
        addRenderableWidget(new Key(x+126,y+180,166,23,cooldown>0?tr("cooldown_op")+" "+cooldown:tr(run.busy()?"abort":"start_op"),()->{
            Tactical.send(Avionics.SORTIE,run.busy()?0:chosen,0,0);
            onClose();
        },()->true)).active=pilot&&cooldown==0&&(run.phase==IDLE||run.busy());
    }
    static String clock(int s){return s/60+":"+(s%60<10?"0":"")+s%60;}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){}
    @Override public void render(GuiGraphics g,int mx,int my,float t){
        int x=left(),y=top();
        g.fillGradient(0,0,width,height,0xb10c1c2a,0xd5040e18);
        box(g,x,y,302,214,0xf5101e29,LINE);
        text(g,tr("sorties"),x+11,y+12,WHITE);
        right(g,tr("rank")+" "+rank(run.xp)+"   /   "+run.xp+" XP",x+291,y+12,ACCENT);
        bar(g,x+11,y+29,280,run.xp%500/500f,ACCENT);
        text(g,FlightBlocks.NAMES[jet.variant]+(jet.systems.mission.wingman?"  /  "+tr("wing"):""),x+12,y+38,CYAN);
        right(g,tr("op"+chosen)+"    "+clock(duration(chosen)),x+291,y+38,CYAN);
        box(g,x+126,y+51,166,77,FIELD,SOFT);
        var pen=new HudInk(g);
        for(int k=0;k<8;k++)g.fill(x+137+20*k,y+52,x+138+20*k,y+127,0x293d637c);
        for(int k=0;k<4;k++)g.fill(x+127,y+59+20*k,x+291,y+60+20*k,0x293d637c);
        int px=x+209,py=y+89;
        pen.ring(px,py,28,0x985e9db5);
        pen.ring(px,py,14,0x985e9db5);
        for(int sign:new int[]{-1,1})pen.line(px,py-5,px+sign*5,py+5,2,ACCENT);
        for(int i=0;i<Math.max(1,goal(chosen));i++){
            int dx=chosen==PATROL?(i-1)*27:0;
            pen.diamond(px+dx,py+(chosen==BREAKAWAY?23:-22)+Math.abs(dx)*.3f,4,RED);
        }
        right(g,"+"+reward(chosen)+" XP",x+285,y+114,GOLD);
        int line=y+136;
        for(var part:font.split(Component.translatable("flightblocks.ui.brief"+chosen),277)){
            if(line>y+165)break;
            g.drawString(font,part,x+11,line,GREY,false);line+=10;
        }
        super.render(g,mx,my,t);
    }
    static void status(HudInk p,HudLayout ui,Sortie r){
        if(r.phase==IDLE)return;
        String progress=goal(r.mode)==0?"":"    "+r.kills+"/"+goal(r.mode);
        String msg=switch(r.phase){
            case READY -> tr("climb");
            case WON -> tr("complete")+"   +"+reward(r.mode)+" XP";
            case LOST -> tr("failed");
            default -> tr("op"+r.mode)+progress+"    "+clock(r.secondsLeft);
        };
        int color=r.phase==LOST?RED:r.phase==WON?ACCENT:r.phase==FLYING&&r.secondsLeft<11?GOLD:WHITE;
        int x=ui.width()/2,y=ui.height()-81;
        int w=Math.min(ui.telemetryWidth(),Math.max(152,font().width(msg)+20));
        rounded(p.g,x-w/2,y,w,19,4,0xc4112030);
        p.label(msg,x,y+5,Math.min(1,(w-8f)/font().width(msg)),color);
        if(r.phase==FLYING)bar(p.g,x-w/2+4,y+17,w-8,r.secondsLeft/(float)duration(r.mode),CYAN);
    }
}
