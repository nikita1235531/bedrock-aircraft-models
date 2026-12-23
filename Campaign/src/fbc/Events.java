package fbc;

import com.google.gson.Gson;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod("fb_campaign")
public final class Events {
    static final TicketController TICKETS=new TicketController(ResourceLocation.parse("fb_campaign:lines"));
    public Events(IEventBus bus){
        ValleyGenerator.TYPES.register(bus);
        Stand.BLOCKS.register(bus);
        bus.addListener((RegisterTicketControllersEvent e)->e.register(TICKETS));
        NeoForge.EVENT_BUS.register(this);
    }
    static final class State extends SavedData {
        static final Gson GSON=new Gson();
        Campaign campaign=new Campaign();
        static State load(CompoundTag n,HolderLookup.Provider lookup){
            var s=new State();
            var json=new StringBuilder();
            for(var chunk:n.getList("region",8))json.append(chunk.getAsString());
            s.campaign=GSON.fromJson(json.toString(),Campaign.class);
            if(s.campaign.version!=Campaign.VERSION)throw new IllegalArgumentException("Unsupported fb_campaign save");
            return s;
        }
        @Override public CompoundTag save(CompoundTag n,HolderLookup.Provider lookup){
            String json=GSON.toJson(campaign);
            var chunks=new ListTag();
            for(int i=0;i<json.length();i+=16000)
                chunks.add(StringTag.valueOf(json.substring(i,Math.min(i+16000,json.length()))));
            n.put("region",chunks);return n;
        }
    }
    static State state(ServerLevel w){
        return w.getDataStorage().computeIfAbsent(new SavedData.Factory<>(State::new,State::load),"fb_campaign");
    }
    static void radio(ServerLevel w,Campaign c,int t,String text){
        for(var p:w.players()){
            var m=c.members.get(p.getUUID());
            if(t<0||m!=null&&m.team==t)p.sendSystemMessage(Component.literal("§6[Радио] §f"+text));
        }
    }
    static void tickets(ServerLevel w,int t,int i,boolean load){
        var p=Region.belt(t,i);
        for(int x=(p.getX()-3)>>4;x<=(p.getX()+(i==2?75:12))>>4;x++)
            for(int z=(p.getZ()-(i==2?16:2))>>4;z<=(p.getZ()+(i==2?16:2))>>4;z++)
                TICKETS.forceChunk(w,p,x,z,load,true);
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){Control.register(e.getDispatcher());}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){
        ServerLevel w=e.getServer().overworld();
        var s=state(w);var c=s.campaign;
        if(!c.active)return;
        s.setDirty();
        if(!c.ready){
            if(Region.build(w,c)){
                c.ready=true;
                radio(w,c,-1,"Регион готов. /campaign join west или /campaign join east");
            }
            return;
        }
        c.ticks++;
        if(c.ticks%20==0)second(w,c);
        Quarry.tick(w,c);
        for(int t=0;t<2;t++){
            var b=c.bases[t];
            if(b.stage>=3&&b.runway<900){
                Region.runway(w,t,b.runway++-450);
                if(b.runway==900)radio(w,c,t,"ВПП открыта");
            }
            for(int i=0;i<3;i++)if(b.open(i)){
                var line=b.lines[i];
                if(!line.queue.isEmpty()||line.engineer!=null||line.pause>0||w.isPositionEntityTicking(Region.belt(t,i)))
                    Industry.tick(w,c,t,i);
                if(line.ticket&&line.queue.isEmpty()){
                    tickets(w,t,i,false);line.ticket=false;
                }
            }
        }
    }
    static void second(ServerLevel w,Campaign c){
        for(var b:c.bases)b.second();
        for(int id=0;id<c.zones.length;id++){
            var z=c.zones[id];
            int[] n=new int[2];
            for(var p:w.players()){
                var m=c.members.get(p.getUUID());
                if(m==null||p.isSpectator()||p.isCreative()||!p.isAlive()||p.isPassenger()||!p.onGround())continue;
                if(p.distanceToSqr(z.x,Region.Y+1,z.z)>32*32)continue;
                n[m.team]++;
                p.displayClientMessage(Component.literal(z.name+" • "+Control.owner(z)+" • "+
                    Math.abs(z.pressure)*100/(c.captureSeconds*4)+"%"),true);
            }
            if(z.second(n[0],n[1],c.captureSeconds)){
                Region.flag(w,z);
                radio(w,c,-1,z.name+" • "+Control.owner(z));
                for(var p:w.players()){
                    var m=c.members.get(p.getUUID());
                    if(m!=null&&m.team==z.owner&&p.distanceToSqr(z.x,Region.Y+1,z.z)<1024)m.xp+=10;
                }
            }
            if(z.owner>=0){
                if(id==1||id==0&&c.bases[z.owner].stage==1)z.stock=Math.min(512,z.stock+1);
                if(c.ticks%1200==0)c.bases[z.owner].points+=id==2?2:1;
            }
        }
        if(c.eventTicks>0&&!c.paused){
            var city=c.zones[2];
            if(city.owner>=0)c.bases[city.owner].points++;
            if(--c.eventTicks==0)radio(w,c,-1,"Бои за город завершены");
        }
        if(c.ticks%144000==0&&c.eventTicks==0&&w.players().size()>=2)Control.start(w,c);
    }
    static boolean guarded(ServerLevel w,BlockPos p){
        return w==w.getServer().overworld()&&Region.protectedAt(p)&&state(w).campaign.ready;
    }
    @SubscribeEvent public void board(EntityMountEvent e){
        if(!e.isMounting()||!(e.getEntityMounting() instanceof ServerPlayer player))return;
        var vehicle=e.getEntityBeingMounted();
        if(vehicle==null)return;
        for(int t=0;t<2;t++)if(vehicle.getTags().contains("fb_side_"+t)){
            var world=player.serverLevel();
            var m=state(world).campaign.members.get(player.getUUID());
            if(m==null||m.team!=t||!m.role.equals("pilot")){
                player.sendSystemMessage(Component.literal("Нужна роль пилота своей фракции"));
                e.setCanceled(true);
            }
        }
    }
    @SubscribeEvent public void destroy(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel w&&guarded(w,e.getPos())&&!e.getPlayer().hasPermissions(3))e.setCanceled(true);
    }
    @SubscribeEvent public void place(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof ServerLevel w&&guarded(w,e.getPos())&&
            !(e.getEntity() instanceof net.minecraft.world.entity.player.Player p&&p.hasPermissions(3)))e.setCanceled(true);
    }
    @SubscribeEvent public void interact(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getLevel() instanceof ServerLevel w)||!guarded(w,e.getPos()))return;
        if(Quarry.inside(e.getPos())){e.setCanceled(true);return;}
        if(!(e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p))return;
        var c=state(w).campaign;
        var m=c.members.get(p.getUUID());
        int t=e.getPos().getX()<0?0:1;
        if(m==null||m.team!=t){
            if(!p.hasPermissions(3))e.setCanceled(true);
            return;
        }
        var q=e.getPos();
        if(q.equals(Region.depot(t))||q.equals(Region.at(t,-20,-36))){
            e.setCanceled(true);Control.menu(p);return;
        }
        for(int i=0;i<3;i++){
            var r=Region.belt(t,i);
            if(q.equals(r.west(2))){e.setCanceled(true);Control.menu(p);return;}
            if(q.getX()>=r.getX()&&q.getX()<=r.getX()+9&&Math.abs(q.getZ()-r.getZ())<=1
                &&q.getY()==r.getY())e.setCanceled(true);
        }
    }
    @SubscribeEvent public void explosion(ExplosionEvent.Detonate e){
        if(!(e.getLevel() instanceof ServerLevel w)||w!=w.getServer().overworld())return;
        var c=state(w).campaign;
        if(!c.ready)return;
        e.getAffectedBlocks().removeIf(Region::protectedAt);
        var center=e.getExplosion().center();
        for(int t=0;t<2;t++)for(int i=0;i<3;i++){
            var b=c.bases[t];
            if(b.open(i)&&Region.belt(t,i).east(i==2?17:5).distToCenterSqr(center)<(i==2?625:289)){
                b.hit(b.lines[i],c.damage);
                radio(w,c,t,Campaign.FACTORIES[i]+" • "+b.lines[i].hp+" HP");
            }
        }
    }
}
