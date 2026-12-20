package flightblocks;

import java.util.List;
import net.minecraft.client.CameraType;

/** The missile view overlays the rear view without changing the saved vanilla camera. */
final class MissilePerspective {
    enum Action { VANILLA, WATCH, ADVANCE, RETURN }

    static Action action(CameraType current,boolean following,boolean viaCycle,int candidate){
        if(following)return viaCycle?Action.ADVANCE:Action.RETURN;
        return current==CameraType.THIRD_PERSON_BACK && candidate>=0?Action.WATCH:Action.VANILLA;
    }

    static int candidate(int lastShot,boolean localAlive,List<Avionics.Echo> contacts){
        if(lastShot>=0 && localAlive)return lastShot;
        int other=-1;
        for(var e:contacts){
            if(!e.own()||e.kind()>=0||e.kind()==-6)continue;
            if(e.id()==lastShot)return lastShot;
            other=Math.max(other,e.id());
        }
        return other;
    }
}
