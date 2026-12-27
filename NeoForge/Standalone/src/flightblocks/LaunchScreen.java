package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

abstract class LaunchScreen extends Screen {
    private static final int PAPER=0xffedf6fd,MUTED=0xffa3bbc9,SEA=0xff85e5d6,GOLD=0xffffbf72;
    final Vehicle truck;
    final LaunchTerrain map;
    private final EditBox[] fields=new EditBox[3];
    private final boolean left;
    private final int accent;
    private int panel,pw,age,drag=-1;
    private double startX,startY;
    private boolean moved;
    private Button launch,flat,volume;
    static LaunchScreen open(Vehicle v){return v.model.equals("iskander_k")?new K(v):new M(v);}
    static final class M extends LaunchScreen {
        M(Vehicle v){super(v,false,SEA);}
        @Override void insignia(GuiGraphics g,int x,int y){
            for(int i=0;i<3;i++)g.fill(x+i*5,y+6-i*3,x+i*5+3,y+13,SEA);
        }
    }
    static final class K extends LaunchScreen {
        K(Vehicle v){super(v,true,GOLD);}
        @Override void insignia(GuiGraphics g,int x,int y){
            g.renderOutline(x,y,13,13,GOLD);g.fill(x+4,y+4,x+9,y+9,GOLD);
        }
    }
    abstract void insignia(GuiGraphics g,int x,int y);
    private LaunchScreen(Vehicle truck,boolean left,int color){
        super(truck.getName());this.truck=truck;this.left=left;accent=color;
        map=new LaunchTerrain(truck,accent);map.relief=left;
    }
    private static Component tr(String key,Object... values){
        return Component.translatable("flightblocks.launch."+key,values);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){map.close();super.removed();}
    private Button button(Component text,int x,int y,int w,Runnable action){
        return addRenderableWidget(new Button(x,y,w,18,text,b->action.run(),s->s.get()){
            @Override protected void renderWidget(GuiGraphics g,int mx,int my,float t){
                boolean primary=this==launch,selected=(this==flat&&!map.relief)||(this==volume&&map.relief);
                int fill=selected||primary&&active?accent:isHoveredOrFocused()?0xff335061:0xff203847;
                g.fill(getX(),getY(),getX()+getWidth(),getY()+18,fill);
                if(isHoveredOrFocused()&&active)g.renderOutline(getX(),getY(),getWidth(),18,PAPER);
                ConsoleInk.button(g,getMessage(),getX(),getY(),getWidth(),fill==accent,active?PAPER:MUTED);
            }
        });
    }
    @Override protected void init(){
        drag=-1;
        pw=Math.clamp(width/3,120,176);panel=left?0:width-pw;
        map.bounds(left?pw:0,29,width-pw,height-50);
        int x=panel+10,span=pw-20;
        int tools=map.x+map.w-124;
        flat=button(Component.literal("2D"),tools,5,29,()->mode(false));
        volume=button(Component.literal("3D"),tools+31,5,29,()->mode(true));
        button(Component.literal("-"),tools+64,5,24,()->zoom(.8));
        button(Component.literal("+"),tools+90,5,24,()->zoom(1.25));
        var hit=minecraft.player.pick(Vehicle.GRID_RANGE,1,false);
        BlockPos at=hit instanceof BlockHitResult block&&hit.getType()==HitResult.Type.BLOCK
            ?block.getBlockPos():BlockPos.containing(truck.position().add(minecraft.player.getLookAngle().scale(64)));
        int[] values={at.getX(),at.getY(),at.getZ()};
        for(int i=0;i<3;i++){
            String saved=fields[i]==null?Integer.toString(values[i]):fields[i].getValue();
            var box=new EditBox(font,x+16,57+21*i,span-16,15,Component.literal("XYZ".substring(i,i+1))){
                @Override public void renderWidget(GuiGraphics g,int mx,int my,float t){
                    // Keep the native caret, selection and IME behavior during editing.
                    if(isFocused()){super.renderWidget(g,mx,my,t);return;}
                    int x=getX(),y=getY();
                    g.fill(x,y,x+getWidth(),y+getHeight(),0xff0c1b27);
                    g.renderOutline(x,y,getWidth(),getHeight(),isHovered()?accent:0xff325060);
                    ConsoleInk.text(g,getValue(),x+4,y+3,PAPER);
                }
            };
            box.setMaxLength(9);
            box.setFilter(v->v.matches("-?[0-9]*"));
            box.setValue(saved);
            fields[i]=addRenderableWidget(box);
        }
        button(tr("reset"),x,height-86,span,()->{
            map.cx=map.cz=0;map.zoom=1;map.yaw=.65;map.pitch=.68;map.dirty=true;
        });
        launch=button(tr("go"),x,height-62,span,()->{
            var atPos=mark();
            if(atPos==null||!truck.healthy()||truck.rounds()==0)return;
            PacketDistributor.sendToServer(new Fleet.Launch(truck.getId(),atPos));
            onClose();
        });
        button(Component.translatable("gui.cancel"),x,height-41,span,this::onClose);
        tick();
    }
    private void zoom(double n){map.magnify(n,map.x+map.w*.5,map.y+map.h*.5);}
    private void mode(boolean relief){map.relief=relief;map.dirty=true;}
    private BlockPos mark(){
        try{
            var p=new BlockPos(Integer.parseInt(fields[0].getValue()),Integer.parseInt(fields[1].getValue()),Integer.parseInt(fields[2].getValue()));
            return truck.validMark(p)?p:null;
        }catch(NumberFormatException e){return null;}
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=truck||truck.isRemoved()){onClose();return;}
        map.scan(age++<7?32:4);
        launch.active=truck.healthy()&&truck.rounds()>0&&mark()!=null;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!map.inside(x,y))return super.mouseScrolled(x,y,dx,dy);
        map.magnify(Math.pow(1.17,dy),x,y);return true;
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(map.inside(x,y)&&(b==0||b==1)){
            setFocused(null);drag=b;startX=x;startY=y;moved=false;return true;
        }
        return super.mouseClicked(x,y,b);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(drag!=b)return super.mouseDragged(x,y,b,dx,dy);
        if(Math.hypot(x-startX,y-startY)>2)moved=true;
        if(!moved)return true;
        if(b==1&&map.relief){
            map.yaw+=dx*.016;map.pitch=Math.clamp(map.pitch+dy*.01,.36,1.35);map.dirty=true;
        }else map.move(dx,dy);
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(drag!=b)return super.mouseReleased(x,y,b);
        drag=-1;
        if(!moved&&b==0&&Math.hypot(x-startX,y-startY)<3){
            var p=map.pick(x,y);
            if(p!=null){
                fields[0].setValue(""+p.getX());fields[1].setValue(""+p.getY());fields[2].setValue(""+p.getZ());
                launch.active=truck.healthy()&&truck.rounds()>0&&mark()!=null;
            }
        }
        return true;
    }
    private void stroke(GuiGraphics g,double ax,double ay,double bx,double by,int color){
        ConsoleInk.line(g,ax,ay,bx,by,1.75,color);
    }
    private void route(GuiGraphics g,BlockPos p){
        int x=map.sx(0,0),y=map.sy(0,0,0);
        if(p!=null){
            double u=p.getX()-map.ox,v=p.getZ()-map.oz;
            int end=map.sx(u,v),bottom=map.sy(u,v,p.getY()-map.oy);
            double distance=Math.hypot(end-x,bottom-y);
            double bow=Math.clamp(distance*.34,14,map.h*.29);
            double dx=p.getX()-map.ox,dz=p.getZ()-map.oz;
            double flat=Math.hypot(dx,dz);
            double nx=flat<1?1:dz/flat,ny=flat<1?0:-dx/flat;
            if(ny>0){nx=-nx;ny=-ny;}
            var start=new net.minecraft.world.phys.Vec3(0,2,0);
            var finish=new net.minecraft.world.phys.Vec3(u,p.getY()-map.oy,v);
            double px=x,py=y,phase=0;
            for(int i=1;i<=80;i++){
                double t=i/80d;
                var point=FleetArc.point(start,finish,t);
                double lift=FleetArc.arch(t);
                double base=start.y+(finish.y-start.y)*FleetArc.along(t);
                double height=point.y-base;
                // Blend the illustrative bow into the projected arc, anchored at both marks.
                double a=map.projectX(point.x,point.z)+nx*bow*lift*(1-map.depth());
                double b=map.projectY(point.x,point.z,base)+ny*bow*lift*(1-map.depth())
                    -height*Math.min(map.h*.335/FleetArc.RISE*map.depth(),map.scale()*map.rise());
                double len=Math.hypot(a-px,b-py);
                for(double s=0;s<len;){
                    double next=Math.min(len,s+(phase<6?6:10)-phase);
                    if(next<=s)break;
                    if(phase<6)stroke(g,px+(a-px)*s/len,py+(b-py)*s/len,
                        px+(a-px)*next/len,py+(b-py)*next/len,accent);
                    phase+=next-s;
                    if(phase>9.9999)phase=0;
                    else if(Math.abs(phase-6)<.0001)phase=6;
                    s=next;
                }
                px=a;py=b;
            }
            g.renderOutline(end-5,bottom-5,11,11,accent);
            g.fill(end-2,bottom-2,end+3,bottom+3,PAPER);
        }
        g.fill(x-4,y-4,x+5,y+5,0xff0c1b27);insignia(g,x-6,y-6);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){
        g.fill(0,0,width,height,0xff0c1b27);
        g.fill(panel,29,panel+pw,height-21,0xff122634);
        map.draw(g);
        g.enableScissor(map.x,map.y,map.x+map.w,map.y+map.h);
        double grid=Math.max(24,32*map.scale());
        if(map.depth()<1&&!left){
            int gridColor=((int)(36*(1-map.depth()))<<24)|0xb7dbed;
            double gx=map.projectX(0,0)-map.x,gy=map.projectY(0,0,0)-29;
            for(double i=gx-grid*Math.floor(gx/grid);i<map.w;i+=grid)
                ConsoleInk.line(g,map.x+i,29,map.x+i,height-21,1,gridColor);
            for(double i=gy-grid*Math.floor(gy/grid);i<map.h;i+=grid)
                ConsoleInk.line(g,map.x,29+i,map.x+map.w,29+i,1,gridColor);
        }
        for(int radius:new int[]{80,128}){
            double r=radius*map.scale();
            ConsoleInk.ring(g,map.projectX(0,0),map.projectY(0,0,0),r,r*map.tilt(),(accent&0xffffff)|0x54000000);
        }
        var p=mark();
        route(g,p);
        int nx=map.x+20,ny=50;
        stroke(g,nx,ny,nx+(11*Math.sin(map.angle())),ny-(11*Math.cos(map.angle())),accent);
        ConsoleInk.center(g,"N",nx,ny+6,PAPER);
        var hover=map.pick(mx,my);
        if(hover!=null){
            String xyz=hover.getX()+"  "+hover.getY()+"  "+hover.getZ();
            int tx=Math.clamp(mx+8,map.x+4,map.x+map.w-ConsoleInk.width(xyz)-6),ty=Math.max(34,my-16);
            g.fill(tx-3,ty-3,tx+ConsoleInk.width(xyz)+3,ty+11,0xdf0c1b27);
            ConsoleInk.text(g,xyz,tx,ty,truck.validMark(hover)?PAPER:GOLD);
        }
        g.disableScissor();
        g.fill(0,27,width,29,accent);
        int x=panel+10;
        insignia(g,x,7);ConsoleInk.text(g,ConsoleInk.fit(title.getString(),pw-34),x+19,10,PAPER);
        ConsoleInk.text(g,tr("mark"),x,40,accent);
        for(int i=0;i<3;i++)ConsoleInk.text(g,"XYZ".substring(i,i+1),x,60+21*i,MUTED);
        var msg=!truck.healthy()?tr("broken"):truck.rounds()==0?tr("emptyShort"):p==null?tr("range"):
            tr("blocks",Math.round(truck.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(p))));
        ConsoleInk.text(g,msg,x,122,launch.active?PAPER:GOLD);
        ConsoleInk.text(g,tr("ammo",truck.rounds(),truck.slots()),x,137,MUTED);
        if(height>=278){
            g.fill(x,154,x+pw-20,155,0xff325060);
            ConsoleInk.text(g,tr("rise"),x,164,MUTED);
            ConsoleInk.text(g,tr("limit"),x,177,MUTED);
        }
        if(height>=332){
            ConsoleInk.text(g,tr("pan"),x,201,PAPER);
            ConsoleInk.text(g,tr("wheel"),x,215,PAPER);
            if(map.relief)ConsoleInk.text(g,tr("orbit"),x,229,accent);
        }
        ConsoleInk.text(g,Math.round(map.percent())+"%",map.x+9,10,MUTED);
        ConsoleInk.text(g,tr(map.relief?"help3":"help2"),10,height-14,PAPER);
    }
}
