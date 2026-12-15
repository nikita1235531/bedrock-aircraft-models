import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Bake decorative pixel fasteners into game UV islands. Run from NeoForge after atlas generation. */
public class RivetAtlas {
    static final Path folder=Path.of("resources/assets/flightblocks/textures/bedrock");
    record Patch(int x,int y,int color){}
    static final List<Patch> dots=new ArrayList<>();

    static void dot(BufferedImage skin,int x,int y) {
        // Sample an untouched neighbour so repeated builds do not darken the heads.
        int rgb=skin.getRGB(x+1,y);
        for(int i=0;i<2;i++){
            int c=0xff000000;
            for(int shift=0;shift<=16;shift+=8){
                int channel=(rgb>>shift)&255;
                c|=Math.clamp(channel+(skin.getWidth()==256?(i==0?18:-33):(i==0?26:-49)),0,255)<<shift;
            }
            dots.add(new Patch(x,y+i,c));
        }
    }

    static void layout(String name,BufferedImage skin) {
        dots.clear();
        if(name.equals("storm_shadow")){
            // The broad panels run vertically in the atlas, the side strips horizontally.
            for(int x:new int[]{2,17,22,37,42,55,60,73})
                for(int y=7;y<106;y+=11)dot(skin,x,y);
            for(int x:new int[]{6,11,26,31,46,51,64,69})
                for(int y:new int[]{23,55,97})dot(skin,x,y);
            for(int row:new int[]{51,66}){
                int start=row==51?135:108;
                for(int x=start+3;x<start+64;x+=8)
                    for(int y:new int[]{row+2,row+12})dot(skin,x,y);
                for(int x:new int[]{start+3,start+59})
                    for(int y:new int[]{row+5,row+9})dot(skin,x,y);
            }
        }else{
            // Eight UV strips alternate broad faces and narrow bevels.
            boolean big=name.equals("r27");
            for(int j=0;j<80;j+=20){
                for(int x:big?new int[]{24,46,66,79,112}:new int[]{16,25,47,82,113}){
                    dot(skin,x,j+2);
                    dot(skin,x,j+7);
                    dot(skin,x,j+15);
                }
                for(int x:big?new int[]{39,53,60,86,101}:new int[]{31,39,55,70,91,104})
                    dot(skin,x,j+1);
            }
        }
    }

    static void bake(Path path,int u,int v,int scale)throws Exception{
        BufferedImage atlas=ImageIO.read(path.toFile());
        for(Patch p:dots)for(int i=0;i<scale;i++)for(int j=0;j<scale;j++)
            atlas.setRGB((u+p.x)*scale+i,(v+p.y)*scale+j,p.color);
        ImageIO.write(atlas,"png",path.toFile());
    }

    public static void main(String[] args)throws Exception{
        for(String name:List.of("r27","r73","storm_shadow")){
            Path skin=folder.resolve("projectile/"+name+".png");
            layout(name,ImageIO.read(skin.toFile()));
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
