package flightblocks;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.UUID;

/** Short-lived training partners. Only the pilot who spawned one can receive its practice shots. */
@EventBusSubscriber(modid="flightblocks")
public final class TrainingBot {
    private int evadeUntil, dodge;
    private final UUID owner;
    private final Jet leader;
    private final TrainingRoute role;
    private int ready;
    private boolean mission;
    private TrainingBot(ServerPlayer pilot,Jet leader,TrainingRoute role){
        this.owner=pilot.getUUID();
        this.leader=leader;
        this.role=role;
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        var root=Commands.literal("fbtest").requires(s->s.hasPermission(2));
        root.then(Commands.literal("fire").executes(c->{
            ServerPlayer p=c.getSource().getPlayerOrException();
            if(p.isCreative()&&p.getVehicle() instanceof Jet j&&j.getFirstPassenger()==p){
                j.systems.engines.hit(0,18,true);j.syncSystems();
                return 1;
            }
            p.sendSystemMessage(Component.literal("Для теста пожара нужен творческий режим и место пилота."));
            return 0;
        }));
        var fires=Commands.literal("burn");
        for(int i=0;i<Blaze.TANKS;i++){
            int tank=i;
            fires.then(Commands.literal(i==0?"left":i==1?"right":"tank").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                if(!(p.getVehicle() instanceof Jet j)||j.getFirstPassenger()!=p){p.sendSystemMessage(Component.literal("Сядьте на место пилота."));return 0;}
                j.systems.blaze.ignite(tank);j.syncSystems();
                return 1;
            }));
        }
        root.then(fires);
        root.then(missiles());
        root.then(Commands.literal("clear").executes(c->clear(c.getSource().getPlayerOrException(),null)));
        for(TrainingRoute role:TrainingRoute.values()){
            var mode=Commands.literal(role.name().toLowerCase(java.util.Locale.ROOT))
                .executes(c->spawn(c.getSource().getPlayerOrException(),role,role==TrainingRoute.TARGET?0:5));
            for(int i=0;i<FlightBlocks.IDS.length;i++){
                int variant=i;
                mode.then(Commands.literal(FlightBlocks.IDS[i])
                    .executes(c->spawn(c.getSource().getPlayerOrException(),role,variant)));
            }
            root.then(mode);
        }
        event.getDispatcher().register(root);
    }

    /** /fbtest missile [type] [distance] [height] [count]: targets for air defence, from the direction of view. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> missiles(){
        var node=Commands.literal("missile").executes(c->missile(c.getSource(),Weapon.STORM,DISTANCE,HEIGHT,1));
        for(var w:Weapon.values()){
            if(w.station()||w==Weapon.KAB500)continue;
            node.then(Commands.literal(w.id).executes(c->missile(c.getSource(),w,DISTANCE,HEIGHT,1))
                .then(Commands.argument("distance",IntegerArgumentType.integer(60,12000))
                    .executes(c->missile(c.getSource(),w,IntegerArgumentType.getInteger(c,"distance"),HEIGHT,1))
                    .then(Commands.argument("height",IntegerArgumentType.integer(5,400))
                        .executes(c->missile(c.getSource(),w,IntegerArgumentType.getInteger(c,"distance"),IntegerArgumentType.getInteger(c,"height"),1))
                        .then(Commands.argument("count",IntegerArgumentType.integer(1,12))
                            .executes(c->missile(c.getSource(),w,IntegerArgumentType.getInteger(c,"distance"),IntegerArgumentType.getInteger(c,"height"),IntegerArgumentType.getInteger(c,"count")))))));
        }
        return node;
    }
    private static final int DISTANCE=400,HEIGHT=60;
    private static int missile(net.minecraft.commands.CommandSourceStack source,Weapon w,int distance,int height,int count){
        int n=Missile.drill(source.getLevel(),w,source.getPosition(),source.getRotation().y,distance,height,count,source.getPlayer());
        if(n==0){source.sendFailure(Component.literal("Ракета не запущена: точка за границей мира."));return 0;}
        source.sendSuccess(()->Component.literal("Ракета-мишень "+w.label+" × "+n+": "+distance+" бл. впереди, высота "+height+", "
            +Math.round(Missile.drillSpeed(w)*72)+" км/ч. Урона нет. Убрать: /fbtest clear"),false);
        return n;
    }

    private static int clear(ServerPlayer p,TrainingRoute role){
        int count=0;
        for(var level:p.serverLevel().getServer().getAllLevels()){
            var bots=level.getEntitiesOfClass(Jet.class,p.getBoundingBox().inflate(512),
                j->j.bot!=null&&!j.bot.mission&&j.bot.owner.equals(p.getUUID())&&(role==null||j.bot.role==role));
            for(Jet j:bots){j.discard();count++;}
        }
        if(role==null){
            int targets=0;
            for(var level:p.serverLevel().getServer().getAllLevels())targets+=Missile.clearDrills(level);
            Avionics.note(p,"Удалено ботов: "+count+", ракет-мишеней: "+targets);
        }
        return count;
    }

    private Vec3 offset(int tick,int variant){
        if(!mission)return role.offset(tick,variant,ready,tick<evadeUntil?dodge:0)
            .yRot(-leader.getYRot()*Mth.DEG_TO_RAD);
        double ahead=-37;
        double side=-16;
        if(role==TrainingRoute.TARGET){
            side=19*Math.sin(tick*.031)+5*Math.sin(tick*.073);
            ahead=60+17*Math.cos(tick*.021);
        }
        return new Vec3(side,5+2*Math.sin(tick*.026),ahead).yRot(-leader.getYRot()*Mth.DEG_TO_RAD);
    }
    private static int spawn(ServerPlayer p,TrainingRoute role,int variant){
        if(!(p.getVehicle() instanceof Jet leader)||leader.getFirstPassenger()!=p||leader.onGround()){
            p.sendSystemMessage(Component.literal("Для тренировки взлетите за пилота."));
            return 0;
        }
        return create(p,leader,role,variant,false)==null?0:1;
    }
    static Jet partner(ServerPlayer p,Jet leader,boolean chase,int variant){
        return create(p,leader,chase?TrainingRoute.IR:TrainingRoute.TARGET,variant,true);
    }
    void destroyed(Jet jet){if(mission)leader.systems.mission.destroyed(jet);}
    private static Jet create(ServerPlayer p,Jet leader,TrainingRoute role,int variant,boolean mission){
        var level=p.serverLevel();
        Jet j=FlightBlocks.types.get(variant).get().create(level);
        if(j==null)return null;
        j.bot=new TrainingBot(p,leader,role);
        j.systems.refill();
        j.bot.mission=mission;
        Vec3 start=j.bot.offset(0,variant);
        boolean found=false;
        for(int step=10;step>=(mission?10:4);step--){
            Vec3 pos=leader.position().add(start.multiply(step*.1,1,step*.1));
            j.moveTo(pos.x,pos.y,pos.z,leader.getYRot(),0);
            if(level.hasChunkAt(j.blockPosition())&&(mission||level.isPositionEntityTicking(j.blockPosition()))
                    &&level.getWorldBorder().isWithinBounds(j.blockPosition())
                    &&level.noCollision(j,j.getBoundingBox().inflate(4))){
                found=true;
                break;
            }
        }
        if(!found){
            if(!mission)p.sendSystemMessage(Component.literal("Нет места для бота. Наберите высоту и повторите."));
            return null;
        }
        j.down=false;j.gear=j.oldGear=0;
        j.flight.velocity.set(leader.flight.velocity);
        j.setCustomName(Component.literal("BOT "+role));
        if(role!=TrainingRoute.TARGET)j.systems.gunMode=false;
        if(role!=TrainingRoute.TARGET)j.systems.selected=Weapon.shortcut(variant,role==TrainingRoute.IR?84:82);
        if(!mission)clear(p,role);
        if(!level.addFreshEntity(j))return null;
        if(!mission)Avionics.note(p,"BOT "+role+" • "+FlightBlocks.NAMES[variant]+" • "+Math.round(j.distanceTo(leader))+" бл. • /fbtest clear");
        return j;
    }

    boolean freeTraining(){return !mission;}

    boolean active(){
        return leader.isAlive()&&leader.getFirstPassenger() instanceof ServerPlayer pilot&&pilot.getUUID().equals(owner);
    }
    boolean fly(Jet jet){
        if(!active()||jet.tickCount>(mission?3200:2400)||jet.distanceToSqr(leader)>(mission?156*156:384*384)||jet.onGround()
                ||jet.level()!=leader.level()||leader.onGround()){
            jet.discard();return false;
        }
        if(!mission&&role==TrainingRoute.TARGET&&jet.systems.incoming>0&&jet.tickCount>=evadeUntil){
            dodge=dodge==0?(jet.variant%2==0?1:-1):-dodge;
            evadeUntil=jet.tickCount+55;
        }
        // Ease into a moving formation slot without teleporting between ticks.
        var f=jet.flight;
        var error=leader.position().add(offset(jet.tickCount,jet.variant)).subtract(jet.position());
        Vec3 desired=leader.getDeltaMovement().add(error.scale(.075));
        var v=f.velocity;
        v.lerp(new org.joml.Vector3d(desired.x,desired.y,desired.z),.22);
        f.limitSpeed();
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(v.y,Math.hypot(v.x,v.z)));
        float delta=Mth.wrapDegrees(yaw-jet.getYRot());
        float bank=Mth.clamp(delta*7,-46,46);
        f.orient(jet.getYRot()+.35f*delta,Mth.lerp(.22f*jet.systems.faults.elevator(),jet.getXRot(),pitch),Mth.lerp(.16f*jet.systems.faults.pressure(),jet.roll,bank));
        jet.power=(float)Math.min(jet.systems.engines.powerLimit(),v.length()/5.7);
        f.engine.tick(jet.systems.fuel>0?jet.power:0);
        var s=jet.systems;
        if(role==TrainingRoute.IR&&jet.variant==FlightBlocks.F22&&s.ammo[s.selected]==0)
            s.selected=Weapon.shortcut(jet.variant,84,s.selected,s.ammo);
        if(role==TrainingRoute.TARGET){
            if(s.incomingIR>0&&s.flareTicks==0&&s.flares>0&&jet.tickCount%12==0)s.flare();
        }else if(jet.tickCount>20&&s.valid(leader)&&s.ammo[s.selected]>0){
            if(s.locked<0)s.lock(leader);
            ready=Math.min(100,ready+1);
            // Keep the round within its short practice lifetime, even after a hard turn.
            if(ready>=100&&(mission||jet.distanceToSqr(leader)<100*100)&&jet.getLookAngle().dot(leader.position().subtract(jet.position()).normalize())>.65){
                if(s.release(leader)||mission)ready=-140;
            }
        }
        return true;
    }
}
