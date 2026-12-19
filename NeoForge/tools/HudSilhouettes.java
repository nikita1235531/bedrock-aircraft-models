import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

// Run from NeoForge with java tools/HudSilhouettes.java
class HudSilhouettes {
    static Path2D profile(double... points) {
        var path = new Path2D.Double();
        path.moveTo(points[0],points[1]);
        for (int i=2;i<points.length;i+=2) path.lineTo(points[i],points[i+1]);
        for (int i=points.length-2;i>=0;i-=2) path.lineTo(points[i],55-points[i+1]);
        path.closePath();
        return path;
    }
    static void render(String id, String label, int width, Shape shape) throws Exception {
        int scale=8;
        var canvas=new BufferedImage(300*scale,64*scale,BufferedImage.TYPE_BYTE_GRAY);
        var g=canvas.createGraphics();
        g.scale(scale,scale);
        g.setColor(Color.WHITE);
        g.fill(shape);
        g.setStroke(new BasicStroke(1.05f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(shape);
        var font=new Font("DejaVu Sans",Font.BOLD,14);
        var text=font.createGlyphVector(g.getFontRenderContext(),label).getOutline();
        var box=text.getBounds2D();
        g.translate(175-width,49);
        g.scale(width/box.getWidth(),10/box.getHeight());
        g.translate(-box.getX(),-box.getY());
        g.fill(text);
        g.dispose();
        var img=new BufferedImage(300,64,BufferedImage.TYPE_INT_ARGB);
        var raster=canvas.getRaster();
        for(int y=0;y<64;y++) for(int x=0;x<300;x++) {
            double sum=0;
            for(int j=-4;j<scale+4;j++) for(int i=-4;i<scale+4;i++) {
                int u=x*scale+i,v=y*scale+j;
                if(u<0 || v<0 || u>=canvas.getWidth() || v>=canvas.getHeight()) continue;
                sum+=raster.getSample(u,v,0)*Math.min(i+5,12-i)*Math.min(j+5,12-j);
            }
            int alpha=(int)Math.round(sum/(72*72));
            img.setRGB(x,y,alpha<<24|0xffffff);
        }
        ImageIO.write(img,"png",new File("resources/assets/flightblocks/textures/overlay/"+id+".png"));
    }
    public static void main(String[] args) throws Exception {
        render("r60","R-60",33,profile(43,26,47,24.5,65,23,72,21,81,12,86,12,88,22,121,22,143,12,163,11,166,22,170,23));
        render("r77","R-77",33,profile(43,27,51,24,66,22,91,22,110,16,146,16,149,22,155,22,155,11,168,11,168,22,172,23));
        var s=new Path2D.Double();
        // Trace the original 0.5.19 side profile at its HUD size.
        s.moveTo(30.5,26);
        s.quadTo(40,17,56,15.5);
        s.lineTo(88,15.5);s.lineTo(92,12.5);s.lineTo(113,12.5);
        s.lineTo(115,14.5);s.lineTo(168,15.5);
        s.lineTo(170.5,8.5);s.lineTo(173.5,8.5);s.lineTo(172.5,17.5);
        s.lineTo(179,17.5);s.lineTo(183.5,20);s.lineTo(183.5,27.5);
        s.lineTo(173,30);s.lineTo(173.5,38.5);s.lineTo(170.5,38.5);
        s.lineTo(168,31);s.quadTo(152,39.5,143,42.5);
        s.lineTo(105.5,42.5);s.lineTo(104,35.5);s.lineTo(53,35.5);
        s.quadTo(40,33.5,30.5,28);s.closePath();
        render("storm_shadow","STORM SHADOW",108,s);
    }
}
