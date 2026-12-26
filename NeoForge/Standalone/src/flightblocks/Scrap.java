package flightblocks;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Small, temporary visual fragment. No block placement, damage or item drops. */
final class Scrap extends Entity {
    int life=180;
    Scrap(EntityType<?> type,Level level){super(type,level);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder data){}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putInt("FragmentLife",life);}
    @Override protected void readAdditionalSaveData(CompoundTag t){
        if(t.contains("FragmentLife"))life=Math.clamp(t.getInt("FragmentLife"),1,180);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide)return;
        if(--life<=0){discard();return;}
        var speed=getDeltaMovement().add(0,-.045,0);
        move(MoverType.SELF,speed);
        setDeltaMovement(onGround()?speed.multiply(.45,0,.45):speed.scale(.98));
    }
}