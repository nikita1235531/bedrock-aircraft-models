package flightblocks;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;

/** Tail sections 0/1 are the horizontal pair, 2/3 are fins. The single Su-24 fin uses slot 3. */
final class AirframeDamage {
    private int tail;
    int tailState(){return tail;}
    void previewTail(int state){tail=state;}
    int[] marks=new int[0];
    static final int LIMIT=16;
    /** Tail part under a point of the aircraft, taken from the model itself. */
    static int section(int variant,double x,double y,double z){
        String skin=BlockStrike.nearest(variant,x,y,z,.6);
        return skin==null?-1:BlockStrike.tailPart(skin);
    }
    /** Wing zone where the plan of the wing is too coarse: the root and the strake. Only for a wing that is neither swept nor folded. */
    static int wing(int variant,double x,double y,double z){
        String skin=BlockStrike.nearest(variant,x,y,z,.6);
        if(skin==null||!skin.startsWith("wing_skin_")&&!skin.startsWith("break_skin_"))return -1;
        var plan=WingDamage.layout(variant);
        double r=Math.abs(x);
        return (x<0?0:3)+(r>=plan.cut?2:r>=plan.mid?1:0);
    }
    boolean gone(int part){return part>=0&&AirframeHealth.health(tail,part)==0;}
    boolean hit(int part,float points){
        if(part<0||part>3||gone(part)||!Float.isFinite(points)||points<=0)return false;
        tail=AirframeHealth.hit(tail,part,points>=22?100:Math.round(points*2.5f));
        return gone(part);
    }
    int lost(){return (gone(0)?1:0)|(gone(1)?2:0)|(gone(2)?4:0)|(gone(3)?8:0);}
    float pitchScale(){return 1-.39f*Integer.bitCount(lost()&3);}
    float yawScale(int variant){return 1-(variant==2||variant==3?.72f:.36f)*Integer.bitCount(lost()&12);}
    boolean needsService(){return tail!=0||marks.length!=0;}
    void repair(int amount){
        tail=AirframeHealth.repair(tail,amount);
        marks=Arrays.copyOf(marks,Math.max(0,marks.length-amount/5));
    }
    // Local XYZ in 1/32 block units. Two high bits encode the visible mark size.
    private static int coordinate(float x){return Math.clamp(Math.round(x*32)+512,0,1023);}
    static float coordinate(int packed,int axis){return (((packed>>>(axis*10))&1023)-512)/32f;}
    void mark(float x,float y,float z,float points){
        if(!Float.isFinite(x+y+z+points)||Math.abs(x)>10||Math.abs(z)>13.5||y<0||y>7.5||points<=0)return;
        int mark=coordinate(x)|(coordinate(y)<<10)|(coordinate(z)<<20)|(Math.clamp((int)(points/8),0,3)<<30);
        for(int i=0;i<marks.length;i++){
            int old=marks[i];
            if(Math.abs(x-coordinate(old,0))<.2f&&Math.abs(y-coordinate(old,1))<.2f&&Math.abs(z-coordinate(old,2))<.2f){
                marks[i]=(old&0x3fffffff)|(Math.min(3,(old>>>30)+1)<<30);
                return;
            }
        }
        if(marks.length==LIMIT)System.arraycopy(marks,1,marks,0,LIMIT-1);
        else marks=Arrays.copyOf(marks,marks.length+1);
        marks[marks.length-1]=mark;
    }
    void save(CompoundTag t){
        t.putInt("tailDamage",tail);
        if(marks.length>0)t.putIntArray("impactMarks",marks.clone());
    }
    void read(CompoundTag t){
        tail=t.getInt("tailDamage");
        int[] a=t.getIntArray("impactMarks");
        if(!Arrays.equals(a,marks))marks=Arrays.copyOf(a,Math.min(LIMIT,a.length));
    }
}
