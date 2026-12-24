package flightblocks;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

record Pylon(Jet jet,int slot,int station,Weapon store,boolean removing){
    static Weapon held(Player p){
        var stack=p.getMainHandItem();
        if(stack.isEmpty())return null;
        var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        if(!"flightblocks".equals(id.getNamespace()))return null;
        for(var w:Weapon.values())if(w.id.equals(id.getPath()))return w;
        return null;
    }
    // Prefer the station closest to the crosshair, including closely spaced twin rails.
    static double score(Vec3 eye,Vec3 ray,Vec3 center,double reach){
        Vec3 offset=center.subtract(eye);
        double along=offset.dot(ray);
        if(along<0||along>reach||offset.lengthSqr()>reach*reach)return Double.POSITIVE_INFINITY;
        double miss=offset.subtract(ray.scale(along)).lengthSqr();
        return miss>.64?Double.POSITIVE_INFINITY:miss+along*.002;
    }
    static Pylon target(Player p){
        if(p.isPassenger()||p.isSpectator())return null;
        var cart=StoreCart.heldBy(p);
        if(cart!=null&&(p.isShiftKeyDown()||!p.getMainHandItem().isEmpty()||!p.getOffhandItem().isEmpty()))return null;
        var w=cart==null?held(p):CartLoad.at(cart.cargo(),0);
        boolean remove=p.isShiftKeyDown()&&p.getMainHandItem().isEmpty();
        if(!remove&&(w==null||p.isShiftKeyDown()))return null;
        var world=p.level();
        Vec3 eye=p.getEyePosition(),ray=p.getLookAngle(),end=eye.add(ray.scale(p.entityInteractionRange()));
        var wall=world.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        double reach=eye.distanceTo(wall.getLocation()),best=Double.POSITIVE_INFINITY;
        Pylon result=null;
        for(var j:world.getEntitiesOfClass(Jet.class,new AABB(eye,end).inflate(9),v->v.bot==null&&v.isAlive())){
            var rotation=Jet.attitude(j.getYRot(),j.getXRot(),j.roll);
            for(int i=0;i<j.systems.slots.length;i++)for(int n=0;n<Weapon.capacity(j.variant,i);n++){
                var local=Weapon.mount(j.variant,i,n,j.speed()).add(0,-LandingGear.settle(j.variant,j.gear),0);
                var center=j.position().add(Jet.transform(local,rotation));
                double rank=score(eye,ray,center,reach);
                if(remove&&(j.systems.racks[i]&(1<<n))==0)continue;
                if(rank>=best)continue;
                var candidate=new Pylon(j,i,n,remove?j.systems.slots[i]:w,remove);
                if(cart!=null&&candidate.problem()!=null)continue;
                best=rank;
                result=candidate;
            }
        }
        return result;
    }
    static String check(int variant,int slot,int station,long wings,int mask,Weapon current,Weapon store){
        if(!Weapon.validStation(variant,slot,station,wings))return "Стойка повреждена";
        if((mask&(1<<station))!=0)return "Занято";
        if(store!=Weapon.layout(variant)[slot]&&store!=Weapon.alternate(variant,slot))return "Несовместимо";
        if(mask!=0&&store!=current)return "Сначала разгрузите группу";
        return null;
    }
    String problem(){
        var s=jet.systems;
        if(!s.parked()||s.bay.busy())return "Нужна стоянка, тяга 0%, шасси и крылья выпущены";
        if(removing)return (s.racks[slot]&(1<<station))==0?"Пусто":null;
        return check(jet.variant,slot,station,s.wings,s.racks[slot],s.slots[slot],store);
    }
    String name(){return (jet.variant==FlightBlocks.F22?"Отсек ":"Стойка ")+(slot+1)+" • "+(station%2==0?"L":"R")+(station/2+1);}
    static void install(ServerPlayer p,Avionics.Order order){
        var hit=target(p);
        if(hit==null||hit.jet.getId()!=order.a()||hit.slot!=order.b()||hit.station!=order.c())return;
        String error=hit.problem();
        if(error!=null){Avionics.note(p,error);return;}
        var s=hit.jet.systems;
        if(hit.removing){
            if(!p.isCreative()&&!p.addItem(new net.minecraft.world.item.ItemStack(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(hit.store.itemId())))){
                Avionics.note(p,"Нет места в инвентаре");return;
            }
            s.load(hit.slot,s.racks[hit.slot]&~(1<<hit.station));
            if(s.selected==hit.slot)s.lock(null);
            hit.jet.syncSystems();
            Avionics.note(p,"Снято • "+hit.store.label);
            return;
        }
        if(s.slots[hit.slot]!=hit.store){
            if(s.selected==hit.slot)s.lock(null);
            s.slots[hit.slot]=hit.store;
        }
        s.load(hit.slot,s.racks[hit.slot]|(1<<hit.station));
        var cart=StoreCart.heldBy(p);
        if(cart!=null)cart.unloadOne();
        else if(!p.isCreative())p.getMainHandItem().shrink(1);
        hit.jet.syncSystems();
        Avionics.note(p,hit.name()+" • "+hit.store.label+" ✓");
    }
}
