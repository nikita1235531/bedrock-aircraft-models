package flightblocks;

/** Local subscription to one entity. Ignore late frames from a previous camera. */
final class ViewStream {
    private int id=-1;
    private long last;
    private boolean streamed;

    boolean active(){return id>=0;}
    boolean matches(int entity){return active() && id==entity;}
    void start(int entity,boolean streamed,long tick){
        id=entity;
        this.streamed=streamed;
        last=tick;
    }
    boolean receive(int entity,long tick){
        if(!matches(entity))return false;
        last=tick;
        return true;
    }
    boolean lost(boolean missing,long tick){
        return !active() || (streamed?tick-last>60:missing);
    }
    boolean bridgeGap(boolean wasReady,int waiting){
        return active() && streamed && wasReady && waiting<6;
    }
    void clear(){id=-1;}
}
