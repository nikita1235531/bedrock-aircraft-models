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
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

final class Avionics {
    static final int CYCLE=1, LOCK=2, MARK=3, CLEAR=4, FIRE=5, FLARE=6, FOLD=7, SERVICE=8, WAYPOINT=9, SLOT=10, AUTO=11, CLEAR_MARK=13, QUICK=14, EXTINGUISH=15, GEAR=16, FLAPS=17, GUN=18, EJECT=19, SORTIE=20, STATION=22, BOMB=23, CANOPY=24, BOARD=25, CHAFF=26, FIT=27, PYLON=28, STEER=29;
    public record Surface(int plane,int serial,int x,int z) implements CustomPacketPayload {
        static final Type<Surface> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","surface"));
        public Type<Surface> type(){return TYPE;}
    }
    public record Height(int plane,int serial,int x,int y,int z) implements CustomPacketPayload {
        static final Type<Height> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("flightblocks","height"));
        public Type<Height> type(){return TYPE;}
    }
    record Order(int action,int a,int b,int c) implements CustomPacketPayload{
        static final Type<Order> TYPE=new Type<>(FlightBlocks.id("order"));
        static final StreamCodec<RegistryFriendlyByteBuf,Order> CODEC=StreamCodec.of(
            (buf,v)->buf.writeVarInt(v.action).writeInt(v.a).writeInt(v.b).writeInt(v.c),
            b->new Order(b.readVarInt(),b.readInt(),b.readInt(),b.readInt()));
        public Type<Order> type(){return TYPE;}
    }
    record Echo(int id,int kind,double x,double y,double z,float heading,boolean selectable,boolean own){
        int mapKind(){
            if(kind>=0)return 0;
            int code=kind==-6?4:Weapon.fromEcho(kind).mapCode();
            return own?-code:code;
        }
        String label(){return kind==-6?"AMW":kind>=0?FlightBlocks.NAMES[kind]:Weapon.fromEcho(kind).label;}
    }
    record Trace(Vec3 start,Vec3 end,boolean tracer,boolean impact) implements CustomPacketPayload{
        static final Type<Trace> TYPE=new Type<>(FlightBlocks.id("trace"));
        static final StreamCodec<net.minecraft.network.FriendlyByteBuf,Trace> CODEC=StreamCodec.of((buf,t)->{
            buf.writeVec3(t.start);buf.writeVec3(t.end);buf.writeBoolean(t.tracer);buf.writeBoolean(t.impact);
        },buf->new Trace(buf.readVec3(),buf.readVec3(),buf.readBoolean(),buf.readBoolean()));
        public Type<Trace> type(){return TYPE;}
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
        var r=event.registrar(FlightBlocks.PROTOCOL);
        r.playToServer(Surface.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Surface::plane,
            ByteBufCodecs.VAR_INT,Surface::serial,ByteBufCodecs.VAR_INT,Surface::x,ByteBufCodecs.VAR_INT,Surface::z,
            Surface::new),(msg,ctx)->MapSurface.request((ServerPlayer)ctx.player(),msg));
        r.playToClient(Height.TYPE,StreamCodec.composite(ByteBufCodecs.VAR_INT,Height::plane,
            ByteBufCodecs.VAR_INT,Height::serial,ByteBufCodecs.VAR_INT,Height::x,ByteBufCodecs.VAR_INT,Height::y,
            ByteBufCodecs.VAR_INT,Height::z,Height::new),(msg,ctx)->FlightMap.height(msg));

        r.playToServer(Order.TYPE,Order.CODEC,(o,c)->{
            if(!(c.player() instanceof ServerPlayer p))return;
            if(p.getVehicle() instanceof Jet j)j.systems.action(p,o);
            else if(o.action==PYLON)Pylon.install(p,o);
            else if(o.action==BOARD&&!p.isPassenger()&&p.level().getEntity(o.a) instanceof Jet target
                    &&Boarding.target(p)==target)target.boarding.use(p);
        });
        r.playToClient(Trace.TYPE,Trace.CODEC,(t,c)->Tracer.add(t));
        r.playToClient(Sweep.TYPE,Sweep.CODEC,(s,c)->{
            if(c.player().getVehicle() instanceof Jet j && j.getId()==s.jet){
                j.systems.previousContacts=j.systems.contacts;
                j.systems.contacts=s.contacts;
            }
        });
    }
    int modules;
    long wings;
    int health(int part){return AirframeHealth.health(modules,part);}
    final Jet jet;
    final Weapon[] slots;
    final int[] ammo,racks;
    private boolean parked;
    final RaptorBay bay=new RaptorBay();
    final FlightMission mission=new FlightMission();
    final SystemFaults faults=new SystemFaults();
    final WarningScope scope=new WarningScope();
    final Acquisition seeker=new Acquisition();
    private UUID acquiring;
    boolean gunMode=true;
    boolean airSelected(){return !gunMode&&!weapon().ground();}
    private void acquire(Entity e){
        lock(null);
        if(e==null||!airSelected()||ammo[selected]==0)return;
        acquiring=e.getUUID();
        seeker.begin(e.getId());
    }
    int shortcut(int key){
        int slot=Weapon.shortcut(jet.variant,key,gunMode?-1:selected,ammo);
        var wanted=key==82?Weapon.Mode.SARH:Weapon.Mode.IR;
        if(slot>=0&&slots[slot].mode==wanted&&ammo[slot]>0)return slot;
        for(int i=0;i<slots.length;i++)if(slots[i].mode==wanted&&ammo[i]>0)return i;
        return -1;
    }
    int selectedTotal(){return WeaponSelector.total(slots,ammo,selected);}
    private boolean seenRacks;
    private final int[][] raisedAt=new int[4][4];
    float mountLift(int slot,int station,float partial){
        int start=raisedAt[slot][station];
        if(start==0)return 0;
        float u=Math.clamp((jet.tickCount+partial-start+1)/10f,0f,1f);
        return .85f*(1-u*u*(3-2*u));
    }
    private void advanceBay(){
        if(gunMode||ammo[selected]>0)return;
        // Never switch types on the trigger. Keep radar guidance for the last shot.
        int next=WeaponSelector.loaded(slots,ammo,weapon());
        if(next>=0){bay.cancel();selected=next;}
    }
    private void choose(int slot){
        if(gunMode||slot!=selected)lock(null);
        selected=slot;
        gunMode=false;
    }
    long warningTick=Long.MIN_VALUE;
    int chaff=8,chaffTicks,threatAngle,urgency,review,reviewType,reviewPart;
    boolean activeThreat,reviewFire;
    long reviewWings;
    int reviewTail;
    int selected,locked=-1,flares=8,stress,tracked,incoming,incomingIR,flareTicks,cooldown,alarm,lastShot=-1,hitFlash;
    float fuel=100,hull=100,fold,oldFold;
    boolean folding,flapsDown;
    float oldFlaps,flaps;
    BlockPos target,waypoint;
    List<Echo> contacts=List.of(),previousContacts=List.of();
    final Cannon cannon=new Cannon();
    int rounds,gunHit;
    final AirframeDamage damage=new AirframeDamage();
    final EngineDamage engines;
    final FlightStress loads=new FlightStress();
    private UUID lockId;
    private long orderTick=-1;
    private int orders;
    final Set<Entity> launches=new HashSet<>();
    Avionics(Jet j){
        engines=new EngineDamage(j.variant==FlightBlocks.F16C);
        jet=j; rounds=Cannon.capacity(j.variant); slots=Weapon.layout(j.variant).clone();
        ammo=new int[slots.length];
        racks=new int[slots.length];
    }
    boolean parked(){
        if(jet.level().isClientSide)return parked;
        return Weapon.parked(jet.onGround(),jet.flight.velocity.length(),jet.power,jet.gear,fold,folding)
            &&!jet.starting();
    }
    void load(int slot,int mask){
        racks[slot]=mask&Weapon.available(jet.variant,slot,wings);
        ammo[slot]=Integer.bitCount(racks[slot]);
    }
    void refill(){
        for(int i=0;i<slots.length;i++)load(i,-1);
    }
    void loseStores(){
        for(int i=0;i<slots.length;i++)load(i,racks[i]);
        advanceBay();
    }
    Weapon weapon(){return slots[selected];}
    boolean blackout(){return (stress&131072)!=0;}
    int heat(){return stress&255;}
    boolean hot(){return (stress&65536)!=0;}
    // Enumerate loaded contacts once per sweep, without touching unloaded terrain.
    // The cache keeps IDs only so that unloading a dimension releases it.
    private record Index(long tick,int[] ids){}
    private static final Map<net.minecraft.server.level.ServerLevel,Index> INDEX=new WeakHashMap<>();
    private Set<Entity> nearby(){
        var level=(net.minecraft.server.level.ServerLevel)jet.level();
        var index=INDEX.get(level);
        if(index==null||level.getGameTime()-index.tick()>=5||level.getGameTime()<index.tick()){
            var ids=new java.util.ArrayList<Integer>();
            for(var e:level.getAllEntities()){
                if(e instanceof Jet||e instanceof Kab500||e instanceof Missile||e instanceof ru.player.cruisemissiles.entity.MissileEntity)
                    ids.add(e.getId());
            }
            index=new Index(level.getGameTime(),ids.stream().mapToInt(Integer::intValue).toArray());
            INDEX.put(level,index);
        }
        var result=new LinkedHashSet<Entity>();
        for(int id:index.ids()){
            var e=level.getEntity(id);
            if(e!=null)result.add(e);
        }
        result.addAll(ru.player.cruisemissiles.entity.MissileChunkKeeper.activeMissiles());
        result.removeIf(e->!inRange(e));
        return result;
    }
    private boolean inRange(Entity e){
        return e!=null&&e!=jet&&e.isAlive()&&e.level()==jet.level()
            &&(e instanceof Jet other&&other.variant==FlightBlocks.F22
                ?other.systems.bay.visible(e.getX()-jet.getX(),e.getZ()-jet.getZ())
                :FlightScale.visible(0,e.getX()-jet.getX(),e.getZ()-jet.getZ()))
            &&!e.getTags().contains("cruisemissiles:iff_friend")
            &&!(jet.getFirstPassenger() instanceof ServerPlayer p&&e.isInvisibleTo(p));
    }
    boolean valid(Entity e){
        if(!inRange(e))return false;
        if(e instanceof ru.player.cruisemissiles.entity.MissileEntity m)
            return !m.isSamDisabled()&&!m.getTags().contains("cruisemissiles:iff_friend");
        if(e instanceof Missile m)return !Missile.own(m,jet);
        if(!(e instanceof Jet other)||other.onGround())return false;
        Entity pilot=jet.getFirstPassenger(),crew=other.getFirstPassenger();
        return pilot==null||crew==null||!pilot.isAlliedTo(crew);
    }
    private boolean signal(Entity e){
        int reach=weapon().airRange();
        return valid(e)&&jet.distanceToSqr(e)<=reach*reach&&!weapon().mode.lost(true,e instanceof Jet other&&other.systems.flareTicks>0);
    }
    Entity current(){
        Entity e=locked<0?null:Missile.resolve((net.minecraft.server.level.ServerLevel)jet.level(),locked);
        return signal(e)&&e.getUUID().equals(lockId)?e:null;
    }
    boolean tracking(UUID contact,int id){
        return locked>=0 && locked==id && lockId!=null && (contact==null || contact.equals(lockId));
    }
    void lock(Entity e){seeker.clear();acquiring=null;bay.cancel();locked=e==null?-1:e.getId();lockId=e==null?null:e.getUUID();}
    static void note(ServerPlayer p,String text){p.displayClientMessage(Component.literal(text),true);}
    void action(ServerPlayer p,Order o){
        if(orderTick!=jet.level().getGameTime()){orderTick=jet.level().getGameTime();orders=0;}
        if(++orders>5)return;
        if(o.action==CANOPY){jet.boarding.toggle(p);return;}
        if(o.action==EJECT){Parachute.eject(jet,p);return;}
        if(blackout())return;
        if(p!=jet.getFirstPassenger()&&o.action!=WAYPOINT&&o.action!=CLEAR){
            if(jet.variant!=6||p.getVehicle()!=jet)return;
            switch(o.action){
                case MARK,CLEAR_MARK,SLOT,CYCLE,LOCK,QUICK,AUTO,BOMB -> {}
                case FIRE -> {if(gunMode)return;}
                default -> {return;}
            }
        }
        switch(o.action){
            case STATION -> {
                if(!parked()){
                    note(p,"Нужна стоянка • тяга 0% • шасси и крылья выпущены");return;
                }
                int slot=o.a,station=o.b;
                if(!Weapon.validStation(jet.variant,slot,station,wings)||fold>.01f||folding||o.c<0||o.c>1)return;
                int bit=1<<station;
                boolean install=o.c==1;
                if(install==((racks[slot]&bit)!=0))return;
                var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(slots[slot].itemId());
                if(!p.isCreative()){
                    if(install&&!take(p,item)){note(p,"Нет в инвентаре: "+slots[slot].label);return;}
                    if(!install&&!p.addItem(new net.minecraft.world.item.ItemStack(item,1))){
                        note(p,"Нет места в инвентаре");return;
                    }
                }
                load(slot,install?racks[slot]|bit:racks[slot]&~bit);
                advanceBay();
            }
            case SORTIE -> mission.request(p,o.a);
            case CYCLE -> {
                int next=o.a<0?-1:WeaponSelector.next(slots,ammo,gunMode?-1:selected);
                if(next<0){gunMode=true;lock(null);}
                else choose(next);
                note(p,gunMode?"Пушка ×"+rounds:weapon().label+" ×"+selectedTotal());
            }
            case SLOT -> {if(o.a>=0&&o.a<slots.length)choose(o.a);}
            case LOCK -> {
                Entity e=Missile.resolve(p.serverLevel(),o.a);
                if(!airSelected()){note(p,"R / T");break;}
                if(locked==o.a||seeker.candidate==o.a)lock(null);
                else if(signal(e))acquire(e);
                else note(p,"Цель недоступна");
            }
            case AUTO,QUICK -> {
                if(!airSelected()&&o.action==AUTO){note(p,"R / T");break;}
                if(o.action==QUICK){
                    int slot=shortcut(o.a);
                    if(slot<0)break;
                    choose(slot);
                }
                if(locked>=0||seeker.candidate>=0){lock(null);break;}
                Vec3 look=Vec3.directionFromRotation(jet.getXRot(),jet.getYRot());
                var list=nearby();
                Entity best=null;
                double score=.78;
                for(Entity e:list){
                    if(!signal(e))continue;
                    double x=e.position().subtract(jet.position()).normalize().dot(look);
                    if(x>score){best=e;score=x;}
                }
                acquire(best);
                if(best==null)note(p,"Нет воздушной цели");
            }
            case MARK,WAYPOINT -> {
                int x=o.a,y=o.b,z=o.c;
                if(!(o.action==MARK?FlightScale.pin(jet.variant,x-jet.getX(),z-jet.getZ()):FlightScale.visible(1,x-jet.getX(),z-jet.getZ()))||!jet.level().getWorldBorder().isWithinBounds(new BlockPos(x,0,z)))return;
                if(y==Integer.MIN_VALUE){
                    if(!jet.level().hasChunk(x>>4,z>>4)){
                        if(o.action==MARK){note(p,"Неизвестна высота. Введите Y на карте");return;}
                        y=jet.getBlockY();
                    }else y=jet.level().getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                }
                if(jet.level().isOutsideBuildHeight(y)){note(p,"Проверьте высоту Y");return;}
                BlockPos pos=new BlockPos(x,y,z);
                if(o.action==MARK){
                    target=pos;
                    // Keep the selected ground store when several stations accept the same pin.
                    if(gunMode||!weapon().ground()){
                        for(int i=0;i<slots.length;i++)if(slots[i].ground()){choose(i);break;}
                    }
                }
                else waypoint=pos;
            }
            case CLEAR_MARK -> target=null;
            case CLEAR -> {
                if(jet.getFirstPassenger()==p||jet.variant==6){target=null;lock(null);}
                waypoint=null;
            }
            case BOMB -> {
                if(jet.variant!=6)return;
                choose(3);
                fire(p);
            }
            case FIRE -> {if(!gunMode)fire(p);else if(o.a==0)Cannon.fire(jet,p);}
            case FIT -> {
                if(!parked()||bay.busy()){note(p,"Смена подвесок только на стоянке");return;}
                Weapon base=Weapon.layout(jet.variant)[selected],alt=Weapon.alternate(jet.variant,selected);
                if(base==alt){note(p,"Для этой группы нет замены");return;}
                if(!p.isCreative()&&ammo[selected]>0){note(p,"Сначала снимите ракеты этой группы через ]");return;}
                slots[selected]=weapon()==base?alt:base;
                lock(null);
                if(p.isCreative())load(selected,-1);
                note(p,weapon().label+" ×"+ammo[selected]);
            }
            case CHAFF -> {
                if(chaff>0&&chaffTicks==0){
                    chaff--;chaffTicks=30;
                    var world=(net.minecraft.server.level.ServerLevel)jet.level();
                    world.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,jet.getX(),jet.getY()+1,jet.getZ(),34,1.8,.5,1.8,.09);
                    jet.playSound(FlightBlocks.AUDIO.get("flare_burst").get(),.5f,1.4f);
                }
            }
            case STEER -> {if(p.serverLevel().getEntity(o.c) instanceof Missile m)m.steer(p,o.a,o.b);}
            case FLARE -> flare();
            case EXTINGUISH -> {
                if(engines.extinguish()){
                    jet.playSound(net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,.95f,1);
                    note(p,"Пожар потушен");
                }else note(p,engines.charges==0?"Огнетушитель пуст":"Возгорания нет");
            }
            case GUN -> {if(o.a==0||gunMode)Cannon.fire(jet,p);}
            case GEAR -> {if(!jet.onGround())jet.down=!jet.down;}
            case FLAPS -> flapsDown=!flapsDown;
            case FOLD -> {if(jet.variant==5&&jet.onGround()&&jet.speed()<3)folding=!folding;}
            case SERVICE -> {
                if(!parked()){note(p,"Нужна стоянка • тяга 0% • шасси и крылья выпущены");return;}
                if(p.isCreative()){
                    rounds=Cannon.capacity(jet.variant);
                    faults.repair(100);damage.repair(100);engines.service(100);
                    hull=fuel=100;modules=0;wings=0;flares=chaff=8;
                    refill();
                }else {
                    if(fuel<100&&take(p,net.minecraft.world.item.Items.COAL))fuel=Math.min(100,fuel+25);
                    if((hull<100||modules!=0||wings!=0||engines.needsService()||faults.state!=0||damage.needsService())&&take(p,net.minecraft.world.item.Items.IRON_INGOT)){
                        faults.repair(25);damage.repair(25);engines.service(25);
                        hull=Math.min(100,hull+25);
                        modules=AirframeHealth.repair(modules,25);
                        wings=WingDamage.repair(wings,25);
                    }
                    if(rounds<Cannon.capacity(jet.variant)&&take(p,net.minecraft.world.item.Items.GUNPOWDER))rounds=Math.min(Cannon.capacity(jet.variant),rounds+50);
                    if(chaff<8&&take(p,net.minecraft.world.item.Items.IRON_NUGGET))chaff=Math.min(8,chaff+2);
                    if(flares<8&&take(p,net.minecraft.world.item.Items.FIREWORK_ROCKET))flares=Math.min(8,flares+2);
                    for(int i=0;i<slots.length;i++){
                        int empty=Weapon.available(jet.variant,i,wings)&~racks[i];
                        while(empty!=0&&take(p,net.minecraft.core.registries.BuiltInRegistries.ITEM.get(slots[i].itemId()))){
                            load(i,racks[i]|Integer.lowestOneBit(empty));
                            empty&=empty-1;
                        }
                    }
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
    void flare(){
        if(flares<=0||flareTicks>0)return;
        flares--;flareTicks=FlarePath.BURN;
        jet.level().broadcastEntityEvent(jet,Jet.FLARE_BURST);
    }
    void fire(ServerPlayer p){
        if(bay.busy())return;
        if(cooldown>0||fold>.01||ammo[selected]<=0){note(p,"Проверьте подвески");return;}
        Entity e=current();
        if(weapon()==Weapon.KAB500){
            if(jet.onGround()||target==null||!Kab500.reachable(jet.position(),target)){
                note(p,"КАБ-500С • в полёте выберите на J блок ниже самолёта в пределах "+KabMotion.RANGE+" блоков");return;
            }
        }else if(weapon().cruise()){
            if(target==null||!FlightScale.pin(jet.variant,target.getX()-jet.getX(),target.getZ()-jet.getZ())){note(p,"Укажите координаты на J");return;}
            if(!LaunchCourse.allows(weapon(),jet,target)){
                p.displayClientMessage(Component.translatable("flightblocks.ui.alignCourse"),true);
                return;
            }
            var h=jet.level().getHeight(Heightmap.Types.WORLD_SURFACE,jet.getBlockX(),jet.getBlockZ());
            int room=(int)MissileProfile.of(weapon()).clearance();
            if(jet.getY()-h<room){p.displayClientMessage(Component.translatable("flightblocks.ui.releaseHeight",room),true);return;}
        }else if(e==null){note(p,"Нет воздушной цели");return;}
        if(!release(e))note(p,"Пуск недоступен");
    }
    private UUID controller(){
        var pilot=jet.getFirstPassenger();
        return pilot!=null?pilot.getUUID():jet.bot!=null?jet.getUUID():null;
    }
    boolean release(Entity e){
        if(jet.variant==FlightBlocks.F22)
            return cooldown==0&&ammo[selected]>0&&!blackout()&&e!=null&&e==current()
                &&bay.queue(selected,controller(),e.getUUID());
        return releaseNow(e);
    }
    private boolean releaseNow(Entity e){
        if(cooldown>0||ammo[selected]<=0)return false;
        int station=31-Integer.numberOfLeadingZeros(racks[selected]);
        Entity m=Missile.launch(jet,selected,station,e,target);
        if(m==null)return false;
        launches.add(m);
        lastShot=m.getId();cooldown=14;load(selected,racks[selected]&~(1<<station));
        advanceBay();
        jet.playSound(FlightBlocks.AUDIO.get("store_away").get(),.74f,1f);
        return true;
    }
    private Echo echo(Entity e){
        int kind=e instanceof Jet j?j.variant:Missile.tracked(e)?Missile.store(e).echo():-6;
        return new Echo(e.getId(),kind,e.getX(),e.getY(),e.getZ(),e.getYRot(),valid(e),Missile.own(e,jet));
    }
    void tick(){
        oldFold=fold;
        oldFlaps=flaps;
        flaps=net.minecraft.util.Mth.approach(flaps,flapsDown?1:0,.05f*faults.pressure());
        if(jet.level().isClientSide)return;
        mission.tick(jet);
        scope.tick();
        fuel=Math.max(0,fuel-faults.leak());
        if(jet.isInWater()||fuel<=0)engines.putOut();
        float fireDamage=engines.tick();
        if(fireDamage>0){
            jet.damageHull(fireDamage);
            if(jet.isRemoved())return;
        }
        cannon.tick(jet);
        if(gunHit>0)gunHit--;
        if(cooldown>0)cooldown--;
        if(review>0)review--;
        if(chaffTicks>0)chaffTicks--;
        if(incoming>0)incoming--;
        if(incoming==0){urgency=0;activeThreat=false;}
        if(incomingIR>0)incomingIR--;
        if(flareTicks>0)flareTicks--;
        if(hitFlash>0)hitFlash--;
        if(!jet.onGround()||jet.speed()>2)folding=false;
        fold=net.minecraft.util.Mth.approach(fold,folding?1:0,.03f);
        if(tracked>0)tracked--;
        if(!jet.isVehicle()&&jet.bot==null)lock(null);
        Entity candidate=seeker.candidate<0?null:Missile.resolve((net.minecraft.server.level.ServerLevel)jet.level(),seeker.candidate);
        if(seeker.advance(weapon().mode,airSelected()&&!blackout()&&ammo[selected]>0
                &&candidate!=null&&candidate.getUUID().equals(acquiring)&&signal(candidate))){
            lock(candidate);
        }
        if(locked>=0){
            Entity contact=current();
            if(contact==null){lock(null);seeker.miss();}
            else if(contact instanceof Jet other&&weapon().mode==Weapon.Mode.SARH){
                other.systems.tracked=10;
                other.systems.scope.ping(jet.getX()-other.getX(),jet.getZ()-other.getZ(),other.getYRot(),false);
            }
        }
        var pilot=jet.getFirstPassenger();
        stress=loads.tick(pilot==null?-1:pilot.getId(),!jet.onGround(),(float)jet.flight.load,(float)jet.flight.engine.output());
        if(jet.variant==FlightBlocks.F22){
            if(gunMode)bay.cancel();
            Entity contact=bay.busy()&&!blackout()?current():null;
            if(bay.tick(selected,controller(),contact==null?null:contact.getUUID()))
                releaseNow(contact);
        }
        if(!(pilot instanceof ServerPlayer sp&&sp.isCreative()))
            fuel=Math.max(0,fuel-jet.flight.engine.consumption());
        if(hot()&&jet.tickCount%40==0)hull=Math.max(1,hull-.5f);
        launches.removeIf(Entity::isRemoved);
        if(!jet.isVehicle())return;
        if(jet.tickCount%5==0){
            List<Echo> blips=new ArrayList<>();
            var seen=new LinkedHashSet<Entity>();
            var selectedTarget=current();
            if(selectedTarget!=null)seen.add(selectedTarget);
            seen.addAll(launches);
            var candidates=nearby();
            candidates.stream().sorted(Comparator.comparingDouble(jet::distanceToSqr)).forEachOrdered(seen::add);
            for(var e:seen){
                if(blips.size()>=128)break;
                blips.add(echo(e));
            }
            for(Entity e:jet.getPassengers())if(e instanceof ServerPlayer p)
                PacketDistributor.sendToPlayer(p,new Sweep(jet.getId(),blips));
        }
    }
    CompoundTag save(){
        var t=new CompoundTag();
        int fit=0;
        for(int i=0;i<slots.length;i++)if(slots[i]!=Weapon.layout(jet.variant)[i])fit|=1<<i;
        t.putFloat("dragChute",jet.dragChute);
        t.putInt("fit",fit);
        t.putInt("chaff",chaff);t.putInt("chaffTicks",chaffTicks);
        t.putInt("bearing",threatAngle);t.putInt("urgency",urgency);t.putBoolean("arh",activeThreat);
        if(review>0){
            t.putLong("reviewWings",reviewWings);t.putInt("reviewTail",reviewTail);t.putBoolean("reviewFire",reviewFire);
        }
        t.putInt("review",review);t.putInt("reviewType",reviewType);t.putInt("reviewPart",reviewPart);
        t.putBoolean("gunMode",gunMode);
        t.putInt("candidate",seeker.candidate);t.putInt("progress",seeker.progress);t.putInt("lost",seeker.lost);
        if(jet.variant==FlightBlocks.F22){t.putInt("bay",bay.position);t.putInt("baySlot",bay.active);}
        mission.write(t);
        damage.save(t);
        t.putInt("faults",faults.state);t.putInt("scope",scope.mask);
        t.putInt("barrel",cannon.barrel.heat);t.putInt("rounds",rounds);t.putInt("gunHit",gunHit);
        t.putInt("engineL",engines.pack(0));t.putInt("engineR",engines.pack(1));t.putInt("bottle",engines.charges);
        t.putBoolean("parked",parked());
        if(jet.variant==2)t.putString("fencerStore",slots[0].id);
        t.putLong("wings",wings);t.putInt("modules",modules);t.putIntArray("ammo",ammo.clone());t.putIntArray("racks",racks.clone());t.putInt("slot",selected);t.putInt("lock",locked);t.putInt("shot",lastShot);
        t.putInt("flares",flares);t.putInt("tracked",tracked);t.putInt("incoming",incoming);t.putInt("incomingIR",incomingIR);t.putInt("stress",stress);
        t.putInt("cooldown",cooldown);t.putInt("hit",hitFlash);t.putFloat("fold",fold);t.putBoolean("folding",folding);t.putBoolean("flapsDown",flapsDown);
        t.putFloat("fuel",fuel);t.putFloat("hull",hull);
        if(target!=null)t.putLong("target",target.asLong());
        if(waypoint!=null)t.putLong("waypoint",waypoint.asLong());
        return t;
    }
    void read(CompoundTag t,boolean saved){
        int[] a=t.getIntArray("ammo");
        // The MiG-29 has two weapon groups. A hull update is valid even
        // when there are fewer racks, or no ammo data in a legacy save.
        if(!t.contains("hull",net.minecraft.nbt.Tag.TAG_ANY_NUMERIC))return;
        if(!saved)jet.dragChute=t.getFloat("dragChute");
        Weapon.restoreFit(slots,jet.variant,t.getInt("fit"));
        chaff=t.contains("chaff")?Math.clamp(t.getInt("chaff"),0,8):8;
        chaffTicks=saved?0:t.getInt("chaffTicks");
        threatAngle=t.getInt("bearing");urgency=t.getInt("urgency");activeThreat=t.getBoolean("arh");
        reviewWings=t.getLong("reviewWings");reviewTail=t.getInt("reviewTail");reviewFire=t.getBoolean("reviewFire");
        review=saved?0:t.getInt("review");reviewType=t.getInt("reviewType");reviewPart=t.getInt("reviewPart");
        if(!saved)parked=t.getBoolean("parked");
        if(!saved&&jet.variant==FlightBlocks.F22)bay.animate(t.getInt("baySlot"),t.getInt("bay"));
        if(!saved)mission.read(t);
        damage.read(t);
        faults.state=t.getInt("faults");scope.mask=saved?0:t.getInt("scope");
        wings=t.getLong("wings");
        int[] savedRacks=t.getIntArray("racks");
        if(!saved){
            seeker.candidate=t.contains("candidate")?t.getInt("candidate"):-1;
            seeker.progress=t.getInt("progress");seeker.lost=t.getInt("lost");
        }
        gunMode=!t.contains("gunMode")||t.getBoolean("gunMode");
        boolean legacy=jet.variant==FlightBlocks.F22&&!t.contains("baySlot");
        for(int i=0;i<slots.length;i++){
            int old=savedRacks.length==3?savedRacks[0]:(1<<Math.clamp(a.length==0?0:a[0],0,4))-1;
            int mask=Weapon.restoredMask(jet.variant,i,i<a.length?a[i]:0,savedRacks);
            // Old RU aircraft carried Storm Shadows. Never silently convert those to another item.
            if(jet.variant==2&&i==0&&!slots[0].id.equals(t.getString("fencerStore")))mask=0;
            if(!saved&&seenRacks&&parked){
                int added=mask&~racks[i];
                for(int n=0;n<4;n++)if((added&(1<<n))!=0)raisedAt[i][n]=jet.tickCount+1;
            }
            load(i,legacy?RaptorBay.legacyMask(i,old,mask):mask);
        }
        seenRacks=!saved;
        selected=Math.clamp(t.getInt("slot"),0,slots.length-1);
        if(saved)advanceBay();
        locked=saved?-1:t.getInt("lock");lastShot=saved?-1:t.getInt("shot");
        rounds=t.contains("rounds")?Math.clamp(t.getInt("rounds"),0,Cannon.capacity(jet.variant)):Cannon.capacity(jet.variant);
        cannon.barrel.heat=Math.clamp(t.getInt("barrel"),0,100);
        gunHit=saved?0:t.getInt("gunHit");
        engines.restore(0,t.getInt("engineL"));engines.restore(1,t.getInt("engineR"));
        engines.charges=t.contains("bottle")?Math.clamp(t.getInt("bottle"),0,1):1;
        modules=t.getInt("modules");flares=t.getInt("flares");stress=t.getInt("stress");tracked=saved?0:t.getInt("tracked");incoming=saved?0:t.getInt("incoming");incomingIR=saved?0:t.getInt("incomingIR");
        cooldown=t.getInt("cooldown");hitFlash=t.getInt("hit");fold=t.getFloat("fold");folding=t.getBoolean("folding");flapsDown=t.getBoolean("flapsDown");
        if(saved)oldFlaps=flaps=flapsDown?1:0;
        fuel=t.getFloat("fuel");hull=t.getFloat("hull");
        target=t.contains("target")?BlockPos.of(t.getLong("target")):null;
        waypoint=t.contains("waypoint")?BlockPos.of(t.getLong("waypoint")):null;
    }
}