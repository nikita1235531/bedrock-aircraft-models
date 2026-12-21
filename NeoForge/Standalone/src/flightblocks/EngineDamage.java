package flightblocks;

/** One central engine or two independent engines. Damage is permanent until the aircraft is serviced. */
final class EngineDamage {
    private final int[] loss=new int[2], burn=new int[2];
    int charges=1;
    final boolean single;
    EngineDamage(){this(false);}
    EngineDamage(boolean single){this.single=single;}

    boolean burning(int side){return burn[side]>0;}
    boolean fire(){return burning(0)||burning(1);}
    int health(int side){return 100-loss[side];}
    boolean offline(int side){return burning(side)||loss[side]>=100;}
    boolean needsService(){return charges==0||loss[0]+loss[1]>0||fire();}

    void hit(int side,float damage,boolean fueled){
        if(damage<=0||!Float.isFinite(damage))return;
        if(single)side=0;
        int previous=loss[side];
        loss[side]=Math.min(100,previous+Math.round(Math.min(100,damage)*1.6f));
        if(fueled&&previous<100&&!burning(side)&&(damage>=18||previous<55&&loss[side]>=55))
            burn[side]=300;
    }
    void putOut(){burn[0]=burn[1]=0;}
    boolean extinguish(){
        if(charges==0||!fire())return false;
        charges--;
        putOut();
        return true;
    }
    void service(int points){
        putOut();
        charges=1;
        for(int i=0;i<2;i++)loss[i]=Math.max(0,loss[i]-points);
    }
    private float capacity(int i){return offline(i)?0:.55f-.0025f*loss[i];}
    float powerLimit(){return single?2*capacity(0):capacity(0)+capacity(1);}
    // Positive yaw is right. Reduce the bias as the pilot closes the throttle.
    float imbalance(float power){
        if(single)return 0;
        float left=capacity(0),right=capacity(1);
        if(left+right==0)return 0;
        return (left-right)/.55f*Math.clamp(power/(left+right),0f,1f);
    }
    float tick(){
        float damage=0;
        for(int i=0;i<2;i++)if(burn[i]>0&&--burn[i]%10==0){
            loss[i]=Math.min(100,loss[i]+3);
            damage+=1;
        }
        return damage;
    }
    int pack(int side){return loss[side]|burn[side]<<8;}
    void restore(int side,int state){
        if(single&&side==1)return;
        loss[side]=Math.min(100,state&255);
        burn[side]=Math.min(300,state>>>8);
    }
}
