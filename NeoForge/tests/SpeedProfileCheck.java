package flightblocks;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class SpeedProfileCheck {
    public static void main(String[] args) throws Exception {
        String[] names={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34"};
        int[] expected={1237,1237,920,920,1044,1044,983};
        for(int i=0;i<names.length;i++){
            String path="/data/flightblocks/sbw/vehicles/"+names[i]+".json";
            try(var reader=new InputStreamReader(SpeedProfileCheck.class.getResourceAsStream(path), StandardCharsets.UTF_8)){
                var engine=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("EngineInfo");
                double speed=SpeedProfile.cruise(engine.get("SpeedRate").getAsDouble());
                assert speed==expected[i] : names[i]+" "+speed;
            }
        }
        assert SpeedProfile.cruise(Double.NaN)==700;
        assert SpeedProfile.cruise(0)==700;
        assert SpeedProfile.cruise(10)==1600;
        if(args.length>0){
            var loader=SpeedProfileCheck.class.getClassLoader();
            var handler=Class.forName("com.antigravity.superbwarfare_speed.FlightPhysicsHandler",false,loader);
            var vehicle=Class.forName("com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity",false,loader);
            assert handler.getDeclaredMethod("isAerialVehicle",vehicle).getReturnType()==boolean.class;
            assert handler.getDeclaredMethod("getAircraftMaxSpeedKmH",vehicle).getReturnType()==double.class;
        }
        System.out.println("7 speed profiles OK");
    }
}
