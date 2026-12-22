import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import javax.imageio.ImageIO;

/** Compile exterior detail against the final UV layout. No resampling or new livery. */
class FleetAtlas {
    static final Path ROOT = Path.of("resources/assets/flightblocks");
    final String model;
    final BufferedImage skin, mask;
    final int size;

    FleetAtlas(String model, String revision) throws Exception {
        this.model = model;
        Path path = ROOT.resolve("textures/bedrock/vehicle/" + model + ".png");
        Process git = new ProcessBuilder("git","show", revision+":NeoForge/Standalone/"+path)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try (var stream = git.getInputStream()) {
            skin = ImageIO.read(stream);
        }
        if (git.waitFor()!=0 || skin==null) throw new IllegalStateException(path.toString());
        size = skin.getWidth();
        if (size!=1028 || size!=skin.getHeight()) throw new IllegalStateException(model);
        mask = new BufferedImage(size,size,BufferedImage.TYPE_BYTE_GRAY);
        markExterior();
        if (model.equals("su_30") || model.equals("su_33")) nose();
        compile(path);
    }

    void markExterior() throws Exception {
        Graphics2D g = mask.createGraphics();
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(1.6f));
        try (var in = new DataInputStream(new GZIPInputStream(
                Files.newInputStream(ROOT.resolve("aircraft/"+model+".mesh"))))) {
            for (int parts=in.readInt(); parts>0; parts--) {
                String name = in.readUTF();
                in.readUTF();
                in.skipNBytes(12);
                int material = in.readInt(), count = in.readInt();
                if (material!=0 || !name.matches("airframe|duct_.*|leading_edge_.*|pilot_(shell_body|spine|collar|decor_.*|wing_.*|rim_.*|intake_.*|fin_.*|fairing_.*)|move_fb_(wheel|aft_wheel|lenses|tail|flex|sweep|midwing|break|ailbreak|ail|fold|flap|tip|rudder|brake)_.*")) {
                    in.skipNBytes(36L*count);
                    continue;
                }
                for (int i=0; i<count; i+=4) {
                    var path = new Path2D.Float();
                    for (int j=0;j<4;j++) {
                        in.skipNBytes(12);
                        float u = in.readFloat()*size, v = in.readFloat()*size;
                        in.skipNBytes(16);
                        if (j==0) path.moveTo(u,v);
                        else path.lineTo(u,v);
                    }
                    path.closePath();
                    g.fill(path);
                    g.draw(path);
                }
            }
        } finally { g.dispose(); }
    }

    void nose() {
        // Reserved UV space for the two radomes. Preserve the white finish,
        // with a metal probe, section joints and a narrow base gasket.
        for (int y=526;y<615;y++) for (int x=146;x<408;x++) {
            if ((skin.getRGB(x,y)>>>24)!=0) throw new IllegalStateException("occupied radome patch");
            int tone = x<210 ? 193 : 229+(570-y)/8;
            if (x==211 || x==262 || x==319) tone-=12;
            if (x==212 || x==263 || x==320) tone+=6;
            if (x>=392) tone=143;
            skin.setRGB(x,y,0xff000003 + 0x010101*tone);
        }
    }

    // Fill only the missing border texels of a mapped face. Never grow
    // colours through an empty region or into the Su-33 star overlays.
    int border(int x, int y) {
        for (int radius=1;radius<=3;radius++) {
            int best=0,dist=Integer.MAX_VALUE;
            for (int j=-radius;j<=radius;j++) for (int i=-radius;i<=radius;i++) {
                if (x+i<0 || x+i>=size || y+j<0 || y+j>=size || i*i+j*j>=dist) continue;
                int c=skin.getRGB(x+i,y+j);
                if ((c>>>24)==255) {
                    best=c;
                    dist=i*i+j*j;
                }
            }
            if (best!=0) return best;
        }
        return 0;
    }

    static int light(int c) {
        return ((c>>16&255)+2*(c>>8&255)+(c&255))/4;
    }

    int relief(int x,int y,int c) {
        // Lift the lip and recess of long, existing painted seams. Require
        // continuity over three pixels to avoid sharpening single-pixel noise.
        int r=c>>16&255, g=c>>8&255, b=c&255, value=light(c);
        if (r>g+12 || g>b+12 || b-r>96 || value<22 || value>248 || Math.min(x,y)<2
                || Math.max(x,y)>=size-2) return c;
        int shift=0;
        for (int axis=0;axis<2;axis++) {
            int dx=axis, dy=1-axis;
            int local=0, sign=0;
            for (int j=-1;j<=1;j++) {
                int u=x+j*dy, v=y+j*dx;
                int a=skin.getRGB(u-dx,v-dy), m=skin.getRGB(u,v), z=skin.getRGB(u+dx,v+dy);
                int diff=2*light(m)-light(a)-light(z);
                if (((a&m&z)>>>24)!=255 || Math.abs(diff)>44 || Math.abs(diff)<3
                        || (sign!=0 && sign*diff<0)) { local=0; break; }
                sign=Integer.signum(diff);
                local+=diff;
            }
            if (Math.abs(local)>Math.abs(shift)) shift=local;
        }
        int delta=Math.clamp(shift/9,-6,5);
        delta=Math.clamp(delta,-Math.min(r,Math.min(g,b)),255-Math.max(r,Math.max(g,b)));
        return c+0x010101*delta;
    }

    void compile(Path path) throws Exception {
        int sealed=0, detailed=0;
        BufferedImage out = new BufferedImage(size,size,BufferedImage.TYPE_INT_ARGB);
        for (int y=0;y<size;y++) for (int x=0;x<size;x++) {
            int c=skin.getRGB(x,y), next=c;
            boolean decal=model.equals("su_33") && x>=935 && x<=984 && y>=436 && y<=467;
            if (!decal && mask.getRaster().getSample(x,y,0)>0) {
                if ((c>>>24)<26) {
                    int paint=border(x,y);
                    if (paint!=0) { next=paint; sealed++; }
                } else if ((c>>>24)==255) {
                    next=relief(x,y,c);
                    if (next!=c) detailed++;
                }
            }
            out.setRGB(x,y,next);
        }
        if (detailed==0) throw new IllegalStateException(model);
        ImageIO.write(out,"PNG",path.toFile());
        System.out.printf("%s: %d edge pixels, %d seam pixels%n",model,sealed,detailed);
    }

    public static void main(String[] args) throws Exception {
        for (int i=1;i<args.length;i++) new FleetAtlas(args[i],args[0]);
    }
}
