package flightblocks;

import java.util.Arrays;
import java.util.HashSet;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Headless rendering of the same pixels as the in-world MFDs using sample telemetry. */
public class StationCheck {
    private static void modules(){
        assert AirframeHealth.section(0,0)==-1;
        assert AirframeHealth.section(-3,0)==0 && AirframeHealth.section(3,0)==1;
        assert AirframeHealth.section(0,-8)==2 && AirframeHealth.section(0,6)==3;
        for(int part=0;part<4;part++){
            int state=AirframeHealth.hit(0,part,110);
            for(int other=0;other<4;other++)assert AirframeHealth.health(state,other)==(other==part?0:100);
            assert AirframeHealth.health(AirframeHealth.repair(state,20),part)==20;
            assert AirframeHealth.repair(state,100)==0;
            assert AirframeHealth.authority(state,-1)==(part<2?-.5f:-1f);
        }
        assert Stations.bearing(0,-1)==0 && Stations.bearing(1,0)==90;
        assert Stations.bearing(0,1)==180 && Stations.bearing(-1,0)==270;
        int original=Stations.PILOT.page(0);
        Stations.NAV.cycle(0,-1);
        assert Stations.PILOT.page(0)==original;
        Stations.NAV.reset();
    }

    private static PanelPixels render(Stations s,int damage,boolean night){
        var panel=new PanelPixels();
        panel.russian=true;
        var style=s==Stations.MIG?PanelPixels.Layout.MIG:s==Stations.FLANKER?PanelPixels.Layout.FLANKER:PanelPixels.Layout.FENCER;
        panel.draw(9,124,3,-12,172,1400,4,.78,.85,0,1024,false);
        panel.contact(170,524,24,1024,0);
        panel.contact(-412,-328,24,1024,1);
        panel.instruments(style,172,1400,.78,.85,true,false);
        panel.station(s,new Stations.Data(damage,0,124,85,1250,2,2,s==Stations.MIG?-1:2,0),night);
        return panel;
    }

    public static void main(String[] args)throws Exception{
        modules();
        var sheet=new BufferedImage(1120,940,BufferedImage.TYPE_INT_RGB);
        var g=sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x0b141f));g.fillRect(0,0,1120,940);
        g.setFont(new Font("SansSerif",Font.BOLD,22));
        g.setColor(new Color(0xdce9f0));g.drawString("FLIGHT BLOCKS    /    0.5.0",40,43);
        int y=68;
        for(Stations s:Stations.values()){
            var variants=new HashSet<Integer>();
            for(int i=0;i<8;i++){
                for(boolean night:new boolean[]{false,true}){
                    var panel=render(s,0,night);
                    assert variants.add(Arrays.hashCode(panel.pixels));
                }
                s.cycle(0,1);
            }
            var broken=render(s,AirframeHealth.hit(0,3,100),false);
            for(int i=0;i<128;i++)for(int j=0;j<128;j++){
                assert broken.pixels[i*512+j]==PanelPixels.DARK;
                assert broken.pixels[i*512+384+j]==PanelPixels.DARK;
            }
            var sample=render(s,0,false);
            var view=new BufferedImage(512,128,BufferedImage.TYPE_INT_RGB);
            view.setRGB(0,0,512,128,sample.pixels,0,512);
            int accent=switch(s){case MIG->0x61f5aa;case FLANKER->0x68ddff;case PILOT->0xffcc79;case NAV->0x7ef1e3;};
            g.setColor(new Color(0x132331));g.fillRoundRect(28,y,1064,200,12,12);
            g.setColor(new Color(accent));g.fillRect(28,y+17,4,166);
            g.setFont(new Font("SansSerif",Font.BOLD,24));
            g.drawString(s.type,51,y+88);
            g.setFont(new Font("SansSerif",Font.PLAIN,18));
            g.setColor(new Color(0xb5c6d6));g.drawString(s==Stations.NAV?"Штурман":"Пилот",51,y+117);
            String[] labels={"Радар","Полёт","Двигатели","Шасси","Системы","Маршрут","Подвески","Горизонт"};
            for(int i=0;i<4;i++){
                int x=238+i*216;
                g.setColor(new Color(0x314657));g.fillRect(x-3,y+11,154,154);
                g.drawImage(view,x,y+14,x+148,y+162,128*i,0,128*i+128,128,null);
                g.setColor(new Color(accent));
                String title=labels[s.page(i)];
                g.drawString(title,x+74-g.getFontMetrics().stringWidth(title)/2,y+187);
            }
            y+=213;
        }
        g.dispose();
        if(args.length!=0)ImageIO.write(sheet,"png",new File(args[0]));
        System.out.println("4 independent stations, 64 page/night combinations, module repairs and MFD outages OK");
    }
}
