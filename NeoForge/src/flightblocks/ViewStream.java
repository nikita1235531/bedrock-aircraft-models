package flightblocks;

/** Local subscription to one entity. Ignore late frames from a previous camera. */
final class ViewStream {
    private int id=-1;
    private long last;
    private boolean storm;

    boolean active(){return id>=0;}
    boolean matches(int entity){return active() && id==entity;}
    void start(int entity,boolean storm,long tick){
        id=entity;
        this.storm=storm;
        last=tick;
    }
    boolean receive(int entity,long tick){
        if(!matches(entity))return false;
        last=tick;
        return true;
    }
    boolean lost(boolean missing,long tick){
        return !active() || (storm?tick-last>60:missing);
    }
    boolean bridgeGap(boolean wasReady,int waiting){
        return active() && storm && wasReady && waiting<6;
    }
    void clear(){id=-1;}
}
