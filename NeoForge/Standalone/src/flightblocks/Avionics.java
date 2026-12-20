package flightblocks;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;

final class Avionics {
    static final int CYCLE=1, LOCK=2, MARK=3, CLEAR=4, FIRE=5, FLARE=6, FOLD=7, SERVICE=8, WAYPOINT=9, SLOT=10, AUTO=11, KIT=12;
    record Order(int action,int a,int b,int c) implements CustomPacketPayload{
        static final Type<Order> TYPE=new Type<>(FlightBlocks.id("order"));
        static final StreamCodec<RegistryFriendlyByteBuf,Order> CODEC=StreamCodec.of(
            (buf,v)->buf.writeVarInt(v.action).writeInt(v.a).writeInt(v.b).writeInt(v.c),
            b->new Order(b.readVarInt(),b.readInt(),b.readInt(),b.readInt()));
        public Type<Order> type(){return TYPE;}
    }
    record Echo(int id,int kind,double x,double y,double z,float heading,boolean selectable,boolean own){
        String label(){return kind==-6?"AMW":kind>=0?FlightBlocks.NAMES[kind]:Weapon.values()[-kind-1].label;}
    }
    record Sweep(int jet,List<Echo> contacts) implements CustomPacketPayload{
        static final Type<Sweep> TYPE=new Type<>(FlightBlocks.id("sweep"));
        static final StreamCodec<RegistryFriendlyByteBuf,Sweep> CODEC=StreamCodec.of((buf,v)->{
            buf.writeVarInt(v.jet).writeVarInt(v.contacts.size());
            for(var e:v.contacts)buf.writeVarInt(e.id).writeByte(e.kind).writeDouble(e.x).writeDouble(e.y).writeDouble(e.z)
                .writeFloat(e.heading).writeBoolean(e.selectable).writeBoolean(e.own);
        },buf->{
            int id=buf.readVarInt(),size=buf.readVarInt();
            if(size<0||size>128)throw new IllegalArgumentException("Invalid radar count");
            List<Echo> list=new ArrayList<>(size);
            for(int i=0;i<size;i++)list.add(new Echo(buf.readVarInt(),buf.readByte(),buf.readDouble(),buf.readDouble(),
                buf.readDouble(),buf.readFloat(),buf.readBoolean(),buf.readBoolean()));
            return new Sweep(id,List.copyOf(list));
        });
        public Type<Sweep> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        var r=event.registrar("flight4");
        r.playToServer(Order.TYPE,Order.CODEC,(o,c)->{
            if(!(c.player() instanceof ServerPlayer p))return;
            if(o.action==KIT){
                if(!p.isCreative()||o.a<0||o.a>=FlightBlocks.IDS.length)return;
                give(p,FlightBlocks.IDS[o.a],1);
                var set=Weapon.layout(o.a);
                for(int i=0;i<set.length;i++)give(p,set[i].id,Weapon.capacity(o.a,i));
            }else if(p.getVehicle() instanceof Jet j)j.systems.action(p,o);
        });
        r.playToClient(Sweep.TYPE,Sweep.CODEC,(s,c)->{
            if(c.player().getVehicle() instanceof Jet j && j.getId()==s.jet)j.systems.contacts=s.contacts;
        });
    }
    private static void give(ServerPlayer p,String id,int count){
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(FlightBlocks.id(id));
        if(p.getInventory().getFreeSlot()>=0)p.addItem(new net.minecraft.world.item.ItemStack(item,count));
    }
    int modules;
    int health(int part){return AirframeHealth.health(modules,part);}
    final Jet jet;
    final Weapon[] slots;
    final int[] ammo=new int[3];
    int selected,locked=-1,flares=8,stress,incoming,flareTicks,cooldown,alarm,lastShot=-1,hitFlash;
    float fuel=100,hull=100,fold,oldFold;
    boolean folding;
    BlockPos target,waypoint;
    List<Echo> contacts=List.of();
    final FlightStress loads=new FlightStress();
    private UUID lockId;
    private long orderTick=-1;
    private int orders;
    final Set<Entity> launches=new HashSet<>();
    Avionics(Jet j){
        jet=j; slots=Weapon.layout(j.variant);
        for(int i=0;i<slots.length;i++)ammo[i]=Weapon.capacity(j.variant,i);
    }
    Weapon weapon(){return slots[selected];}
    boolean blackout(){return (stress&131072)!=0;}
    int heat(){return stress&255;}
    boolean hot(){return (stress&65536)!=0;}
    boolean valid(Entity e){
        if(e==null||e==jet||!e.isAlive()||jet.distanceToSqr(e)>1024*1024)return false;
        if(e instanceof ru.player.cruisemissiles.entity.MissileEntity m)
            return !m.isSamDisabled()&&!Missile.own(m,jet);
        if(e instanceof Missile m)return !Missile.own(m,jet);
        if(!(e instanceof Jet other)||other.onGround())return false;
        Entity pilot=jet.getFirstPassenger(),crew=other.getFirstPassenger();
        return pilot==null||crew==null||!pilot.isAlliedTo(crew);
    }
    Entity current(){
        Entity e=locked<0?null:Missile.resolve((net.minecraft.server.level.ServerLevel)jet.level(),locked);
        return valid(e)&&e.getUUID().equals(lockId)?e:null;
    }
    void lock(Entity e){locked=e==null?-1:e.getId();lockId=e==null?null:e.getUUID();}
    static void note(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    void action(ServerPlayer p,Order o){
        if(orderTick!=jet.level().getGameTime()){orderTick=jet.level().getGameTime();orders=0;}
        if(blackout()||++orders>5)return;
        if(p!=jet.getFirstPassenger() && o.action!=MARK && o.action!=WAYPOINT && o.action!=LOCK && o.action!=CLEAR)return;
        switch(o.action){
            case CYCLE -> selected=(selected+1)%slots.length;
            case SLOT -> {if(o.a>=0&&o.a<slots.length)selected=o.a;}
            case LOCK -> {
                Entity e=Missile.resolve(p.serverLevel(),o.a);
                if(locked==o.a)lock(null);
                else if(valid(e))lock(e);
                else note(p,"Цель недоступна");
            }
            case AUTO -> {
                if(locked>=0){lock(null);break;}
                Vec3 look=Vec3.directionFromRotation(jet.getXRot(),jet.getYRot());
                var list=jet.level().getEntities(jet,jet.getBoundingBox().inflate(1024),this::valid);
                Entity best=null;
                double score=.78;
                for(Entity e:list){
                    double x=e.position().subtract(jet.position()).normalize().dot(look);
                    if(x>score){best=e;score=x;}
                }
                lock(best);
                if(best==null)note(p,"Нет воздушной цели");
            }
            case MARK,WAYPOINT -> {
                int x=o.a,y=o.b,z=o.c;
                if(Math.abs(x-jet.getX())>4096||Math.abs(z-jet.getZ())>4096||!jet.level().getWorldBorder().isWithinBounds(new BlockPos(x,0,z)))return;
                if(y==Integer.MIN_VALUE){
                    if(!jet.level().hasChunk(x>>4,z>>4)){
                        if(o.action==MARK){note(p,"Неизвестна высота. Введите Y на карте");return;}
                        y=jet.getBlockY();
                    }else y=jet.level().getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                }
                if(jet.level().isOutsideBuildHeight(y)){note(p,"Проверьте высоту Y");return;}
                BlockPos pos=new BlockPos(x,y,z);
                if(o.action==MARK){target=pos;if(slots[0]==Weapon.STORM){selected=0;lock(null);}}
                else waypoint=pos;
            }
            case CLEAR -> {target=waypoint=null;lock(null);}
            case FIRE -> fire(p);
            case FLARE -> {
                if(flares>0&&flareTicks==0){
                    flares--;flareTicks=35;
                    p.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.FIREWORK,jet.getX(),jet.getY()+2,jet.getZ(),36,2,.6,2,.28);
                }
            }
            case FOLD -> {if(jet.variant==5&&jet.onGround()&&jet.speed()<3)folding=!folding;}
            case SERVICE -> {
                if(!jet.onGround()||jet.speed()>2||jet.power>.01){note(p,"Остановитесь и уберите тягу");return;}
                if(p.isCreative()){
                    hull=fuel=100;modules=0;flares=8;
                    for(int i=0;i<slots.length;i++)ammo[i]=Weapon.capacity(jet.variant,i);
                }else {
                    if(fuel<100&&take(p,net.minecraft.world.item.Items.COAL))fuel=Math.min(100,fuel+25);
                    if((hull<100||modules!=0)&&take(p,net.minecraft.world.item.Items.IRON_INGOT)){
                        hull=Math.min(100,hull+25);
                        modules=AirframeHealth.repair(modules,25);
                    }
                    if(flares<8&&take(p,net.minecraft.world.item.Items.FIREWORK_ROCKET))flares=Math.min(8,flares+2);
                    for(int i=0;i<slots.length;i++)while(ammo[i]<Weapon.capacity(jet.variant,i)&&
                        take(p,net.minecraft.core.registries.BuiltInRegistries.ITEM.get(FlightBlocks.id(slots[i].id))))ammo[i]++;
                }
                note(p,"Обслуживание • топливо "+Math.round(fuel)+"% • корпус "+Math.round(hull)+"%");
            }
        }
        jet.syncSystems();
    }
    private boolean take(ServerPlayer p,net.minecraft.world.item.Item item){
        for(var s:p.getInventory().items)if(s.is(item)){s.shrink(1);return true;}
        return false;
    }
    void fire(ServerPlayer p){
        if(cooldown>0||fold>.01||ammo[selected]<=0){note(p,"Проверьте подвески");return;}
        Entity e=current();
        if(weapon()==Weapon.STORM){
            if(target==null){note(p,"Укажите координаты на J");return;}
            var h=jet.level().getHeight(Heightmap.Types.WORLD_SURFACE,jet.getBlockX(),jet.getBlockZ());
            if(jet.getY()-h<80){note(p,"Для сброса нужно 80 блоков над землёй");return;}
        }else if(e==null){note(p,"Нет воздушной цели");return;}
        Entity m=Missile.launch(jet,selected,ammo[selected]-1,e,target);
        if(m==null){note(p,"AMW • пуск недоступен");return;}
        launches.add(m);
        lastShot=m.getId();cooldown=14;ammo[selected]--;
        jet.playSound(net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH,.9f,.65f);
    }
    private Echo echo(Entity e){
        int kind=e instanceof Jet j?j.variant:Missile.tracked(e)?-1-Missile.store(e).ordinal():-6;
        return new Echo(e.getId(),kind,e.getX(),e.getY(),e.getZ(),e.getYRot(),valid(e),Missile.own(e,jet));
    }
    void tick(){
        oldFold=fold;
        if(jet.level().isClientSide)return;
        if(cooldown>0)cooldown--;
        if(incoming>0)incoming--;
        if(flareTicks>0)flareTicks--;
        if(hitFlash>0)hitFlash--;
        if(!jet.onGround()||jet.speed()>2)folding=false;
        fold=net.minecraft.util.Mth.approach(fold,folding?1:0,.03f);
        if(locked>=0&&current()==null)lock(null);
        if(!jet.isVehicle())lock(null);
        var pilot=jet.getFirstPassenger();
        stress=loads.tick(pilot==null?-1:pilot.getId(),!jet.onGround(),(float)jet.flight.load,jet.power);
        if(!(pilot instanceof ServerPlayer sp&&sp.isCreative()))
            fuel=Math.max(0,fuel-.003f*jet.power-.006f*Throttle.burner(jet.power));
        if(hot()&&jet.tickCount%40==0)hull=Math.max(1,hull-.5f);
        launches.removeIf(Entity::isRemoved);
        if(!jet.isVehicle())return;
        if(jet.tickCount%5==0){
            List<Echo> blips=new ArrayList<>();
            for(var m:launches)if(blips.size()<128)blips.add(echo(m));
            for(var m:ru.player.cruisemissiles.entity.MissileChunkKeeper.activeMissiles()){
                if(blips.size()>=128)break;
                if(m.level()==jet.level()&&m.isAlive()&&!launches.contains(m)&&jet.distanceToSqr(m)<=1024*1024)
                    blips.add(echo(m));
            }
            for(var e:jet.level().getEntities(jet,jet.getBoundingBox().inflate(1024),a->a instanceof Jet||a instanceof Missile||a instanceof ru.player.cruisemissiles.entity.MissileEntity)){
                if(blips.size()>=128)break;
                if(!launches.contains(e)&&jet.distanceToSqr(e)<=1024*1024&&blips.stream().noneMatch(b->b.id()==e.getId()))blips.add(echo(e));
            }
            for(Entity e:jet.getPassengers())if(e instanceof ServerPlayer p)
                PacketDistributor.sendToPlayer(p,new Sweep(jet.getId(),blips));
        }
    }
    CompoundTag save(){
        var t=new CompoundTag();
        t.putInt("modules",modules);t.putIntArray("ammo",ammo);t.putInt("slot",selected);t.putInt("lock",locked);t.putInt("shot",lastShot);
        t.putInt("flares",flares);t.putInt("incoming",incoming);t.putInt("stress",stress);
        t.putInt("cooldown",cooldown);t.putInt("hit",hitFlash);t.putFloat("fold",fold);t.putBoolean("folding",folding);
        t.putFloat("fuel",fuel);t.putFloat("hull",hull);
        if(target!=null)t.putLong("target",target.asLong());
        if(waypoint!=null)t.putLong("waypoint",waypoint.asLong());
        return t;
    }
    void read(CompoundTag t,boolean saved){
        int[] a=t.getIntArray("ammo");
        if(a.length!=3)return;
        for(int i=0;i<slots.length;i++)ammo[i]=Math.clamp(a[i],0,Weapon.capacity(jet.variant,i));
        selected=Math.clamp(t.getInt("slot"),0,slots.length-1);
        locked=saved?-1:t.getInt("lock");lastShot=saved?-1:t.getInt("shot");
        modules=t.getInt("modules");flares=t.getInt("flares");stress=t.getInt("stress");incoming=t.getInt("incoming");
        cooldown=t.getInt("cooldown");hitFlash=t.getInt("hit");fold=t.getFloat("fold");folding=t.getBoolean("folding");
        fuel=t.getFloat("fuel");hull=t.getFloat("hull");
        target=t.contains("target")?BlockPos.of(t.getLong("target")):null;
        waypoint=t.contains("waypoint")?BlockPos.of(t.getLong("waypoint")):null;
    }
}