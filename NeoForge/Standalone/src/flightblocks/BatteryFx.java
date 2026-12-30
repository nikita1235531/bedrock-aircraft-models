package flightblocks;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** Places of the smoke and fire on a Pantsir and a Tor. The pictures themselves are made by {@link MissileFx}. */
final class BatteryFx {
    static void guns(Vehicle v){
        if(!(v.level() instanceof ClientLevel level))return;
        Vec3 f=v.aimDirection(),pivot=v.mount(),up=v.local(new Vec3(0,1,0)).subtract(pivot),right=v.local(new Vec3(1,0,0)).subtract(pivot);
        for(int side=-1;side<=1;side+=2)
            MissileFx.battery(level,v.local(Vehicle.muzzle(side)),v.local(new Vec3(side*.95,.10,.25)),f,up,right.scale(side),v.getDeltaMovement());
    }
    static void launch(Vehicle v,int tube){
        if(!(v.level() instanceof ClientLevel level))return;
        if(v.tor())MissileFx.catapult(level,v.local(Vehicle.cell(tube).add(0,1.45,0)),v.getDeltaMovement());
        else MissileFx.backblast(level,v.local(Vehicle.tube(tube,-.55)),v.local(Vehicle.tube(tube,3.0)),v.aimDirection(),v.getDeltaMovement());
    }
}
