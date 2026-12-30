package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Screen overlay of ground vehicles: state, ammunition, the small radar and the gun sight. */
final class StationHud {
    static boolean sight;
    private static float zoom=1;
    private static Component tr(String key,Object... args){return Component.translatable("flightblocks.sam."+key,args);}
    static Vehicle station(Minecraft mc){
        return mc.player!=null&&mc.player.getVehicle() instanceof Vehicle v&&v.sam()?v:null;
    }
    static void tick(Minecraft mc){
        var v=station(mc);
        if(v==null||v.slots()==0||!v.armed())sight=false;
        if(v==null)FleetScope.reset();
        zoom+=((sight?.30f:1)-zoom)*.3f;
    }
    static float zoom(){return zoom;}
    /** The sight rides on the turret, a little above the launcher. */
    static Client.View view(Vehicle v,float t){
        float yaw=v.getViewYRot(t)+Mth.rotLerp(t,v.oldTurret,v.seenTurret),pitch=-Mth.lerp(t,v.oldTilt,v.seenTilt);
        Vec3 at=v.getPosition(t).add(v.mount().subtract(v.position())).add(0,v.tor()?2.05:.95,0).add(Vec3.directionFromRotation(v.tor()?0:pitch,yaw).scale(v.tor()?2.5:1.4));
        var target=FleetScope.track(v,v.target());
        if(target!=null){
            // Follow the target itself. The launcher leads it.
            Vec3 d=FleetScope.at(target,t).subtract(at);
            yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
        }
        return new Client.View(at,yaw,pitch,0);
    }
    static boolean draw(Minecraft mc,GuiGraphics g,float partial){
        var v=station(mc);
        if(v==null)return false;
        var font=mc.font;
        String state=!v.healthy()?"broken":v.lift()<40?v.deploying()?"deploying":v.lift()==0?"stowed":"folding":!v.armed()?"silent":v.target()>=0?"locked":"search";
        var target=FleetScope.track(v,v.target());
        int color=state.equals("search")||state.equals("locked")?FleetScope.GREEN:FleetScope.OCHRE;
        Component name=v.getName(),status=tr(state),mode=tr(v.fireMode()==2?v.radar()?"scan":"auto":v.fireMode()==1?"assist":"manual");
        Component hint=tr(!v.commands(mc.player)?"hint_driver":v.lift()<40?v.seat(mc.player)>0?"hint_operator":"hint_deploy":!v.armed()?"hint_radar":v.radar()?"hint_dome":target==null?"hint_search":v.pantsir()?"hint_guns":"hint_fire");
        int w=Math.max(150,Math.max(font.width(hint),font.width(name)+font.width(status)+16)+14),h=v.radar()?38:v.air.spec.shells()>0?60:50;
        g.fill(7,7,7+w,7+h,0xd2141617);g.fill(7,7,9,7+h,color);
        g.drawString(font,name,14,12,FleetScope.WHITE,false);
        g.drawString(font,status,w+1-font.width(status),12,color,false);
        g.drawString(font,mode,14,23,FleetScope.OCHRE,false);
        String pace=Math.round(Math.abs(v.travel-v.previousTravel)*72)+" km/h";
        g.drawString(font,pace,w+1-font.width(pace),23,FleetScope.GREY,false);
        g.drawString(font,hint,14,34,FleetScope.GREY,false);
        if(!v.radar()){
            int n=v.slots(),each=Math.min(9,(w-20)/n);
            for(int i=0;i<n;i++)g.fill(14+i*each,46,14+i*each+each-2,53,i<v.rounds()?FleetScope.OCHRE:0xff3a3e42);
            if(v.air.spec.shells()>0){
                g.fill(14,57,w,61,0xff3a3e42);
                g.fill(14,57,14+(w-14)*v.shells()/v.air.spec.shells(),61,v.shells()<200?FleetScope.RED:0xffb7bfc4);
            }
        }
        if(v.armed()){
            int r=Math.clamp(g.guiHeight()/6,31,54);
            FleetScope.draw(g,v,g.guiWidth()-r-10,r+10,r,Math.max(v.radar()?512:256,FleetScope.fit(v)),false,partial);
            // A small copy of the tracking camera under the radar while there is something to see.
            if(!v.radar()&&!sight&&TargetCamera.busy(v)){int cw=2*r,ch=cw*3/4;TargetCamera.draw(g,v,g.guiWidth()-cw-10,2*r+18,cw,ch,partial);}
        }
        if(sight)reticle(g,mc,v,target);
        return true;
    }
    private static void reticle(GuiGraphics g,Minecraft mc,Vehicle v,AirDefense.Track t){
        int x=g.guiWidth()/2,y=g.guiHeight()/2,c=t==null?FleetScope.GREY:FleetScope.RED,r=26;
        for(int s=-1;s<=1;s+=2){
            g.fill(x+s*r-(s>0?8:0),y-r,x+s*r+(s>0?0:8),y-r+1,c);g.fill(x+s*r-(s>0?8:0),y+r,x+s*r+(s>0?0:8),y+r+1,c);
            g.fill(x+s*r,y-r,x+s*r+1,y-r+8,c);g.fill(x+s*r,y+r-8,x+s*r+1,y+r+1,c);
            g.fill(x+s*5-(s<0?6:0),y,x+s*5+(s<0?0:6),y+1,c);g.fill(x,y+s*5-(s<0?6:0),x+1,y+s*5+(s<0?0:6),c);
        }
        if(t==null)return;
        double d=t.pos().distanceTo(v.position());
        var line=Component.empty().append(FleetScope.name(t)).append("  "+Math.round(d)+" m  "+Math.round(t.motion().length()*72)+" km/h");
        g.drawCenteredString(mc.font,line,x,y+r+8,FleetScope.WHITE);
        boolean guns=v.air.spec.guns()>0&&d<=v.air.spec.guns(),missile=v.rounds()>0&&d>=v.air.spec.near()&&d<=v.air.spec.reach();
        g.drawCenteredString(mc.font,tr(missile?"ready_missile":guns?"ready_guns":"out_of_zone"),x,y+r+19,missile||guns?FleetScope.GREEN:FleetScope.OCHRE);
    }
}
