package flightblocks;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import ru.player.cruisemissiles.entity.*;

/** Same native AMW interceptor as the legacy StoreRelease handoff. */
final class Missile extends Buk9M317MissileEntity {
    static final ResourceLocation STORM=ResourceLocation.fromNamespaceAndPath("cruisemissiles","missile_storm_shadow");
    static final ResourceLocation KH59M=ResourceLocation.fromNamespaceAndPath("cruisemissiles","missile_kh59m");
    final Weapon weapon;
    private UUID carrier,initialContact;
    private double travelled;
    private Jet burstTarget;
    private boolean directBurst;

    void recordBurst(Jet target,boolean direct){
        burstTarget=target;
        directBurst=direct;
    }

    private void resolveHit(ServerLevel world,Jet jet,Vec3 start,float before){
        if(!jet.isAlive()||own(this,jet)||jet.isInvulnerable()
                ||jet.getTags().contains("cruisemissiles:iff_friend"))return;
        Vec3 end=position();
        boolean burst=burstTarget==jet;
        if(!burst && (isRemoved()||!hasClearedTube()))return;
        if(!burst && start.distanceTo(jet.position())>start.distanceTo(end)+16)return;
        double entry=AirRound.firstContact(PlaneCollision.partsOf(jet),start,end);
        boolean direct=entry<=1 || (burst&&directBurst);
        boolean nearby=burst && ru.player.cruisemissiles.missile.SamWarhead.proximityTriggered(end,jet);
        if(!direct&&!nearby)return;
        var tag=getPersistentData();
        ServerPlayer pilot=tag.hasUUID("FlightBlocksPilot")
            && world.getPlayerByUUID(tag.getUUID("FlightBlocksPilot")) instanceof ServerPlayer p?p:null;
        var crew=jet.getFirstPassenger();
        if(pilot!=null&&(jet.isInvulnerableTo(pilot.damageSources().playerAttack(pilot))
                ||pilot.isAlliedTo(jet)||crew!=null&&(pilot.isAlliedTo(crew)
                ||crew instanceof net.minecraft.world.entity.player.Player other
                   &&(!pilot.server.isPvpAllowed()||!pilot.canHarmPlayer(other)))))return;
        Vec3 point=entry<=1?start.lerp(end,entry):end;
        if(!burst){
            // A wing or tail can extend outside AMW's central target box.
            if(blockedFrom(world,start,point))return;
            setPos(point);
            destroyJoltBody();
            discard();
            ru.player.cruisemissiles.missile.SamWarhead.detonateAirIntercept(
                world,point,jet,true,end.subtract(start).normalize());
        }
        // Credit any native damage before applying the missing hull loss.
        float now=jet.systems.hull;
        float missing=AirRound.remainingDamage(before,now,direct,nearby);
        if(missing<=0||!jet.isAlive())return;
        if(now<before)jet.damageHull(missing);
        else jet.impact(point,missing,pilot,start.subtract(end),true);
    }

    private int coastTicks;
    private long lastFlightTick=Long.MIN_VALUE;
    private Vec3 inherited=Vec3.ZERO;
    private final LaunchTrail trail=new LaunchTrail();
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> LAUNCH_AGE=
        net.minecraft.network.syncher.SynchedEntityData.defineId(Missile.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> PRACTICE=
        net.minecraft.network.syncher.SynchedEntityData.defineId(Missile.class,net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder){
        super.defineSynchedData(builder);
        builder.define(PRACTICE,false);
        builder.define(LAUNCH_AGE,0);
    }
    @Override public boolean shouldBeSaved(){return !entityData.get(PRACTICE)&&super.shouldBeSaved();}
    @Override public void tick(){
        if(!entityData.get(PRACTICE)){
            super.tick();
            if(level().isClientSide())trail.sample(weapon,age(),position(),getYRot(),getXRot());
            return;
        }
        // Training rounds never enter the AMW launch, chunk-loading or explosion paths.
        baseTick();
        if(!(level() instanceof ServerLevel world)){
            if(entityData.get(LAUNCH_AGE)>=0)trail.sample(weapon,tickCount,position(),getYRot(),getXRot());
            return;
        }
        if(coastTicks>0){coast(world);return;}
        if(!(world.getEntity(carrier) instanceof Jet source)||source.bot==null||!source.bot.active()
                ||!(world.getEntity(initialContact) instanceof Jet target)||!target.isAlive()){
            discard();return;
        }
        Vec3 offset=target.position().add(0,Jet.AXIS,0).subtract(position());
        boolean held=weapon.role().independent(tickCount)||source.systems.tracking(initialContact,target.getId());
        if(weapon.mode.lost(held,target.systems.flareTicks>0)
                ||AirRound.passed(getDeltaMovement().subtract(inherited),offset,tickCount)){
            entityData.set(LAUNCH_AGE,-1);
            coastTicks=1;
            coast(world);
            return;
        }
        warn(target);
        Vec3 step=AirRound.practiceStep(weapon.role(),inherited,getDeltaMovement(),offset,tickCount);
        Vec3 next=position().add(step);
        if(tickCount>150||blocked(world,next)){discard();return;}
        Vec3 direction=step.subtract(inherited);
        setRot((float)Math.toDegrees(Math.atan2(-direction.x,direction.z)),
            (float)-Math.toDegrees(Math.atan2(direction.y,direction.horizontalDistance())));
        setDeltaMovement(step);
        boolean hit=target.getBoundingBox().inflate(.25).clip(position(),next).isPresent()
            ||target.getBoundingBox().contains(next);
        setPos(next);
        if(hit){
            target.systems.mission.practiceHit(source);
            if(target.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer p)
                Avionics.note(p,"Учебное попадание • "+weapon.label);
            discard();
        }
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        if(entityData.get(PRACTICE)||entityData.get(LAUNCH_AGE)<0){setPos(x,y,z);setRot(yaw,pitch);}
        else super.lerpTo(x,y,z,yaw,pitch,steps);
    }

    Missile(EntityType<? extends Missile> type,Level world,Weapon weapon){
        super(type,world);this.weapon=weapon;
    }
    static boolean storm(Entity e){return e instanceof MissileEntity&&STORM.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));}
    static boolean kh59(Entity e){
        return e instanceof MissileEntity && KH59M.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    }
    static boolean tracked(Entity e){return e instanceof Kab500||e instanceof Missile||storm(e)||kh59(e);}
    int age(){return entityData.get(LAUNCH_AGE);}
    static Weapon store(Entity e){
        if(e instanceof Kab500)return Weapon.KAB500;
        if(e instanceof Missile m)return m.weapon;
        if(kh59(e))return Weapon.KH59M;
        if(e==null)return Weapon.STORM;
        String skin=e instanceof AmwAnimation a?a.flightblocks$store():"";
        for(Weapon w:Weapon.values())
            if(w.cruise()&&(w.id.equals(skin)||e.getTags().contains("flightblocks_store/"+w.id)))return w;
        return e.getTags().contains("flightblocks_scalp")?Weapon.SCALP:Weapon.STORM;
    }
    static boolean own(Entity e,Jet j){
        if(e instanceof Kab500 bomb)return j.getUUID().equals(bomb.source);
        if(e instanceof Missile m)return j.getUUID().equals(m.carrier);
        return e instanceof MissileEntity&&e.getTags().contains("flightblocks/"+j.getUUID());
    }
    static Entity resolve(ServerLevel world,int id){
        Entity e=world.getEntity(id);
        if(e!=null)return e;
        for(var m:MissileChunkKeeper.activeMissiles())if(m.getId()==id&&m.level()==world&&m.isAlive())return m;
        return AmwRadar.detachedById(world,id);
    }
    private static void rememberPilot(Entity missile,Jet jet){
        if(jet.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer p)
            missile.getPersistentData().putUUID("FlightBlocksPilot",p.getUUID());
    }
    static Entity launch(Jet jet,int slot,int index,Entity target,BlockPos mark){
        var level=(ServerLevel)jet.level();
        var w=jet.systems.slots[slot];
        var mount=Weapon.mount(jet.variant,slot,index,jet.speed());
        if(jet.variant==FlightBlocks.F22)mount=mount.add(0,-.78,0);
        var pos=jet.position().add(Jet.transform(mount,
            Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)));
        if(w==Weapon.KAB500)return Kab500.drop(level,jet,pos,mark);
        if(w.cruise()){
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(w.amwType()).orElse(null);
            if(type==null)return null;
            if(!(type.create(level) instanceof MissileEntity m))return null;
            m.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),jet.getXRot());
            m.addTag("flightblocks_store/"+w.id);
            m.addTag("flightblocks/"+jet.getUUID());
            rememberPilot(m,jet);
            if(!level.addFreshEntity(m))return null;
            try{
                var release=CruiseRelease.of(jet.getYRot(),jet.getDeltaMovement());
                m.initMountedRoute(List.of(mark),m.getMissileType().flight().defaultCruiseAltitude(),
                    release.forward(),release.inherited(),CruiseRelease.DELAY);
                return m;
            }catch(RuntimeException ex){
                m.discard();
                System.getLogger("flightblocks").log(System.Logger.Level.ERROR,"AMW mounted route",ex);
                return null;
            }
        }
        var m=FlightBlocks.MISSILES.get(w).get().create(level);
        if(m==null)return null;
        rememberPilot(m,jet);
        m.carrier=jet.getUUID();
        m.initialContact=target.getUUID();
        m.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),jet.getXRot());
        if(jet.bot!=null){
            m.getEntityData().set(PRACTICE,true);
            m.inherited=jet.getDeltaMovement();
            m.setDeltaMovement(m.inherited.add(jet.getLookAngle().scale(.15)));
            return level.addFreshEntity(m)?m:null;
        }
        m.setHomingTarget(target.getId());
        m.launchAlong(jet.getLookAngle());
        m.beginVisibleRailLaunch();
        if(level.addFreshEntity(m))return m;
        m.discard();return null;
    }
    private void warn(Jet target){
        target.systems.incoming=10;
        target.systems.scope.ping(getX()-target.getX(),getZ()-target.getZ(),target.getYRot(),true);
        if(weapon.mode==Weapon.Mode.IR)target.systems.incomingIR=10;
    }

    private boolean blocked(ServerLevel world,Vec3 next){
        return blockedFrom(world,position(),next);
    }
    private boolean blockedFrom(ServerLevel world,Vec3 from,Vec3 next){
        return world.clip(new ClipContext(from,next,ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE,this)).getType()!=HitResult.Type.MISS;
    }

    private void coast(ServerLevel world){
        Vec3 motion=getDeltaMovement();
        Vec3 next=position().add(motion);
        travelled+=motion.length();
        if(coastTicks++>30||travelled>=weapon.airRange()||motion.lengthSqr()<.001
                ||!world.hasChunkAt(BlockPos.containing(next))||blocked(world,next)){
            discard();
            return;
        }
        setOldPosAndRot();
        setPos(next);
        setDeltaMovement(motion.scale(.98).add(0,-.015,0));
    }

    @Override public void drivenFlightTick(ServerLevel world){
        if(entityData.get(PRACTICE)||isRemoved()||lastFlightTick==world.getGameTime())return;
        lastFlightTick=world.getGameTime();
        if(coastTicks>0){
            entityData.set(LAUNCH_AGE,-1);
            coast(world);
            return;
        }
        int id=engagementTargetId();
        Entity contact=resolve(world,id);
        Jet source=carrier!=null&&world.getEntity(carrier) instanceof Jet jet?jet:null;
        int age=getFlightTicks();
        entityData.set(LAUNCH_AGE,age);
        boolean held=weapon.role().independent(age)
            ||source!=null&&source.isAlive()&&source.systems.tracking(initialContact,id);
        boolean lost=weapon.mode.lost(held,contact instanceof Jet target&&target.systems.flareTicks>0);
        if(lost||contact==null||!contact.isAlive()
                ||AirRound.passed(getDeltaMovement(),contact.getBoundingBox().getCenter().subtract(position()),getFlightTicks())){
            entityData.set(LAUNCH_AGE,-1);
            setHomingTarget(-1);
            destroyJoltBody();
            coastTicks=1;
            if(source!=null&&source.getFirstPassenger() instanceof ServerPlayer pilot)
                pilot.displayClientMessage(Component.translatable("flightblocks.ui.trackLost",weapon.label),true);
            coast(world);
            return;
        }
        if(contact instanceof Jet target)warn(target);
        Vec3 before=position();
        float hull=contact instanceof Jet jet?jet.systems.hull:0;
        burstTarget=null;
        super.drivenFlightTick(world);
        if(contact instanceof Jet jet)resolveHit(world,jet,before,hull);
        burstTarget=null;
        travelled+=before.distanceTo(position());
        if(!isRemoved()&&(travelled>=weapon.airRange()||getFlightTicks()>1050))discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(carrier!=null)tag.putUUID("FlightBlocksCarrier",carrier);
        if(initialContact!=null)tag.putUUID("FBContact",initialContact);
        tag.putDouble("FBTravel",travelled);
        tag.putInt("FBCoast",coastTicks);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        if(tag.hasUUID("FlightBlocksCarrier"))carrier=tag.getUUID("FlightBlocksCarrier");
        if(tag.hasUUID("FBContact"))initialContact=tag.getUUID("FBContact");
        travelled=tag.getDouble("FBTravel");
        coastTicks=tag.getInt("FBCoast");
    }
}