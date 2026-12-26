package flightblocks;

import java.util.ArrayList;
import java.util.List;
import flightblocks.TabletLayout.Rect;

final class TabletLayoutCheck {
    private static void check(int w,int h,int slots){
        var hud=HudLayout.of(w,h,slots);
        assert hud.mapX()+hud.side()<hud.width()/2-hud.compassHalf();
        assert hud.stripY()>hud.height()/2 && hud.stripX()>2*hud.dialRadius()+25;
        assert hud.mapY()+hud.side()+15<hud.height()-2*hud.dialRadius()-20;
        int[] hudRows={hud.bayY(),hud.contactY(),hud.navigationY(),hud.coordinatesY(),hud.controlsY(),hud.stripY()};
        assert hudRows[0]>0;
        for(int i=1;i<hudRows.length;i++)assert hudRows[i]-hudRows[i-1]>=11;
        for(int width:new int[]{50,130,180,255})assert width*HudLayout.fitStrip(width,.85f)<=130.01;
        var p=HudLayout.within(30,40,6);
        assert Math.abs(Math.hypot(p.x(),p.y())-6)<.001;
        assert HudLayout.radar(0,20,0,false).y()==-20;
        assert HudLayout.radar(-20,0,90,false).y()==-20;
        assert HudLayout.radar(0,20,90,true).y()==20;
        for(int range:new int[]{128,256,512,1024}){
            assert HudLayout.pixel(0,hud.side(),range)==0;
            assert HudLayout.pixel(range,hud.side(),range)==Math.round(hud.side()/2f);
        }
        var ui=TabletLayout.of(w,h);
        List<Rect> controls=new ArrayList<>(List.of(ui.filter(),ui.layer(),ui.launch(),
            new Rect(ui.listX(),ui.top(),ui.list(),ui.size())));
        Rect map=new Rect(ui.mapX(),ui.top(),ui.size(),ui.size());
        for(int i=0;i<slots;i++)controls.add(ui.slot(i,slots));
        for(int i=0;i<3;i++)controls.add(ui.action(i));
        for(var rect:controls)assert separate(rect,map):rect;
        for(int i=0;i<3;i++){
            var zoom=ui.zoom(i);
            assert map.hit(zoom.x(),zoom.y()) && map.hit(zoom.x()+zoom.w()-1,zoom.y()+zoom.h()-1);
            controls.add(zoom);
        }
        for(var a:controls){
            assert a.x()>=0 && a.y()>=0 && a.x()+a.w()<=w && a.y()+a.h()<=h:a;
            assert a.hit(a.x(),a.y()) && !a.hit(a.x()+a.w(),a.y()) && !a.hit(a.x(),a.y()+a.h());
            for(var b:controls)if(a!=b)assert separate(a,b):a+" overlaps "+b;
        }
        if(ui.rail()>0)assert 21+32*slots+44<=ui.size();
        var rows=MapPanel.layout(ui.size(),ui.list(),true);
        assert rows.start()+rows.rows()*MapPanel.ROW<=ui.size();
        assert rows.card()>0 && rows.rows()>=2;
        assert MapPixels.world(ui.size()/2.0,ui.size(),-43.75,128)==-44;
    }
    private static boolean separate(Rect a,Rect b){
        return a.x()+a.w()<=b.x() || b.x()+b.w()<=a.x() || a.y()+a.h()<=b.y() || b.y()+b.h()<=a.y();
    }
    static void run(){
        assert MapPixels.row(-.5,32).equals("Z") && MapPixels.row(0,32).equals("A");
        assert MapPixels.column(-32,32).equals("26") && MapPixels.column(32,32).equals("2");
        assert MapPixels.shade(true,70,65)==MapPixels.shade(true,65,70);
        assert MapPixels.shade(false,-61,Integer.MIN_VALUE)==MapPixels.shade(false,-61,-61);
        assert MapPixels.shade(false,70,65)>MapPixels.shade(false,65,70);
        int cases=0;
        for(int w:new int[]{320,360,400,449,450,451,480,640,854,960,1280})
            for(int h:new int[]{240,260,270,360,480,540,720,1080})
                for(int slots=2;slots<=3;slots++){
                    check(w,h,slots);
                    cases++;
                }
        System.out.println(cases+" HUD and tablet layouts OK");
    }
}
