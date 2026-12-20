package flightblocks;

/** Local visual transitions. A newly tracked wreck must not replay its crash. */
final class DamageState {
    private float last=-1;
    private int faults, cooldown;
    private boolean destroyed;
    static final int BREAKUP=22;

    int update(float health,int current,boolean wreck){
        float loss=last-health;
        boolean fresh=last>=0 && !destroyed;
        int broken=current & ~faults;
        last=health;
        faults=current;
        destroyed=wreck || health<=0;
        if(cooldown>0)cooldown--;
        if(!fresh)return 0;
        if(destroyed)return BREAKUP;
        if(broken!=0 || (loss>.001f && cooldown==0)){
            cooldown=5;
            return Math.clamp(2+Math.round(loss*22)+Integer.bitCount(broken),2,9);
        }
        return 0;
    }

    interface Paint { void box(int x,int y,int width,int height,int color); }

    static int tint(float hp){
        return hp<=.25f?0xffff594c:hp<=.60f?0xffffb44d:0xff9ad4db;
    }

    static void diagram(Paint pen,float hp,int faults){
        int skin=tint(hp);
        pen.box(16,1,2,5,skin);
        pen.box(15,5,4,19,skin);
        pen.box(12,10,10,15,skin);
        for(int i=0;i<6;i++){
            int length=2*i+6;
            pen.box(17-length,12+i,length*2,3,skin);
        }
        pen.box(7,25,20,2,skin);
        pen.box(5,27,24,2,skin);
        pen.box(16,24,2,7,skin);
        for(int side=0;side<2;side++){
            int x=10+side*9;
            pen.box(x,19,5,12,0xff121e29);
            pen.box(x+1,20,3,10,(faults&(1<<side))!=0?0xffff594c:0xff5fe0ac);
            int wheel=6+side*18;
            pen.box(wheel,16,4,6,0xff121e29);
            pen.box(wheel+1,17,2,4,(faults&(4<<side))!=0?0xffff594c:0xff5fe0ac);
        }
    }
}
