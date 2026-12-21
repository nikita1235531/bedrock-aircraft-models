package flightblocks;

/** Timed game lock, in server ticks. A changed contact starts a fresh attempt. */
final class Acquisition {
    int candidate=-1,progress,lost;
    int duration(Weapon.Mode mode){return mode==Weapon.Mode.IR?12:18;}
    void clear(){candidate=-1;progress=lost=0;}
    void begin(int id){clear();candidate=id;}
    void miss(){clear();lost=24;}
    boolean advance(Weapon.Mode mode,boolean valid){
        if(lost>0)lost--;
        if(candidate<0)return false;
        if(!valid){miss();return false;}
        return ++progress>=duration(mode);
    }
}
