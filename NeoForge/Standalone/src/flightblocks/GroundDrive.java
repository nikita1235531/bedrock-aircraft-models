package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Ground vehicles in blocks and ticks. Wheels steer like a car, tracks turn on the spot. Weight,
 * grip, slopes and soft ground matter. The model holds no world reference, so tests can run it.
 */
final class GroundDrive {
    /** base: wheelbase, 0 for tracks. turn: front wheel angle, or turning rate of tracks, in radians. */
    record Profile(double top,double reverse,double power,double brake,double base,double turn,double grip,double length,double width){
        boolean tracked(){return base==0;}
    }
    private static final Profile BUK=new Profile(.50,.20,.0085,.034,0,.040,.030,3.3,1.3);
    private static final Profile TOR=new Profile(.54,.22,.0098,.036,0,.044,.032,3.4,1.45);
    private static final Profile TANK=new Profile(.62,.26,.0120,.042,0,.050,.036,3.2,1.5);
    private static final Profile PANTSIR=new Profile(.74,.22,.0088,.030,5.6,Math.toRadians(33),.026,3.6,1.25);
    private static final Profile ISKANDER=new Profile(.66,.20,.0068,.027,6.4,Math.toRadians(30),.022,4.4,1.3);
    private static final Profile GUN=new Profile(.17,.12,.0060,.030,0,.040,.020,1.8,1.1);
    static Profile of(String model){
        return switch(model){
            case "kf51_panther" -> TANK;
            case "pantsir_s1" -> PANTSIR;
            case "tor_m2" -> TOR;
            case "iskander_m","iskander_k" -> ISKANDER;
            case "d30" -> GUN;
            default -> BUK;
        };
    }

    final Profile profile;
    double speed,steer;
    float pitch,oldPitch,roll,oldRoll,sink,oldSink;
    GroundDrive(Profile profile){this.profile=profile;}

    /**
     * One tick. gas and wheel run from -1 to 1, a positive wheel turns right. firm is the ground
     * factor, slope the climb angle ahead in radians. Returns the change of heading in radians.
     */
    double step(double gas,double wheel,boolean brake,double firm,double slope,double limit){
        double top=Math.min(limit,(speed<0?profile.reverse:profile.top)*firm);
        boolean against=gas*speed<-1e-4;
        if(brake||against)speed-=Mth.clamp(speed,-profile.brake,profile.brake);
        else if(gas!=0){
            // Constant power: strong at a crawl, weak near the top speed.
            double part=Math.min(1,Math.abs(speed)/Math.max(.05,top));
            speed+=gas*profile.power*firm*(1.25-part*part*1.25);
        }else speed-=Mth.clamp(speed,-.0042,.0042);
        // Rolling drag above the limit of the ground, so sand slows a fast truck down gently.
        if(Math.abs(speed)>top)speed-=Math.signum(speed)*Math.min(.018,Math.abs(speed)-top);
        double pull=-.013*Math.sin(slope);
        boolean parked=gas==0&&Math.abs(speed)<.02;
        if(parked&&(brake||Math.abs(slope)<.45))speed=0;
        else speed+=pull;
        if(profile.tracked()){
            double part=Math.min(1,Math.abs(speed)/profile.top);
            double want=wheel*profile.turn*(1-.45*part)*(speed<-.02?-1:1);
            steer+=Mth.clamp(want-steer,-.0065,.0065);
            return Mth.clamp(steer,-cornering(),cornering());
        }
        // The driver cannot throw the wheel over at speed.
        double want=wheel*profile.turn*(1-.72*Math.min(1,Math.abs(speed)/profile.top));
        steer+=Mth.clamp(want-steer,-.034,.034);
        return Mth.clamp(speed/profile.base*Math.tan(steer),-cornering(),cornering());
    }
    /** Highest turning rate that the tyres or tracks hold at the present speed. */
    private double cornering(){return Math.abs(speed)<.05?1:profile.grip/Math.abs(speed);}
    void crash(){speed*=-.12;}

    /** Settles the hull on the ground under its corners. Runs on both sides with the same blocks. */
    void settle(Level level,Vec3 at,float yaw,boolean grounded){
        oldPitch=pitch;oldRoll=roll;oldSink=sink;
        float wantPitch=0,wantRoll=0;
        if(grounded){
            double s=Math.sin(Math.toRadians(yaw)),c=Math.cos(Math.toRadians(yaw)),l=profile.length,w=profile.width;
            double fl=height(level,at,-s*l+c*w,c*l+s*w),fr=height(level,at,-s*l-c*w,c*l-s*w);
            double bl=height(level,at,s*l+c*w,-c*l+s*w),br=height(level,at,s*l-c*w,-c*l-s*w);
            wantPitch=(float)Math.toDegrees(Math.atan2((fl+fr-bl-br)*.5,2*l));
            wantRoll=(float)Math.toDegrees(Math.atan2((fr+br-fl-bl)*.5,2*w))*.7f;
        }
        pitch+=(Mth.clamp(wantPitch,-24,24)-pitch)*.24f;
        roll+=(Mth.clamp(wantRoll,-16,16)-roll)*.22f;
    }
    /** Hides the vertical jump of a one-block step. dy is the movement of this tick. */
    void suspend(double dy){
        if(dy>.3&&dy<1.6||dy<-.3&&dy>-1.6)sink-=(float)dy;
        sink*=.72f;
    }
    double slope(){return Math.toRadians(pitch);}

    private static double height(Level level,Vec3 at,double dx,double dz){
        int x=Mth.floor(at.x+dx),z=Mth.floor(at.z+dz);
        if(!level.hasChunk(x>>4,z>>4))return at.y;
        var pos=new BlockPos.MutableBlockPos();
        for(int y=Mth.floor(at.y+1.3);y>=Mth.floor(at.y-1.7);y--){
            var shape=level.getBlockState(pos.set(x,y,z)).getCollisionShape(level,pos);
            if(shape.isEmpty())continue;
            double top=y+shape.max(Direction.Axis.Y);
            if(top<=at.y+1.35)return top;
        }
        return at.y-1.1;
    }
    /** Paved ground is fast, loose ground slow. */
    static double firmness(BlockState ground,boolean water,boolean tracked){
        if(water)return tracked?.34:.22;
        if(ground.is(net.minecraft.tags.BlockTags.SAND)||ground.is(net.minecraft.tags.BlockTags.SNOW))return tracked?.80:.58;
        if(ground.is(net.minecraft.tags.BlockTags.DIRT))return tracked?.92:.78;
        if(ground.is(net.minecraft.world.level.block.Blocks.SOUL_SAND)||ground.is(net.minecraft.world.level.block.Blocks.MUD))return .45;
        return 1;
    }
}
