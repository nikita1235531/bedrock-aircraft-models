package fbc;

import java.util.Arrays;
import java.util.UUID;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import static net.minecraft.commands.Commands.*;

final class Control {
    static String owner(Campaign.Zone z){return z.owner<0?"Нейтрально":Campaign.NAMES[z.owner];}
    static void start(ServerLevel w,Campaign c){
        c.eventTicks=1200;c.paused=false;c.eventId++;
        Events.radio(w,c,-1,"Бои за город • 20 минут • +1 очко в секунду");
    }
    static void register(CommandDispatcher<CommandSourceStack> d){
        var root=literal("campaign").executes(x->{menu(x.getSource().getPlayerOrException());return 1;});
        root.then(literal("progress").executes(x->{
            var s=x.getSource();
            var w=s.getServer().overworld();
            var c=Events.state(w).campaign;
            s.sendSuccess(()->Component.literal(c.ready?"Регион готов":"Подготовка • "+c.build+"/"+Region.TOTAL),false);
            return c.build;
        }));
        for(String verb:"init event hit tune demo".split(" ")){
            root.then(literal(verb).requires(s->s.hasPermission(verb.equals("init")||verb.equals("tune")||verb.equals("demo")?4:3))
                .then(argument("args",StringArgumentType.greedyString()).executes(x->
                    admin(x.getSource(),verb,StringArgumentType.getString(x,"args").split(" +")))));
        }
        for(String verb:"join role load order repair status deposit advance relief".split(" ")){
            var node=literal(verb).executes(x->action(x.getSource().getPlayerOrException(),verb,""));
            node.then(argument("arg",StringArgumentType.word()).executes(x->
                action(x.getSource().getPlayerOrException(),verb,StringArgumentType.getString(x,"arg"))));
            root.then(node);
        }
        d.register(root);
    }
    static int admin(CommandSourceStack s,String cmd,String[] a){
        var w=s.getServer().overworld();
        var data=Events.state(w);var c=data.campaign;
        if(cmd.equals("init")&&a.length==1&&a[0].equals("CONFIRM_NEW_WORLD")&&!c.active){
            if(!(w.getChunkSource().getGenerator() instanceof ValleyGenerator)){
                s.sendFailure(Component.literal("Нужен новый мир с level-type=fb_campaign:watershed"));return 0;
            }
            c.active=true;data.setDirty();
            w.getWorldBorder().setCenter(0,0);w.getWorldBorder().setSize(Terrain.SIZE);
            s.sendSuccess(()->Component.literal("Подготовка региона • "+Region.TOTAL+" тиков"),true);return 1;
        }
        if(!c.ready){s.sendFailure(Component.literal("Регион не готов • "+c.build+"/"+Region.TOTAL));return 0;}
        try{
            switch(cmd){
                case "demo" -> {
                    if(!a[0].equals("both")||c.bases[0].stage!=1||c.bases[1].stage!=1)return 0;
                    for(int t=0;t<2;t++){
                        var b=c.bases[t];
                        b.stage=3;b.coal+=96;b.metal+=256;
                        Region.stage(w,t,2);
                        Region.stage(w,t,3);
                        String[] products={"minecraft:gunpowder","flightblocks:r27","flightblocks:mig_29"};
                        for(int i=0;i<products.length;i++){
                            if(!b.lines[i].order(b,i,products[i]))continue;
                            Events.tickets(w,t,i,true);
                            b.lines[i].ticket=true;
                        }
                    }
                    Events.radio(w,c,-1,"Демонстрация • обе базы на III этапе, линии запущены");
                }
                case "hit" -> {
                    int t=Integer.parseInt(a[0]),i=Integer.parseInt(a[1]);
                    if(!c.bases[t].open(i))return 0;
                    c.bases[t].hit(c.bases[t].lines[i],c.damage);
                }
                case "event" -> {
                    if(a[0].equals("start")&&c.eventTicks==0)start(w,c);
                    else if(a[0].equals("pause"))c.paused=true;
                    else if(a[0].equals("resume"))c.paused=false;
                    else if(a[0].equals("reset")&&s.hasPermission(4)&&a.length==3&&a[2].equals("confirm")
                        &&Integer.parseInt(a[1])==c.eventId){c.eventTicks=0;c.paused=false;}
                    else return 0;
                }
                case "tune" -> {
                    int v=Integer.parseInt(a[1]);
                    if(a[0].equals("capture")&&v>=5&&v<=600)c.captureSeconds=v;
                    else if(a[0].equals("damage")&&v>=1&&v<=100)c.damage=v;
                    else if(a[0].equals("rpm")&&v>=16&&v<=128)c.rpm=v;
                    else return 0;
                }
                default -> {return 0;}
            }
        }catch(NumberFormatException|IndexOutOfBoundsException e){return 0;}
        data.setDirty();s.sendSuccess(()->Component.literal("Кампания • "+cmd+" "+String.join(" ",a)),true);return 1;
    }
    static int msg(ServerPlayer p,String text){
        p.sendSystemMessage(Component.literal(text));return 1;
    }
    static int action(ServerPlayer p,String verb,String arg){
        var w=p.serverLevel();
        if(w!=w.getServer().overworld()||!p.isAlive()||p.isSpectator())return 0;
        var data=Events.state(w);var c=data.campaign;
        if(!c.ready)return msg(p,"Регион • "+c.build+"/"+Region.TOTAL);
        data.setDirty();
        var m=c.members.get(p.getUUID());
        if(m==null&&verb.equals("join")&&(arg.equals("west")||arg.equals("east"))){
            int team=arg.equals("west")?0:1;
            long count=c.members.values().stream().filter(a->a.team==team).count();
            if(count*2>c.members.size())return msg(p,"Выберите другую сторону для равенства сил");
            if(p.getTeam()!=null)return msg(p,"Для вступления сначала выйдите из текущей команды scoreboard");
            m=new Campaign.Member(team);
            c.members.put(p.getUUID(),m);
            var board=w.getScoreboard();
            var name="fbc_"+arg;
            var group=board.getPlayerTeam(name);
            if(group==null)group=board.addPlayerTeam(name);
            group.setAllowFriendlyFire(false);
            board.addPlayerToTeam(p.getScoreboardName(),group);
            var home=Region.at(team,-20,-22);
            p.setRespawnPosition(w.dimension(),home,180,true,false);
            p.teleportTo(home.getX()+.5,home.getY(),home.getZ()+.5);
            return msg(p,"Фракция • "+Campaign.NAMES[team]+" • /campaign");
        }
        if(m==null)return msg(p,"/campaign join west или /campaign join east");
        int t=m.team;var b=c.bases[t];
        boolean home=Region.at(t,-20,-36).distToCenterSqr(p.position())<400;
        boolean depot=Region.depot(t).distToCenterSqr(p.position())<144;
        switch(verb){
            case "role" -> {
                if(!home||!Arrays.asList("engineer","commander","pilot","logistics","infantry").contains(arg))
                    return msg(p,"Выберите роль в штабе");
                m.role=arg;return msg(p,"Роль • "+arg);
            }
            case "load" -> {
                int id=arg.equals("coal")?0:arg.equals("metal")?1:-1;
                if(id<0)return msg(p,"/campaign load coal или metal");
                var z=c.zones[id];
                if(z.owner!=t||z.stock<16||p.distanceToSqr(z.x,97,z.z)>32*32)
                    return msg(p,"Нужна своя точка, 16 единиц сырья и присутствие на месте");
                String seal=UUID.randomUUID().toString();
                var stack=new ItemStack(id==0?Items.COAL_BLOCK:Items.RAW_IRON_BLOCK);
                stack.set(DataComponents.CUSTOM_NAME,Component.literal("Партия "+seal));
                if(!p.addItem(stack))return msg(p,"Освободите слот");
                z.stock-=16;c.cargo.put(seal,id);
                return msg(p,"Доставьте груз на склад X "+Region.depot(t).getX()+", Z "+Region.depot(t).getZ());
            }
            case "deposit" -> {
                if(!depot)return msg(p,"Подойдите к складу X "+Region.depot(t).getX()+", Z "+Region.depot(t).getZ());
                int count=0;
                for(var stack:p.getInventory().items){
                    String name=stack.getHoverName().getString();
                    if(!name.startsWith("Партия "))continue;
                    var id=c.cargo.get(name.substring(7));
                    if(id==null||!stack.is(id==0?Items.COAL_BLOCK:Items.RAW_IRON_BLOCK))continue;
                    c.cargo.remove(name.substring(7));stack.shrink(1);count++;
                    if(id==0)b.coal+=16;else b.metal+=16;
                }
                b.deliveries+=count;m.xp+=count*(m.role.equals("logistics")?8:5);b.points+=count*3;
                return msg(p,"Принято партий • "+count);
            }
            case "advance" -> {
                if(!home||!m.role.equals("commander"))return msg(p,"Командир должен быть в штабе");
                if(!b.upgrade())return msg(p,"Условия перехода не выполнены • /campaign status");
                Region.stage(w,t,b.stage);
                Events.radio(w,c,t,"Открыт этап "+b.stage);return 1;
            }
            case "relief" -> {
                if(!depot||b.reserveCooldown>0||b.coal>0||b.energy>0||c.zones[0].owner==t)
                    return msg(p,"Резерв недоступен");
                b.coal+=16;b.metal+=4;b.reserveCooldown=3600;
                return msg(p,"Резерв выдан • 16 угля и 4 металла");
            }
            case "order" -> {
                if(!home||!m.role.equals("commander"))return msg(p,"Заказы оформляет командир в штабе");
                int i=arg.equals("ammo")?0:arg.equals("r27")||arg.equals("storm_shadow")?1:
                    Arrays.asList(Campaign.AIR).contains(arg)?2:-1;
                if(i<0)return msg(p,"Неизвестный рецепт");
                var line=b.lines[i];
                if(!line.order(b,i,i==0?"minecraft:gunpowder":"flightblocks:"+arg))
                    return msg(p,"Проверьте этап, металл и место в очереди");
                if(!line.ticket){Events.tickets(w,t,i,true);line.ticket=true;}
                return msg(p,"Заказ принят • "+arg);
            }
            case "repair" -> {
                for(int i=0;i<3;i++)if(b.open(i)&&Region.belt(t,i).distToCenterSqr(p.position())<=64){
                    var line=b.lines[i];
                    if(!m.role.equals("engineer")||line.engineer!=null||b.metal<2||line.hp==100&&line.wear==0)
                        return msg(p,"Нужны инженер, 2 металла и повреждение или износ");
                    line.engineer=p.getUUID();line.repairTicks=0;
                    return msg(p,"Оставайтесь у привода 5 секунд");
                }
                return msg(p,"Подойдите к приводу линии");
            }
            default -> {
                msg(p,"Счёт • Запад "+c.bases[0].points+" / Восток "+c.bases[1].points);
                msg(p,Campaign.NAMES[t]+" • "+m.role+" • XP "+m.xp+" • этап "+b.stage+" • очки "+b.points+
                    " • уголь "+b.coal+" • металл "+b.metal+" • энергия "+b.energy+" • щит "+b.shield);
                msg(p,"Доставки "+b.deliveries+" • выпуск "+b.produced+" • сервис "+b.repairs+
                    " • ВПП "+b.runway+"/900 • событие №"+c.eventId+" • "+c.eventTicks+" с");
                for(var z:c.zones)msg(p,z.name+" ("+z.x+", "+z.z+") • "+owner(z)+" • запас "+z.stock);
                for(int i=0;i<3;i++)if(b.open(i)){
                    var l=b.lines[i];
                    msg(p,Campaign.FACTORIES[i]+" • "+l.hp+" HP • износ "+l.wear+"% • "+l.queue.size()+
                        "/8 • "+l.work*100/l.target(i)+"% "+(l.missing>40?"Нет заготовки":!l.issue.isEmpty()?l.issue:
                        l.queue.isEmpty()?"Ожидание":l.hp==0?"Требуется ремонт":l.pause>0?"Аварийная остановка":
                        l.ready(i)?"Занят выход":l.wear>=100?"Требуется обслуживание":
                        b.energy<=0?"Нет энергии":i==2&&b.runway<900?"Строится ВПП":l.queue.peek()));
                }
                return 1;
            }
        }
    }

    static void menu(ServerPlayer p){
        var w=p.serverLevel();
        if(w!=w.getServer().overworld())return;
        var c=Events.state(w).campaign;
        var m=c.members.get(p.getUUID());
        if(m==null||!c.ready){action(p,"status","");return;}
        var b=c.bases[m.team];
        var slots=new SimpleContainer(36);
        var actions=new String[36];
        class Button {
            void add(int slot,Item item,String label,String command){
                var stack=new ItemStack(item);
                stack.set(DataComponents.CUSTOM_NAME,Component.literal(label));
                slots.setItem(slot,stack);actions[slot]=command;
            }
        }
        var ui=new Button();
        ui.add(0,Items.MAP,"Сводка • "+b.points+" очков","status");
        ui.add(1,Items.COAL,"Карьер • "+owner(c.zones[0]),"load coal");
        ui.add(2,Items.RAW_IRON,"Рудник • "+owner(c.zones[1]),"load metal");
        ui.add(3,Items.BARREL,"Сдать груз • на складе","deposit");
        ui.add(4,Items.CHEST,"Аварийный резерв","relief");
        ui.add(5,Items.ANVIL,"Обслужить привод","repair");
        ui.add(6,Items.BEACON,"Развитие • этап "+b.stage,"advance");
        int k=9;
        for(String role:"commander engineer logistics pilot infantry".split(" "))
            ui.add(k++,Items.LEATHER_HELMET,"Роль • "+role,"role "+role);
        ui.add(18,Items.GUNPOWDER,"Заказать патроны • 2 металла","order ammo");
        ui.add(19,Items.FIREWORK_ROCKET,"Р-27 • 6 металла","order r27");
        ui.add(20,Items.FIREWORK_ROCKET,"Storm Shadow • 6 металла","order storm_shadow");
        k=21;
        for(String id:Campaign.AIR)ui.add(k++,Items.ELYTRA,id+" • 48 металла","order "+id);
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new ChestMenu(MenuType.GENERIC_9x4,id,inv,slots,4){
            @Override public ItemStack quickMoveStack(Player player,int slot){return ItemStack.EMPTY;}
            @Override public void clicked(int slot,int key,ClickType type,Player player){
                if(type!=ClickType.PICKUP||slot<0||slot>=actions.length||actions[slot]==null)return;
                String[] args=actions[slot].split(" ");
                p.closeContainer();
                action(p,args[0],args.length==2?args[1]:"");
            }
        },Component.literal("Водораздел • "+Campaign.NAMES[m.team])));
    }
}
