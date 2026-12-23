package fbc;

import java.util.*;
import static fbc.Hamlet.Part.*;

public class TerrainTest {
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void village(int[] site){
        var tiles=new Hamlet.Part[180][117][12];
        int doors=0;
        for(int i=0;i<180;i++)for(int j=0;j<117;j++){
            int x=site[0]+i-90,z=site[1]+j-58;
            var l=Terrain.at(x,z);
            require(l.y()==96&&l.clear(),"uneven plot "+x+" "+z);
            var col=tiles[i][j];
            Hamlet.column(x,z,(y,p)->col[y]=p);
            if(col[1]==DOOR_LOW_N||col[1]==DOOR_LOW_S)doors++;
        }
        require(doors==12,"doors");
        for(int i=15;i<180;i+=30)for(int side:new int[]{-1,1}){
            int j=58+side*11;
            while(j>=0&&j<117&&tiles[i][j][1]==null)j+=side;
            require(j>0&&j<116&&tiles[i][j][1]==(side>0?DOOR_LOW_N:DOOR_LOW_S),"entrance");
            var found=EnumSet.noneOf(Hamlet.Part.class);
            var queue=new ArrayDeque<Integer>();
            var seen=new HashSet<Integer>();
            queue.add(i*128+j+side);
            while(!queue.isEmpty()){
                int v=queue.remove();
                if(!seen.add(v))continue;
                int a=v/128,b=v%128;
                var c=tiles[a][b];
                for(int h=1;h<=4;h++)if(c[h]!=null)found.add(c[h]);
                if(c[1]!=null&&c[1]!=CARPET||c[2]!=null)continue;
                require(c[0]==PLANKS,"open wall");
                for(int d:new int[]{1,-1,128,-128})queue.add(v+d);
            }
            require(found.containsAll(EnumSet.of(TABLE,SEAT_E,SEAT_W,STOVE,BARREL,WORKBENCH,BOOKS,BED_FOOT,BED_HEAD,LAMP,CARPET)),"unreachable furniture "+found);
        }
    }
    static void road(int x,int z){
        var l=Terrain.at(x,z);
        require(l.y()==96&&l.clear()&&(l.cover()==Terrain.ROAD||l.cover()==Terrain.STRIPE),
                "broken route "+x+" "+z);
    }
    static void banks(){
        require(Terrain.baseZ(0)+450<Terrain.FIRST&&Terrain.baseZ(1)-450>Terrain.LAST,"wrong banks");
        for(int t=0;t<2;t++){
            int bx=Terrain.baseX(t),bz=Terrain.baseZ(t);
            for(int z=-450;z<450;z++)for(int x=46;x<=82;x++){
                var l=Terrain.at(bx+x,bz+z);
                require(l.clear()&&l.y()==96&&l.cover()==Terrain.MEADOW&&!l.bridge(),"runway intersection "+t+" "+x+" "+z);
            }
            int shore=t==0?Hamlet.NORTH:Hamlet.SOUTH;
            int gate=bz+Terrain.gateZ(t),tip=t==0?Terrain.FIRST:Terrain.LAST;
            require(Math.abs(gate-shore)+Math.abs(bx+37)+Math.abs(shore-tip)==2296,"unbalanced gate route");
            for(int z=Math.min(bz,shore);z<=Math.max(bz,shore);z++)road(bx+37,z);
            for(int x=-Terrain.SPACING;x<=Terrain.SPACING;x++)road(x,shore);
        }
        System.out.println("PASS: opposite banks, both runways and access roads to all three crossings");
    }
    public static void main(String[] args){
        banks();
        for(int[] s:Hamlet.SITES)village(s);
        int height=0,peak=0;
        for(int z=0;z<=1035;z++){
            int h=Terrain.at(0,z).y();
            if(h>height){height=h;peak=z;}
        }
        require(height>180&&peak>150&&peak<900,"ridge");
        System.out.println("Ridge y="+height+" at z="+peak);
        for(int bx:new int[]{-4200,0,4200}){
            int river=0;
            for(int z=1000;z<=4500;z++)for(int x=bx-5;x<=bx+5;x++){
                if(bx==0&&z<1035)continue;
                var l=Terrain.at(x,z);
                if(!l.bridge()){require(l.y()==96&&l.clear(),"approach");continue;}
                if(x==bx&&l.y()<Terrain.WATER)river++;
                require(l.y()<=96,"buried span at "+x+" "+z+" y="+l.y());
                var col=new Crossing.Material[130];
                Crossing.column(z,l,(y,b)->col[y]=b);
                require(col[96]!=null,"missing deck");
                for(int y=97;y<108;y++)require(col[y]==null,"blocked span");
            }
            System.out.println("Crossing "+bx+" over "+river+" water columns");
            require(river>300,"missing river");
        }
        int[] counts=new int[12];
        for(int x=-8192;x<8192;x+=23)for(int z=-8192;z<8192;z+=23){
            var l=Terrain.at(x,z);counts[l.cover()]++;
            require(l.y()>0&&l.y()<=315,"height");
        }
        System.out.println("Cover samples "+Arrays.toString(counts));
        for(int c:counts)require(c>0,"missing cover");
        System.out.println("PASS: "+Hamlet.SITES.length*12+" houses, 3 crossings, ridge, 16K terrain");
    }
}
