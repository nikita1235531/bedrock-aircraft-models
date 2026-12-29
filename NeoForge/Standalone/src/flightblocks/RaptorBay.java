package flightblocks;

import java.util.UUID;

/** Server-owned bay cycle. A queued shot is never restored from a world save. */
final class RaptorBay {
    static final int TRAVEL=8;
    private static final int DWELL=6;
    private record Request(int slot, UUID pilot, UUID target) {}
    private Request pending;
    private int hold;
    int position,active,display;
    static String side(int slot){return slot==1?" L":slot==2?" R":"";}
    /** Two bays under the belly. Slot zero hangs one missile in each, the other slots fill one bay. */
    static double center(int slot){return slot==0?0:slot==1?-.46:.46;}
    static double spread(int slot){return slot==0?.46:.19;}
    static boolean opens(int slot,int bay){return slot==0||slot==bay;}
    static int legacyMask(int slot,int longRange,int ir){
        return (slot==1?ir:slot==0?longRange:longRange>>2)&3;
    }
    float previous,opening;

    boolean queue(int slot, UUID pilot, UUID target){
        if(slot<0||slot>=3||pending!=null||pilot==null||target==null)return false;
        pending=new Request(slot,pilot,target);
        return true;
    }
    boolean busy(){return pending!=null;}
    void cancel(){pending=null;}
    boolean tick(int slot, UUID pilot, UUID target){
        if(pending!=null&&(!pending.pilot.equals(pilot)||!pending.target.equals(target)||pending.slot!=slot))cancel();
        if(pending!=null){
            if(active!=slot&&position>0){hold=0;position--;return false;}
            active=slot;
            if(position<TRAVEL){position++;return false;}
            cancel();
            hold=DWELL;
            return true;
        }
        if(hold>0)hold--;
        else if(position>0)position--;
        return false;
    }
    void animate(int slot,int step){
        if(display!=slot){
            if(opening>0||previous>0){animate(0);return;}
            display=slot;
        }
        animate(step);
    }
    void animate(int step){
        previous=opening;
        opening+=Math.clamp((step-opening*TRAVEL),-1f,1f)/TRAVEL;
    }
    boolean visible(double dx,double dz){
        int range=FlightScale.AIR*(position==0?1:2)/3;
        return dx*dx+dz*dz<=range*(double)range;
    }
}
