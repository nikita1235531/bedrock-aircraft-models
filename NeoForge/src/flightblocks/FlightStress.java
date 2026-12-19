package flightblocks;

/** Arcade values at 20 ticks per second. Only the server advances these timers. */
final class FlightStress {
    private float heat, strain;
    private int pilot=-1, unconscious, recovery;
    private boolean hot;

    int tick(int id, boolean airborne, float g, float power) {
        if(id!=pilot || !airborne){
            pilot=id;
            unconscious=recovery=0;
            strain=0;
        }
        float load=airborne && id!=-1 ? Math.abs(g) : 1;
        float burn=Math.clamp((power-1)/2,0,1);
        heat=Math.clamp(heat+(airborne ? .065f*Math.max(0,load-3)+.19f*burn-.09f : -.4f),0,100);
        hot=heat>=95 || (hot && heat>65);
        if(unconscious>0) {
            if(--unconscious==0)recovery=60;
        } else if(recovery>0) {
            recovery--;
            strain=Math.max(0,strain-3);
        } else {
            strain=Math.clamp(strain+(load>5 ? (load-5)*.65f : -1.6f),0,100);
            if(strain>=100)unconscious=35;
        }
        return Math.round(heat) | Math.round(strain)<<8 | (hot?65536:0) | (unconscious>0?131072:0);
    }
}
