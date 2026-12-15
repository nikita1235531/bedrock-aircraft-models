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

    // Keep the 256-unit UV grid and paint the physical texture at half resolution.
    static void graphite(){
        final int body=0x808d93, gold=0xd9b453, charcoal=0x292d32;
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int color=body;
            if(x==127 && y<17)color=y<8?charcoal:gold;
            if(y>=17 && y<25 && (x==125 || x==126))color=x==125?charcoal:gold;
            if((x>=108 && y==61)||(x>=118 && y==60))color=charcoal;
            if(x>=108 && y==62)color=gold;
            if(x>=46 && x<56 && y>=41 && y<48)color=charcoal;
            if(x>=88 && x<=110 && y==54)color=0x929fa4;
            if(x>=88 && x<=110 && y==56)color=0x738087;
            pixel(x,y,color,0);
        }
        for(int u=0;u<33;u++)for(int v=0;v<8;v++){
            int shade=0;
            if(u==6 || u==26)shade-=18;
            if(u==7 || u==27)shade+=5;
            if((u==5 || u==25) && (v==2 || v==5))shade-=14;
            if(u>=14 && u<=22 && v==6 && u%2==0)shade-=12;
            int color=body;
            if((u==2 && v==2) || (u==3 && v==5))color=0xc39e46;
            pixel(99-u,25+v,color,shade);
            pixel(54+u,33+v,color,shade);
        }
        for(int x=0;x<38;x++)for(int y=0;y<54;y++){
            boolean upper=x<10 || (x>=20 && x<29);
            int u=upper?y:53-y;
            int edge=x<20?x%10:(x-20)%9;
            int shade=0;
            if(edge==0 || edge==(x<20?9:8))shade+=4;
            if(u==10 || u==43)shade-=18;
            if(u==11 || u==44)shade+=6;
            if((u==9 || u==42) && (edge==1 || edge==7))shade-=14;
            pixel(x,y,body,shade);
        }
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
            new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB):ImageIO.read(path.toFile());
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
                if(name.equals("storm_shadow")&&su24)bake(path,0,320,scale*2);
            }
        }
    }
}
