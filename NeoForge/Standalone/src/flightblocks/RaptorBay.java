package flightblocks;

import java.util.UUID;

/** Server-owned bay cycle. A queued shot is never restored from a world save. */
final class RaptorBay {
    static final int TRAVEL=8;
    private static final int DWELL=6;
    private record Request(int slot, UUID pilot, UUID target) {}
    private Request pending;
    private int hold;
    int position;
    float previous,opening;

    boolean queue(int slot, UUID pilot, UUID target){
        if(pending!=null||pilot==null||target==null)return false;
        pending=new Request(slot,pilot,target);
        return true;
    }
    boolean busy(){return pending!=null;}
    void cancel(){pending=null;}
    boolean tick(int slot, UUID pilot, UUID target){
        if(pending!=null&&(!pending.pilot.equals(pilot)||!pending.target.equals(target)||pending.slot!=slot))cancel();
        if(pending!=null){
            if(position<TRAVEL){position++;return false;}
            cancel();
            hold=DWELL;
            return true;
        }
        if(hold>0)hold--;
        else if(position>0)position--;
        return false;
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
