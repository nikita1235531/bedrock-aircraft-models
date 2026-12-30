package flightblocks;

import java.util.*;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Cuts the mesh of a round into what is left after a hit: five lengths of the body, counted from the nose, and one whole
 * fin of either side. Small parts stay on the length they are mounted on.
 */
final class MissileWreck {
    static final int LENGTHS=5,PIECES=LENGTHS+2;
    private static final int S=9,Q=4*S;
    /** Vertices by piece for every part of the model, in the order of the model. */
    final float[][][] vertices;
    /** Middle of every piece in the frame of the round, null where the round has none. */
    final Vec3[] middle=new Vec3[PIECES];

    /** Connected surface: a tube, a fin, a hook. */
    private static final class Shell{
        final List<Integer> quads=new ArrayList<>();
        final float[] min={9e9f,9e9f,9e9f},max={-9e9f,-9e9f,-9e9f};
        int part;
        float mid(int a){return (min[a]+max[a])/2;}
        float span(int a){return max[a]-min[a];}
    }
    /** names, x of the pivots and vertices of the parts; swing is the angle of an opened wing panel. */
    MissileWreck(String[] names,float[][] pivots,float[][] meshes,float height,float swing){
        var out=new FloatList[meshes.length][PIECES];
        for(var row:out)for(int i=0;i<PIECES;i++)row[i]=new FloatList();
        var shells=new ArrayList<Shell>();
        float nose=9e9f,tail=-9e9f,reach=0;
        boolean panels=false;
        for(int p=0;p<meshes.length;p++){
            if(names[p].equals("carrier_rack"))continue;
            float[] v=meshes[p];
            for(int i=0;i<v.length;i+=S){nose=Math.min(nose,v[i+2]);tail=Math.max(tail,v[i+2]);reach=Math.max(reach,(float)Math.hypot(v[i],v[i+1]-height));}
            if(names[p].startsWith("move_panel_")){
                panels=true;
                out[p][pivots[p][0]<0?LENGTHS:LENGTHS+1].add(v,0,v.length);
            }else shells(p,v,shells);
        }
        float length=tail-nose;
        Shell[] fins=new Shell[2];
        if(!panels)for(var s:shells){
            float far=(float)Math.hypot(Math.max(-s.min[0],s.max[0]),Math.max(height-s.min[1],s.max[1]-height));
            if(Math.abs(s.mid(0))<.02f||s.min[0]*s.max[0]<0||s.span(2)>length*.6f||far<reach*.6f)continue;
            int side=s.mid(0)<0?0:1;
            if(fins[side]==null||area(s)>area(fins[side]))fins[side]=s;
        }
        for(var s:shells){
            float[] v=meshes[s.part];
            int fin=s==fins[0]?LENGTHS:s==fins[1]?LENGTHS+1:-1;
            boolean cut=fin<0&&s.span(2)>length/LENGTHS*1.2f;
            int whole=fin>=0?fin:Mth.clamp((int)((s.mid(2)-nose)/length*LENGTHS),0,LENGTHS-1);
            for(int q:s.quads)
                if(cut)for(int k=0;k<LENGTHS;k++)slice(v,q,k==0?-9e9f:nose+length*k/LENGTHS,k==LENGTHS-1?9e9f:nose+length*(k+1)/LENGTHS,out[s.part][k]);
                else out[s.part][whole].add(v,q,Q);
        }
        vertices=new float[meshes.length][PIECES][];
        for(int k=0;k<PIECES;k++){
            double x=0,y=0,z=0;int n=0;
            for(int p=0;p<meshes.length;p++){
                float[] v=vertices[p][k]=out[p][k].array();
                boolean panel=names[p].startsWith("move_panel_");
                double a=panel?-(names[p].endsWith("-1")?-1:1)*swing:0,c=Math.cos(a),s=Math.sin(a);
                for(int i=0;i<v.length;i+=S){
                    double dx=v[i]-pivots[p][0],dz=v[i+2]-pivots[p][2];
                    x+=pivots[p][0]+dx*c+dz*s;y+=v[i+1];z+=pivots[p][2]-dx*s+dz*c;n++;
                }
            }
            if(n>0)middle[k]=new Vec3(x/n,y/n,z/n);
        }
    }
    private static float area(Shell s){return s.span(2)*(float)Math.hypot(s.span(0),s.span(1));}

    private static void shells(int part,float[] v,List<Shell> all){
        int n=v.length/Q;
        int[] root=new int[n];
        var corner=new HashMap<Long,Integer>();
        for(int q=0;q<n;q++){
            root[q]=q;
            for(int i=q*Q;i<(q+1)*Q;i+=S){
                long key=(Math.round(v[i]*1000)+50000L)*10000000000L+(Math.round(v[i+1]*1000)+50000L)*100000L+Math.round(v[i+2]*1000)+50000L;
                Integer other=corner.putIfAbsent(key,q);
                if(other!=null)root[find(root,q)]=find(root,other);
            }
        }
        var map=new HashMap<Integer,Shell>();
        for(int q=0;q<n;q++){
            var s=map.computeIfAbsent(find(root,q),k->{var fresh=new Shell();fresh.part=part;all.add(fresh);return fresh;});
            s.quads.add(q*Q);
            for(int i=q*Q;i<(q+1)*Q;i+=S)for(int a=0;a<3;a++){s.min[a]=Math.min(s.min[a],v[i+a]);s.max[a]=Math.max(s.max[a],v[i+a]);}
        }
    }
    private static int find(int[] root,int i){while(root[i]!=i)i=root[i]=root[root[i]];return i;}

    /** The part of a quad between two planes across the body, as quads again. */
    private static void slice(float[] v,int at,float from,float to,FloatList out){
        float low=9e9f,high=-9e9f;
        for(int i=at;i<at+Q;i+=S){low=Math.min(low,v[i+2]);high=Math.max(high,v[i+2]);}
        if(high<=from||low>=to){
            // A flat face that lies in the plane itself belongs to the length behind it.
            if(low==high&&low==from)out.add(v,at,Q);
            return;
        }
        if(low>=from&&high<=to){out.add(v,at,Q);return;}
        List<float[]> shape=new ArrayList<>();
        for(int i=0;i<4;i++)shape.add(Arrays.copyOfRange(v,at+i*S,at+(i+1)*S));
        shape=clip(clip(shape,from,1),to,-1);
        for(int i=1;i+1<shape.size();i+=2){
            out.add(shape.get(0),0,S);out.add(shape.get(i),0,S);out.add(shape.get(i+1),0,S);
            out.add(shape.get(Math.min(i+2,shape.size()-1)),0,S);
        }
    }
    private static List<float[]> clip(List<float[]> shape,float plane,int keep){
        var out=new ArrayList<float[]>();
        for(int i=0;i<shape.size();i++){
            float[] a=shape.get(i),b=shape.get((i+1)%shape.size());
            float da=(a[2]-plane)*keep,db=(b[2]-plane)*keep;
            if(da>=0)out.add(a);
            if(da>0&&db<0||da<0&&db>0){
                float t=da/(da-db);
                float[] c=a.clone();
                for(int k=0;k<8;k++)c[k]=a[k]+(b[k]-a[k])*t;
                out.add(c);
            }
        }
        return out;
    }
    private static final class FloatList{
        private float[] data=new float[256];private int size;
        void add(float[] v,int from,int n){
            if(size+n>data.length)data=Arrays.copyOf(data,Math.max(size+n,data.length*2));
            System.arraycopy(v,from,data,size,n);size+=n;
        }
        float[] array(){return Arrays.copyOf(data,size);}
    }
}
