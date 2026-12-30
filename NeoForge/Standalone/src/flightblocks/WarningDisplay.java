package flightblocks;

import static flightblocks.Deck.tr;
import net.minecraft.client.Minecraft;

final class WarningDisplay {
    private static final int LOCK=0xffffbd59, LAUNCH=0xffff594c, INK=0xffb7bfc4;
    static void draw(HudInk p,HudLayout ui,Jet j){
        int x=ui.width()-65,y=68,bits=j.systems.scope.mask;
        var f=j.systems.faults;
        if(f.loss(SystemFaults.GLASS)>0&&Minecraft.getInstance().options.getCameraType().isFirstPerson())
            cracks(p,ui,f.loss(SystemFaults.GLASS));
        p.g.fill(x-48,y-53,x+48,y+47,0x85101e29);
        p.label(j.variant==FlightBlocks.RAFALE?"SPECTRA":tr("scope"),x,y-50,.79f,INK);
        p.ring(x,y,33,0x99607a50);
        p.ring(x,y,21,0x88586058);
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6;
            float dx=(float)Math.sin(a),dy=-(float)Math.cos(a);
            boolean lock=(bits&(1<<i))!=0,incoming=(bits&(1<<(12+i)))!=0;
            p.line(x+dx*33,y+dy*33,x+dx*37,y+dy*37,i%3==0?2:1,INK);
            if(lock)p.line(x+dx*23,y+dy*23,x+dx*31,y+dy*31,5,LOCK);
            if(incoming){
                int c=j.tickCount%8<5?LAUNCH:0xffffb3a5;
                for(int sign:new int[]{-1,1})
                    p.line(x+dx*11,y+dy*11,x+dx*19+dy*5*sign,y+dy*19-dx*5*sign,2,c);
            }
        }
        p.line(x,y-7,x,y+6,2,INK);
        p.line(x-6,y+2,x,y-2,1.5f,INK);
        p.line(x+6,y+2,x,y-2,1.5f,INK);
        int row=y+45;
        if((f.leak()>0||j.systems.blaze.leaking())&&j.systems.fuel>0)p.label(tr("leak"),x,row+=11,.82f,LOCK);
        if(f.loss(SystemFaults.HYDRAULICS)>0)
            p.label(tr("pressure")+" "+Math.round(f.pressure()*100)+"%",x,row+=11,.82f,LOCK);
        if(f.loss(SystemFaults.LINKAGE)>0)
            p.label(tr(f.jammed()?"jam":"linkage"),x,row+11,.82f,f.jammed()?LAUNCH:LOCK);
    }
    private static void cracks(HudInk p,HudLayout ui,int severity){
        // Fixed fracture paths keep the glass stable while the camera rolls.
        for(int i=0;i<1+severity/40;i++){
            int side=i==1?-1:1;
            float x=side>0?0:ui.width(),y=ui.height()*(i==0?.33f:i==1?.56f:.73f);
            float slope=i==2?-1:1;
            for(int k=0;k<4+severity/24;k++){
                float u=x+side*(k%2==0?21:10),v=y+slope*(k%3==0?-5:13);
                p.line(x,y,u,v,2,0x70383d40);
                p.line(x,y-1,u,v-1,.85f,0xbbd6dadc);
                if(k%2==1){
                    p.line(u,v,u+side*7,v-slope*16,.85f,0xb0dcdfe1);
                    p.line(u+side*7,v-slope*16,u+side*19,v-slope*20,.6f,0x90d4d8da);
                }
                x=u;y=v;
            }
        }
    }
}
