package flightblocks;

/** Server-owned sortie clock. Times are ticks, except the published countdown. */
final class Sortie {
    static final int IDLE=0, READY=1, FLYING=2, WON=3, LOST=4;
    static final int INTERCEPT=1, BREAKAWAY=2, PATROL=3;
    int mode,phase,kills,xp,secondsLeft;
    private int ticks;
    private boolean paid;
    static int goal(int mode){return mode==PATROL?3:mode==INTERCEPT?1:0;}
    static int duration(int mode){return mode==PATROL?150:mode==BREAKAWAY?45:75;}
    static int reward(int mode){return mode==PATROL?300:mode==BREAKAWAY?150:100;}
    static int rank(int xp){return 1+xp/500;}
    boolean busy(){return phase==READY||phase==FLYING;}
    boolean start(int id){
        if(phase!=IDLE||id<1||id>3)return false;
        mode=id;phase=READY;kills=0;paid=false;
        ticks=duration(mode)*20;
        secondsLeft=duration(mode);
        return true;
    }
    void launch(){if(phase==READY)phase=FLYING;}
    void cancel(){paid=false;phase=mode=kills=secondsLeft=ticks=0;}
    boolean joinable(){return phase==READY||phase==FLYING&&ticks>20*(duration(mode)-10);}
    void mirror(Sortie leader){
        mode=leader.mode;phase=leader.phase;kills=leader.kills;secondsLeft=leader.secondsLeft;
    }
    boolean settle(){
        if(phase!=WON||paid)return false;
        paid=true;
        xp=(int)Math.min(1000000000L,(long)xp+reward(mode));
        return true;
    }
    void down(){
        if(phase==FLYING&&goal(mode)>0&&++kills>=goal(mode))phase=WON;
    }
    void fail(){if(busy())phase=LOST;}
    void tick(){
        if(phase!=FLYING)return;
        secondsLeft=(--ticks+19)/20;
        if(ticks==0)phase=mode==BREAKAWAY?WON:LOST;
    }
}
