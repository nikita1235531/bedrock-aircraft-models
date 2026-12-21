package flightblocks;

/** One second of relative aircraft poses, with an explicit end frame on destruction. */
final class PoseTape {
    static final int CAPACITY=21, STRIDE=8;
    private final int[] ring=new int[CAPACITY*STRIDE];
    private int head,size;
    void append(float yaw,float pitch,float roll,float gear,float hull,long wings,int tail){
        int i=head*STRIDE;
        ring[i++]=Math.round(yaw*100);
        ring[i++]=Math.round(pitch*100);
        ring[i++]=Math.round(roll*100);
        ring[i++]=Math.round(gear*100);
        ring[i++]=Math.round(hull);
        ring[i++]=(int)wings;
        ring[i++]=(int)(wings>>>32);
        ring[i]=tail;
        head=(head+1)%CAPACITY;
        size=Math.min(CAPACITY,size+1);
    }
    int[] snapshot(){
        int[] out=new int[size*STRIDE];
        for(int i=0;i<size;i++)
            System.arraycopy(ring,Math.floorMod(head-size+i,CAPACITY)*STRIDE,out,i*STRIDE,STRIDE);
        return out;
    }
    static long wings(int[] frames,int start){
        return Integer.toUnsignedLong(frames[start+5])|((long)frames[start+6]<<32);
    }
}
