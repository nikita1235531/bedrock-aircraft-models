package flightblocks.mixin;

import flightblocks.DroneLink;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.player.cruisemissiles.entity.Mavic3TEntity;

@Mixin(value=Mavic3TEntity.class,remap=false)
abstract class FpvLinkMixin implements DroneLink {
    @Unique private static final EntityDataAccessor<Optional<BlockPos>> FB_ORIGIN=
        SynchedEntityData.defineId(Mavic3TEntity.class,EntityDataSerializers.OPTIONAL_BLOCK_POS);
    @Unique private static final EntityDataAccessor<Byte> FB_EFFECT=
        SynchedEntityData.defineId(Mavic3TEntity.class,EntityDataSerializers.BYTE);
    @Unique private static final byte CLEAR=0,STATIC=1,CUT=2;
    @Unique private int flightblocks$remaining;
    @Unique private Mavic3TEntity flightblocks$self(){return (Mavic3TEntity)(Object)this;}

    @Inject(method="defineSynchedData",at=@At("TAIL"))
    private void flightblocks$define(SynchedEntityData.Builder data,CallbackInfo ci){
        data.define(FB_ORIGIN,Optional.empty());
        data.define(FB_EFFECT,CLEAR);
    }
    public BlockPos flightblocks$anchor(){return flightblocks$self().getEntityData().get(FB_ORIGIN).orElse(null);}
    public boolean flightblocks$cut(){return flightblocks$self().getEntityData().get(FB_EFFECT)==CUT;}
    public boolean flightblocks$static(){return flightblocks$self().getEntityData().get(FB_EFFECT)==STATIC;}
    public void flightblocks$wire(BlockPos origin,boolean cut){
        var d=flightblocks$self();
        if(!d.isKvn())return;
        flightblocks$remaining=0;
        d.getEntityData().set(FB_ORIGIN,Optional.of(origin.immutable()));
        d.getEntityData().set(FB_EFFECT,cut?CUT:CLEAR);
    }
    public void flightblocks$pulse(){
        var d=flightblocks$self();
        if(!d.isKvn()||flightblocks$anchor()!=null)return;
        flightblocks$remaining=7;
        d.getEntityData().set(FB_EFFECT,STATIC);
    }
    @Inject(method="tick",at=@At("HEAD"))
    private void flightblocks$expire(CallbackInfo ci){
        if(flightblocks$remaining>0 && --flightblocks$remaining==0)
            flightblocks$self().getEntityData().set(FB_EFFECT,CLEAR);
    }
    @Inject(method="addAdditionalSaveData",at=@At("TAIL"))
    private void flightblocks$save(CompoundTag tag,CallbackInfo ci){
        if(flightblocks$anchor()!=null){
            tag.putLong("FlightBlocksFiber",flightblocks$anchor().asLong());
            tag.putBoolean("FlightBlocksCut",flightblocks$cut());
        }
    }
    @Inject(method="readAdditionalSaveData",at=@At("TAIL"))
    private void flightblocks$load(CompoundTag tag,CallbackInfo ci){
        if(tag.contains("FlightBlocksFiber",4))
            flightblocks$wire(BlockPos.of(tag.getLong("FlightBlocksFiber")),tag.getBoolean("FlightBlocksCut"));
    }
    @ModifyVariable(method="pickUp",at=@At("STORE"),ordinal=0)
    private ItemStack flightblocks$recover(ItemStack original){
        return flightblocks$anchor()!=null && !flightblocks$cut()
            ?new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("flightblocks:fpv_fiber"))):original;
    }
}
