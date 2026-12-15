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
            if(u==28 || u==43)shade-=12;
            if(u==29 || u==44)shade+=6;
            if((u==27 || u==42) && (v==3 || v==10))shade-=16;
            if((v==2 || v==12) && u%6==3 && u>=15)shade-=12;
            if(u>=33 && u<=38 && v>=3 && v<=5)shade+=v==5?-9:6;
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
            if(u==46 || u==71)shade-=12;
            if(u==47 || u==72)shade+=6;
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
        details(body);
    }

    static void details(int body){
        // Narrow mirrored UV strip on the curved front.
        for(int x=2;x<=12;x++)for(int y=19;y<=92;y++){
            int edge=Math.abs(x-7);
            int shade=edge<=2?10:edge==3?4:edge==4?-3:-9;
            if(y==40 || y==41 || y==76)shade-=17;
            if(y==42 || y==77)shade+=8;
            if((y==38 || y==74) && (edge==2 || edge==4))shade-=18;
            if(y>=56 && y<=62 && edge==4)shade+=10;
            if(y>=57 && y<=60 && edge==5)shade+=5;
            pixel(x,y,body,shade);
        }
        // The aft mesh reuses short strips. Keep shading continuous across repeats.
        int[][] sides={{240,51,248,63,4,14},{240,65,252,76,4,13},
            {198,94,200,94,2,12},{232,94,92,96,2,11},{98,96,100,96,2,10},
            {130,96,132,96,2,9},{241,103,243,103,2,8},{117,106,119,106,2,7},
            {88,108,90,108,2,6},{92,113,113,113,2,5}};
        for(int n=0;n<sides.length;n++){
            int[] r=sides[n];
            int w=r[4],h=r[5];
            for(int i=0;i<w;i++)for(int j=0;j<h;j++){
                int shade=j==0?15:j<h/2?4:j==h-1?-14:-8;
                if(n==1 || n==5 || n==9)shade-=15;
                if(n==2 || n==6)shade+=5;
                if(i==1 && (j==2 || j==h-3) && (n==0 || n==3 || n==7))shade-=18;
                pixel(r[0]+w-1-i,r[1]+j,body,shade);
                pixel(r[2]+i,r[3]+j,body,shade);
            }
        }
        // Paired upper and lower strips, plus the small tail fins.
        int[][] roof={{87,119,17,3},{121,119,16,3},{153,119,15,3},
            {36,127,15,1},{98,127,14,1},{154,127,13,1},{206,127,12,1},
            {0,128,11,1},{44,128,10,1},{84,128,9,1},{120,128,8,1},
            {152,128,7,1},{180,128,6,1}};
        for(int[] r:roof)for(int x=0;x<r[2];x++)for(int y=0;y<r[3];y++){
            int shade=x==0 || x==r[2]-1?16:9;
            if(r[2]==15 || r[2]==9 || r[2]==6)shade-=14;
            pixel(r[0]+x,r[1]+y,body,shade);
            pixel(r[0]+r[2]+x,r[1]+y,body,shade-19);
        }
        for(int x=95;x<=111;x++)for(int y=107;y<=112;y++){
            int shade=y==107?17:y==112?-16:0;
            if(x==98 || x==108)shade-=15;
            if(x==99 || x==109)shade+=7;
            pixel(x,y,body,shade);
        }
        // Dark inset on the end face, with a light bevel.
        for(int[] r:new int[][]{{102,114,8,5},{228,105,6,8},{132,114,6,5}})
            for(int i=0;i<r[2];i++)for(int j=0;j<r[3];j++){
                boolean rim=r[0]!=132 || i==0 || j==0 || i==r[2]-1 || j==r[3]-1;
                pixel(r[0]+i,r[1]+j,rim?0x535f68:0x20262d,j==0?13:0);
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
