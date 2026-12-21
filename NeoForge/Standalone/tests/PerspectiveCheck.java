package flightblocks;

import static flightblocks.MissilePerspective.*;
import static flightblocks.MissilePerspective.Action.*;
import static net.minecraft.client.CameraType.*;
import java.util.List;

final class PerspectiveCheck {
    private static Avionics.Echo echo(int id,int kind,boolean own){
        return new Avionics.Echo(id,kind,0,0,0,0,!own,own);
    }

    static void run(){
        assert FIRST_PERSON.cycle()==THIRD_PERSON_BACK;
        assert THIRD_PERSON_BACK.cycle()==THIRD_PERSON_FRONT;
        assert THIRD_PERSON_FRONT.cycle()==FIRST_PERSON;
        for(var type:net.minecraft.client.CameraType.values()){
            assert action(type,false,false,-1)==VANILLA;
            assert action(type,true,false,42)==RETURN;
        }
        assert action(FIRST_PERSON,false,false,42)==VANILLA;
        assert action(THIRD_PERSON_BACK,false,false,42)==WATCH;
        assert action(THIRD_PERSON_BACK,true,true,-1)==ADVANCE;
        assert action(THIRD_PERSON_FRONT,false,false,42)==VANILLA;
        assert candidate(42,true,List.of())==42;
        assert candidate(-1,false,List.of())==-1;
        assert candidate(42,false,List.of(echo(42,-3,false),echo(22,0,true),echo(37,-6,true)))==-1;
        for(var store:Weapon.values()){
            int kind=-1-store.ordinal();
            var contacts=List.of(echo(12,kind,true),echo(17,-2,true),echo(29,kind,false));
            assert candidate(12,false,contacts)==12;
            assert candidate(99,false,contacts)==17;
        }
        System.out.println("F5 perspective cycle, skip, manual return and five missile variants OK");
    }
}
