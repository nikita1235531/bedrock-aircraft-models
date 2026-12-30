package flightblocks;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;

/** Model-space dimensions in blocks. UA variants use their parent airframe's hinges. */
@EventBusSubscriber(modid="flightblocks")
final class Boarding {
    record Profile(float degrees,int ticks,double x,double top,double z) {
        float step(float progress,boolean open){
            float next=progress+(open?1f:-1f)/ticks;
            return next>.99999f?1:next<.00001f?0:next;
        }
        float angle(float progress){
            float t=progress*progress*(3-2*progress);
            return degrees*t;
        }
    }
    static Profile profile(int variant){
        return switch(variant){
            case 0,1 -> new Profile(47,39,.98,2.66,-4.18);
            case 2,3 -> new Profile(47,42,1.08,3.10,-5.9);
            case 4 -> new Profile(34,54,.96,3.12,-4.89);
            case 5 -> new Profile(44,46,.93,3.17,-4.95);
            case 6 -> new Profile(-88,36,0,1.79,-1.55);
            case 7 -> new Profile(76,38,.96,2.34,-4.46);
            case 8 -> new Profile(42,44,1.02,2.14,-2.98);
            case 9 -> new Profile(36,50,.93,2.21,-5.92);
            default -> throw new IllegalArgumentException("airframe "+variant);
        };
    }
    static boolean lateral(int id){return id==6||id==7;}
    static boolean hatch(String bone){return bone.equals("move_fb_canopy")||bone.equals("move_fb_canopy_right");}
    static float degrees(int id,String bone,float progress){
        // Side-hinged halves mirror each other. The Su-24 halves both rise about the rear arch.
        return (lateral(id)&&bone.endsWith("_right")?-1:1)*profile(id).angle(progress);
    }
    final Jet jet;
    final Profile spec;
    boolean requested,emergency;
    private ServerPlayer waiting,leaver;
    private boolean second;

    static int climbTime(Profile profile){return Climb.pace(profile.top,.062);}
    private Vec3 seated(ServerPlayer p,boolean second){
        return world(jet.eye(second)).subtract(0,p.getEyeHeight(),0);
    }
    /** From the ground beside the nose to the seat. */
    private Climb.Route route(ServerPlayer p,Vec3 start,boolean second){
        int ladder=count()==2&&start.distanceToSqr(rung(1,0))<start.distanceToSqr(rung(0,0))?1:0;
        Vec3 foot=rung(ladder,0),top=rung(ladder,1),seat=seated(p,second);
        // Cross the sill before lowering into the seat. The Su-34 crew comes up through the floor and passes between the seats.
        Vec3 over=jet.variant==6?world(new Vec3(0,3.51,-4.68)).subtract(0,p.getEyeHeight(),0):top.lerp(seat,.5).add(0,.17,0);
        int side=jet.variant==6?0:ladder==1&&jet.variant!=4?-1:1,approach=Climb.pace(start.distanceTo(foot),.115),climb=climbTime(spec);
        return new Climb.Route(new Vec3[]{start,foot,top,over,seat},new int[]{approach,climb,Math.max(15,Climb.pace(top.distanceTo(over),.045)),Math.max(15,Climb.pace(over.distanceTo(seat),.045))},
            jet.getYRot(),side,jet.variant==6?approach:approach+climb-4,false,false);
    }
    Boarding(Jet j){jet=j;spec=profile(j.variant);}
    boolean ready(){return jet.hood==1&&requested;}
    boolean parked(){return jet.onGround()&&jet.gear>.95f&&jet.flight.velocity.length()<.1;}
    private int count(){return jet.variant>=2&&jet.variant<=4?2:1;}
    private Vec3 world(Vec3 local){
        return jet.position().add(Jet.transform(local,Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
    }
    Vec3 rung(int index,double t){
        boolean bottom=jet.variant==6;
        double side=index==1&&jet.variant!=4?-1:1;
        double x=bottom?0:side*(spec.x+(index==1&&jet.variant==4?.46:0)+.43*(1-t));
        double z=spec.z+(index==1&&jet.variant==4?1.49:0)+(bottom?-.35*(1-t):0);
        return world(new Vec3(x,(spec.top-LandingGear.settle(jet.variant,jet.gear))*t,z));
    }
    // The cockpit is several blocks ahead of the vanilla four-block body hitbox.
    static Jet target(Player player){
        Vec3 a=player.getEyePosition(),end=a.add(player.getLookAngle().scale(player.entityInteractionRange()));
        var wall=player.level().clip(new ClipContext(a,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        double limit=a.distanceToSqr(wall.getLocation());
        Jet closest=null;
        for(var j:player.level().getEntitiesOfClass(Jet.class,new AABB(a,end).inflate(9),v->v.bot==null&&v.isAlive())){
            Boarding b=j.boarding;
            for(int i=-1;i<b.count();i++){
                AABB box;
                if(i<0){
                    Vec3 eye=b.world(j.eye(false));
                    box=AABB.ofSize(eye,1.85,1.5,1.85);
                }else if(j.hood>.01f||j.variant==6)box=new AABB(b.rung(i,0),b.rung(i,1)).inflate(.34);
                else continue;
                Vec3 hit=box.contains(a)?a:box.clip(a,end).orElse(null);
                if(hit!=null&&a.distanceToSqr(hit)<limit){limit=a.distanceToSqr(hit);closest=j;}
            }
        }
        return closest;
    }
    void toggle(ServerPlayer p){
        if(!parked()){Avionics.note(p,"Открытие доступно на стоянке");return;}
        waiting=leaver=null;
        requested=!requested;
    }
    /** One click: the canopy opens and the player climbs as soon as it is out of the way. */
    void use(ServerPlayer p){
        if(!parked()||p.isPassenger()||p.isSpectator()||p.isShiftKeyDown()||Climb.busy(p)||jet.bot!=null||!jet.canAddPassenger(p))return;
        double reach=Math.min(p.distanceToSqr(rung(0,0)),p.distanceToSqr(rung(1,0)));
        if(reach>12){Avionics.note(p,jet.variant==6?"Подойдите к лестнице за носовым колесом":"Подойдите к носу самолёта");return;}
        requested=true;
        waiting=p;
        if(!ready())Avionics.note(p,"Открываю кабину");
    }
    /** Shift in the seat of a parked aircraft: open up and climb down. */
    void leave(ServerPlayer p){
        if(!parked()||jet.power>.02f){if(leaver!=p)Avionics.note(p,"Выход на стоянке, тяга 0%");return;}
        if(leaver==p)return;
        leaver=p;requested=true;
        if(!ready())Avionics.note(p,"Открываю кабину");
    }
    private boolean free(){return ready()&&jet.isAlive();}
    void tick(){
        if(!parked()){requested=false;waiting=leaver=null;}
        jet.hood=spec.step(jet.hood,requested);
        if(!ready())return;
        if(waiting!=null){
            var p=waiting;waiting=null;
            if(!p.isAlive()||p.isRemoved()||p.level()!=jet.level()||p.isPassenger()||!jet.canAddPassenger(p)
                ||Math.min(p.distanceToSqr(rung(0,0)),p.distanceToSqr(rung(1,0)))>16)return;
            second=jet.isVehicle();
            Climb.start(p,jet,route(p,p.position(),second),()->free()&&second==jet.isVehicle()&&jet.canAddPassenger(p),()->{
                if(p.startRiding(jet))requested=false;
            });
        }
        if(leaver!=null){
            var p=leaver;leaver=null;
            if(p.getVehicle()!=jet)return;
            boolean rear=p!=jet.getFirstPassenger();
            emergency=true;p.stopRiding();emergency=false;
            Vec3 seat=seated(p,rear);
            p.teleportTo(seat.x,seat.y,seat.z);
            Climb.start(p,jet,route(p,rung(0,0).add(rung(0,0).subtract(rung(0,1)).multiply(1,0,1).normalize().scale(.9)),rear).back(p.getYRot()),this::free,()->{
                if(!jet.isVehicle())requested=false;
            });
        }
    }
    @SubscribeEvent public static void lock(EntityMountEvent event){
        if(!event.isDismounting()||!(event.getEntityMounting() instanceof Player p)||!p.isAlive()||!p.isShiftKeyDown())return;
        if(event.getEntityBeingMounted() instanceof Jet j&&j.isAlive()&&!j.boarding.emergency){
            event.setCanceled(true);
            if(p instanceof ServerPlayer pilot)j.boarding.leave(pilot);
        }else if(event.getEntityBeingMounted() instanceof Vehicle v&&v.isAlive()&&v.cab!=null&&!v.leaving){
            event.setCanceled(true);
            if(p instanceof ServerPlayer driver)v.leave(driver);
        }
    }
}
