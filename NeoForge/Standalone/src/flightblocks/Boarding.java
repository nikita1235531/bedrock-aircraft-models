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
            case 6 -> new Profile(-88,36,0,1.79,-2.97);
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
    private ServerPlayer climber;
    private int ladder,step,approachTicks,seatTicks;
    private boolean second;
    int climberId(){return climber==null?-1:climber.getId();}

    // A short acceleration ramp at each end with a constant climbing pace in between.
    static double travel(double t){
        if(t<=0)return 0;
        if(t>=1)return 1;
        if(t>.5)return 1-travel(1-t);
        return (t<.2?2.5*t*t:t-.1)/.8;
    }
    static int duration(double distance){
        return Math.max(8,(int)Math.ceil(distance*10));
    }
    static Vec3 path(Vec3 start,Vec3 foot,Vec3 top,Vec3 seat,int tick,int approach,int climb,int settle){
        if(tick<=approach)return start.lerp(foot,travel((double)tick/approach));
        tick-=approach;
        if(tick<=climb)return foot.lerp(top,travel((double)tick/climb));
        double t=travel((double)(tick-climb)/settle);
        // Cross the sill before lowering the viewpoint into the seat.
        return top.lerp(seat,t).add(0,.14*4*t*(1-t),0);
    }
    static int climbTime(Profile profile){return (int)Math.ceil(profile.top*19);}
    static Vec3 hatchPath(Vec3 top,Vec3 seat,Vec3 aisle,double time){
        // Keep the eye below the roof. Cross the seat backs through the middle.
        double t=travel(time);
        double shift=travel((time-.78)/.22);
        return top.lerp(aisle,t).add(seat.subtract(aisle).scale(shift));
    }
    void writeClimb(net.minecraft.nbt.CompoundTag tag){
        if(climber==null)return;
        tag.putInt("climber",climber.getId());
        tag.putInt("step",step-approachTicks);
        tag.putInt("approach",approachTicks);
        tag.putInt("settle",seatTicks);
        tag.putInt("side",jet.variant==6?0:ladder==1&&jet.variant!=4?-1:1);
    }
    private Vec3 seated(ServerPlayer p){
        return world(jet.eye(second)).subtract(0,p.getEyeHeight(),0);
    }
    private Vec3 start,last;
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
        double z=spec.z+(index==1&&jet.variant==4?1.49:0)+(bottom?.38*(1-t):0);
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
        if(climber==null)requested=!requested;
    }
    void use(ServerPlayer p){
        if(!parked()||p.isPassenger()||p.isSpectator()||p.isShiftKeyDown()||climber!=null||jet.bot!=null)return;
        if(!requested){requested=true;Avionics.note(p,"Открытие кабины");return;}
        if(!ready()||!jet.canAddPassenger(p))return;
        ladder=count()==2&&p.distanceToSqr(rung(1,0))<p.distanceToSqr(rung(0,0))?1:0;
        if(p.distanceToSqr(rung(ladder,0))>2.25){
            Avionics.note(p,jet.variant==6?"Подойдите к лестнице за носовым колесом":"Подойдите к лестнице и нажмите ПКМ");
            return;
        }
        start=last=p.position();climber=p;step=0;
        second=jet.isVehicle();
        approachTicks=duration(start.distanceTo(rung(ladder,0)));
        seatTicks=jet.variant==6?42:duration(rung(ladder,1).distanceTo(seated(p))+.28)+8;
        jet.syncSystems();
    }
    void tick(){
        if(!parked())requested=false;
        jet.hood=spec.step(jet.hood,requested);
        ServerPlayer p=climber;
        if(p==null)return;
        if(!ready()||second!=jet.isVehicle()||!p.isAlive()||p.isRemoved()||p.level()!=jet.level()||p.isPassenger()||p.isShiftKeyDown()
                ||p.position().distanceToSqr(last)>1||!jet.canAddPassenger(p)){
            climber=null;return;
        }
        int climb=climbTime(spec);
        Vec3 next=path(start,rung(ladder,0),rung(ladder,1),seated(p),++step,approachTicks,climb,seatTicks);
        int progress=step-approachTicks;
        if(jet.variant==6&&progress>climb){
            Vec3 aisle=world(new Vec3(0,3.51,-4.68)).subtract(0,p.getEyeHeight(),0);
            next=hatchPath(rung(0,1),seated(p),aisle,(progress-climb)/(double)seatTicks);
        }
        Vec3 delta=next.subtract(p.position());
        if(!jet.level().noCollision(p,p.getBoundingBox().expandTowards(delta).deflate(.005))){
            climber=null;Avionics.note(p,"Лестница перекрыта");return;
        }
        p.teleportTo(next.x,next.y,next.z);
        p.resetFallDistance();last=next;
        if(step>=approachTicks+climb+seatTicks){
            climber=null;
            if(p.startRiding(jet)){
                requested=false;
                if(p.isCreative()&&jet.getFirstPassenger()==p){
                    jet.systems.refill();
                    jet.syncSystems();
                    Avionics.note(p,"Вооружение загружено");
                }
            }
        }
    }
    @SubscribeEvent public static void lock(EntityMountEvent event){
        if(event.isDismounting()&&event.getEntityBeingMounted() instanceof Jet j
                &&event.getEntityMounting() instanceof Player p&&p.isAlive()&&j.isAlive()
                &&!j.boarding.emergency&&p.isShiftKeyDown()&&j.hood<1)
            event.setCanceled(true);
    }
}
