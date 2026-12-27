package flightblocks;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;

public final class AssetTest {
    private static InputStream resource(String path){
        return Objects.requireNonNull(AssetTest.class.getResourceAsStream("/assets/flightblocks/"+path),path);
    }
    public static void main(String[] args) throws Exception {
        assert ReceiverRange.accepts(165*165);
        assert !ReceiverRange.accepts(165*165+.001);
        assert ReceiverRange.noise(0)==.29f;
        assert ReceiverRange.noise(80*80)==.47f;
        assert ReceiverRange.noise(105*105)>.65f;
        assert ReceiverRange.noise(130*130)==.90f;
        assert ReceiverRange.noise(165*165)==.915f;
        for(int i=1;i<=165;i++)assert ReceiverRange.noise(i*i)>ReceiverRange.noise((i-1)*(i-1));
        try(var in=AssetTest.class.getResourceAsStream("/data/flightblocks/tags/entity_type/radar_targets.json")){
            var tag=com.google.gson.JsonParser.parseReader(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            assert !tag.get("replace").getAsBoolean();
            var targets=new HashSet<String>();
            tag.getAsJsonArray("values").forEach(v->targets.add(v.getAsString()));
            assert targets.size()==FlightBlocks.IDS.length;
            for(String id:FlightBlocks.IDS)assert targets.contains("flightblocks:"+id):id;
        }
        for(String name:List.of("chuika_hand","chuika_inventory","chuika_ground","chuika_third","ew_station","fiber_spool","fpv_fiber","pilot_monitor")){
            try(var in=resource("models/item/"+name+".json")){
                var model=com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
                assert !model.getAsJsonArray("elements").isEmpty():name;
                for(var entry:model.getAsJsonObject("textures").entrySet()){
                    String path=entry.getValue().getAsString();
                    if(path.startsWith("#"))continue;
                    try(var texture=resource("textures/"+path.substring("flightblocks:".length())+".png")){
                        assert ImageIO.read(texture)!=null:path;
                    }
                }
            }
        }
        try(var in=AssetTest.class.getResourceAsStream("/data/flightblocks/recipe/fpv_fiber.json")){
            var recipe=com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
            var inputs=new HashSet<String>();
            recipe.getAsJsonArray("ingredients").forEach(i->inputs.add(i.getAsJsonObject().get("item").getAsString()));
            assert inputs.equals(Set.of("flightblocks:kvn","flightblocks:fiber_spool"));
            assert recipe.getAsJsonObject("result").get("id").getAsString().equals("flightblocks:fpv_fiber");
        }
        try(var in=resource("blockstates/ew_station.json")){
            var states=com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonObject("variants");
            assert states.size()==16;
            for(String direction:List.of("north","south","west","east"))for(String half:List.of("upper","lower"))
                for(boolean lit:new boolean[]{true,false}){
                    var key="facing="+direction+",half="+half+",lit="+lit;
                    var name="block/ew_station_"+half+(lit?"_on":"");
                    assert states.getAsJsonObject(key).get("model").getAsString().equals("flightblocks:"+name);
                    try(var model=resource("models/"+name+".json")){assert model.read()!=-1;}
                }
        }
        for(String sound:List.of("ew_power","chuika_key"))try(var in=resource("sounds/"+sound+".ogg")){
            assert Arrays.equals(in.readNBytes(4),new byte[]{79,103,103,83});
        }
        try(var in=resource("models/item/store_cart.json")){
            assert new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).contains("flightblocks:block/store_cart");
        }
        try(var in=resource("models/block/store_cart.json")){assert in.read()!=-1;}
        for(String locale:List.of("ru_ru","en_us"))try(var in=resource("lang/"+locale+".json")){
            String labels=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            for(String key:List.of("item.flightblocks.chuika","item.flightblocks.fiber_spool","block.flightblocks.ew_station",
                    "flightblocks.chuika.empty","flightblocks.chuika.cut","flightblocks.link.optical","flightblocks.link.radio","flightblocks.link.noise","item.flightblocks.fpv_fiber","item.flightblocks.pilot_monitor","flightblocks.monitor.help"))
                assert labels.contains(key):locale+" "+key;
            for(String key:"folded deploying undeploying off spinning align fault ammo empty locked remote auto manual select stale fire".split(" "))
                assert labels.contains("\"flightblocks.buk."+key+"\""):locale+" "+key;
            for(String key:List.of("hangar","ordnance","spec","standard","airGround","air","fits","orbit","wingStatus","listView"))
                assert labels.contains("\"flightblocks.ui."+key+"\""):locale+" "+key;
            for(var weapon:Weapon.values())
                assert labels.contains("\"item.flightblocks."+weapon.id+"\""):locale+" "+weapon;
        }
        for(var weapon:Weapon.values())try(var in=resource("textures/overlay/"+weapon.id+".png")){
            assert in.read()!=-1;
        }
        for(String id:List.of("ew_mast","ew_panel")){
            try(var in=resource("blockstates/"+id+".json")){
                var states=com.google.gson.JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject().getAsJsonObject("variants");
                for(String dir:List.of("north","east","south","west"))for(boolean on:List.of(true,false)){
                    var entry=states.getAsJsonObject("facing="+dir+",lit="+on);
                    assert entry.get("model").getAsString().equals("flightblocks:block/"+id+(on?"_on":""));
                }
            }
            for(String file:List.of("item/"+id,"block/"+id,"block/"+id+"_on"))
                try(var in=resource("models/"+file+".json")){assert in.read()!=-1;}
        }
        for(String atlas:List.of("ew_idle","ew_active"))try(var in=resource("textures/block/"+atlas+".png")){
            var image=ImageIO.read(in);
            assert image.getWidth()==128 && image.getHeight()==128;
        }
        var icons=new ArrayList<>(List.of(FlightBlocks.IDS));
        for(var w:Weapon.values())icons.add(w.id);
        for(String id:icons){
            try(var in=resource("models/item/"+id+".json")){
                String json=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
                assert json.contains("minecraft:builtin/entity")&&json.contains("flightblocks:item/"+id+"\""):id;
            }
            try(var in=resource("aircraft/"+id.replace("_ua","")+".mesh")){
                assert in.read()!=-1:id;
            }
        }
        try(var in=resource("textures/wing_mist.png")){
            var mist=ImageIO.read(in);
            assert mist.getWidth()==256 && mist.getHeight()==128;
        }
        for(var id:List.of("su_30","su_34","f16c","f22"))
            for(var action:List.of("engine","start","flyby"))
                try(var in=new DataInputStream(resource("sounds/"+id+"_"+action+".ogg"))){
                    assert in.readInt()==0x4f676753;
                }
        assert AircraftLod.at(47*47)==AircraftLod.CLOSE;
        assert AircraftLod.at(48*48)==AircraftLod.MEDIUM;
        assert AircraftLod.at(128*128)==AircraftLod.FAR;
        try(var in=resource("textures/bedrock/wreck/impact.png")){
            var marks=ImageIO.read(in);
            assert marks.getWidth()==128&&marks.getHeight()==32;
            var variants=new HashSet<Integer>();
            for(int x=0;x<128;x+=32){
                assert (marks.getRGB(x+16,16)>>>24)==255;
                assert (marks.getRGB(x,0)>>>24)==0;
                variants.add(Arrays.hashCode(marks.getRGB(x,0,32,32,null,0,32)));
            }
            assert variants.size()==4;
        }
        try(var in=resource("textures/canopy.png")){
            var glass=ImageIO.read(in);
            assert glass.getWidth()==512&&glass.getHeight()==512;
            int clear=0,glints=0;
            for(int y=0;y<glass.getHeight();y++)for(int x=0;x<glass.getWidth();x++){
                int alpha=glass.getRGB(x,y)>>>24;
                if(alpha==0)clear++;
                if(alpha>200)glints++;
            }
            assert clear>glass.getWidth()*glass.getHeight()*.90 && glints>500;
        }
        for(String id:List.of("mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22")){
            String model=id.replace("_ua","");
            var tracks=ImportedRig.tracks(model);
            boolean imported=!tracks.isEmpty();
            int panes=0,fixedPanes=0;
            for(String file:List.of("bedrock/vehicle/"+id,"item/"+id,"canopy","metal")){
                try(var in=resource("textures/"+file+".png")){
                    var image=ImageIO.read(in);
                    assert image!=null:file;
                    if(file.startsWith("bedrock/vehicle/"))
                        assert image.getWidth()==1024&&image.getHeight()==image.getWidth():file;
                }
            }
            var parents=new HashMap<String,String>();
            int variant=Arrays.asList(FlightBlocks.IDS).indexOf(id);
            var anchors=new HashSet<String>();
            var pivots=new HashMap<String,Float>();
            int wheels=0,rings=0,panels=0,scars=0;
            var hinges=new TrailingEdgeTest();
            int[] crowns=new int[2];
            // Match JetRenderer's override order. On the Su-24 the base mesh
            // has an empty display anchor and all active displays are in cab_*.
            record Faces(int material,int count){}
            var rendered=new HashMap<String,Faces>();
            int[] cost=new int[3];
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(resource("aircraft/"+model+".mesh"))))){
                int count=in.readInt();
                for(int i=0;i<count;i++){
                    String name=in.readUTF(),parent=in.readUTF();
                    assert parents.put(name,parent)==null:name;
                    float px=in.readFloat(),py=in.readFloat(),pz=in.readFloat();
                    assert Float.isFinite(px)&&Float.isFinite(py)&&Float.isFinite(pz);
                    pivots.put(name,px);
                    if(name.startsWith("move_fb_pylon_")||name.startsWith("move_fb_tip_rail_")){
                        int side=name.endsWith("_l")?0:1;
                        String suffix=side==0?"l":"r";
                        if(model.equals("su_24m")){
                            assert parent.endsWith("_"+suffix)&&Math.abs(pivots.get(parent)-px)<.0001:name;
                            assert parent.matches("move_fb_(inner|mid|outer)_[lr]"):parent;
                        }else assert parent.equals("move_fb_flex_"+suffix):name;
                        int before=anchors.size();
                        for(int slot=0;slot<Weapon.layout(variant).length;slot++){
                            for(int n=side;n<Weapon.capacity(variant,slot);n+=2){
                                if(Weapon.mount(variant,slot,n,0).distanceToSqr(new net.minecraft.world.phys.Vec3(px,py,pz))<1e-8)
                                    anchors.add(slot+"/"+n);
                            }
                        }
                        assert anchors.size()==before+1:id+" "+name;
                    }
                    if(model.equals("f22")&&name.startsWith("move_fb_jet_")){
                        assert Math.abs(px-(name.endsWith("_l")?-.738f:.738f))<.001f;
                        assert Math.abs(py-1.904f)<.001f&&Math.abs(pz-6.982f)<.001f;
                    }
                    int mat=in.readInt(),vertices=in.readInt();
                    assert mat>=0&&mat<=3&&vertices>=0&&vertices%4==0;
                    if(name.startsWith("move_fb_scar") && vertices>0)scars++;
                    rendered.put(name,new Faces(mat,vertices/4));
                    if(mat==1){
                        panes+=vertices/4;
                        if(parent.isEmpty())fixedPanes+=vertices/4;
                        else assert parent.equals("move_fb_canopy")||model.equals("su_24m")&&parent.equals("move_fb_canopy_right"):id+" floating glass "+name;
                    }
                    if(imported&&name.startsWith("move_fb_wheel_")){
                        assert tracks.containsKey(parent)&&vertices>0;
                        wheels++;
                    }
                    if(imported&&name.startsWith("move_bb_"))assert tracks.containsKey(name);
                    if(name.startsWith("move_fb_jet_")){
                        int limit=imported?0:switch(model){case "rafale_c" -> 196; case "f16c" -> 192; case "f22" -> 552; default -> 0;};
                        assert vertices/4==limit:id+" "+name;
                    }
                    if(name.startsWith("pilot_rim_"))assert vertices/4==160:id;
                    if(model.equals("f22")&&name.startsWith("rim_")){
                        assert parent.equals("move_fb_jet_"+name.substring(4));
                        assert vertices/4==(name.endsWith("_l")?96:102);
                    }
                    if(mat==3&&name.contains("wheel"))wheels++;
                    if(mat==3&&name.contains("rim"))rings++;
                    boolean rafaleGlass=id.equals("rafale_c")&&(name.equals("glass")||name.equals("fixed_glass"));
                    boolean projected=(model.equals("su_24m")||model.equals("rafale_c"))&&
                            (name.startsWith("move_fb_door_")||name.startsWith("gear_lip_")||
                             name.startsWith("move_fb_canard_")||name.startsWith("move_fb_brake_lower_")||
                             name.equals("pilot_shell_body"));
                    float[] surface=vertices>0&&(TrailingEdge.surface(name)||name.startsWith("move_fb_sweep_"))
                            ?new float[vertices*9]:null;
                    float firstU=0,firstV=0;
                    float x=0,z=0,u=0,uvY=0;
                    float[] center=new float[3];
                    for(int j=0;j<vertices;j++){
                        for(int k=0;k<9;k++){
                            float v=in.readFloat();
                            if(surface!=null)surface[9*j+k]=v;
                            assert Float.isFinite(v):name;
                            if(k<3)assert Math.abs(v)<32:name;
                            if(id.equals("f22")&&name.startsWith("duct_")){
                                if(k<3)center[k]=(j%4==0?0:center[k])+v/4;
                                if(k==6&&j%4==3&&center[1]>2.85f&&center[2]>0&&center[2]<6.3f){
                                    assert v>0:name+" inward normal above exhaust";
                                    crowns[center[0]<0?0:1]++;
                                }
                            }
                            if(projected){
                                if(k==0)x=v;
                                if(k==2)z=v;
                                if(k==3)u=v;
                                if(k==4)uvY=v;
                                // The Su-24 radome ends at z=-8.67 and has its own paint cell.
                                if(k==6 && (name.startsWith("move_fb_canard_")?Math.abs(v)>.9f:
                                        name.equals("pilot_shell_body")?v<-.94f&&z> -8.67f:v<-.90f)){
                                    boolean foreplane=model.equals("rafale_c")&&name.startsWith("move_fb_canard_");
                                    float texX=foreplane?952.2f+40*z:500+40*z;
                                    float texY=foreplane?528+40*Math.abs(x):360+40*x;
                                    assert Math.abs(u*1024-texX)<.01f:id+" "+name+" U";
                                    assert Math.abs(uvY*1024-texY)<.01f:id+" "+name+" V";
                                    // Rafale canard root starts at |x|=0.77 (v=558.8 px).
                                    if(foreplane)assert texX>=800&&texX<900&&texY>=558.79f&&texY<640;
                                }
                            }
                            if(rafaleGlass&&k==3){
                                if(j%4==0)firstU=v;
                                assert Math.abs(v-firstU)<.10f:name+" repeated U";
                            }
                            if(rafaleGlass&&k==4){
                                if(j%4==0)firstV=v;
                                assert Math.abs(v-firstV)<.18f:name+" repeated V";
                            }
                            if(k==3||k==4)assert v>=-.001f&&v<=1.001f:name+" UV "+v;
                        }
                    }
                    if(surface!=null)hinges.check(variant,name,surface);
                }
                assert in.read()==-1;
            }
            hinges.finish(variant);
            try(var in=new DataInputStream(new GZIPInputStream(resource("aircraft/cab_"+id+".mesh")))){
                for(int n=in.readInt();n>0;n--){
                    String name=in.readUTF();
                    in.readUTF();
                    in.skipNBytes(12);
                    int mat=in.readInt(),vertices=in.readInt();
                    assert vertices>=0&&vertices%4==0;
                    in.skipNBytes(36L*vertices);
                    rendered.put(name,new Faces(mat,vertices/4));
                }
                assert in.read()==-1;
            }
            for(var entry:rendered.entrySet()){
                String name=entry.getKey();
                var f=entry.getValue();
                if(f.material==2)panels+=f.count;
                for(var lod:AircraftLod.values()){
                    if(lod.visible(name,f.material))cost[lod.ordinal()]+=f.count;
                    else assert !name.startsWith("move_fb_jet_")&&!name.startsWith("move_fb_door_")
                            &&!name.startsWith("move_bay_")&&!name.startsWith("move_fb_wheel_"):name;
                }
            }
            int seats=model.equals("su_30")||model.equals("su_24m")||model.equals("su_34")?2:1;
            assert panels==seats:id+" active displays "+panels;
            int expected=switch(model){
                case "mig_29","su_24m","su_30","su_33","rafale_c","f16c" -> 6;
                case "su_34" -> 8;
                default -> 0;
            };
            assert anchors.size()==expected:id;
            assert parents.containsKey("move_boarding_0"):id;
            assert parents.containsKey("move_boarding_1")==(model.equals("su_30")||model.equals("su_24m")):id;
            if(model.equals("su_24m")){
                assert "su24m".equals(parents.get("detail_drag_chute"));
                for(String side:List.of("l","r")){
                    for(int i=0;i<3;i++)
                        assert ((i==2?"move_fb_break_":"move_fb_sweep_")+side).equals(parents.get("move_fb_slat_"+i+"_"+side));
                    for(int i=0;i<2;i++)
                        assert ("move_fb_sweep_"+side).equals(parents.get("move_fb_spoiler_"+i+"_"+side));
                    assert ("pilot_rim_"+side).equals(parents.get("detail_pilot_rim_"+side));
                    for(String gauge:List.of("speed","power"))
                        assert "instrument_gauge_panel".equals(parents.get("move_fb_gauge_"+gauge+"_"+side));
                }
                assert "move_fb_canopy_right".equals(parents.get("door_glass_right"));
                assert "move_fb_canopy".equals(parents.get("door_glass_left"));
            }
            for(String bone:parents.keySet()){
                var seen=new HashSet<String>();
                for(String b=bone;!b.isEmpty();b=parents.get(b)){
                    assert parents.containsKey(b)&&seen.add(b):bone;
                }
            }
            if(imported){
                assert cost[2]>1500&&cost[2]<=cost[1]&&cost[1]<=cost[0]:id;
                assert wheels==(model.equals("su_34")?5:3):id;
                assert panes==switch(model){
                    case "f16c"->28; case "f22"->18; case "su_34"->14; case "mig_29"->34; default->24;
                }:id;
                assert (model.equals("su_34")?"":"move_fb_canopy").equals(parents.get("glass")):id;
                assert fixedPanes==switch(model){
                    case "su_34"->14; case "su_30","su_33"->6; case "mig_29"->18;
                    case "f16c"->7; default->0;
                }:id+" fixed panes "+fixedPanes;
                if(model.equals("su_30")||model.equals("su_33"))
                    assert "move_fb_canopy".equals(parents.get("canopy_arch")):id;
                if(model.equals("f22"))assert parents.keySet().containsAll(List.of("rim_l","rim_r"));
                assert parents.keySet().containsAll(tracks.keySet());
                for(var entry:tracks.entrySet()){
                    var name=entry.getKey();
                    var keys=entry.getValue();
                    assert keys.length>=2&&keys[0][0]==0;
                    for(int i=1;i<keys.length;i++)assert keys[i][0]>keys[i-1][0];
                    for(int i=0;i<=100;i++)assert Math.abs(ImportedRig.pose(id,name,i*.01f).lengthSquared()-1)<1e-5;
                    if(!name.contains("Hatch"))assert Math.abs(ImportedRig.pose(id,name,0).w-1)<1e-5;
                    if(!name.contains("Hatch"))assert Math.abs(ImportedRig.pose(id,name,1).w)<.95;
                }
                System.out.println(id+" "+panes+" glass panels, "+wheels+" wheel groups");
                continue;
            }
            assert panes==(model.equals("rafale_c")?28:23):id;
            assert fixedPanes==(model.equals("rafale_c")?14:7):id;
            assert cost[0]>cost[1]&&cost[1]>cost[2]:Arrays.toString(cost);
            System.out.println(id+" LOD faces "+Arrays.toString(cost));
            assert !parents.containsKey("fine_arch")&&!parents.containsKey("fine_service"):id;
            for(String side:List.of("l","r")){
                assert ("move_fb_tip_"+side).equals(parents.get("nav_lens_"+side));
                assert parents.containsKey("move_fb_breakcap_torn_"+side);
                assert !parents.containsKey("fine_link_ail_"+side);
                assert !parents.containsKey("fine_compressor_"+side);
                assert !parents.containsKey("fine_exhaust_"+side);
                if(parents.containsKey("pilot_rim_"+side))
                    assert ("pilot_rim_"+side).equals(parents.get("rim_back_"+side));
            }
            for(String suffix:List.of("_l","_r")){
                for(String part:id.equals("f16c")?List.of("move_fb_ail","leading_edge"):List.of("move_fb_ail","move_fb_flap")){
                    String surface=part+suffix;
                    assert parents.containsKey(surface):id+" "+surface;
                    for(String b=parents.get(surface);!b.isEmpty();b=parents.get(b)){
                        assert !b.startsWith("move_gear_")&&!b.startsWith("move_fb_hatch_")
                            &&!b.startsWith("move_fb_door_")&&!b.startsWith("move_fb_flap_"):id+" "+surface+" "+b;
                    }
                }
            }
            for(String suffix:List.of("0","-1","1")){
                assert !parents.containsKey("fine_hydraulic_"+suffix);
                assert !parents.containsKey("fine_rotor_"+suffix);
                assert parents.containsKey("gear_well_"+suffix):id+" well "+suffix;
                assert ("move_gear_"+suffix).equals(parents.get("move_fb_strut_"+suffix)):id+" strut "+suffix;
                assert ("move_gear_"+suffix).equals(parents.get("move_fb_bogie_"+suffix)):id+" bogie "+suffix;
                assert ("move_fb_bogie_"+suffix).equals(parents.get("move_fb_wheel_"+suffix)):id+" wheel "+suffix;
                assert !parents.containsKey("bay_"+suffix):id+" old fairing "+suffix;
                for(int i=0;i<8;i++)for(int side:new int[]{-1,1})
                    assert parents.containsKey("move_fb_door_"+suffix+"_"+i+"_"+side):id+" door "+suffix;
            }
            if(parents.containsKey("move_fb_lenses"))assert "move_fb_strut_0".equals(parents.get("move_fb_lenses")):id;
            if(id.equals("f22")){
                assert crowns[0]>10&&crowns[0]==crowns[1];
                for(int i=0;i<3;i++)for(String side:List.of("l","r"))assert parents.containsKey("move_bay_"+i+"_"+side);
                assert "move_fb_canopy".equals(parents.get("glass"));
            }
            if(id.equals("f16c")){
                assert "move_fb_canopy".equals(parents.get("glass"));
                assert parents.containsKey("move_fb_jet_l")&&!parents.containsKey("move_fb_jet_r");
                System.out.printf("%s: %d bones, canopy, 3 wheels, 1 exhaust%n",id,parents.size());
                continue;
            }
            assert scars==12:id;
            assert rings==2 && wheels==(id.equals("su_34")?5:3);
            System.out.printf("%s: %d bones, %d displays, %d hubs, %d exhausts%n",id,parents.size(),panels,wheels,rings);
        }
        try(var in=resource("textures/pylon.png")){
            var atlas=ImageIO.read(in);
            assert atlas.getWidth()==64&&atlas.getHeight()==32;
        }
        for(var weapon:Weapon.values()){
            String id=weapon.id;
            float aft=Float.NEGATIVE_INFINITY;
            for(String file:List.of("bedrock/projectile/","item/","overlay/")){
                try(var in=resource("textures/"+file+id+".png")){
                    var img=ImageIO.read(in);
                    assert img!=null:id;
                    if(file.startsWith("bedrock")){
                        int size=id.equals("scalp_eg")?512:128;
                        assert img.getWidth()==size && img.getHeight()==size:id;
                    }
                    if(file.equals("overlay/")){
                        assert img.getWidth()==300&&img.getHeight()==64;
                        int visible=0;
                        for(int y=0;y<64;y++)for(int x=0;x<300;x++){
                            if((img.getRGB(x,y)>>>24)==0)continue;
                            assert x>=27&&x<187&&y>=5&&y<46:id;
                            visible++;
                        }
                        assert visible>0:id;
                    }
                }
            }
            Set<String> bones=new HashSet<>();
            int total=0;
            try(var in=new DataInputStream(new GZIPInputStream(resource("aircraft/"+id+".mesh")))){
                for(int count=in.readInt();count>0;count--){
                    assert bones.add(in.readUTF());
                    in.readUTF();
                    for(int i=0;i<3;i++)assert Float.isFinite(in.readFloat());
                    assert in.readInt()==0;
                    int countV=in.readInt();
                    assert countV>=0&&countV%4==0;
                    total+=countV;
                    for(int j=0;j<countV;j++)for(int k=0;k<9;k++){
                        float f=in.readFloat();
                        if(k==2)aft=Math.max(aft,f);
                        assert Float.isFinite(f);
                        if(k==3||k==4)assert f>=0&&f<=1;
                    }
                }
                assert total>0&&in.read()==-1;
            }
            if(weapon!=Weapon.KAB500)assert Math.abs(aft-MissileVisual.nozzle(weapon))<.001f:id;
            if(id.equals("kab500"))assert bones.containsAll(List.of("carrier_rack","case","planes","glass","fittings"));
            if(id.equals("kh69")||id.equals("storm_shadow")||id.equals("scalp_eg"))assert bones.containsAll(List.of("move_panel_-1","move_panel_1","move_tail_upper","move_tail_lower"));
            System.out.printf("%s: %d vertices, UV, textures OK%n",id,total);
        }
    }
}
