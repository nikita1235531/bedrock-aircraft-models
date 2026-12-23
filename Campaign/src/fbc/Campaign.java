package fbc;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent rules. All durations use server ticks. No wall-clock catch-up. */
final class Campaign {
    static final String[] NAMES = {"Запад", "Восток"};
    static final String[] FACTORIES = {"Патроны", "Ракеты", "Авиация"};
    static final String[] AIR = {"mig_29","mig_29_ua","su_24m","su_24m_ua","su_30","su_33","su_34","rafale_c","f16c","f22"};
    static final int[] COST = {2,6,48};
    static final int[] SECONDS = {60,180,900};
    static final int[] POWER = {1,2,4};
    static final int MAX_QUEUE = 8;
    static final int VERSION = 3;
    int version = VERSION;
    int build, ticks, eventTicks, eventId;
    boolean active, ready, paused, pitLoaded;
    int pitCycle;
    String pitToken="";
    int captureSeconds = 90, damage = 25, rpm = 64;
    final Base[] bases = {new Base(), new Base()};
    final Zone[] zones = {new Zone("Карьер",0,0), new Zone("Рудник",0,Terrain.MINE),
        new Zone("Город",0,Terrain.CITY)};
    final Map<String,Integer> cargo = new HashMap<>();
    final Map<UUID,Member> members = new HashMap<>();

    static final class Member {
        int team, xp;
        String role = "infantry";
        Member(int team) {this.team=team;}
    }
    static final class Zone {
        String name;
        int x,z,owner=-1,pressure,idle,stock;
        Zone(String name,int x,int z){this.name=name;this.x=x;this.z=z;}

        // Signed pressure. Neutralization and occupation are separate phases.
        boolean second(int west,int east,int seconds) {
            if(west+east==0) {
                if(++idle>15) pressure=approachZero(pressure,Math.max(1,seconds*4/50));
                return false;
            }
            idle=0;
            if(west>0 && east>0) return false;
            int side=west>0?0:1;
            int delta=Math.min(6,3+Math.max(west,east));
            if(side==owner) {
                pressure=approachZero(pressure,delta);
                return false;
            }
            pressure+=side==0?-delta:delta;
            if(Math.abs(pressure)<seconds*4) return false;
            pressure=0;
            owner=owner<0?side:-1;
            return true;
        }
        static int approachZero(int n,int d){return Integer.signum(n)*Math.max(0,Math.abs(n)-d);}
    }

    static final class Base {
        int runway, stage=1, coal, metal, energy, deliveries, points, produced, repairs, planes, shield;
        int reserveCooldown;
        final Line[] lines={new Line(),new Line(),new Line()};
        boolean open(int id){return stage>=(id==2?3:2);}
        boolean upgrade(){
            if(stage==1 && deliveries>=2 && coal>=16 && metal>=24){coal-=16; metal-=24;}
            else if(stage==2 && produced>=8 && metal>=96 && energy>=48){metal-=96;energy-=48;}
            else if(stage==3 && planes>0 && repairs>=3 && metal>=224){metal-=224;}
            else return false;
            stage++;
            points+=50;
            return true;
        }
        void second(){
            if(reserveCooldown>0) reserveCooldown--;
            if(stage>=2 && coal>0 && energy<=2280){coal--;energy+=120;}
            if(stage==4 && shield<240 && energy>240){energy--;shield++;}
        }
        boolean repair(Line l) {
            if(metal<2 || (l.hp>=100 && l.wear==0))return false;
            metal-=2;
            l.hp=Math.min(100,l.hp+5);
            l.wear=0;
            repairs++;
            return true;
        }
        boolean hit(Line l,int damage) {
            if(shield>=120){shield-=120;return false;}
            l.hp=Math.max(0,l.hp-damage);
            l.pause=200;
            return true;
        }
    }

    static final class Line {
        final ArrayDeque<String> queue=new ArrayDeque<>();
        int hp=100,pause,wear,work,debt;
        String token="",issue="";
        boolean transit,received,ticket;
        UUID engineer;
        int repairTicks, preview, missing;
        boolean order(Base b,int id,String item) {
            if(!b.open(id)||queue.size()>=MAX_QUEUE||b.metal<COST[id])return false;
            b.metal-=COST[id];
            queue.add(item);
            return true;
        }
        int target(int id){return SECONDS[id]*20*64;}
        boolean ready(int id){return work>=target(id);}
        int speed(Base b,int id,int baseRpm){
            if(!b.open(id)||queue.isEmpty()||pause>0||hp==0||wear>=100||b.energy<=0||ready(id))return 0;
            return Math.max(1,baseRpm*hp/100);
        }
        // One unit of work = one rpm for one tick. Energy fractions survive stops.
        void advance(Base b,int id,int actual,int allowed) {
            if(allowed<=0||actual!=allowed||b.energy<=0||(!transit&&!received)||ready(id))return;
            int step=Math.min(actual,target(id)-work);
            work+=step;
            debt+=POWER[id]*step*(b.stage==4?6:5);
            b.energy-=debt/6400;
            debt%=6400;
        }
        void finish(Base b,int id){
            if(!ready(id)||transit||!received||queue.isEmpty())throw new IllegalStateException();
            queue.remove();
            token="";issue="";work=0;received=false;
            wear=Math.min(100,wear+5);
            b.produced++;
            if(id==2)b.planes++;
            b.points+=id==2?25:2;
        }
    }
}
