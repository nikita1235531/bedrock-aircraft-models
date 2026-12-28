package flightblocks;

/** A trained pilot stands nine times his weight for some seven seconds. 20 ticks per second. Only the server advances these timers. */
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
        float load=airborne && id!=-1 ? g<0 ? 4-1.6f*g : g : 1;       // blood in the head hurts sooner than weight
        float burn=Throttle.burner(power);
        heat=Math.clamp(heat+(airborne ? .065f*Math.max(0,load-4)+.19f*burn-.09f : -.4f),0,100);
        hot=heat>=95 || (hot && heat>65);
        if(unconscious>0) {
            if(--unconscious==0)recovery=60;
        } else if(recovery>0) {
            recovery--;
            strain=Math.max(0,strain-3);
        } else {
            strain=Math.clamp(strain+(load>6.2f ? (load-6.2f)*.24f : -1.2f),0,100);
            if(strain>=100)unconscious=35;
        }
        return Math.round(heat) | Math.round(strain)<<8 | (hot?65536:0) | (unconscious>0?131072:0);
    }
}
