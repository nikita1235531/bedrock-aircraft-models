package flightblocks;

import static flightblocks.Avionics.*;
import static flightblocks.Deck.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.*;

final class CabinScreen extends Screen {
    final Jet jet;
    final Avionics s;
    final int page;
    int top;
    private Deck.Key maintenance;
    private static final String[] PAGES={"default","radar","flight","engine","wheels","diag","route","weapons","horizon"};
    CabinScreen(Jet j,int page){
        super(Component.literal("Flight Blocks"));
        jet=j;s=j.systems;this.page=page;
    }
    public boolean isPauseScreen(){return false;}
    public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=jet){onClose();return;}
        if(maintenance!=null)maintenance.active=jet.getFirstPassenger()==minecraft.player&&s.parked();
    }
    private Deck.Key button(int x,int y,int width,String label,Runnable action){
        return addRenderableWidget(new Deck.Key(x,y,width,17,label,action));
    }
    private void change(int p){minecraft.setScreen(p==0?new FlightMap(jet):new CabinScreen(jet,p));}
    private static float cycleVolume(float current){return current==0?1:current-.25f;}
    protected void init(){
        top=(height-212)/2;
        int x=width/2-125;
        button(x,top+188,120,tr("map")+"  J",()->change(0));
        button(x+130,top+188,120,page==2?tr("settings"):tr("service"),()->change(page==2?3:2));
        if(page==5){
            button(x,top+46,120,tr("audio_engines")+"   "+Math.round(JetAudio.engines*100)+"%",()->{
                JetAudio.engines=cycleVolume(JetAudio.engines);rebuildWidgets();
            });
            button(x+130,top+46,120,tr("cabin_gain")+"   "+Math.round(JetAudio.cabins*100)+"%",()->{
                JetAudio.cabins=cycleVolume(JetAudio.cabins);rebuildWidgets();
            });
            button(x,top+75,120,tr("audio_guns")+"   "+Math.round(JetAudio.guns*100)+"%",()->{
                JetAudio.guns=cycleVolume(JetAudio.guns);rebuildWidgets();
            });
            button(x+130,top+75,120,tr("aviation")+"   "+Math.round(PresentationOptions.aviation*100)+"%",()->{
                float value=PresentationOptions.aviation;
                PresentationOptions.aviation=value<=0?1:Math.max(0,value-.25f);
                rebuildWidgets();
            });
            button(x,top+104,250,tr("audio_radio")+"   "+Math.round(JetAudio.radio*100)+"%",()->{
                JetAudio.radio=cycleVolume(JetAudio.radio);rebuildWidgets();
            });
            String event=FlightAlerts.warning(jet.variant,"pull_up");
            String voice=event.startsWith("us_")?"EN":"RU";
            button(x,top+124,250,tr("voice_test")+"  /  "+voice,()->Tactical.previewVoice(minecraft,jet))
                .active=!Tactical.quiet&&JetAudio.radio>0;
            if(AirframeAudio.supports(jet.variant)){
                button(x,top+144,120,tr(AirframeAudio.cabinMix?"audio_cabin":"audio_auto"),()->{
                    AirframeAudio.cabinMix=!AirframeAudio.cabinMix;
                    AirframeAudio.panel(jet,"switch",.35f);
                    rebuildWidgets();
                });
                button(x+130,top+144,120,tr("settings"),()->change(3));
            }else button(x,top+144,250,tr("settings"),()->change(3));
        }else if(page==4){
            button(x,top+146,120,tr("reset"),()->Tactical.resetPages(jet));
        }else if(page==2){
            boolean pilot=jet.getFirstPassenger()==minecraft.player;
            for(int i=0;i<s.slots.length;i++){
                int slot=i;
                addRenderableWidget(new Deck.Key(x,top+51+i*18,120,17,typed(s,i),
                    ()->Tactical.send(SLOT,slot,0,0),()->!s.gunMode&&s.selected==slot)).active=pilot;
            }
            maintenance=button(x,top+125,120,tr("maintain"),()->Tactical.order(SERVICE));
            maintenance.active=pilot&&s.parked();
            if(jet.variant!=5)button(x+130,top+125,120,tr("stores"),()->minecraft.setScreen(new LoadoutScreen(jet)));
            if(jet.variant==5)button(x+130,top+125,120,tr("wings"),()->Tactical.order(FOLD)).active=pilot;
        }else{
            button(x,top+164,250,tr("audio"),()->change(5));
            button(x,top+144,120,tr(Pursuit.enabled?"chase":"classic"),()->{
                Pursuit.enabled=!Pursuit.enabled;rebuildWidgets();
            });
            button(x+130,top+144,120,tr("sorties"),()->minecraft.setScreen(new Briefing(jet)));
            button(x,top+40,120,tr("gauges"),()->Tactical.analog=!Tactical.analog);
            button(x,top+60,120,tr("light"),()->Tactical.night=!Tactical.night);
            button(x,top+80,120,tr("range"),()->Tactical.range=FlightScale.next(Tactical.range));
            button(x,top+100,120,tr("orientation"),()->Tactical.north=!Tactical.north);
            button(x,top+120,120,tr("alerts"),()->Tactical.quiet=!Tactical.quiet);
        }
    }
    public boolean mouseClicked(double x,double y,int button){
        if(page==4&&x>=width/2-125&&x<width/2+125&&y>=top+40&&y<top+(jet.variant==FlightBlocks.RAFALE?112:136)){
            int i=(int)(y-top-40)/24;
            int[] layout=Tactical.pages(jet);
            layout[i]=Math.floorMod(layout[i]+(button==1?-1:1),PAGES.length);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    public void render(GuiGraphics g,int mx,int my,float t){
        backdrop(g,width,height);
        box(g,width/2-134,top,268,212,PANEL,LINE);
        panel(g,width/2-133,top+1,266,29,ACTIVE);
        int x=width/2-125;
        g.drawCenteredString(font,FlightBlocks.NAMES[jet.variant]+"   /   "+(page==5?tr("audio"):page==2?tr("service"):page==4?tr("screens"):tr("settings")),width/2,top+12,ACCENT);
        if(page==5){

            text(g,fit(tr(Tactical.quiet?"voice_muted":"audio_hint"),250),x,top+164,GREY);
            text(g,fit(minecraft.options.keyTogglePerspective.getTranslatedKeyMessage().getString()+"  "+tr("view_modes"),250),x,top+176,ACCENT);
        }else if(page==4){
            int[] layout=Tactical.pages(jet);
            for(int i=0;i<(jet.variant==FlightBlocks.RAFALE?3:4);i++){
                int y=top+40+i*24;
                panel(g,x,y,250,22,mx>=x&&mx<x+250&&my>=y&&my<y+22?HOVER:FIELD);
                g.drawString(font,tr("screen")+" "+(i+1),x+6,y+7,CYAN);
                g.drawString(font,"‹  "+tr(PAGES[layout[i]])+"  ›",x+115,y+7,ACCENT);
            }
            g.drawString(font,tr("cycle"),x,top+171,GREY);
        }else if(page==2){
            g.drawString(font,tr("hull")+" "+Math.round(s.hull)+"%    "+tr("fuel")+" "+Math.round(s.fuel)+"%    "+tr("flares")+" "+s.flares,x,top+34,-1);
            for(int i=0;i<s.slots.length;i++){
                panel(g,x+122,top+51+i*18,128,17,FIELD);
                icon(g,s.slots[i].id,x+134,top+52+i*18,44,15);
                right(g,s.ammo[i]+" / "+Weapon.capacity(jet.variant,i),x+245,top+56+i*18,!s.gunMode&&i==s.selected?ACCENT:WHITE);
            }
            g.drawString(font,tr("stationary"),x,top+150,GOLD);
            g.drawString(font,tr("supplies"),x,top+163,GREY);
        }else{
            String[] info={Tactical.analog?tr("altMode"):tr("stock"),Tactical.night?tr("night"):tr("day"),Tactical.range+" "+tr("metres"),Tactical.north?tr("north"):tr("heading"),Tactical.quiet?tr("off"):tr("on")};
            for(int i=0;i<info.length;i++){
                int y=top+40+i*20;
                panel(g,x+122,y,128,17,FIELD);
                text(g,info[i],x+130,y+5,ACCENT);
            }
        }
        super.render(g,mx,my,t);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
}
