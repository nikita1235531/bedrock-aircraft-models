package flightblocks;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Client animation in blocks and ticks. The existing countermeasure timer stays authoritative. */
record FlarePath(Vec3 origin,Vec3 inherited,Vec3 kick,int delay) {
    static final int BURN=35,PAIRS=5,TRAIL=12;

    static FlarePath create(Vec3 base,Vec3 velocity,Quaternionf pose,int side,int pair){
        int delay=pair;
        Vec3 port=Jet.transform(new Vec3(side*.94,1.58,2.88),pose);
        Vec3 local=new Vec3(side*(.89-.11*pair),-.15-.105*pair,.51+.09*pair);
        Vec3 impulse=new Vec3(pose.transform(local.toVector3f()));
        return new FlarePath(base.add(port).add(velocity.scale(delay)),velocity,impulse,delay);
    }

    Vec3 at(double age){
        double t=Math.max(0,age-delay);
        // Air drag sheds forward speed while the fan keeps expanding.
        double carry=-Math.expm1(-.16*t)/.16;
        double spread=-Math.expm1(-.055*t)/.055;
        return origin.add(inherited.scale(carry)).add(kick.scale(spread)).add(0,-.013*t*t,0);
    }
}
