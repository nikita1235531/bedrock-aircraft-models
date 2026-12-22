package flightblocks;

import java.util.List;
import java.io.DataInputStream;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.CompoundTag;

final class PresentationCheck {
    static void run() throws Exception {
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            String id=FlightBlocks.IDS[variant].replace("_ua","");
            float closed=AircraftEffects.aperture(variant,0);
            assert closed>.8f&&closed<AircraftEffects.aperture(variant,.5f);
            assert AircraftEffects.aperture(variant,1)==1;
            assert AircraftEffects.lip(variant,4,5)==0;
            assert AircraftEffects.lip(variant,6,5)==1;
            var mounts=Weapon.layout(variant);
            assert !Weapon.validStation(variant,-1,0,0)&&!Weapon.validStation(variant,mounts.length,0,0);
            for(int i=0;i<mounts.length;i++){
                for(int n=0;n<Weapon.capacity(variant,i);n++)assert Weapon.validStation(variant,i,n,0)==(variant!=FlightBlocks.F16C);
                assert !Weapon.validStation(variant,i,Weapon.capacity(variant,i),0);
            }
            int ports=0,painted=0,metal=0,brakes=0,doors=0,legs=0;
            var stream=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/aircraft/"+id+".mesh");
            try(var in=new DataInputStream(new GZIPInputStream(stream))){
                for(int n=in.readInt();n>0;n--){
                    String name=in.readUTF();
                    in.readUTF();in.skipNBytes(12);
                    int material=in.readInt(),count=in.readInt();
                    assert !name.equals("move_fb_brake"):id;
                    if(name.startsWith("move_fb_brake_")){
                        assert count>0&&Airbrake.degrees(variant,name,0)==0;
                        assert Airbrake.degrees(variant,name,1)*(name.contains("upper")?-1:1)>0;
                        brakes++;
                    }
                    if(name.startsWith("move_fb_door_")&&count>0)doors|=1<<(1+LandingGear.leg(name));
                    if(name.startsWith("move_fb_strut_")&&count>0)legs|=1<<(1+LandingGear.leg(name));
                    if(name.startsWith("move_fb_jet_"))ports++;
                    if(count>0&&AircraftEffects.nozzle(name))metal++;
                    if(material==0&&AircraftEffects.exterior(name))painted+=count;
                    in.skipNBytes(36L*count);
                }
            }
            assert doors==7&&legs==7:id;
            assert brakes==new int[]{2,2,2,2,1,1,0,0,4,0}[variant]:id;
            assert ports==(variant==FlightBlocks.F16C?1:2)&&metal>=ports&&painted>0:id;
            for(String cue:List.of("radio_threat","radio_decoy","radio_attack","radio_g_limit")){
                String voice=FlightAlerts.radio(variant,cue);
                assert voice.startsWith(variant==7?"rafale_":variant==8||variant==9?"us_":"radio_");
                sound(voice);
            }
        }
        for(String cue:List.of("engine","fuel","hot","pull_up","sink_rate","too_low_gear"))sound("us_"+cue);
        assert FlightAlerts.strain(8,false)==0&&FlightAlerts.strain(1,true)==0;
        assert FlightAlerts.strain(7,true)>FlightAlerts.strain(4,true);
        assert AircraftEffects.mist(1,9,true)==0;
        assert AircraftEffects.mist(3,3,true)>AircraftEffects.mist(3,3,false);
        assert !AircraftEffects.exterior("pilot_seat")&&!AircraftEffects.exterior("glass")&&!AircraftEffects.exterior("move_fb_dials");
        assert !Weapon.validStation(7,2,0,WingDamage.impact(0,2,40));
        var state=new AirframeDamage();
        state.mark(7,2.5f,3,14);state.mark(0,6,6,9);
        var tag=new CompoundTag();state.save(tag);
        var loaded=new AirframeDamage();loaded.read(tag);
        assert loaded.marks.length==2;
        loaded.repair(100);assert loaded.marks.length==0;
        for(String s:List.of("strain_air","strain_hull","rafale_pull_up","rafale_sink_rate","rafale_too_low_gear",
                "rafale_hot","rafale_engine","rafale_fuel"))sound(s);
        System.out.println(FlightBlocks.IDS.length+" aircraft: nozzle meshes, exterior, stores, damage, vapor and radio checks OK");
    }
    private static void sound(String id) throws Exception {
        try(var in=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/sounds/"+id+".ogg")){
            assert in!=null&&new String(in.readNBytes(4),java.nio.charset.StandardCharsets.US_ASCII).equals("OggS"):id;
        }
    }
}
