package flightblocks;

import java.io.*;
import java.nio.file.*;
import java.util.zip.GZIPInputStream;

/** Every missile must fall into pieces without losing or inventing any of its skin. */
final class WreckCheck {
    private static double area(float[] v){
        double sum=0;
        for(int i=0;i<v.length;i+=36)for(int t=0;t<2;t++){
            int a=i,b=i+9*(t+1),c=i+9*(t+2);
            double ux=v[b]-v[a],uy=v[b+1]-v[a+1],uz=v[b+2]-v[a+2],wx=v[c]-v[a],wy=v[c+1]-v[a+1],wz=v[c+2]-v[a+2];
            sum+=Math.sqrt(Math.pow(uy*wz-uz*wy,2)+Math.pow(uz*wx-ux*wz,2)+Math.pow(ux*wy-uy*wx,2))/2;
        }
        return sum;
    }
    static void run() throws IOException{
        for(var w:Weapon.values()){
            if(w==Weapon.KAB500)continue;
            Path file=Path.of("resources/assets/flightblocks/aircraft/"+w.id+".mesh");
            String[] names;float[][] pivots,meshes;
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))){
                int n=in.readInt();names=new String[n];pivots=new float[n][3];meshes=new float[n][];
                for(int i=0;i<n;i++){
                    names[i]=in.readUTF();in.readUTF();
                    for(int k=0;k<3;k++)pivots[i][k]=in.readFloat();
                    in.readInt();meshes[i]=new float[in.readInt()*9];
                    for(int k=0;k<meshes[i].length;k++)meshes[i][k]=in.readFloat();
                }
            }
            var wreck=new MissileWreck(names,pivots,meshes,MissileVisual.height(w),MissileVisual.swing(w,900));
            double whole=0,parts=0;int pieces=0;
            for(int i=0;i<names.length;i++)if(!names[i].equals("carrier_rack")){whole+=area(meshes[i]);for(var v:wreck.vertices[i])parts+=area(v);}
            for(int k=0;k<MissileWreck.PIECES;k++)if(wreck.middle[k]!=null)pieces++;
            assert Math.abs(parts/whole-1)<.002:w+" skin "+whole+" "+parts;
            assert pieces>=5:w+" pieces "+pieces;
            for(int k=1;k<MissileWreck.LENGTHS;k++)assert wreck.middle[k]!=null&&wreck.middle[k-1]!=null&&wreck.middle[k].z>wreck.middle[k-1].z:w+" order "+k;
            System.out.printf("wreck %s pieces %d%n",w.id,pieces);
        }
    }
}
