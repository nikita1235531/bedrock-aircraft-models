package flightblocks;

import java.util.*;
import net.minecraft.core.BlockPos;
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
            if(level().isClientSide())trail.draw(this,entityData.get(LAUNCH_AGE)-AirRole.RELEASE,1.35);
            return;
        }
        // Training rounds never enter the AMW launch, chunk-loading or explosion paths.
        baseTick();
        if(!(level() instanceof ServerLevel world))return;
        if(!(world.getEntity(carrier) instanceof Jet source)||source.bot==null||!source.bot.active()
                ||!(world.getEntity(initialContact) instanceof Jet target)||!target.isAlive()
                ||weapon.mode.lost(source.systems.tracking(initialContact,target.getId()),target.systems.flareTicks>0)){
            discard();return;
        }
        target.systems.incoming=10;
        target.systems.scope.ping(getX()-target.getX(),getZ()-target.getZ(),target.getYRot(),true);
        if(weapon.mode==Weapon.Mode.IR)target.systems.incomingIR=10;
        Vec3 end=target.position().add(0,Jet.AXIS,0);
        Vec3 next=source.position().add(0,Jet.AXIS,0).lerp(end,Math.min(1,tickCount/90.0));
        setDeltaMovement(next.subtract(position()));
        setPos(next);
        if(tickCount>=90){
            target.systems.mission.practiceHit(source);
            if(target.getFirstPassenger() instanceof net.minecraft.server.level.ServerPlayer p)
                Avionics.note(p,"Учебное попадание • "+weapon.label);
            discard();
        }
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int steps){
        if(entityData.get(PRACTICE)){setPos(x,y,z);setRot(yaw,pitch);}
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
    static Weapon store(Entity e){return e instanceof Kab500?Weapon.KAB500:e instanceof Missile m?m.weapon:kh59(e)?Weapon.KH59M:e!=null&&(e.getTags().contains("flightblocks_scalp")||e instanceof AmwAnimation a&&a.flightblocks$french())?Weapon.SCALP:Weapon.STORM;}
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
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(w==Weapon.KH59M?KH59M:STORM).orElse(null);
            if(type==null)return null;
            if(!(type.create(level) instanceof MissileEntity m))return null;
            m.moveTo(pos.x,pos.y,pos.z,jet.getYRot(),jet.getXRot());
            if(w==Weapon.SCALP)m.addTag("flightblocks_scalp");
            m.addTag("flightblocks/"+jet.getUUID());
            rememberPilot(m,jet);
            if(!level.addFreshEntity(m))return null;
            try{
                m.initMountedRoute(List.of(mark),m.getMissileType().flight().defaultCruiseAltitude(),
                    m.getLookAngle(),jet.getDeltaMovement(),12);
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
            return level.addFreshEntity(m)?m:null;
        }
        m.setHomingTarget(target.getId());
        m.launchAlong(jet.getLookAngle());
        m.beginVisibleRailLaunch();
        if(level.addFreshEntity(m))return m;
        m.discard();return null;
    }
    @Override public void drivenFlightTick(ServerLevel world){
        if(entityData.get(PRACTICE))return;
        Entity contact=world.getEntity(engagementTargetId());
        int age=(int)getFlightTicks();
        entityData.set(LAUNCH_AGE,age);
        boolean held=weapon.role().independent(age)||weapon.mode!=Weapon.Mode.SARH ||
            carrier!=null && world.getEntity(carrier) instanceof Jet source && source.isAlive()
            && source.systems.tracking(initialContact,engagementTargetId());
        if(weapon.mode.lost(held,contact instanceof Jet target && target.systems.flareTicks>0)){
            discard();
            return;
        }
        if(contact instanceof Jet target){
            target.systems.incoming=10;
            target.systems.scope.ping(getX()-target.getX(),getZ()-target.getZ(),target.getYRot(),true);
            if(weapon.mode==Weapon.Mode.IR)target.systems.incomingIR=10;
        }
        Vec3 before=position();
        super.drivenFlightTick(world);
        travelled+=before.distanceTo(position());
        if(!isRemoved()&&(travelled>=weapon.airRange()||getFlightTicks()>1050))discard();
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(carrier!=null)tag.putUUID("FlightBlocksCarrier",carrier);
        if(initialContact!=null)tag.putUUID("FBContact",initialContact);
        tag.putDouble("FBTravel",travelled);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        if(tag.hasUUID("FlightBlocksCarrier"))carrier=tag.getUUID("FlightBlocksCarrier");
        if(tag.hasUUID("FBContact"))initialContact=tag.getUUID("FBContact");
        travelled=tag.getDouble("FBTravel");
    }
}