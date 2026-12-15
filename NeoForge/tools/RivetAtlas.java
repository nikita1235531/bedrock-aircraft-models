import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Bake decorative pixel fasteners into game UV islands. Run from NeoForge after atlas generation. */
public class RivetAtlas {
    static final Path folder=Path.of("resources/assets/flightblocks/textures/bedrock");
    record Patch(int x,int y,int color){}
    static final List<Patch> dots=new ArrayList<>();

    static void pixel(int x,int y,int rgb,int shade){
        dots.add(new Patch(x,y,0xff000000|(rgb+shade*0x010101)));
    }

    // Work in panel coordinates, then mirror the side strips into their UV islands.
    static void graphite(){
        // Use one base paint for all panels, with a narrow edge highlight.
        final int body=0x808d93, gold=0xd9b453, charcoal=0x292d32;
        for(int y=0;y<256;y++)for(int x=0;x<256;x++){
            int color=body;
            if(x>=254 && y<34)color=y<17?charcoal:gold;
            if(y>=34 && y<49 && x>=250 && x<254)color=x<252?charcoal:gold;
            if((x>=216 && y==122)||(x>=236 && y==121))color=charcoal;
            if((x>=216 && y==125)||(x>=236 && y==124))color=gold;
            if(x>=92 && x<112 && y>=81 && y<96)color=charcoal;
            if(x>=176 && x<222 && y==108)color=0x929fa4;
            if(x>=176 && x<222 && y==113)color=0x738087;
            pixel(x,y,color,0);
        }
        for(int u=0;u<66;u++)for(int v=0;v<15;v++){
            int shade=v==0?18:v<7?4:v<14?-8:-14;
            if(u==12 || u==52)shade-=16;
            if(u==13 || u==53)shade+=5;
            if((u==11 || u==51) && (v==3 || v==10))shade-=13;
            if(u>=31 && u<39 && v==11 && u%2==1)shade-=11;
            int color=body;
            if((u>=4 && u<=5 && v>=3 && v<=4) || (u>=6 && u<=7 && v>=9 && v<=10)){
                color=0xb09648;
                shade-=u%2*13;
            }
            pixel(200-u,51+v,color,shade);
            pixel(108+u,66+v,color,shade);
        }
        for(int x=0;x<76;x++)for(int y=0;y<108;y++){
            boolean upper=x<20 || (x>=40 && x<58);
            int u=upper?y:107-y;
            int edge=x<40?x%20:(x-40)%18;
            int shade=upper?10:-12;
            if(edge==0 || edge==(x<40?19:17))shade+=10;
            if(u==20 || u==85)shade-=16;
            if(u==21 || u==86)shade+=5;
            if((u==19 || u==84) && (edge==3 || edge==14))shade-=13;
            pixel(x,y,body,shade);
        }
        // The curved nose samples a narrow strip under the top panel.
        for(int x=2;x<=12;x++)for(int y=9;y<19;y++)
            pixel(x,y,0x15191e,y==18?10:x<6?4:0);
        // Separate UV islands on the flat end and its bevels.
        int[][] cap={{41,117,4,3},{224,118,6,3},{183,119,6,3},{211,119,12,2},
            {115,113,8,5},{228,113,4,5},{230,118,4,2},{40,120,4,2},
            {254,117,2,2},{47,119,2,2},{242,128,14,1},{253,119,2,2},
            {44,120,2,2},{49,120,8,2},{96,129,18,1}};
        for(int[] r:cap)for(int y=r[1];y<r[1]+r[3];y++)
            for(int x=r[0];x<r[0]+r[2];x++)pixel(x,y,0x12161a,0);
    }

    static void silver(boolean big){
        int[] seams=big?new int[]{24,45,68,80,113}:new int[]{16,24,48,81,114};
        for(int y=0;y<80;y++)for(int x=big?5:8;x<(big?125:120);x++){
            int j=y%20;
            int shade=j<5?5:j<10?-6:j<16?-9:9;
            int color=big?0xa4b3b7:0xafbdbf;
            if(x<(big?21:15))shade+=16;
            if(x>=(big?116:99))shade-=14;
            if(big && x>=69 && x<80)shade-=8;
            for(int seam:seams){
                if(x==seam)shade-=20;
                if(x==seam+1)shade+=10;
                if(x==seam-1 && (j==2 || j==7))shade-=17;
            }
            if(j==6 && (big?x>=52 && x<63:x>=58 && x<69) && x%2==0)shade-=14;
            if((big?x>=31 && x<=33:x>=19 && x<=21) && j>=4 && j<6)color=0x9e514b;
            pixel(x,y,color,shade);
        }
    }

    static void layout(String name){
        dots.clear();
        if(name.equals("storm_shadow"))graphite();
        else silver(name.equals("r27"));
    }

    static void bake(Path path,int u,int v,int scale)throws Exception{
        BufferedImage atlas=path.endsWith("storm_shadow.png")?
            new BufferedImage(256,256,BufferedImage.TYPE_INT_RGB):ImageIO.read(path.toFile());
        for(Patch p:dots)for(int i=0;i<scale;i++)for(int j=0;j<scale;j++)
            atlas.setRGB((u+p.x)*scale+i,(v+p.y)*scale+j,p.color);
        ImageIO.write(atlas,"png",path.toFile());
    }

    public static void main(String[] args)throws Exception{
        for(String name:List.of("r27","r73","storm_shadow")){
            Path skin=folder.resolve("projectile/"+name+".png");
            layout(name);
            bake(skin,0,0,1);
            for(String plane:List.of("mig_29","mig_29_ua","su_33","su_24m","su_24m_ua")){
                Path path=folder.resolve("vehicle/"+plane+".png");
                int scale=plane.endsWith("_ua")?2:1;
                boolean su24=plane.startsWith("su_24m");
                if(name.equals("r27"))bake(path,su24?896:0,su24?512:640,scale);
                if(name.equals("r73")&&plane.equals("su_33"))bake(path,0,768,1);
                if(name.equals("storm_shadow")&&su24)bake(path,0,640,scale);
            }
        }
    }
}
