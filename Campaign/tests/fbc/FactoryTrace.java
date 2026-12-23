package fbc;

/** Standalone controller check. Model a straight, unobstructed belt and an empty output slot. */
public class FactoryTrace {
    public static void main(String[] args) {
        var b=new Campaign.Base();
        b.stage=2;
        b.coal=1;
        b.metal=2;
        var line=b.lines[0];
        if(!line.order(b,0,"minecraft:gunpowder"))throw new AssertionError();
        float position=0;
        int receivedAt=0,delivery=0;
        for(int tick=0;tick<=1240;tick++){
            if(tick>0&&tick%20==0)b.second();
            int rpm=line.speed(b,0,64);
            if(tick%20==0&&line.ready(0)&&line.received){
                line.finish(b,0);
                delivery=tick;
            }else if(rpm>0){
                if(line.token.isEmpty()){
                    line.token="test";line.transit=true;
                    position=.5f;
                }else{
                    if(line.transit){
                        position+=rpm/480f;
                        if(position>=9.1f){
                            line.transit=false;line.received=true;receivedAt=tick;
                        }
                    }
                    line.advance(b,0,rpm,rpm);
                }
            }
            if(args.length>0)System.out.println(tick+","+b.metal+","+b.coal+","+b.energy+","+rpm+","+
                (line.transit?position:0)+","+(delivery==0?line.work:line.target(0))+","+b.produced);
        }
        if(b.metal!=0||b.coal!=0||b.energy!=60||b.produced!=1||line.wear!=5||
            delivery!=1240||receivedAt!=85||!line.queue.isEmpty())throw new AssertionError();
        if(args.length==0)System.out.println("PASS: controller, transit at 85, issue at 1240, remaining energy 60");
    }
}
