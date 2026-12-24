package flightblocks;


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
    private static final EntityDataAccessor<Integer> GRIP=SynchedEntityData.defineId(StoreCart.class,EntityDataSerializers.INT);
    private Vec3 wheelPos;
    private int blocked;
    int grip(){return entityData.get(GRIP);}
    void release(){entityData.set(GRIP,-1);blocked=0;}
    static StoreCart heldBy(Player player){
        if(player==null)return null;
        for(var cart:player.level().getEntitiesOfClass(StoreCart.class,player.getBoundingBox().inflate(5)))
            if(cart.grip()==player.getId())return cart;
        return null;
    }
    int gripTicks;
    float gripProgress(float partial){
        float t=Math.clamp((gripTicks+partial)/6f,0f,1f);
        return t*t*(3-2*t);
    }
    void unloadOne(){entityData.set(LOAD,cargo()>>>8);}
    float wheel,oldWheel;
    StoreCart(EntityType<? extends StoreCart> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){builder.define(LOAD,0);builder.define(GRIP,-1);}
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
        if(grip()!=-1&&grip()!=p.getId()){Avionics.note(p,"Тележка занята");return InteractionResult.CONSUME;}
        if(grip()==p.getId()){
            release();
            Avionics.note(p,"Ручка отпущена");
        }else if(store!=null){
            if(load!=0)Avionics.note(p,"Сначала снимите груз • Shift + ПКМ");
            else if(!stack.getComponentsPatch().isEmpty())Avionics.note(p,"Нужен стандартный предмет");
            else{
                entityData.set(LOAD,CartLoad.push(load,store));
                if(!p.isCreative())stack.shrink(1);
                Avionics.note(p,"Установлены опоры • "+store.label);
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
            if(p.isPassenger()||!p.getOffhandItem().isEmpty()||heldBy(p)!=null){
                Avionics.note(p,"Освободите обе руки");return InteractionResult.CONSUME;
            }
            Vec3 offset=position().subtract(p.position()).multiply(1,0,1);
            if(offset.length()>2.9||offset.normalize().dot(Vec3.directionFromRotation(0,p.getYRot()))<.65||
                    Math.abs(p.getY()-getY())>1||!p.hasLineOfSight(this)){
                Avionics.note(p,"Подойдите ближе и повернитесь к тележке");return InteractionResult.CONSUME;
            }
            setYRot(p.getYRot());
            entityData.set(GRIP,p.getId());
            Avionics.note(p,"Ведите тележку • ПКМ или Shift — отпустить");
        }
        return InteractionResult.CONSUME;
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide){
            gripTicks=grip()<0?0:Math.min(6,gripTicks+1);
            oldWheel=wheel;
            if(wheelPos!=null){
                var travel=position().subtract(wheelPos).dot(Vec3.directionFromRotation(0,getYRot()));
                wheel+=(float)Math.clamp(travel,-.6,.6)/.23f;
            }
            wheelPos=position();
            return;
        }
        var motion=new Vec3(0,Math.max(-1,getDeltaMovement().y-.08),0);
        if(grip()!=-1){
            if(!(level().getEntity(grip()) instanceof ServerPlayer p)||!p.isAlive()||p.isPassenger()||p.isSpectator()
                ||p.isShiftKeyDown()||!p.getMainHandItem().isEmpty()||!p.getOffhandItem().isEmpty()
                ||distanceToSqr(p)>12||Math.abs(p.getY()-getY())>1||!p.hasLineOfSight(this)){
                release();
            }else{
                float yaw=net.minecraft.util.Mth.approachDegrees(getYRot(),p.getYRot(),6);
                setYRot(yaw);
                var store=CartLoad.at(cargo(),0);
                var step=CartPush.step(position(),p.position(),yaw,store);
                double overhang=CartFit.of(store).length()*.5-.71;
                Vec3 nose=Vec3.directionFromRotation(0,yaw).scale(overhang);
                var bounds=getBoundingBox().move(step).expandTowards(nose).expandTowards(nose.scale(-1));
                if(level().noCollision(this,bounds.deflate(.015))){
                    blocked=0;motion=motion.add(step);
                }else if(++blocked>8){release();Avionics.note(p,"Путь перекрыт");}
            }
        }
        move(MoverType.SELF,motion);
        setDeltaMovement(0,verticalCollision?0:motion.y,0);
    }
}
