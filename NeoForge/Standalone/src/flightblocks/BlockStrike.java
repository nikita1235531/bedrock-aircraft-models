package flightblocks;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Intersectiond;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Server block contacts use the baked surfaces, never the player's coarse walking boxes. */
final class BlockStrike {
    record Hit(int zone,double time,Vec3 point,boolean hull){}
    record State(int id,float gear,float fold,double speed,long wings,int lost,
                 float brake,float flaps,float hood,float bank,float elevator){}
    private record Bone(String name,String parent,Vector3d pivot,float[] xyz,Vector3d min,Vector3d max){}
    private static final Map<String,Map<String,Bone>> CACHE=new ConcurrentHashMap<>();

    private static Map<String,Bone> load(String id){
        var bones=new LinkedHashMap<String,Bone>();
        String path="/assets/flightblocks/aircraft/"+id+".mesh";
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                Objects.requireNonNull(BlockStrike.class.getResourceAsStream(path),path))))){
            int count=in.readInt();
            if(count<1||count>512)throw new IOException(path);
            for(int i=0;i<count;i++){
                String name=in.readUTF(),parent=in.readUTF();
                var pivot=new Vector3d(in.readFloat(),in.readFloat(),in.readFloat());
                int material=in.readInt(),n=in.readInt();
                if(n<0||n>500000||n%4!=0)throw new IOException(name);
                boolean decoration=name.startsWith("move_boarding_")||material==2||name.startsWith("move_fb_scar")||name.startsWith("move_fb_spoiler_")||name.startsWith("detail_")||name.startsWith("inner_")||name.startsWith("ladder")
                    ||name.equals("move_fb_recess")||name.startsWith("move_fb_jet_");
                if(decoration){in.skipNBytes(n*36L);n=0;}
                float[] xyz=new float[3*n];
                var lo=new Vector3d(Double.POSITIVE_INFINITY);
                var hi=new Vector3d(Double.NEGATIVE_INFINITY);
                for(int j=0;j<xyz.length;j+=3){
                    for(int k=0;k<3;k++){
                        double p=xyz[j+k]=in.readFloat();
                        lo.setComponent(k,Math.min(p,lo.get(k)));
                        hi.setComponent(k,Math.max(p,hi.get(k)));
                    }
                    in.skipNBytes(24);
                }
                bones.put(name,new Bone(name,parent,pivot,xyz,lo,hi));
            }
        }catch(IOException e){throw new UncheckedIOException(path,e);}
        return bones;
    }

    private static final String[] SKIN={"tail_skin_","pilot_fin_","fin_sensor_","rudder_skin_","wing_skin_","break_skin_","airframe","pilot_spine","pilot_intake_",
        "pilot_fairing_","aft_fairing_","tail_sting","tail_beam","chute_box","canopy","windscreen","glazing","strake","boom","intake","sting"};
    /** Name of the outer skin closest to a point of the undeformed aircraft, null when none is near. Lifting surfaces win a tie at the root. */
    static String nearest(int id,double x,double y,double z,double limit){
        var p=new Vector3d(x,y,z);
        var a=new Vector3d();var b=new Vector3d();var c=new Vector3d();var q=new Vector3d();
        String best=null;
        double least=limit;
        for(Bone bone:CACHE.computeIfAbsent(FlightBlocks.IDS[id].replace("_ua",""),BlockStrike::load).values()){
            int rank=0;
            while(rank<SKIN.length&&!bone.name.startsWith(SKIN[rank]))rank++;
            if(rank==SKIN.length||bone.xyz.length==0)continue;
            double bonus=rank<6?.03:0;
            if(x<bone.min.x-limit||x>bone.max.x+limit||y<bone.min.y-limit||y>bone.max.y+limit||z<bone.min.z-limit||z>bone.max.z+limit)continue;
            float[] v=bone.xyz;
            for(int i=0;i<v.length;i+=12){
                a.set(v[i],v[i+1],v[i+2]);
                for(int k=3;k<=6;k+=3){
                    b.set(v[i+k],v[i+k+1],v[i+k+2]);c.set(v[i+k+3],v[i+k+4],v[i+k+5]);
                    Intersectiond.findClosestPointOnTriangle(a,b,c,p,q);
                    double d=q.distance(p)-bonus;
                    if(d<least){least=d;best=bone.name;}
                }
            }
        }
        return best;
    }
    static int tailPart(String name){
        int side=name.endsWith("_l")?0:1;
        if(name.startsWith("move_fb_tail_")||name.startsWith("tail_skin_"))return side;
        return name.startsWith("pilot_fin_")||name.startsWith("fin_sensor_")||name.startsWith("rudder_skin_")||name.startsWith("move_fb_rudder_")?2+side:-1;
    }

    /** Turn about a hinge that runs aft and down along the span. */
    private static void hinge(Matrix4d m,int side,double slope,double drop,double angle){
        double length=Math.sqrt(1+slope*slope+drop*drop);
        m.rotate(angle,1/length,-side*drop/length,side*slope/length);
    }

    // Follow the same parent chain as JetRenderer, including absent parts.
    private static int pose(Map<String,Bone> model,Bone b,Matrix4d m,State s){
        int group=b.parent.isEmpty()?0:pose(model,model.get(b.parent),m,s);
        if(group<0)return -1;
        String n=b.name;
        int tail=tailPart(n);
        if(tail>=0&&(s.lost&(1<<tail))!=0)return -1;
        if(!n.startsWith("move_"))return group;
        boolean flank=s.id>=4&&s.id<=6;
        if(!WingDamage.visible(n,s.wings,flank))return -1;
        int side=n.endsWith("_l")?-1:1;
        var p=b.pivot;
        var hinges=Hinges.of(s.id);
        var table=MotionTable.of(s.id);
        LandingGear.Pose surface;
        m.translate(p);
        if(LandingGear.moving(n)){
            var local=LandingGear.pose(s.id,n,1-s.gear);
            if(local==null)return -1;
            m.translate(local.x(),local.y(),local.z()).rotate(new Quaterniond(local.rotation())).scale(local.scaleX(),local.scaleYZ(),local.scaleYZ());
            group=3;
        }else if(table!=null&&(surface=table.surface(n,s.flaps,s.brake*Airbrake.airspeed(s.speed),s.hood,(float)(((s.id==FlightBlocks.RAFALE?.18*s.elevator:0)-side*.30*s.bank)*WingDamage.control(s.wings,side<0?0:1)*Math.max(0,1-s.fold*10)),
                (float)((s.id<4?.24:.125)*s.elevator-side*.09*s.bank),-.23f*s.bank))!=null){
            m.translate(surface.x(),surface.y(),surface.z()).rotate(new Quaterniond(surface.rotation()));
        }else if(n.startsWith("move_fb_flex_")){
            group=side<0?1:2;
        }else if(n.startsWith("move_fb_fold_")){
            m.rotateZ(side*1.57*s.fold);
        }else if(n.startsWith("move_fb_sweep_")){
            double a=.49*FlightProfile.fencerSweep(s.speed);
            // Combined span and sweep transforms form an affine shear.
            m.mul(new Matrix4d().m00(Math.cos(a)-.46*Math.sin(a)).m02(side*(Math.sin(a)+.46*(Math.cos(a)-1))));
        }else if(n.startsWith("move_fb_brake_")){
            if(Airbrake.dorsal(s.id)&&s.brake<=.001f)return -1;
            m.rotateX(Math.toRadians(Airbrake.degrees(s.id,n,s.brake)));
        }else if(n.startsWith("move_fb_slat_")){
            double t=s.flaps*s.flaps*(3-2*s.flaps);
            hinge(m,side,hinges.slat(),hinges.drop(),-hinges.slatTravel()*t);
        }else if(n.startsWith("move_fb_flap_")){
            double t=s.flaps*s.flaps*(3-2*s.flaps);
            hinge(m,side,hinges.flap(),hinges.drop(),hinges.flapTravel()*t);
        }else if(n.startsWith("move_fb_ail_")){
            double deflection=(s.id==FlightBlocks.RAFALE?.18*s.elevator:0)-side*.30*s.bank+hinges.droop((float)(s.flaps*s.flaps*(3-2*s.flaps)));
            hinge(m,side,hinges.aileron(),hinges.drop(),deflection*WingDamage.control(s.wings,side<0?0:1)*Math.max(0,1-s.fold*10));
        }else if(n.startsWith("move_fb_canard_")){
            m.rotateX(-.31*s.elevator);
        }else if(n.startsWith("move_fb_tail_")){
            double angle=(s.id<4?.24:.125)*s.elevator-side*.09*s.bank;
            m.rotateX(angle);
        }else if(n.startsWith("move_fb_rudder_")){
            m.rotateY(-.23*s.bank);
        }else if(Boarding.hatch(n)){
            double angle=Math.toRadians(Boarding.degrees(s.id,n,s.hood));
            if(Boarding.lateral(s.id))m.rotateZ(angle);
            else m.rotateX(angle);
        }
        m.translate(-p.x,-p.y,-p.z);
        return group;
    }

    // Vanilla collision shapes omit water. Join adjacent cells of equal height
    // so a low pass over the sea doesn't test every triangle against each cell.
    private static void addWater(ServerLevel level,AABB box,List<AABB> blocks){
        int x0=Mth.floor(box.minX),x1=Mth.floor(box.maxX);
        int z0=Mth.floor(box.minZ),z1=Mth.floor(box.maxZ);
        int y0=Math.max(level.getMinBuildHeight(),Mth.floor(box.minY));
        int y1=Math.min(level.getMaxBuildHeight()-1,Mth.floor(box.maxY));
        var pos=new BlockPos.MutableBlockPos();
        for(int cx=x0>>4;cx<=x1>>4;cx++)for(int cz=z0>>4;cz<=z1>>4;cz++){
            var chunk=level.getChunkSource().getChunkNow(cx,cz);
            if(chunk==null)continue;
            int left=Math.max(x0,cx*16),right=Math.min(x1,cx*16+15);
            for(int y=y0;y<=y1;y++){
                var section=chunk.getSection(chunk.getSectionIndex(y));
                if(section.hasOnlyAir()||!section.maybeHas(state->state.getFluidState().is(FluidTags.WATER))){
                    y|=15;
                    continue;
                }
                for(int z=Math.max(z0,cz*16);z<=Math.min(z1,cz*16+15);z++){
                    int start=left;
                    float height=0;
                    for(int x=left;x<=right;x++){
                        var fluid=chunk.getFluidState(pos.set(x,y,z));
                        float next=fluid.is(FluidTags.WATER)?fluid.getHeight(level,pos):0;
                        if(next==height)continue;
                        if(height>0)blocks.add(new AABB(start,y,z,x,y+height,z+1));
                        height=next;
                        start=x;
                    }
                    if(height>0)blocks.add(new AABB(start,y,z,right+1,y+height,z+1));
                }
            }
        }
    }

    // Cache small local boxes for each structural bone. Split along long spans,
    // clipping edges at slice boundaries so tapered tips do not get a full chord.
    private record Slice(Bone bone,Vector3d lo,Vector3d hi){}
    private static final Map<String,List<Slice>> SLICES=new ConcurrentHashMap<>();
    private static List<Slice> slices(Map<String,Bone> model){
        var result=new ArrayList<Slice>();
        for(var b:model.values()){
            if(b.xyz.length==0)continue;
            var span=new Vector3d(b.max).sub(b.min);
            if(span.lengthSquared()<.04)continue;
            int axis=span.maxComponent();
            int count=(int)Math.ceil(span.get(axis)/.83);
            double width=span.get(axis)/count;
            var p=new Vector3d();
            var q=new Vector3d();
            var cut=new Vector3d();
            for(int i=0;i<count;i++){
                double start=b.min.get(axis)+i*width,end=start+width;
                var lo=new Vector3d(Double.POSITIVE_INFINITY);
                var hi=new Vector3d(Double.NEGATIVE_INFINITY);
                for(int j=0;j<b.xyz.length;j+=3){
                    int k=j%12==9?j-9:j+3;
                    p.set(b.xyz[j],b.xyz[j+1],b.xyz[j+2]);
                    q.set(b.xyz[k],b.xyz[k+1],b.xyz[k+2]);
                    double a=p.get(axis),z=q.get(axis);
                    if(a>=start&&a<=end){lo.min(p);hi.max(p);}
                    if(a==z)continue;
                    for(int edge=0;edge<2;edge++){
                        double t=((edge==0?start:end)-a)/(z-a);
                        if(t>0&&t<1){p.lerp(q,t,cut);lo.min(cut);hi.max(cut);}
                    }
                }
                if(lo.isFinite())result.add(new Slice(b,lo,hi));
            }
        }
        return result;
    }

    static ArrayList<PlaneCollision.OBB> boxes(State s,Vector3d origin,Quaterniond rotation){
        String key=FlightBlocks.IDS[s.id].replace("_ua","");
        var model=CACHE.computeIfAbsent(key,BlockStrike::load);
        var slices=SLICES.computeIfAbsent(key,k->slices(model));
        var result=new ArrayList<PlaneCollision.OBB>(slices.size());
        var m=new Matrix4d();
        Bone last=null;
        int group=-1;
        double settle=LandingGear.settle(s.id,s.gear);
        for(var slice:slices){
            if(last!=slice.bone){
                last=slice.bone;
                group=pose(model,last,m.identity(),s);
            }
            if(group<0)continue;
            var lo=new Vector3d();
            var hi=new Vector3d();
            m.transformAab(slice.lo,slice.hi,lo,hi);
            var center=lo.add(hi,new Vector3d()).mul(.5);
            var half=hi.sub(lo).mul(.5);
            half.max(new Vector3d(.012));
            center.y-=Jet.AXIS+settle;
            rotation.transform(center);
            center.y+=Jet.AXIS;
            result.add(new PlaneCollision.OBB(center.add(origin),half,rotation));
        }
        return result;
    }

    static List<Hit> contacts(Jet jet,Vec3 movement,float brake){
        var v=jet.flight;
        var from=new Quaterniond(Jet.attitude(jet.getYRot(),jet.getXRot(),jet.roll)).normalize();
        var to=new Quaterniond(Jet.attitude((float)v.yaw,(float)v.pitch,(float)v.roll)).normalize();
        double angle=2*Math.acos(Math.min(1,Math.abs(from.dot(to))));
        if(jet.onGround()&&movement.horizontalDistanceSqr()<1e-10&&angle<1e-6&&jet.gear==jet.oldGear
                &&jet.systems.fold==jet.systems.oldFold&&jet.oldHood==jet.hood)return List.of();
        var s=new State(jet.variant,jet.gear,jet.systems.fold,v.velocity.length()*72,jet.systems.wings,
            jet.systems.damage.lost(),brake,jet.systems.flaps,jet.hood,v.aileron(),v.elevator());
        // Query the world once even in a fast roll. Each substep sweeps its
        // full translation, with attitude sampled at the middle of the arc.
        int slices=Math.clamp((int)Math.ceil(angle*80),1,32);
        var step=movement.scale(1./slices);
        var poses=new Quaterniond[slices];
        var min=new Vector3d();
        var max=new Vector3d();
        AABB path=null;
        for(int i=0;i<slices;i++){
            poses[i]=from.slerp(to,(i+.5)/slices,new Quaterniond());
            var m=new Matrix4d().translation(0,Jet.AXIS,0).rotate(poses[i])
                .translate(0,-Jet.AXIS-LandingGear.settle(s.id,s.gear),0);
            m.transformAab(-9.2,0,-13.2,9.2,7,12.6,min,max);
            var box=new AABB(min.x,min.y,min.z,max.x,max.y,max.z).move(step.scale(i)).expandTowards(step);
            path=path==null?box:path.minmax(box);
        }
        var blocks=new ArrayList<AABB>();
        for(var shape:jet.level().getBlockCollisions(jet,path.move(jet.position())))
            shape.forAllBoxes((x,y,z,u,w,h)->blocks.add(new AABB(x,y,z,u,w,h)));
        int solidCount=blocks.size();
        if(jet.level() instanceof ServerLevel level)addWater(level,path.move(jet.position()),blocks);
        if(blocks.isEmpty())return List.of();
        boolean landing=s.gear>=.95&&movement.y<=0&&
            !Dynamics.groundCrash(jet.onGround(),true,movement.y,s.gear,v.pitch,v.roll);
        // Use the runway height at the start of the tick. Later slices can
        // dip below it before vanilla movement clips the descent.
        double support=jet.gearSupportHeight(movement,landing);
        var hits=new ArrayList<Hit>();
        for(int i=0;i<slices;i++){
            var pose=poses[i];
            var start=jet.position().add(step.scale(i));
            for(var hit:sweep(s,pose,start,step,blocks,support,solidCount)){
                hits.add(new Hit(hit.zone,(i+hit.time)/slices,hit.point,hit.hull));
                // Only the first blocking contact survives this sweep. Gear
                // also has zone -1, even though it is not part of the hull.
                if(hit.hull && jet.level() instanceof ServerLevel level)
                    JetParticles.scrape(level,hit.point,movement);
                if(hit.zone<0)return hits;
            }
        }
        return hits;
    }

    static List<Hit> sweep(State s,Quaterniond rotation,Vec3 start,Vec3 step,List<AABB> blocks,boolean landing){
        return sweep(s,rotation,start,step,blocks,landing?start.y:Double.NEGATIVE_INFINITY,blocks.size());
    }

    // Water entries follow the solids. Even a wingtip or wheel touching
    // water is a fatal contact, with no runway support or scraping sparks.
    static List<Hit> sweep(State s,Quaterniond rotation,Vec3 start,Vec3 step,List<AABB> blocks,double support,int solidCount){
        var model=CACHE.computeIfAbsent(FlightBlocks.IDS[s.id].replace("_ua",""),BlockStrike::load);
        var root=new Matrix4d().translation(start.x,start.y+Jet.AXIS,start.z).rotate(rotation)
            .translate(0,-Jet.AXIS-LandingGear.settle(s.id,s.gear),0);
        var wing=WingDamage.layout(s.id);
        var first=new Hit[7];
        var m=new Matrix4d();
        var lo=new Vector3d();
        var hi=new Vector3d();
        var a=new Vector3d();
        var b=new Vector3d();
        var c=new Vector3d();
        var test=new TriangleSweep();
        var inverse=new Matrix4d();
        var local=new Vector3d();
        for(Bone bone:model.values()){
            float[] xyz=bone.xyz;
            if(xyz.length==0)continue;
            int group=pose(model,bone,m.set(root),s);
            if(group<0)continue;
            m.transformAab(bone.min,bone.max,lo,hi);
            var bounds=new AABB(lo.x,lo.y,lo.z,hi.x,hi.y,hi.z).expandTowards(step);
            if(group==1||group==2)inverse.set(m).invert();
            for(int index=0;index<blocks.size();index++){
                var block=blocks.get(index);
                boolean water=index>=solidCount;
                if(!bounds.intersects(block))continue;
                if(!water&&group==3&&block.maxY<=support+1e-4)continue;
                for(int i=0;i<xyz.length;i+=12){
                    m.transformPosition(a.set(xyz[i],xyz[i+1],xyz[i+2]));
                    m.transformPosition(b.set(xyz[i+3],xyz[i+4],xyz[i+5]));
                    for(int j=i+6;j<=i+9;j+=3){
                        m.transformPosition(c.set(xyz[j],xyz[j+1],xyz[j+2]));
                        if(!b.equals(c)){
                            double t=test.entry(a,b,c,block,step);
                            if(t<=1&&(first[0]==null||t<first[0].time)){
                                var point=block.getCenter();
                                int zone=-1;
                                if(group==1||group==2){
                                    // A single long triangle can span several wing zones.
                                    inverse.transformPosition(local.set(point.x-t*step.x,point.y-t*step.y,point.z-t*step.z));
                                    double r=Math.abs(Math.clamp(local.x,bone.min.x,bone.max.x));
                                    zone=(group-1)*3+(r>=wing.cut?2:r>=wing.mid?1:0);
                                    if(zone%3==2&&WingDamage.broken(s.wings,group-1)){b.set(c);continue;}
                                }
                                if(water)zone=-1;
                                Hit old=first[zone+1];
                                if(old==null||old.time>t){
                                    // The block centre buries sparks inside the runway.
                                    if(group==0||water)point=new Vec3(
                                        Math.clamp((a.x+b.x+c.x)/3+t*step.x,block.minX,block.maxX),
                                        Math.clamp((a.y+b.y+c.y)/3+t*step.y,block.minY,block.maxY),
                                        Math.clamp((a.z+b.z+c.z)/3+t*step.z,block.minZ,block.maxZ));
                                    first[zone+1]=new Hit(zone,t,point,!water&&group==0);
                                }
                            }
                        }
                        b.set(c);
                    }
                }
            }
        }
        var result=new ArrayList<Hit>();
        for(var hit:first)if(hit!=null)result.add(hit);
        result.sort(Comparator.comparingDouble(Hit::time));
        return result;
    }
}
