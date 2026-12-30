package flightblocks;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * The tracking camera of a launcher: a close look at the locked target. The picture is built from the radar track, so it
 * works at any distance, also where the game itself no longer draws the target.
 */
final class TargetCamera {
    private static final ResourceLocation FIRE=FlightBlocks.id("textures/fx/missile_fx.png");
    private static final int ACQUIRE=14,AFTER=46;
    private static AirDefense.Track last;
    private static int station=-1;
    /** Where it was last seen. */
    private static Vec3 seen=Vec3.ZERO;
    private static long since,gone=-1000,hit=-1000;

    private static Component tr(String key,Object... args){return Component.translatable("flightblocks.camera."+key,args);}
    private static long now(){var level=Minecraft.getInstance().level;return level==null?0:level.getGameTime();}
    static void reset(){last=null;station=-1;gone=hit=-1000;}
    /** The server saw the target of this launcher burst. */
    static void hit(int vehicle){if(vehicle==station)hit=now();}
    /** Something to look at: a target, or the moments after it. */
    static boolean busy(Vehicle v){return v.armed()&&FleetScope.track(v,v.target())!=null||station==v.getId()&&now()-gone<AFTER;}

    static void draw(GuiGraphics g,Vehicle v,int x,int y,int w,int h,float partial){
        long time=now();
        var target=v.armed()?FleetScope.track(v,v.target()):null;
        if(station!=v.getId()){reset();station=v.getId();}
        if(target!=null){
            if(last==null||last.id()!=target.id()||gone>=since){since=time;gone=-1000;}
            last=target;
        }else if(last!=null&&gone<since)gone=time;
        g.fill(x-1,y-1,x+w+1,y+h+1,FleetScope.RING);
        g.enableScissor(x,y,x+w,y+h);
        boolean after=target==null&&last!=null&&time-gone<AFTER,struck=after&&time-hit<AFTER;
        if(target==null&&!after)idle(g,v,x,y,w,h,time);
        else picture(g,v,last,x,y,w,h,time+partial,after,struck,partial);
        g.disableScissor();
        if(target==null&&!after)last=null;
    }

    private static void idle(GuiGraphics g,Vehicle v,int x,int y,int w,int h,long time){
        g.fill(x,y,x+w,y+h,0xff101214);
        noise(g,x,y,w,h,time,26,0x20ffffff);
        var font=Minecraft.getInstance().font;
        var text=tr(v.armed()?"search":"off");
        g.drawCenteredString(font,text,x+w/2,y+h/2-4,FleetScope.GREY);
        corners(g,x+w/2,y+h/2,w/3,h/3,FleetScope.RING);
    }

    private static void picture(GuiGraphics g,Vehicle v,AirDefense.Track t,int x,int y,int w,int h,float time,boolean after,boolean struck,float partial){
        var mc=Minecraft.getInstance();
        if(!after)seen=FleetScope.at(t,partial);
        Vec3 delta=seen.subtract(v.mount());
        double range=Math.max(1,delta.length());
        Vec3 look=delta.scale(1/range);
        float settle=Mth.clamp((time-since)/ACQUIRE,0,1);
        settle=settle*settle*(3-2*settle);
        // The mount hunts a little and lags when it has just swung over.
        float cx=x+w/2f+(float)(Math.sin(time*.31)+Math.sin(time*.83)*.5)*w*.012f+(1-settle)*w*.42f*(t.id()%2==0?1:-1);
        float cy=y+h/2f+(float)(Math.sin(time*.27+1)+Math.sin(time*.71)*.5)*h*.012f-(1-settle)*h*.18f;
        sky(g,mc,look,t,x,y,w,h,time,partial);

        float size=w*.60f*(.72f+.28f*settle),zoom=1,turn=0;
        if(t.motion().lengthSqr()>1e-4){
            // A target that comes straight at the launcher shows only its nose: go closer and look a little from the side.
            double along=Math.abs(t.motion().normalize().dot(look)),across=Math.sqrt(1-Math.min(1,along*along));
            zoom=(float)Math.min(t.kind()<20?1.25:1.55,1/Math.max(.3,Math.hypot(across,.5)));
            turn=(float)Math.max(0,(along-.8)/.2)*30;
            // To the side it already flies to, so that the turn never hides it.
            Vec3 right=new Vec3(-look.z,0,look.x),m=t.motion();
            if(Math.abs(m.yRot((float)Math.toRadians(turn)).dot(right))<Math.abs(m.yRot((float)-Math.toRadians(turn)).dot(right)))turn=-turn;
        }
        if(!after||!struck&&time-gone<4){
            g.pose().pushPose();
            g.pose().translate(cx,cy,180);
            g.pose().scale(1,-1,1);
            // World to camera: the line of sight becomes the axis into the screen.
            var view=new Matrix4f().setLookAlong((float)look.x,(float)look.y,(float)look.z,0,1,0).getNormalizedRotation(new Quaternionf());
            g.pose().mulPose(view);
            g.pose().mulPose(com.mojang.math.Axis.YP.rotationDegrees(turn));
            model(g,mc,t,size*zoom,time);
            g.pose().popPose();
        }
        if(struck)burst(g,cx,cy,w,time-hit);
        else if(after)noise(g,x,y,w,h,(long)time,Math.min(26,6+(int)(time-gone)),0x34ffffff);
        noise(g,x,y,w,h,(long)time,(int)Math.min(9,1+range/1400),0x16ffffff);
        overlay(g,v,t,x,y,w,h,cx,cy,range,time,after,struck,settle,size);
    }
    /** Sky of the hour, a horizon where the camera looks low, and pale clouds that run past a fast target. */
    private static void sky(GuiGraphics g,Minecraft mc,Vec3 look,AirDefense.Track t,int x,int y,int w,int h,float time,float partial){
        Vec3 c=mc.level.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(),partial);
        int top=0xff000000|(int)(c.x*205)<<16|(int)(c.y*205)<<8|(int)(c.z*205);
        float day=(float)Math.clamp((c.x+c.y+c.z)/2.1,.08,1);
        int low=0xff000000|(int)(188*day)<<16|(int)(205*day)<<8|(int)(224*day);
        g.fillGradient(x,y,x+w,y+h,top,low);
        // Drift of the background across the picture, against the motion of the target.
        Vec3 side=new Vec3(-look.z,0,look.x);
        double run=t.motion().dot(side.lengthSqr()<1e-6?new Vec3(1,0,0):side.normalize()),pace=Math.signum(run)*(1.2+Math.min(7,Math.abs(run)*1.5));
        int cloud=(int)(58*day)<<24|0xffffff;
        for(int i=0;i<6;i++){
            int cw=w/5+(i*37%5)*w/14,ch=Math.max(3,h/22+(i*13%3)*2),span=w+cw*2;
            int px=x-cw+Math.floorMod((int)(i*span*.37-time*pace*(.6+.12*(i%4))),span),py=y+(i*53%97)*h/110;
            g.fill(px,py,px+cw,py+ch,cloud);g.fill(px+cw/5,py-ch/2,px+cw*3/5,py,cloud);
        }
        double tilt=Math.toDegrees(Math.asin(Mth.clamp(look.y,-1,1)));
        int horizon=y+h/2+(int)(tilt*h/9);
        if(horizon<y+h){
            int ground=0xff000000|(int)(84*day)<<16|(int)(98*day)<<8|(int)(72*day),haze=0xff000000|(int)(134*day)<<16|(int)(148*day)<<8|(int)(140*day);
            g.fillGradient(x,Math.max(y,horizon),x+w,Math.max(y,horizon)+h,haze,ground);
        }
    }
    private static void model(GuiGraphics g,Minecraft mc,AirDefense.Track t,float size,float time){
        var pose=g.pose();var buffers=g.bufferSource();
        Vec3 m=t.motion();
        float yaw=(float)Math.toDegrees(Math.atan2(-m.x,m.z)),pitch=(float)-Math.toDegrees(Math.atan2(m.y,m.horizontalDistance())),roll=0;
        // The round itself knows its attitude better, as long as the client has it.
        var entity=mc.level.getEntity(t.id());
        if(entity!=null){yaw=entity.getYRot();pitch=entity.getXRot();if(entity instanceof Missile round)roll=round.bank;}
        Lighting.setupForEntityInInventory();
        int light=LightTexture.FULL_BRIGHT;
        pose.pushPose();
        pose.mulPose(Jet.attitude(yaw,pitch,roll));
        if(t.kind()<20)Miniatures.portrait(FlightBlocks.IDS[t.kind()],size,pose,buffers,light);
        else if(t.kind()<AirDefense.BOMB||t.kind()==AirDefense.BOMB){
            var w=t.kind()==AirDefense.BOMB?Weapon.KAB500:Weapon.values()[t.kind()-20];
            float half=Math.max(1,MissileVisual.nozzle(w)),k=size/(2*half);
            pose.scale(k,k,k);pose.translate(0,-MissileVisual.height(w),0);
            StoreRenderer.draw(w,900,pose,buffers,light);
            if(w!=Weapon.KAB500){
                int burn=entity instanceof Missile round?round.burn():60,lit=entity instanceof Missile round?round.lit():20;
                MotorPlume.draw(w,Math.max(1,lit)+(time%1),burn,pose,buffers);
            }
        }else{
            String id=t.kind()==AirDefense.ROTOR?"helicopter":t.kind()==AirDefense.DRONE?entity instanceof Drone d?d.model:"shahed136":"iskander_m";
            float k=size*.95f;
            if(t.kind()==AirDefense.ROCKET){k=size/5;pose.scale(k,k,k);StoreRenderer.draw(Weapon.M9317,900,pose,buffers,light);}
            else{
                pose.scale(k,k,k);
                mc.getItemRenderer().renderStatic(new ItemStack(BuiltInRegistries.ITEM.get(FlightBlocks.id(id))),ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,mc.level,0);
            }
        }
        pose.popPose();
        g.flush();
        Lighting.setupFor3DItems();
    }
    /** The hit, seen through the same camera: the clouds of the blast sheet, growing and going out. */
    private static void burst(GuiGraphics g,float cx,float cy,int w,float age){
        if(age<3){int r=(int)(w*(.25+.2*age));g.fill((int)cx-r,(int)cy-r/8,(int)cx+r,(int)cy+r/8,0xc0fff4d0);g.fill((int)cx-r/8,(int)cy-r,(int)cx+r/8,(int)cy+r,0xc0fff4d0);}
        g.pose().pushPose();g.pose().translate(0,0,260);
        for(int i=15;i>=0;i--){
            // A sunflower spreads the clouds evenly, the outer ones lie behind.
            double a=i*2.4,reach=w*Math.sqrt(i/15.)*(.07+.020*Math.sqrt(age));
            int cell=age<9+i%4?8+i%8:age<20+i%5?16+i%8:36+i%4,s=(int)(w*(.17+.026*Math.sqrt(age)*(1+(i*7%4)*.16)));
            int px=(int)(cx+Math.cos(a)*reach),py=(int)(cy+Math.sin(a)*reach*.8-age*.10);
            float dim=cell>=36?.34f+.05f*(i*5%4):1,fade=Mth.clamp((AFTER-age)/12f,0,1);
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            g.setColor(dim,dim,dim,fade);
            g.blit(FIRE,px-s/2,py-s/2,s,s,cell%8*32,cell/8*32,32,32,256,160);
        }
        g.setColor(1,1,1,1);
        g.pose().popPose();
    }
    private static void overlay(GuiGraphics g,Vehicle v,AirDefense.Track t,int x,int y,int w,int h,float cx,float cy,double range,float time,boolean after,boolean struck,float settle,float size){
        var font=Minecraft.getInstance().font;
        g.pose().pushPose();g.pose().translate(0,0,400);
        // Scan lines and a dark rim make it a screen.
        for(int i=y;i<y+h;i+=3)g.fill(x,i,x+w,i+1,0x12000000);
        g.fill(x,y,x+w,y+13,0xc0101214);g.fill(x,y+h-13,x+w,y+h,0xc0101214);
        int color=t.friend()?FleetScope.GREEN:struck?FleetScope.OCHRE:FleetScope.RED;
        if(!after){
            int r=(int)(size*(.62f+.5f*(1-settle)));
            corners(g,(int)cx,(int)cy,r,Math.min(h/2-15,(int)(r*.62f)),color);
            int mx=x+w/2,my=y+h/2;
            for(int s=-1;s<=1;s+=2){g.fill(mx+s*5-(s<0?5:0),my,mx+s*5+(s<0?0:5),my+1,0xb0e9ebec);g.fill(mx,my+s*5-(s<0?5:0),mx+1,my+s*5+(s<0?0:5),0xb0e9ebec);}
        }
        String name=font.plainSubstrByWidth(FleetScope.name(t).getString(),w-46);
        g.drawString(font,name,x+3,y+3,FleetScope.WHITE,false);
        String zoom="x"+Math.max(1,Math.min(99,Math.round(range/90)));
        g.drawString(font,zoom,x+w-3-font.width(zoom),y+3,FleetScope.OCHRE,false);
        Component state=struck?tr("destroyed"):after?tr("lost"):settle<1?tr("acquiring"):t.engaged()?tr("round_away"):tr("locked");
        boolean blink=!after&&t.engaged()&&(int)time/5%2==0;
        if(!blink)g.drawString(font,state,x+3,y+h-10,color,false);
        String far=Math.round(range)+" m";
        g.drawString(font,far,x+w-3-font.width(far),y+h-10,FleetScope.WHITE,false);
        if(h>=84&&!after){
            String pace=Math.round(t.motion().length()*72)+" km/h";
            g.drawString(font,pace,x+w-3-font.width(pace),y+h-23,FleetScope.WHITE,true);
        }
        g.pose().popPose();
    }
    private static void corners(GuiGraphics g,int x,int y,int rx,int ry,int color){
        int l=Math.max(4,Math.min(rx,ry)/3);
        for(int s=-1;s<=1;s+=2)for(int k=-1;k<=1;k+=2){
            int a=x+s*rx,b=y+k*ry;
            g.fill(Math.min(a,a-s*l),b,Math.max(a,a-s*l)+1,b+1,color);g.fill(a,Math.min(b,b-k*l),a+1,Math.max(b,b-k*l)+1,color);
        }
    }
    /** Grain of the picture: percent of small squares, thrown anew every tick. */
    private static void noise(GuiGraphics g,int x,int y,int w,int h,long time,int percent,int color){
        var r=new java.util.Random(time*31+7);
        int n=w*h*percent/100/9;
        for(int i=0;i<n;i++){int a=x+r.nextInt(w),b=y+r.nextInt(h);g.fill(a,b,a+3,b+1+r.nextInt(2),color);}
    }
}
