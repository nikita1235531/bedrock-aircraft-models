package flightblocks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.core.registries.BuiltInRegistries;

// Preserve saved carts from 0.13.3 and earlier without overwriting terrain.
final class StoreCart extends Entity {
    private int cargo;
    StoreCart(EntityType<? extends StoreCart> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putInt("Cargo",cargo);}
    @Override protected void readAdditionalSaveData(CompoundTag t){cargo=t.getInt("Cargo");}
    private void recover(net.minecraft.world.level.ItemLike item){
        var drop=spawnAtLocation(item);
        if(drop!=null)drop.setUnlimitedLifetime();
    }
    @Override public void tick(){
        if(level().isClientSide)return;
        recover(FlightBlocks.CART_ITEM.get());
        for(int i=0;i<CartLoad.size(cargo);i++){
            Weapon store=CartLoad.at(cargo,i);
            if(store!=null)recover(BuiltInRegistries.ITEM.get(store.itemId()));
        }
        discard();
    }
}
