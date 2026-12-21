package flightblocks;

import java.util.HashSet;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

final class ImpactHistory {
    private final PoseTape tape=new PoseTape();
    private UUID shooter;
    private int hitTick=-100;
    private String component;
    private Vector3f point,direction;

    void sample(Jet j){
        tape.append(j.getYRot(),j.getXRot(),j.roll,j.gear,j.systems.hull,j.systems.wings,j.systems.damage.tailState());
    }

    void mark(Jet j,Vector3f local,int wing,int tail,int fault,ServerPlayer pilot,Vec3 path){
        shooter=pilot==null?null:pilot.getUUID();
        hitTick=j.tickCount;
        direction=null;
        point=null;
        component="hull";
        if(!local.isFinite()||Math.abs(local.x)>10||Math.abs(local.y)>5||Math.abs(local.z)>13)return;
        point=local;
        if(path!=null&&path.lengthSqr()>1.e-6)
            direction=Jet.attitude(j.getYRot(),j.getXRot(),j.roll).transformInverse(path.normalize().toVector3f());
        if(wing>=0)component=wing<3?"left":"right";
        else if(tail>=0)component="tail";
        else if(local.z>2&&local.z<11&&Math.abs(local.x)<2.6)component=local.x<0?"engine_l":"engine_r";
        else component=switch(fault){
            case SystemFaults.TANK->"tank";
            case SystemFaults.HYDRAULICS->"hydraulics";
            case SystemFaults.LINKAGE->"linkage";
            case SystemFaults.GLASS->"glass";
            default->"hull";
        };
    }

    void finish(Jet j,ServerLevel world){
        var viewers=new HashSet<ServerPlayer>();
        for(var e:j.getPassengers())if(e instanceof ServerPlayer p)viewers.add(p);
        boolean recent=j.tickCount-hitTick<=80;
        if(recent&&shooter!=null&&world.getEntity(shooter) instanceof ServerPlayer p)viewers.add(p);
        if(viewers.isEmpty())return;
        sample(j);
        var t=new CompoundTag();
        t.putInt("model",j.variant);
        t.putIntArray("poses",tape.snapshot());
        t.putFloat("fold",j.systems.fold);
        t.putString("part",recent?component:"hull");
        t.putIntArray("marks",j.systems.damage.marks.clone());
        if(recent&&point!=null){
            t.putFloat("x",point.x);t.putFloat("y",point.y);t.putFloat("z",point.z);
            if(direction!=null&&hitTick==j.tickCount){
                t.putFloat("dx",direction.x);t.putFloat("dy",direction.y);t.putFloat("dz",direction.z);
            }
        }
        for(var player:viewers)PacketDistributor.sendToPlayer(player,new FlightLink.Replay(t));
    }
}
