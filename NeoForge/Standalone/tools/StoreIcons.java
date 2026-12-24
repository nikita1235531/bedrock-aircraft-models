import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;

/** Orthographic pixel icons from the shipped model and atlas, including transparent fins. */
class StoreIcons {
    record Vertex(double x,double y,double z,float u,float v,int tint,float light){}
    record Triangle(Vertex a,Vertex b,Vertex c,BufferedImage tex,boolean glass){}
    final List<Triangle> triangles=new ArrayList<>();
    double left=1e6,right=-1e6,top=1e6,bottom=-1e6;
    static BufferedImage texture(String path)throws IOException{
        return ImageIO.read(TextureBake.OUT.resolve(path+".png").toFile());
    }
    StoreIcons(String id,boolean plane,boolean item)throws IOException{
        var paint=texture("bedrock/"+(plane?"vehicle/":"projectile/")+id);
        var metal=texture("metal");
        var pylon=texture("pylon");
        var file=TextureBake.ROOT.resolve("aircraft/"+id.replace("_ua","")+".mesh");
        double turn=plane?.68:item?.56:0;
        try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(file)))){
            for(int n=in.readInt();n>0;n--){
                String name=in.readUTF();
                in.readUTF();in.skipNBytes(12);
                int mat=in.readInt(),count=in.readInt();
                if(mat==2||name.contains("breakcap")||name.startsWith("move_fb_scar")||
                   name.startsWith("move_boarding_")||name.equals("carrier_rack")){
                    in.skipNBytes(36L*count);
                    continue;
                }
                boolean rack=name.startsWith("move_fb_pylon_")||name.startsWith("move_fb_tip_rail_");
                var tex=rack?pylon:mat==3?metal:paint;
                for(int i=0;i<count;i+=4){
                    var q=new Vertex[4];
                    for(int j=0;j<4;j++){
                        double x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
                        float u=in.readFloat(),v=in.readFloat();
                        float nx=in.readFloat(),ny=in.readFloat(),nz=in.readFloat();
                        int tint=(int)in.readFloat();
                        double h=plane?.94*x-.34*y:-.97*y-.24*x;
                        double sx=z*Math.cos(turn)-h*Math.sin(turn);
                        double sy=h*Math.cos(turn)+z*Math.sin(turn);
                        double depth=plane?.34*x+.94*y:-.97*x+.24*y;
                        float light=Math.clamp(.84f+.27f*ny-.15f*nx-.12f*nz,.55f,1.1f);
                        q[j]=new Vertex(sx,sy,depth,u,v,tint,light);
                        left=Math.min(left,sx);right=Math.max(right,sx);
                        top=Math.min(top,sy);bottom=Math.max(bottom,sy);
                    }
                    triangles.add(new Triangle(q[0],q[1],q[2],tex,mat==1));
                    triangles.add(new Triangle(q[0],q[2],q[3],tex,mat==1));
                }
            }
        }
        // Deck.icon samples only [27,187) x [5,46). Leave a clear edge in that window.
        var out=new BufferedImage(item?64:300,64,BufferedImage.TYPE_INT_ARGB);
        double scale=Math.min((item?61:156)/(right-left),(item?61:39)/(bottom-top));
        double ox=(item?32:107)-scale*(left+right)*.5,oy=(item?32:25.5)-scale*(top+bottom)*.5;
        double[] depth=new double[out.getWidth()*64];
        Arrays.fill(depth,Double.NEGATIVE_INFINITY);
        for(Triangle t:triangles)draw(t,out,depth,ox,oy,scale);
        TextureBake.guard(out);
        TextureBake.save(out,(item?"item/":"overlay/")+id);
    }

    static void draw(Triangle t,BufferedImage out,double[] depth,double ox,double oy,double scale){
        var a=t.a;var b=t.b;var c=t.c;
        double x0=ox+a.x*scale,y0=oy+a.y*scale;
        double bx=(b.x-a.x)*scale,by=(b.y-a.y)*scale,cx=(c.x-a.x)*scale,cy=(c.y-a.y)*scale;
        double det=bx*cy-cx*by;
        if(Math.abs(det)<1e-8)return;
        int xMin=(int)(x0+Math.min(0,Math.min(bx,cx))),xMax=(int)(x0+Math.max(0,Math.max(bx,cx)));
        int yMin=(int)(y0+Math.min(0,Math.min(by,cy))),yMax=(int)(y0+Math.max(0,Math.max(by,cy)));
        for(int y=yMin;y<=yMax;y++)for(int x=xMin;x<=xMax;x++){
            double j=((x+.5-x0)*cy-(y+.5-y0)*cx)/det;
            double k=((y+.5-y0)*bx-(x+.5-x0)*by)/det;
            double i=1-j-k;
            if(Math.min(i,Math.min(j,k))< -1e-7)continue;
            double z=i*a.z+j*b.z+k*c.z;
            int pixel=y*out.getWidth()+x;
            if(z<=depth[pixel])continue;
            int w=t.tex.getWidth(),h=t.tex.getHeight();
            int u=Math.clamp((int)((i*a.u+j*b.u+k*c.u)*w),0,w-1);
            int v=Math.clamp((int)((i*a.v+j*b.v+k*c.v)*h),0,h-1);
            int sample=t.glass?0xff43627d:t.tex.getRGB(u,v);
            if((sample>>>24)<26)continue;
            int rgb=0xff000000;
            for(int channel=0;channel<24;channel+=8){
                int tint=t.glass?255:a.tint>>channel&255;
                rgb|=TextureBake.clip(Math.round((sample>>channel&255)*tint*a.light/255))<<channel;
            }
            out.setRGB(x,y,rgb);depth[pixel]=z;
        }
    }
    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        for(String id:TextureBake.PLANES)new StoreIcons(id,true,true);
        try(var files=Files.list(TextureBake.OUT.resolve("bedrock/projectile"))){
            for(var p:files.toList()){
                String id=p.getFileName().toString().replace(".png","");
                new StoreIcons(id,false,false);
                new StoreIcons(id,false,true);
            }
        }
    }
}
