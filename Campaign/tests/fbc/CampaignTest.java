package fbc;

import com.google.gson.Gson;
import java.util.UUID;

public class CampaignTest {
    public static void main(String[] args) {
        var g=new Gson();
        for(int hp:new int[]{100,75,50,25,0}) {
            var b=new Campaign.Base();
            b.stage=2;b.energy=240;b.metal=4;
            var l=b.lines[0];
            assert l.order(b,0,"gunpowder");
            l.hp=hp;
            l.transit=true;
            int ticks=hp==0?1000:120000/hp;
            for(int t=0;t<ticks;t++){
                assert !l.ready(0);
                int rpm=l.speed(b,0,64);
                l.advance(b,0,rpm,rpm);
            }
            assert l.ready(0)==(hp>0);
            assert b.energy==(hp>0?180:240);
        }
        var c=new Campaign();
        var uid=UUID.randomUUID();
        c.members.put(uid,new Campaign.Member(0));
        var b=c.bases[0];
        var z=c.zones[0];
        for(int i=0;i<89;i++)assert !z.second(1,0,90);
        for(int i=0;i<300;i++)assert !z.second(1,1,90);
        assert z.second(1,0,90)&&z.owner==0;
        b.coal=32;b.metal=120;
        assert !b.upgrade();
        b.deliveries=2;assert b.upgrade();
        for(int i=0;i<180;i++)z.second(0,1,90);
        assert z.owner==1&&b.coal==16;
        b.second();assert b.energy==120&&b.coal==15;
        var l=b.lines[0];
        assert !b.lines[2].order(b,2,"mig_29");
        for(int i=0;i<8;i++)assert l.order(b,0,"gunpowder");
        assert !l.order(b,0,"gunpowder")&&b.metal==80;
        l.advance(b,0,64,64); assert l.work==0;
        l.transit=true;l.token="in-flight";
        l.advance(b,0,0,64);assert l.work==0;
        l.advance(b,0,64,64);assert l.work==64;
        b.hit(l,25);assert l.hp==75&&l.speed(b,0,64)==0;
        var restored=g.fromJson(g.toJson(c),Campaign.class);
        assert restored.members.get(uid).team==0;
        l=restored.bases[0].lines[0];b=restored.bases[0];
        assert l.queue.size()==8 && l.work==64 && l.pause==200 && l.transit && l.token.equals("in-flight");
        l.pause=0;assert l.speed(b,0,64)==48;
        assert b.repair(l)&&l.hp==80;
        b.energy=0;assert l.speed(b,0,64)==0;
        b.shield=120;assert !b.hit(l,25)&&l.hp==80&&b.shield==0;
        l.transit=false;l.received=true;l.work=l.target(0);l.finish(b,0);
        assert b.produced==1&&l.queue.size()==7&&!l.received;
        try { l.finish(b,0); throw new AssertionError(); } catch(IllegalStateException expected){}
        for(int line=0;line<3;line++){
            var base=new Campaign.Base();
            base.stage=4;base.metal=1000;base.energy=5000;
            var machine=base.lines[line];
            assert machine.order(base,line,"demo");
            machine.received=true;
            int ticks=0;
            while(!machine.ready(line)){
                machine.advance(base,line,96,machine.speed(base,line,96));
                assert ++ticks<=12000;
            }
            assert ticks==Campaign.SECONDS[line]*40/3;
            assert base.energy==5000-Campaign.SECONDS[line]*Campaign.POWER[line]*6/5;
        }
        System.out.println("PASS: capture, supplies, stages, queue, drive, HP, power, repair, shield, restart, delivery");
    }
}
