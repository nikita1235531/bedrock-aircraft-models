package flightblocks;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class SpeedProfileCheck {
    public static void main(String[] args) throws Exception {
        String[] names={"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34"};
        for(int i=0;i<names.length;i++){
            String path="/data/flightblocks/sbw/vehicles/"+names[i]+".json";
            try(var reader=new InputStreamReader(SpeedProfileCheck.class.getResourceAsStream(path), StandardCharsets.UTF_8)){
                var engine=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("EngineInfo");
                assert engine.get("SpeedRate").getAsDouble()>0;
            }
        }
        for(var v:java.util.List.of(new net.minecraft.world.phys.Vec3(18,0,0),
                new net.minecraft.world.phys.Vec3(0,-14,0),new net.minecraft.world.phys.Vec3(-7,-8,12),
                new net.minecraft.world.phys.Vec3(1,2,3),net.minecraft.world.phys.Vec3.ZERO)){
            var limited=SpeedProfile.limit(v);
            assert Math.abs(limited.length()*72-Math.min(450,v.length()*72))<1e-8;
            assert limited.cross(v).length()<1e-8;
        }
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
