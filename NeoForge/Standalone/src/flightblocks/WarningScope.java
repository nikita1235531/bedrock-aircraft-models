package flightblocks;

/** Keep simultaneous contacts in separate sectors. Only the bit mask goes to clients. */
final class WarningScope {
    static final int SECTORS=12;
    private final byte[] life=new byte[SECTORS*2];
    int mask;
    void ping(double dx,double dz,float yaw,boolean incoming){
        var p=HudLayout.radar(dx,dz,yaw,false);
        int sector=Math.floorMod((int)Math.round(Math.atan2(p.x(),-p.y())*6/Math.PI),SECTORS);
        int bit=sector+(incoming?SECTORS:0);
        life[bit]=10;
        mask|=1<<bit;
    }
    void tick(){
        for(int i=0;i<life.length;i++)if(life[i]>0&&--life[i]==0)mask&=~(1<<i);
    }
}
