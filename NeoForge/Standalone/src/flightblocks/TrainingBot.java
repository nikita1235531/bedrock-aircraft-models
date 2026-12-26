package flightblocks;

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
    private enum Role { TARGET, IR, SARH }
    private final UUID owner;
    private final Jet leader;
    private final Role role;
    private int ready;
    private boolean mission;
    private TrainingBot(ServerPlayer pilot,Jet leader,Role role){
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
        root.then(Commands.literal("clear").executes(c->clear(c.getSource().getPlayerOrException(),null)));
        for(Role role:Role.values()){
            var mode=Commands.literal(role.name().toLowerCase(java.util.Locale.ROOT))
                .executes(c->spawn(c.getSource().getPlayerOrException(),role,role==Role.TARGET?0:5));
            for(int i=0;i<FlightBlocks.IDS.length;i++){
                int variant=i;
                mode.then(Commands.literal(FlightBlocks.IDS[i])
                    .executes(c->spawn(c.getSource().getPlayerOrException(),role,variant)));
            }
            root.then(mode);
        }
        event.getDispatcher().register(root);
    }

    private static int clear(ServerPlayer p,Role role){
        int count=0;
        for(var level:p.serverLevel().getServer().getAllLevels()){
            var bots=level.getEntitiesOfClass(Jet.class,p.getBoundingBox().inflate(512),
                j->j.bot!=null&&!j.bot.mission&&j.bot.owner.equals(p.getUUID())&&(role==null||j.bot.role==role));
            for(Jet j:bots){j.discard();count++;}
        }
        if(role==null)Avionics.note(p,"Удалено ботов: "+count);
        return count;
    }

    private Vec3 offset(int tick){
        double ahead=role==Role.TARGET?39:role==Role.IR?-37:-42;
        double side=role==Role.TARGET?11*Math.sin(tick*.044):role==Role.IR?-16:16;
        if(mission&&role==Role.TARGET){
            side=19*Math.sin(tick*.031)+5*Math.sin(tick*.073);
            ahead=60+17*Math.cos(tick*.021);
        }
        return new Vec3(side,5+2*Math.sin(tick*.026),ahead).yRot(-leader.getYRot()*Mth.DEG_TO_RAD);
    }
    private static int spawn(ServerPlayer p,Role role,int variant){
        if(!(p.getVehicle() instanceof Jet leader)||leader.getFirstPassenger()!=p||leader.onGround()){
            p.sendSystemMessage(Component.literal("Для тренировки взлетите за пилота."));
            return 0;
        }
        return create(p,leader,role,variant,false)==null?0:1;
    }
    static Jet partner(ServerPlayer p,Jet leader,boolean chase,int variant){
        return create(p,leader,chase?Role.IR:Role.TARGET,variant,true);
    }
    void destroyed(Jet jet){if(mission)leader.systems.mission.destroyed(jet);}
    private static Jet create(ServerPlayer p,Jet leader,Role role,int variant,boolean mission){
        var level=p.serverLevel();
        Jet j=FlightBlocks.types.get(variant).get().create(level);
        if(j==null)return null;
        j.bot=new TrainingBot(p,leader,role);
        j.systems.refill();
        j.bot.mission=mission;
        Vec3 pos=leader.position().add(j.bot.offset(0));
        j.moveTo(pos.x,pos.y,pos.z,leader.getYRot(),0);
        if(!level.hasChunkAt(j.blockPosition())||!level.getWorldBorder().isWithinBounds(j.blockPosition())
                ||!level.noCollision(j,j.getBoundingBox().inflate(4))){
            if(!mission)p.sendSystemMessage(Component.literal("Нет места для бота. Наберите высоту и повторите."));
            return null;
        }
        j.down=false;j.gear=j.oldGear=0;
        j.flight.velocity.set(leader.flight.velocity);
        j.setCustomName(Component.literal("BOT "+role));
        if(role!=Role.TARGET)j.systems.gunMode=false;
        if(role!=Role.TARGET)j.systems.selected=Weapon.shortcut(variant,role==Role.IR?84:82);
        if(!mission)clear(p,role);
        if(!level.addFreshEntity(j))return null;
        if(!mission)Avionics.note(p,"BOT "+role+" • "+FlightBlocks.NAMES[variant]+" • /fbtest clear");
        return j;
    }

    boolean active(){
        return leader.isAlive()&&leader.getFirstPassenger() instanceof ServerPlayer pilot&&pilot.getUUID().equals(owner);
    }
    boolean fly(Jet jet){
        if(!active()||jet.tickCount>(mission?3200:2400)||jet.distanceToSqr(leader)>156*156||jet.onGround()
                ||jet.level()!=leader.level()||leader.onGround()){
            jet.discard();return false;
        }
        // Ease into a moving formation slot without teleporting between ticks.
        var f=jet.flight;
        var error=leader.position().add(offset(jet.tickCount)).subtract(jet.position());
        Vec3 desired=leader.getDeltaMovement().add(error.scale(.075));
        var v=f.velocity;
        v.lerp(new org.joml.Vector3d(desired.x,desired.y,desired.z),.22);
        if(v.length()>Dynamics.MAX)v.normalize(Dynamics.MAX);
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        float pitch=(float)-Math.toDegrees(Math.atan2(v.y,Math.hypot(v.x,v.z)));
        float delta=Mth.wrapDegrees(yaw-jet.getYRot());
        float bank=Mth.clamp(delta*7,-46,46);
        f.orient(jet.getYRot()+.35f*delta,Mth.lerp(.22f*jet.systems.faults.elevator(),jet.getXRot(),pitch),Mth.lerp(.16f*jet.systems.faults.pressure(),jet.roll,bank));
        jet.power=(float)Math.min(jet.systems.engines.powerLimit(),v.length()/5.7);
        f.engine.tick(jet.systems.fuel>0?jet.power:0);
        var s=jet.systems;
        if(role==Role.IR&&jet.variant==FlightBlocks.F22&&s.ammo[s.selected]==0)
            s.selected=Weapon.shortcut(jet.variant,84,s.selected,s.ammo);
        if(role==Role.TARGET){
            if(s.incomingIR>0&&s.flareTicks==0&&s.flares>0&&jet.tickCount%12==0)s.flare();
        }else if(jet.tickCount>20&&s.valid(leader)&&s.ammo[s.selected]>0){
            if(s.locked<0)s.lock(leader);
            if(++ready>=100&&jet.getLookAngle().dot(leader.position().subtract(jet.position()).normalize())>.65){
                s.release(leader);
                ready=-140;
            }
        }
        return true;
    }
}
