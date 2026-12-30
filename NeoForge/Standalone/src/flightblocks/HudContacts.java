package flightblocks;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import static flightblocks.Deck.*;

/** Capture the actual world projection before Minecraft switches to orthographic GUI coordinates. */
final class HudContacts {
    private static final Matrix4f clip=new Matrix4f();
    private static Vec3 eye;
    private static float partial;
    private static int carrier=-1;
    static void frame(RenderLevelStageEvent event,Jet j){
        carrier=j==null?-1:j.getId();
        if(j==null)return;
        clip.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        eye=event.getCamera().getPosition();
        partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
    }
    private final HudInk ink;
    private final HudLayout ui;
    private final Jet jet;
    private final float[] xs=new float[14],ys=new float[14];
    private int used;
    private HudLayout.Point locked;
    private Vec3 trackVelocity;
    private static final int HOSTILE=0xffd8564a, FRIEND=0xffb7bfc4;
    private HudContacts(HudInk ink,HudLayout ui,Jet j){this.ink=ink;this.ui=ui;jet=j;}

    static String distance(double d){
        if(d<1000)return Math.round(d)+" m";
        long n=Math.round(d/10);
        return (n/100)+"."+(n%100<10?"0":"")+(n%100)+" km";
    }
    private static HudLayout.Point project(Vec3 vector,HudLayout ui){
        var p=clip.transform(new Vector4f((float)vector.x,(float)vector.y,(float)vector.z,1));
        if(p.w<.01f||!p.isFinite())return null;
        float x=(1+p.x/p.w)*ui.width()/2,y=(1-p.y/p.w)*ui.height()/2;
        return x<12||x>ui.width()-12||y<44||y>ui.height()-44?null:new HudLayout.Point(x,y);
    }
    static void gunSight(HudInk ink,HudLayout ui,Jet j){
        if(carrier!=j.getId()||eye==null)return;
        var rotation=j.rotation(partial);
        var muzzle=j.getPosition(partial).add(Jet.transform(Cannon.muzzle(j.variant),rotation));
        var direction=rotation.transform(new org.joml.Vector3f(0,0,-1));
        Vec3 aim=muzzle.add(GunBallistics.sight(new Vec3(direction.x,direction.y,direction.z),j.flightVelocity())).subtract(eye);
        var nose=project(aim,ui);
        if(Pursuit.enabled&&j.flightVelocity().lengthSqr()>.2){
            var vector=project(j.flightVelocity().normalize().scale(256),ui);
            if(vector!=null&&(nose==null||Math.hypot(nose.x()-vector.x(),nose.y()-vector.y())>14)){
                float x=vector.x(),y=vector.y();
                ink.ring(x,y,4,ACCENT);
                ink.stroke(x-11,y,x-4,y,ACCENT);ink.stroke(x+4,y,x+11,y,ACCENT);
                ink.stroke(x,y-4,x,y-9,ACCENT);
            }
        }
        if(nose==null||j.systems.rounds==0)return;
        float x=nose.x(),y=nose.y();
        if(Pursuit.enabled){
            ink.ring(x,y,7,WHITE);
            ink.stroke(x-12,y,x-7,y,WHITE);ink.stroke(x+7,y,x+12,y,WHITE);
            ink.stroke(x,y+7,x,y+11,WHITE);
        }
        ink.line(x-1,y,x+1,y,2,WHITE);
        if(j.systems.gunHit>0)for(int dx:new int[]{-1,1})for(int dy:new int[]{-1,1})
            ink.stroke(x+3*dx,y+3*dy,x+6*dx,y+6*dy,GOLD);
    }
    private void mark(Vec3 world,String name,String pilot,int color,boolean selected,boolean pin){
        Vec3 delta=world.subtract(eye);
        Vector4f p=clip.transform(new Vector4f((float)delta.x,(float)delta.y,(float)delta.z,1));
        if(!p.isFinite())return;
        int cx=ui.width()/2,cy=ui.height()/2;
        float dx=p.x*cx,dy=-p.y*cy;
        if(p.w>.01f){dx/=p.w;dy/=p.w;}
        else if(selected){
            if(Math.abs(dx)+Math.abs(dy)<.01f)dy=1;
            float k=ui.width()/(float)Math.hypot(dx,dy);
            dx*=k;dy*=k;
        }else return;
        if(selected){
            locked=new HudLayout.Point(dx,dy);
            if(p.w<=.01f||Math.abs(dx)>cx-22||Math.abs(dy)>cy-28){
                String contact=name+"  "+distance(world.distanceTo(jet.position()));
                ink.label(contact,ui.stripX()+65,ui.contactY(),HudLayout.fitStrip(font().width(contact),.85f),HOSTILE);
            }
        }
        float x=cx+dx,y=cy+dy;
        if(p.w<=.01f||x<22||x>ui.width()-22||y<21||y>ui.height()-28)return;
        if(x<ui.mapX()+ui.side()+10&&y<ui.mapY()+ui.side()+18 ||
           x>ui.stripX()-30&&y>ui.bayY()-14 ||
           x<ui.dialRadius()*2+30&&y>ui.height()-ui.dialRadius()*2-30)return;
        if(pin)ink.box(x-3,y-3,6,6,color);
        else if(selected&&jet.systems.locked<0)ink.box(x-12,y-12,24,24,GOLD);
        else if(selected){
            int green=FlightHud.TRACK;
            ink.box(x-12,y-12,24,24,green);
            if(jet.systems.weapon().mode==Weapon.Mode.IR)ink.ring(x,y,11,FlightHud.SEEK);
            float info=x>ui.width()-83?x-44:x+44;
            ink.label(distance(world.distanceTo(jet.position())),info,y-10,.86f,green);
            if(trackVelocity!=null){
                ink.label(FlightScale.kmh(trackVelocity.length())+" km/h",info,y+2,.86f,green);
                // Project the relative motion of the contact, independent of weapon type.
                var drift=project(delta.add(trackVelocity.subtract(jet.flightVelocity()).scale(8)),ui);
                if(drift!=null&&Math.hypot(drift.x()-x,drift.y()-y)>18){
                    ink.ring(drift.x(),drift.y(),3.5f,green);
                }
            }
        }
        else ink.diamond(x,y,3.5f,color);
        if(used==xs.length)return;
        for(int i=0;i<used;i++)if(Math.abs(xs[i]-x)<55&&Math.abs(ys[i]-y)<35)return;
        xs[used]=x;ys[used++]=y;
        float gap=Math.abs(dx)<32&&Math.abs(dy)<32?21:selected?14:8;
        if(!pin)gap=Math.max(gap,Math.min(34,1500/Math.max(1,p.w)));
        if(y<46&&Math.abs(dx)<ui.compassHalf()+20)return;
        if(!pilot.isEmpty())ink.label(pilot,x,y-gap-16,.78f,color);
        ink.label(name,x,y-gap-7,.8f,color);
        float rangeY=y+gap;
        if(Math.abs(dx)<34&&Math.abs(rangeY-cy)<23)rangeY=cy+23;
        if(!selected||jet.systems.locked<0)ink.label(distance(world.distanceTo(jet.position())),x,rangeY,.78f,color);
    }
    private void contact(Avionics.Echo e,boolean selected){
        var entity=jet.level().getEntity(e.id());
        if(entity!=null && (!entity.isAlive()||entity.isInvisibleTo(Minecraft.getInstance().player)))return;
        Vec3 pos=entity==null?new Vec3(e.x(),e.y(),e.z()):entity.getPosition(partial);
        String pilot=entity instanceof Jet&&entity.hasCustomName()?fit(entity.getName().getString(),65):"";
        if(e.kind()>=0){
            pos=pos.add(0,Jet.AXIS,0);
            if(entity!=null && entity.getFirstPassenger() instanceof net.minecraft.world.entity.player.Player p
                && !p.isInvisibleTo(Minecraft.getInstance().player))pilot=fit(p.getName().getString(),65);
        }
        if(selected){
            if(entity instanceof Jet target)trackVelocity=target.flightVelocity();
            else if(entity!=null)trackVelocity=entity.getDeltaMovement();
            else for(var previous:jet.systems.previousContacts)if(previous.id()==e.id()){
                // Radar snapshots are five server ticks apart, even beyond entity range.
                trackVelocity=new Vec3(e.x()-previous.x(),e.y()-previous.y(),e.z()-previous.z()).scale(.2);
                break;
            }
        }
        boolean objective=e.id()==jet.systems.mission.contact;
        mark(pos,e.label(),objective?tr("objective"):pilot,objective?GOLD:e.selectable()||selected?HOSTILE:FRIEND,selected,false);
    }
    static HudLayout.Point draw(HudInk ink,HudLayout ui,Jet jet){
        if(carrier!=jet.getId()||eye==null)return null;
        HudContacts view=new HudContacts(ink,ui,jet);
        var s=jet.systems;
        int lock=s.airSelected()?(s.locked>=0?s.locked:s.seeker.candidate):-1;
        for(var e:s.contacts)if(e.id()==lock){view.contact(e,true);break;}
        if(s.target!=null&&s.weapon().ground())view.mark(s.target.getCenter(),"XYZ","",GOLD,false,true);
        if(s.waypoint!=null)view.mark(s.waypoint.getCenter(),"NAV","",GOLD,false,true);
        // Aircraft first: there is room for a few labels only. Then the missiles and bombs that can be shot at.
        for(int pass=0;pass<2;pass++)
            for(var e:s.contacts)if(e.id()!=lock&&e.id()!=jet.getId()&&!e.own()&&(pass==0?e.kind()>=0:e.kind()<0&&e.selectable()))
                view.contact(e,false);
        return view.locked;
    }
}
