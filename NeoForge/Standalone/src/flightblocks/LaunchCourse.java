package flightblocks;

import net.minecraft.core.BlockPos;

/** Signed yaw correction to the centre of a map pin, in Minecraft degrees. */
final class LaunchCourse {
    static final int LIMIT=10;

    static boolean required(Weapon weapon){
        return weapon==Weapon.STORM||weapon==Weapon.KH69;
    }

    static double correction(double dx,double dz,double yaw){
        if(!Double.isFinite(dx)||!Double.isFinite(dz)||!Double.isFinite(yaw)
                ||Math.hypot(dx,dz)<1.e-6)return Double.NaN;
        double delta=Math.toDegrees(Math.atan2(-dx,dz))-yaw;
        return Math.IEEEremainder(delta,360);
    }

    static double correction(Jet jet,BlockPos pin){
        return pin==null?Double.NaN:correction(pin.getX()+.5-jet.getX(),pin.getZ()+.5-jet.getZ(),jet.getYRot());
    }

    static boolean aligned(double angle){
        return Math.abs(angle)<=LIMIT+1.e-7;
    }

    static boolean allows(Weapon weapon,Jet jet,BlockPos pin){
        return !required(weapon)||aligned(correction(jet,pin));
    }
}
