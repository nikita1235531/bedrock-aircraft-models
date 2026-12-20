package flightblocks;

import static flightblocks.Avionics.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.*;

final class CabinScreen extends Screen {
    final Jet jet;
    final Avionics s;
    final int page;
    int top;
    static final String[] PAGES={"Штатный","Радар","Полёт","Двигатели","Шасси","Диагностика","Маршрут","Подвески","Горизонт"};
    static final int MINT=0xff84f3d9,AMBER=0xffffc16a,DIM=0xff9aafbf;
    CabinScreen(Jet j,int page){
        super(Component.literal("Flight Blocks"));
        jet=j;s=j.systems;this.page=page;
    }
    public boolean isPauseScreen(){return false;}
    public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=jet){onClose();return;}
    }
    private void button(int x,int y,int width,String label,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,width,17).build());
    }
    private void change(int p){minecraft.setScreen(p==0?new FlightMap(jet):new CabinScreen(jet,p));}
    protected void init(){
        top=(height-212)/2;
        int x=width/2-125;
        button(x,top+188,120,"Карта J",()->change(0));
        button(x+130,top+188,120,page==2?"Настройки":"Ангар",()->change(page==2?3:2));
        if(page==4){
            button(x,top+146,120,"Сброс",()->Arrays.fill(Tactical.pages(jet),0));
        }else if(page==2){
            for(int i=0;i<s.slots.length;i++){
                int slot=i;
                button(x,top+61+i*20,120,s.slots[i].label,()->Tactical.send(SLOT,slot,0,0));
            }
            button(x,top+125,120,"Обслужить",()->Tactical.order(SERVICE));
            if(jet.variant==5)button(x+130,top+125,120,"Крылья [K]",()->Tactical.order(FOLD));
        }else{
            button(x,top+40,120,"Приборы",()->Tactical.analog=!Tactical.analog);
            button(x,top+60,120,"Яркость",()->Tactical.night=!Tactical.night);
            button(x,top+80,120,"Дальность",()->Tactical.range=Tactical.range==1024?128:Tactical.range*2);
            button(x,top+100,120,"Ориентация",()->Tactical.north=!Tactical.north);
            button(x,top+120,120,"Оповещения",()->Tactical.quiet=!Tactical.quiet);
        }
    }
    public boolean mouseClicked(double x,double y,int button){
        if(page==4&&x>=width/2-125&&x<width/2+125&&y>=top+40&&y<top+136){
            int i=(int)(y-top-40)/24;
            int[] layout=Tactical.pages(jet);
            layout[i]=Math.floorMod(layout[i]+(button==1?-1:1),PAGES.length);
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    public void render(GuiGraphics g,int mx,int my,float t){
        g.fill(0,0,width,height,0xf009141f);
        int x=width/2-125;
        g.drawCenteredString(font,FlightBlocks.NAMES[jet.variant]+"   /   "+(page==2?"АНГАР":"КАБИНА"),width/2,top+12,MINT);
        if(page==4){
            int[] layout=Tactical.pages(jet);
            for(int i=0;i<4;i++){
                int y=top+40+i*24;
                g.fill(x,y,x+250,y+22,0xff193347);
                g.drawString(font,"Экран "+(i+1),x+6,y+7,DIM);
                g.drawString(font,"‹  "+PAGES[layout[i]]+"  ›",x+115,y+7,MINT);
            }
            g.drawString(font,"ЛКМ вперёд   ПКМ назад",x,top+171,DIM);
        }else if(page==2){
            g.drawString(font,"Корпус "+Math.round(s.hull)+"%    Топливо "+Math.round(s.fuel)+"%    ЛТЦ "+s.flares,x,top+34,-1);
            for(int i=0;i<s.slots.length;i++)g.drawString(font,(i==s.selected?"▶ ":"")+s.ammo[i]+" / "+Weapon.capacity(jet.variant,i),x+130,top+66+i*20,MINT);
            g.drawString(font,"На земле • остановка и тяга 0%",x,top+150,AMBER);
            g.drawString(font,"Уголь, железо, фейерверки и ракеты",x,top+163,DIM);
        }else{
            String[] info={Tactical.analog?"Альтернативные":"Штатные",Tactical.night?"Ночь":"День",Tactical.range+" м",Tactical.north?"Север":"Курс",Tactical.quiet?"Выкл":"Вкл"};
            for(int i=0;i<info.length;i++)g.drawString(font,info[i],x+130,top+45+i*20,MINT);
            g.drawString(font,"Y выбор   V пуск   R захват   M ЛТЦ",x,top+153,DIM);
        }
        super.render(g,mx,my,t);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
}