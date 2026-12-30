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
    record Profile(float degrees,int ticks) {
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
            case 0,1 -> new Profile(45,39);
            case 2,3 -> new Profile(84,42);
            case 4 -> new Profile(40,54);
            case 5 -> new Profile(38,46);
            case 6 -> new Profile(-88,36);
            case 7 -> new Profile(78,38);
            case 8 -> new Profile(40,44);
            case 9 -> new Profile(30,50);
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

    /** The first on board flies. */
    private Mount way(ServerPlayer p,int seat,boolean leaving){
        int craft=Mount.craft(jet.variant),door=Mount.door(craft,seat);
        return new Mount(jet.getId(),jet.position(),jet.getYRot(),jet.getXRot(),jet.roll,craft,seat,door,leaving?world(Mount.exit(craft,seat,door)):p.position(),leaving);
    }
    Boarding(Jet j){jet=j;spec=profile(j.variant);}
    boolean ready(){return jet.hood==1&&requested;}
    boolean parked(){return jet.onGround()&&jet.gear>.95f&&jet.flight.velocity.length()<.1;}
    private int count(){return jet.variant>=2&&jet.variant<=4?2:1;}
    private Vec3 world(Vec3 local){
        return jet.position().add(Jet.transform(local,Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
    }
    private Vec3 local(Vec3 at){
        return Jet.transform(at.subtract(jet.position()),Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll).conjugate());
    }
    /** Where the way to a seat begins, on the ground. */
    Vec3 foot(int seat){return world(Mount.foot(Mount.craft(jet.variant),seat));}
    /** Along the ladder of a seat, 0 at the ground and 1 at the sill. */
    private Vec3 rung(int seat,double t){
        Vec3 f=Mount.foot(Mount.craft(jet.variant),seat);
        return world(jet.variant==6?new Vec3(0,2*t,f.z+.45+.4*t):new Vec3(f.x*(.8-.2*t),(jet.eye(seat>0).y-.4)*t,f.z));
    }
    /** Close enough to the ladder and on its side of the nose, so that nobody walks through the fuselage. */
    private boolean near(ServerPlayer p,int seat,double reach){
        Vec3 f=Mount.foot(Mount.craft(jet.variant),seat),at=local(p.position());
        return at.subtract(f).horizontalDistanceSqr()<reach&&Math.abs(at.y)<1.6&&(jet.variant==6||at.x*Math.signum(f.x)>.3);
    }
    private int next(){return jet.isVehicle()?1:0;}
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
        if(!near(p,next(),14)){
            Avionics.note(p,jet.variant==6?"Подойдите к лестнице за носовым колесом":next()==0?"Подойдите к лестнице у левого борта"
                :jet.variant==4?"Место лётчика занято, подойдите ко второй лестнице слева":"Место лётчика занято, подойдите к правому борту");
            return;
        }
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
                ||!near(p,next(),18))return;
            second=jet.isVehicle();
            Climb.start(p,jet,way(p,next(),false),()->free()&&second==jet.isVehicle()&&jet.canAddPassenger(p),()->{
                if(p.startRiding(jet))requested=false;
            });
        }
        if(leaver!=null){
            var p=leaver;leaver=null;
            if(p.getVehicle()!=jet)return;
            boolean rear=p!=jet.getFirstPassenger();
            emergency=true;p.stopRiding();emergency=false;
            var way=way(p,rear?1:0,true);
            Vec3 at=way.at(0);
            p.teleportTo(at.x,at.y,at.z);
            Climb.start(p,jet,way,this::free,()->{
                if(!jet.isVehicle())requested=false;
            });
        }
    }
    @SubscribeEvent public static void lock(EntityMountEvent event){
        if(!event.isDismounting()||!(event.getEntityMounting() instanceof Player p)||!p.isAlive()||!p.isShiftKeyDown())return;
        if(event.getEntityBeingMounted() instanceof Jet j&&j.isAlive()&&!j.boarding.emergency){
            event.setCanceled(true);
            if(p instanceof ServerPlayer pilot)j.boarding.leave(pilot);
        }else if(event.getEntityBeingMounted() instanceof Vehicle v&&v.isAlive()&&v.cab&&!v.leaving){
            event.setCanceled(true);
            if(p instanceof ServerPlayer driver)v.leave(driver);
        }
    }
}
