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
    static int section(int variant,double x,double y,double z){
        int side=x<0?0:1;
        double r=Math.abs(x);
        if(variant==FlightBlocks.F22){
            if(z>3&&z<7.8&&y>2.86&&y<5.96&&Math.abs(r-1.91-.48*(y-2.7))<.35)return 2+side;
            return z>4.5&&z<9.3&&r>1.8&&r<4.4&&Math.abs(y-2.47)<.38?side:-1;
        }
        if(variant==FlightBlocks.F16C){
            if(z>3.7&&z<7&&r<.28&&y>2.95&&y<5.2)return 3;
            return z>4.6&&z<7.25&&r>1.37&&r<3.2&&Math.abs(y-2.31)<.35?side:-1;
        }
        if(variant==FlightBlocks.RAFALE)return z>2.5&&z<7.4&&r<.4&&y>2.8&&y<5.5?3:-1;
        if(variant<2){
            if(z>=2.7&&z<=6.6&&y>2.25&&y<5&&Math.abs(r-1.6-.105*(y-2.1))<.3)return 2+side;
            if(z>=4.4&&z<7.9&&r>1.75&&r<4&&Math.abs(y-1.9)<.4)return side;
        }else if(variant<4){
            if(z>=4&&z<=11.7&&y>3.45&&y<7&&r<.4)return 3;
            if(z>=5.3&&z<=10.6&&r>1.5&&r<4.4&&Math.abs(y-2.9)<.45)return side;
        }else{
            if(z>=3&&z<8.65&&y>3.12&&y<6.9&&Math.abs(r-2)<.49)return 2+side;
            if(z>=5&&z<10.1&&r>2.05&&r<5.4&&Math.abs(y-2.48)<.6)return side;
        }
        return -1;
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
