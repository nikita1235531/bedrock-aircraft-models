package flightblocks;

import java.util.List;
import java.io.DataInputStream;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.CompoundTag;

final class PresentationCheck {
    static void run() throws Exception {
        checkSoundBanks();
        try(var in=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/textures/cockpit/trim.png")){
            var trim=javax.imageio.ImageIO.read(in);
            assert trim.getWidth()==384 && trim.getHeight()==32;
        }
        var panel=new PanelPixels();
        panel.standby(300,600,.75,97,1,false);
        var previous=panel.pixels.clone();
        panel.flightDials(-45,-8,0,false);
        int start=256*PanelPixels.SIZE;
        assert java.util.Arrays.equals(previous,0,start,panel.pixels,0,start);
        for(int y=start;y<previous.length;y+=PanelPixels.SIZE)
            assert java.util.Arrays.equals(previous,y,y+320,panel.pixels,y,y+320);
        previous=panel.pixels.clone();
        panel.flightDials(315,-8,0,false);
        assert java.util.Arrays.equals(previous,panel.pixels);
        panel.flightDials(80,21,1,true);
        assert !java.util.Arrays.equals(previous,panel.pixels);
        assert RaptorExhaust.travel(-1)==0 && RaptorExhaust.travel(0)==1;
        assert RaptorExhaust.travel(6.47f-6.982f)==0;
        assert RaptorExhaust.travel(6.97f-6.982f)==1;
        assert RaptorExhaust.opening(0,0)<RaptorExhaust.opening(1,0);
        assert RaptorExhaust.opening(1,0)<RaptorExhaust.opening(1,1);
        assert RaptorExhaust.flatten(0)==1 && RaptorExhaust.flatten(2)==0;
        RaptorExhaust.plume((x,y,z,r,g,b,a)->{
            assert z<0 && z>-.385f && x>.3f && y<.3f;
        }).emit(.3f,.3f,0,255,255,255,1);
        for(int i=0;i<=20;i++){
            float heat=i/20f,flame=Math.max(0,2*heat-1);
            int[] count={0};
            RaptorExhaust.glow(heat,flame,1,16,(x,y,z,r,g,b,a)->{
                assert z<-.51f&&z>-.73f && Math.abs(x)<.52f && Math.abs(y)<.225f*RaptorExhaust.opening(heat,flame);
                assert a>=0 && a<=255;
                count[0]++;
            });
            assert i==0?count[0]==0:count[0]>0 && count[0]%4==0;
            RaptorExhaust.glow(heat,flame,-1,16,(x,y,z,r,g,b,a)->{throw new AssertionError("front glow");});
        }
        for(int variant=0;variant<FlightBlocks.IDS.length;variant++){
            assert AirframeAudio.supports(variant)==(variant!=1&&variant!=3);
            String base=FlightBlocks.IDS[variant].replace("_ua","");
            if(variant<7&&variant!=1&&variant!=3){
                assert FlightAlerts.engine(variant).equals("ru_"+base);
                sound(FlightAlerts.engine(variant,"ready"));
            }else assert FlightAlerts.engine(variant).equals(base);
            if(AirframeAudio.supports(variant)){
                for(String key:List.of("stop","decel","intake","exhaust","burner","burn_on","burn_off",
                        "wind","fault","hood_open","hood_close","gear_open","gear_close","latch","switch",
                        "touch","hit","crash","caution","urgent"))sound(FlightAlerts.engine(variant,key));
            }
            String id=FlightBlocks.IDS[variant].replace("_ua","");
            float closed=AircraftEffects.aperture(variant,0,0);
            assert closed>.8f&&closed<AircraftEffects.aperture(variant,.5f,.5f);
            assert AircraftEffects.aperture(variant,1,1)==1;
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
            var rig=ImportedRig.tracks(id);
            if(rig.isEmpty()){
                assert doors==7&&legs==7:id;
                assert brakes==new int[]{2,2,2,2,1,1,0,0,4,0}[variant]:id;
                assert metal>=ports:id;
            }else{
                assert rig.keySet().stream().filter(n->!n.contains("Hatch")).count()==3:id;
                assert rig.keySet().stream().filter(n->n.contains("Hatch")).count()>=3:id;
            }
            assert ports==(variant==FlightBlocks.F16C?1:2)&&painted>0:id;
            for(String cue:List.of("engine","start","flyby"))sound(FlightAlerts.engine(variant,cue));
            String profile=JetMix.profile(variant);
            assert profile.equals(variant<7?"mig_29":variant==7?"rafale_c":variant==8?"f16c":"f22");
            for(String suffix:List.of("engine","start","stop","intake","exhaust","hot","cab_idle","cab_max","cab_hot","cab_start","cab_stop"))
                sound(profile+"_"+suffix);
            String gun=JetMix.gun(variant);
            sound(gun+"_attack");
            sound(gun+"_release");
            assert PresentationCheck.class.getResource("/assets/flightblocks/aircraft/cab_"+FlightBlocks.IDS[variant]+".mesh")!=null;
            try(var in=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/textures/cockpit/"+FlightBlocks.IDS[variant]+".png")){
                var skin=javax.imageio.ImageIO.read(in);
                assert skin.getWidth()==1024 && skin.getHeight()==1024;
            }
            assert gun.equals(variant==7?"giat":variant>=8?"vulcan":"gsh");
            for(String suffix:List.of("_1","_2","_3","_far"))sound(gun+suffix);
            String prefix=variant>=7?"us_":variant==1||variant==3?"ua_":"ru_";
            for(String cue:List.of("engine","fuel","hot","pull_up","sink_rate","too_low_gear",
                    "threat","decoy","attack","g_limit")){
                String event=FlightAlerts.warning(variant,cue);
                String expected=prefix.equals("ru_")?switch(cue){
                    case "threat" -> "su_33_incoming";
                    case "attack" -> "su_33_lock";
                    case "g_limit" -> "radio_g_limit";
                    case "pull_up","sink_rate","too_low_gear" -> "su_33_"+cue;
                    default -> prefix+cue;
                }:prefix+cue;
                assert event.equals(expected):id+" "+cue;
                assert FlightAlerts.radio(variant,"radio_"+cue).equals(event);
                assert FlightAlerts.voiceGain(event)>0&&FlightAlerts.voiceGain(event)<=1;
                // The existing Su-33 events use different filenames for terrain alerts.
                sound(switch(event){
                    case "su_33_pull_up" -> "su_33_climb";
                    case "su_33_sink_rate" -> "su_33_low";
                    case "su_33_too_low_gear" -> "su_33_gear";
                    default -> event;
                });
            }
        }
        for(String id:List.of("burner","burner_on","burner_off","intake","spool_stop","engine_fault",
                "throttle_down","vulcan_up","vulcan_down","blast_far"))sound(id);
        engineMix();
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
    private static void engineMix(){
        var mix=new JetMix();
        assert mix.transition(0)==JetMix.Cue.NONE;
        assert mix.transition(.04f)==JetMix.Cue.START;
        assert mix.transition(1)==JetMix.Cue.NONE;
        assert mix.transition(1.05f)==JetMix.Cue.LIGHT;
        assert mix.transition(1.02f)==JetMix.Cue.NONE;
        assert mix.transition(1)==JetMix.Cue.CUT;
        int decels=0;
        for(int i=1;i<=21;i++)if(mix.transition(1-.04f*i)==JetMix.Cue.DECEL)decels++;
        assert decels==1;
        assert mix.transition(0)==JetMix.Cue.STOP;
        assert mix.transition(0)==JetMix.Cue.NONE;
        var engines=new EngineDamage();
        mix.update(1.1f,360,-1,engines);
        float intake=mix.intake,exhaust=mix.exhaust,burner=mix.burner;
        assert mix.fault==0&&burner>0;
        mix.update(1.1f,360,1,engines);
        assert mix.intake>intake&&mix.exhaust<exhaust&&mix.burner<burner;
        engines.hit(0,20,true);
        mix.update(.45f,120,0,engines);
        assert mix.fault>0&&mix.burner==0;
        mix.update(0,0,0,engines);
        assert mix.fault+mix.turbine+mix.exhaust+mix.intake==0;
        assert JetMix.range(192,56,192)==0&&JetMix.range(10,56,192)>JetMix.range(60,56,192);
        assert JetMix.delay(20)==0&&JetMix.delay(120)>0&&JetMix.delay(200)>JetMix.delay(120);
    }

    private static void checkSoundBanks() throws Exception {
        try(var in=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/sounds.json")){
            var manifest=com.google.gson.JsonParser.parseReader(
                new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for(String plane:List.of("mig_29","su_24m","su_30","su_33","su_34")){
                for(String cue:List.of("engine","intake","exhaust","burner","wind","flyby","fault",
                        "start","stop","decel","burn_on","burn_off","gear_open","gear_close",
                        "hood_open","hood_close","latch","switch","ready","touch","hit","crash",
                        "caution","urgent")){
                    String id="ru_"+plane+"_"+cue;
                    var sounds=manifest.getAsJsonObject(id).getAsJsonArray("sounds");
                    assert sounds.size()==1 && sounds.get(0).getAsString().equals("flightblocks:"+id):id;
                    sound(id);
                }
            }
        }
    }

    private static void sound(String id) throws Exception {
        try(var in=PresentationCheck.class.getResourceAsStream("/assets/flightblocks/sounds/"+id+".ogg")){
            assert in!=null&&new String(in.readNBytes(4),java.nio.charset.StandardCharsets.US_ASCII).equals("OggS"):id;
        }
    }
}
