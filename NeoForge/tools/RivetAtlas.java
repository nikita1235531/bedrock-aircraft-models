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
            if((u==11 || u==51) && (v==3 || v==10))shade-=9;
            if(u==28 || u==43)shade-=12;
            if(u==29 || u==44)shade+=6;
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
        lowerPanels(body);
    }

    static void lowerPanels(int body){
        for(int x=0;x<100;x++)for(int y=0;y<27;y++){
            int edge=Math.min(y,15-y);
            // Match the fuselage paint and keep the shading relative to that swatch.
            int shade=y<16?(edge==0?10:edge==1?-4:0):y<19?9:y<24?-8:-12;
            if(y==20 || y==25)shade+=6;
            if(x<4)shade=x==0?18:x==1?-14:4;
            if(x==14 || x==43 || x==58 || x==79)shade-=16;
            if(x==15 || x==44 || x==59 || x==80)shade+=5;
            if(edge>=3 && x>=22 && x<=37){
                boolean rim=edge==3 || x==22 || x==37;
                shade=rim?-14:edge==4 || x==23?6:-3;
            }
            if(y==21 && x>=27 && x<=34 && x%2==0)shade-=13;
            if(edge>=5 && edge<=6 && x>=64 && x<=71)shade=edge==5?-9:5;
            pixel(96+x,210+y,body,shade);
        }
        // A single mirrored pixel-art panel for the two side views.
        for(int x=0;x<100;x++)for(int y=0;y<16;y++){
            int shade=y==0?9:y>=14?-17:-8;
            if(x==79)shade=-32;
            if(x==80)shade=6;
            int color=body+shade*0x010101;
            int left=1+(14-y)/3;
            if(y>=1 && y<=14 && x>=left && x<=19){
                if(y==1 || x==left)color=0xc2cacc;
                else if(y==14 || x==19)color=0x323d46;
                else if(x<11)color=y<=3?0xa9b1b2:y>=11?0x424e59:0x69757c;
                else color=slat(18-x,14-y);
            }
            pixel(96+x,238+y,color,0);
        }
        for(int x=0;x<48;x++)for(int y=0;y<16;y++)
            pixel(202+x,229+y,slat(Math.min(x,47-x),y),0);
    }

    static int slat(int edge,int row){
        if(row>=14)return 0xbec8cb;
        if(row<2 || edge==0)return 0x202830;
        if(row%2==1)return 0x111921;
        return edge==1?0x414951:row<6?0x78838a:0x9ca6aa;
    }

    static void details(int body){
        // Narrow mirrored UV strip on the curved front.
        for(int x=2;x<=12;x++)for(int y=19;y<=92;y++){
            int edge=Math.abs(x-7);
            int shade=edge<=2?10:edge==3?4:edge==4?-3:-9;
            if(y==40 || y==41 || y==76)shade-=17;
            if(y==42 || y==77)shade+=8;
            if(y>=56 && y<=62 && edge==4)shade+=10;
            if(y>=57 && y<=60 && edge==5)shade+=5;
            pixel(x,y,body,shade);
        }
        // Aft UVs use the unused rows below the fairing. Keep seams aligned
        // through all eight strips, including the narrow bevels.
        for(int strip=0;strip<4;strip++)for(int x=0;x<76;x++){
            int height=strip==3?4:24;
            for(int y=0;y<height;y++){
                int edge=Math.min(y,height-1-y);
                int shade=switch(strip){
                    case 0 -> y<12?4:-8;
                    case 1 -> 9;
                    case 2 -> -12;
                    default -> 2;
                };
                if(strip!=3 && edge==0)shade+=7;
                if(strip==1 && edge<3)shade+=4;
                if(x==14 || x==27 || x==59 || x==70)shade-=16;
                if(x==15 || x==28 || x==60 || x==71)shade+=7;
                if(x>=72)shade-=13;
                if(strip==0 && x>=17 && x<=23 && y>=6 && y<=8)
                    shade+=y==8?-13:6;
                if(strip==0 && x>=62 && x<=67 && (y==9 || y==13))shade-=16;
                if(strip==1 && x>=37 && x<=51 && edge>=8)
                    shade+=edge==8 || x==37 || x==51?-10:3;
                pixel(x,168+strip*24+y,body,shade);
            }
        }
        // Pixel trim and recessed centre on the back of the model.
        for(int y=0;y<16;y++)for(int x=0;x<16;x++){
            int edge=Math.min(Math.min(x,15-x),Math.min(y,15-y));
            pixel(80+x,168+y,body,edge==0?9:edge==1?-8:-19);
            int color=edge==0?0x4a565f:edge==1?0x313a43:0x1c242c;
            pixel(100+x,168+y,color,y==1?9:y>=13?-6:0);
        }
        // Low-resolution stepped ring on a graphite tile, without antialiasing.
        String[] badge={"..####..",".#++++#.","#+....+#","#+....+#",
                        "#+....+#","#+....+#",".#++++#.","..####.."};
        for(int y=0;y<8;y++)for(int x=0;x<8;x++){
            char mark=badge[y].charAt(x);
            pixel(120+x,168+y,mark=='#'?0x29343e:mark=='+'?0x46525b:0x78868d,0);
        }
        // Closed outline for the raised top plate.
        for(int y=0;y<38;y++)for(int x=0;x<14;x++){
            boolean border=x==0 || x==13 || y==0 || y==37;
            pixel(144+x,168+y,border?0x58656e:body,border?0:x==1?10:0);
        }
        int[] chips={0x242931,0xe5bc55,0x818e95,0x121921,0x25303a,0x56646f,
                     0x9caab1,0x74828a,0x65727b,0x36434d};
        for(int i=0;i<chips.length;i++)pixel(160+i,168,chips[i],0);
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
        for(String name:args.length==0?List.of("r27","r73","storm_shadow"):List.of(args)){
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
