package flightblocks;

import static flightblocks.Avionics.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import java.util.*;

final class FlightMap extends Screen {
    final Jet jet;
    final Avionics s;
    final int page;
    double cx,cz,zoom=2;
    int side,mid,top;
    static final String[] PAGES={"Штатный","Радар","Полёт","Двигатели","Шасси","Диагностика","Маршрут","Подвески","Горизонт"};
    boolean center=true;
    EditBox[] fields=new EditBox[3];
    String error="";
    private final java.util.List<Integer> labelRows=new ArrayList<>();
    static final int MINT=0xff84f3d9,AMBER=0xffffc16a,DIM=0xff9aafbf;
    FlightMap(Jet j,int page){
        super(Component.literal("Flight Blocks"));
        jet=j;s=j.systems;this.page=page;
        cx=j.getX();cz=j.getZ();
    }
    public boolean isPauseScreen(){return false;}
    public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=jet){onClose();return;}
        if(center){cx=jet.getX();cz=jet.getZ();}
    }
    private void button(int x,int y,int width,String label,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,width,17).build());
    }
    private void change(int p){minecraft.setScreen(new FlightMap(jet,p));}
    protected void init(){
        side=width-138;mid=side/2;top=(height-212)/2;
        if(page<=1){
            int x=side+7;
            button(x,top+34,124,"Подвеска  ›",()->Tactical.order(CYCLE));
            button(x,top+54,124,"Пуск  [Enter]",()->Tactical.order(FIRE));
            button(x,top+74,124,"Камера",()->{Tactical.track(jet);onClose();});
            button(x,top+94,124,page==0?"Ввести XYZ":"К карте",()->change(1-page));
            button(x,top+114,124,"Сброс  [Del]",()->Tactical.order(CLEAR));
            button(x,top+191,124,"Сервис",()->change(2));
            if(page==1){
                int y=height/2-48;
                for(int i=0;i<3;i++){
                    var box=new EditBox(font,mid-49,y+i*23,108,18,Component.literal("XYZ".substring(i,i+1)));
                    box.setMaxLength(9);
                    if(s.target!=null)box.setValue(""+new int[]{s.target.getX(),s.target.getY(),s.target.getZ()}[i]);
                    fields[i]=addRenderableWidget(box);
                }
                setInitialFocus(fields[0]);
                button(mid-60,y+72,120,"Записать XYZ",this::submit);
            }
        }else{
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
    }
    private void submit(){
        try{
            int x=Integer.parseInt(fields[0].getValue().trim()),y=Integer.parseInt(fields[1].getValue().trim()),z=Integer.parseInt(fields[2].getValue().trim());
            if(Math.abs(x-jet.getX())>4096||Math.abs(z-jet.getZ())>4096||jet.level().isOutsideBuildHeight(y)){
                error="Вне диапазона";return;
            }
            Tactical.send(MARK,x,y,z);change(0);
        }catch(NumberFormatException ex){error="Укажите три числа";}
    }
    public boolean keyPressed(int key,int scan,int mods){
        if(page!=1&&key==74){onClose();return true;}
        if(page==0&&key==67){change(1);return true;}
        if(page==0&&key==261){Tactical.order(CLEAR);return true;}
        if(page<=1&&(key==257||key==335)){if(page==1)submit();else Tactical.order(FIRE);return true;}
        if(page==0&&key==32){center=true;return true;}
        return super.keyPressed(key,scan,mods);
    }
    private int px(double x){return mid+(int)Math.round((x-cx)/zoom);}
    private int py(double z){return height/2+(int)Math.round((z-cz)/zoom);}
    private double wx(double x){return cx+(x-mid)*zoom;}
    private double wz(double y){return cz+(y-height/2)*zoom;}
    private boolean map(double x,double y){return page==0&&x>5&&x<side-5&&y>20&&y<height-23;}
    public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(!map(x,y))return super.mouseScrolled(x,y,horizontal,vertical);
        double a=wx(x),b=wz(y);
        zoom=Math.clamp(zoom*Math.pow(1.3,-vertical),.25,32);
        cx+=a-wx(x);cz+=b-wz(y);center=false;return true;
    }
    public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(map(x,y)&&button==2){cx-=dx*zoom;cz-=dy*zoom;center=false;return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    private Echo nearest(double x,double y){
        Echo best=null;double dist=9;
        for(var e:s.contacts){
            double d=Math.hypot(px(e.x())-x,py(e.z())-y);
            if(e.selectable()&&d<dist){best=e;dist=d;}
        }
        return best;
    }
    public boolean mouseClicked(double x,double y,int button){
        if(page==4&&x>=width/2-125&&x<width/2+125&&y>=top+40&&y<top+136){
            int i=(int)(y-top-40)/24;
            int[] layout=Tactical.pages(jet);
            layout[i]=Math.floorMod(layout[i]+(button==1?-1:1),PAGES.length);
            return true;
        }
        if(!map(x,y))return super.mouseClicked(x,y,button);
        var e=nearest(x,y);
        if(button==0&&e!=null&&s.weapon()!=Weapon.STORM)Tactical.send(LOCK,e.id(),0,0);
        else if(button==0||button==1)Tactical.send(button==0?MARK:WAYPOINT,Mth.floor(wx(x)),Integer.MIN_VALUE,Mth.floor(wz(y)));
        return true;
    }
    private void mark(GuiGraphics g,int x,int y,int color,String text){
        g.fill(x-3,y-3,x+4,y+4,0xd0121f28);
        g.fill(x-2,y-2,x+3,y+3,color);
        g.drawString(font,text,x+6,y-4,color);
    }
    private void drawMap(GuiGraphics g,int mx,int my){
        g.enableScissor(5,20,side-5,height-23);
        int step=Math.max(2,side/160);
        for(int y=20;y<height-23;y+=step){
            int from=5,last=0;
            for(int x=5;x<side-5;x+=step){
                int c=FlightTerrain.color(minecraft.level,Mth.floor(wx(x)),Mth.floor(wz(y)));
                if(c!=last){
                    if(last!=0)g.fill(from,y,x,y+step,0xff000000|last);
                    from=x;last=c;
                }
            }
            if(last!=0)g.fill(from,y,side-5,y+step,0xff000000|last);
        }
        int grid=16;
        while(grid/zoom<28)grid*=2;
        for(double a=Math.floor(wx(5)/grid)*grid;a<wx(side);a+=grid)g.fill(px(a),20,px(a)+1,height,0x405e899b);
        for(double a=Math.floor(wz(20)/grid)*grid;a<wz(height);a+=grid)g.fill(5,py(a),side,py(a)+1,0x405e899b);
        if(s.target!=null)mark(g,px(s.target.getX()),py(s.target.getZ()),AMBER,"XYZ");
        if(s.waypoint!=null)mark(g,px(s.waypoint.getX()),py(s.waypoint.getZ()),MINT,"WP");
        labelRows.clear();
        for(var e:s.contacts){
            int x=px(e.x()),y=py(e.z());
            int color=e.id()==s.locked?AMBER:e.own()?MINT:e.selectable()?0xffff7972:DIM;
            if(e.id()==s.locked)g.renderOutline(x-6,y-6,13,13,color);
            boolean show=e.id()==s.locked||labelRows.stream().noneMatch(row->Math.abs(y-row)<10);
            mark(g,x,y,color,show?e.label():"");
            if(show)labelRows.add(y);
        }
        int x=px(jet.getX()),y=py(jet.getZ());
        double a=Math.toRadians(jet.getYRot());
        for(int i=2;i<=10;i++)g.fill(x-(int)(Math.sin(a)*i),y+(int)(Math.cos(a)*i),x-(int)(Math.sin(a)*i)+2,y+(int)(Math.cos(a)*i)+2,-1);
        mark(g,x,y,-1,"");
        g.disableScissor();
        var e=nearest(mx,my);
        g.drawString(font,(e==null?"X "+Mth.floor(wx(mx))+"   Z "+Mth.floor(wz(my)):e.label()+"  Y "+(int)e.y())+"   Сетка "+grid,8,7,MINT);
        g.drawString(font,s.weapon()==Weapon.STORM?"ЛКМ XYZ   ПКМ маршрут":"ЛКМ цель   ПКМ маршрут",8,height-21,DIM);
        g.drawString(font,"СКМ сдвиг   Пробел центр",8,height-11,DIM);
    }
    public void render(GuiGraphics g,int mx,int my,float t){
        g.fill(0,0,width,height,0xf009141f);
        if(page<=1){
            g.fill(side,0,width,height,0xff112431);
            if(page==0)drawMap(g,mx,my);
            else{
                for(int i=0;i<3;i++)g.drawString(font,"XYZ".substring(i,i+1),mid-62,height/2-43+i*23,MINT);
                g.drawCenteredString(font,error,mid,height/2+52,AMBER);
            }
            int x=side+9;
            g.drawString(font,FlightBlocks.NAMES[jet.variant],x,top+6,MINT);
            g.drawString(font,s.weapon().label+"  ×"+s.ammo[s.selected],x,top+19,-1);
            g.drawString(font,"XYZ  "+Tactical.pos(s.target),x,top+135,AMBER);
            g.drawString(font,"WP  "+Tactical.pos(s.waypoint),x,top+147,MINT);
            String lock="—";
            for(var e:s.contacts)if(e.id()==s.locked)lock=e.label();
            g.drawString(font,"Захват  "+lock,x,top+159,-1);
            String status=s.ammo[s.selected]==0?"Пусто":s.cooldown>0?"Ожидание":(s.weapon()==Weapon.STORM?s.target==null:s.locked<0)?"Нет цели":"Цель выбрана";
            g.drawString(font,status,x,top+175,MINT);
        }else{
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
        }
        super.render(g,mx,my,t);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float t){}
}