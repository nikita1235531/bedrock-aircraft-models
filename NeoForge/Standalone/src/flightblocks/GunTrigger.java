package flightblocks;

/** Only an attack started in gun mode may repeat. Never repeat a store release. */
final class GunTrigger {
    private boolean burst;
    int poll(boolean enabled,boolean gun,boolean pressed,boolean down){
        if(!enabled){burst=false;return 0;}
        if(pressed)burst=gun;
        boolean repeat=burst&&gun&&down;
        burst=repeat;
        if(pressed&&!gun)return Avionics.FIRE;
        return repeat||pressed?Avionics.GUN:0;
    }
}
