package flightblocks;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.registries.BuiltInRegistries;

final class StoreCart extends Entity {
    private static final EntityDataAccessor<Integer> LOAD=SynchedEntityData.defineId(StoreCart.class,EntityDataSerializers.INT);
    private UUID puller;
    float wheel,oldWheel;
    StoreCart(EntityType<? extends StoreCart> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(LOAD,0);}
    @Override public boolean isPickable(){return !isRemoved();}
    @Override public boolean canBeCollidedWith(){return !isRemoved();}
    int cargo(){return entityData.get(LOAD);}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putInt("Cargo",cargo());}
    @Override protected void readAdditionalSaveData(CompoundTag t){entityData.set(LOAD,t.getInt("Cargo"));}
    @Override public InteractionResult interact(Player player,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||player.isSpectator()||isRemoved())return InteractionResult.PASS;
        if(!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
        var stack=p.getMainHandItem();
        int load=cargo();
        var store=Pylon.held(p);
        if(puller!=null&&!puller.equals(p.getUUID())){Avionics.note(p,"Тележка занята");return InteractionResult.CONSUME;}
        if(store!=null){
            if(CartLoad.size(load)==4)Avionics.note(p,"Тележка заполнена");
            else if(!stack.getComponentsPatch().isEmpty())Avionics.note(p,"Нужен стандартный предмет");
            else{
                entityData.set(LOAD,CartLoad.push(load,store));
                if(!p.isCreative())stack.shrink(1);
                Avionics.note(p,store.label+" • "+CartLoad.size(cargo())+"/4");
            }
        }else if(stack.is(Items.STICK)&&load==0){
            if(!p.isCreative()&&!p.addItem(new ItemStack(FlightBlocks.CART_ITEM.get())))Avionics.note(p,"Нет места");
            else discard();
        }else if(stack.isEmpty()&&p.isShiftKeyDown()){
            Weapon last=CartLoad.at(load,0);
            if(last==null)Avionics.note(p,"Тележка пуста");
            else if(p.addItem(new ItemStack(BuiltInRegistries.ITEM.get(last.itemId()))))entityData.set(LOAD,load>>>8);
            else Avionics.note(p,"Нет места в инвентаре");
        }else if(stack.isEmpty()){
            puller=puller==null?p.getUUID():null;
            Avionics.note(p,puller==null?"Тележка остановлена":"Тележка следует за вами • ПКМ для остановки");
        }
        return InteractionResult.CONSUME;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            oldWheel=wheel;
            wheel+=(float)Math.min(.65,Math.hypot(getX()-xo,getZ()-zo))/.19f;
            return;
        }
        var motion=new Vec3(0,Math.max(-1,getDeltaMovement().y-.08),0);
        if(puller!=null){
            var p=level().getPlayerByUUID(puller);
            if(p==null||!p.isAlive()||p.isPassenger()||p.isSpectator()||distanceToSqr(p)>64)puller=null;
            else{
                var d=p.position().subtract(position()).multiply(1,0,1);
                if(d.length()>1.7){
                    setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
                    motion=motion.add(d.normalize().scale(Math.min(.31,d.length()-1.7)));
                }
            }
        }
        move(MoverType.SELF,motion);
        setDeltaMovement(0,verticalCollision?0:motion.y,0);
    }
}
