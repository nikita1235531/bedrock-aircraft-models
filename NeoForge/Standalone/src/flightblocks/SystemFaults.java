package flightblocks;

/** Independent damage bytes. Missing NBT in older worlds means all systems are intact. */
final class SystemFaults {
    static final int TANK=0, HYDRAULICS=1, LINKAGE=2, GLASS=3;
    int state;
    int loss(int part){return 100-AirframeHealth.health(state,part);}
    void hit(int part,float points){
        state=AirframeHealth.hit(state,part,Math.round(Math.min(points,50)*2.5f));
    }
    int strike(int wing,int tail,float x,float y,float z,float points){
        int part;
        if(wing>=0)part=wing%3==0?HYDRAULICS:-1;
        else if(tail>=0)part=LINKAGE;
        else if(Math.abs(x)>2.6||Math.abs(y)>2.5||Math.abs(z)>12)return -1;
        else if(z<-3)part=y>-.4?GLASS:-1;
        else if(z<=2)part=y<.45?TANK:HYDRAULICS;
        else part=HYDRAULICS;
        hit(part,points);
        return part;
    }
    float leak(){return loss(TANK)<15?0:loss(TANK)*.00065f;}
    float pressure(){return 1-.008f*loss(HYDRAULICS);}
    boolean jammed(){return loss(LINKAGE)>=75;}
    float elevator(){return jammed()?0:pressure()*(1-.008f*loss(LINKAGE));}
    void repair(int amount){state=AirframeHealth.repair(state,amount);}
}
