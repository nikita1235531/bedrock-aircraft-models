package flightblocks;

/** Independent expiries keep a later lock message from hiding a launch. */
final class CabinAlert {
    private int lock, incoming;
    void receive(boolean launched){
        if(launched)incoming=24;
        else lock=30;
    }
    void tick(){
        if(lock>0)lock--;
        if(incoming>0)incoming--;
    }
    int mode(){return incoming>0?2:lock>0?1:0;}
    void clear(){lock=incoming=0;}
}
