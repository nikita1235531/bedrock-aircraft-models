package fbc;

import static java.lang.Math.*;

/** Each lot is evaluated independently in world space, including across chunk seams. */
final class Hamlet {
    static final int NORTH=1280, SOUTH=3800, HALF=90;
    static final int[][] SITES={{-6200,NORTH},{-3120,NORTH},{980,NORTH},{5290,NORTH},
        {-5600,SOUTH},{-1950,SOUTH},{1790,SOUTH},{6470,SOUTH},
        {-2340,Terrain.MINE},{3200,Terrain.MINE},{-3290,Terrain.CITY},{3640,Terrain.CITY}};
    static int distance(int x,int z){
        int d=256;
        for(int[] s:SITES)if(abs(z-s[1])<320)d=min(d,max(abs(x-s[0])-HALF,abs(z-s[1])-58));
        return d;
    }
    interface Writer { void put(int y,Part part); }
    enum Part {
        LAWN,PATH,FENCE,LOG,LEAVES,FARM,WHEAT,HAY,PLANKS,WHITE,BRICK,BEIGE,GLASS,GREEN_ROOF,
        RED_ROOF,GRAY_ROOF,CHIMNEY,BED_FOOT,BED_HEAD,DOOR_LOW_N,DOOR_HIGH_N,DOOR_LOW_S,DOOR_HIGH_S,
        TABLE,SEAT_E,SEAT_W,STOVE,BARREL,BOOKS,WORKBENCH,LAMP,CARPET,SHELF,STONE,FENCE_NS
    }
    static void column(int x,int z,Writer out){
        for(int[] site:SITES){
            int u=x-site[0],v=z-site[1];
            if(u< -HALF||u>=HALF||abs(v)<8||abs(v)>58)continue;
            int lot=(u+HALF)/30, variant=Terrain.hash(site[0]+lot,v<0?-1:1)%3;
            int a=u+HALF-lot*30-15, b=abs(v)-24-variant*2;
            plot(a,b,abs(v),v<0,variant,out);
            return;
        }
    }
    static void plot(int x,int z,int depth,boolean north,int style,Writer out){
        int a=abs(x),b=abs(z),width=6+style;
        out.put(0,a<=1&&z<0?Part.PATH:Part.LAWN);
        if(depth==10&&a>2||depth==57)out.put(1,Part.FENCE);
        else if((x==-15||x==14)&&depth>10&&depth<57)out.put(1,Part.FENCE_NS);
        if(depth>=11&&depth<=17){
            int dx=x-(style==1?-10:10),dz=depth-14;
            if(dx==0&&dz==0)for(int y=1;y<=5;y++)out.put(y,Part.LOG);
            for(int y=5;y<=9;y++)if(dx*dx+dz*dz+(y-7)*(y-7)*2<=10)out.put(y,Part.LEAVES);
        }
        if(a>=3&&a<=6&&depth==12)out.put(1,Part.LEAVES);
        if(depth>37&&depth<54&&x>=-11&&x<=1){
            if(x%5!=0){out.put(0,Part.FARM);out.put(1,Part.WHEAT);}
            else out.put(0,Part.PATH);
        }
        if(depth>=36&&x>=3){
            int dx=x-8,dz=depth-(depth<46?40:51);
            if(dx==0&&dz==0)for(int y=1;y<=4;y++)out.put(y,Part.LOG);
            for(int y=4;y<=8;y++)if(dx*dx+dz*dz+(y-6)*(y-6)*2<=10)out.put(y,Part.LEAVES);
        }
        if(x>=-13&&x<=-11&&depth>=31&&depth<=33)out.put(1,Part.HAY);
        if(a>width+1||b>6)return;
        Part roof=style==0?Part.RED_ROOF:style==1?Part.GREEN_ROOF:Part.GRAY_ROOF;
        int top=9-b/2;
        out.put(top,roof);
        if(a>width||b>5){
            if(a<=2&&z==-6)out.put(4,roof);
            return;
        }
        out.put(0,Part.PLANKS);
        if(a==width||b==5){
            for(int h=1;h<top;h++){
                Part wall=style==0?Part.WHITE:style==1?Part.BEIGE:Part.BRICK;
                if(x==0&&z==-5&&h<=2)wall=north?(h==1?Part.DOOR_LOW_S:Part.DOOR_HIGH_S):
                    (h==1?Part.DOOR_LOW_N:Part.DOOR_HIGH_N);
                else if(a==width&&b==5)wall=Part.LOG;
                else if(h==1)wall=Part.STONE;
                else if(h>=2&&h<=3&&(a==width?b==2||b==3:a==3||a==4))wall=Part.GLASS;
                else if(h>=5)wall=Part.PLANKS;
                out.put(h,wall);
            }
            return;
        }
        out.put(5,Part.PLANKS);
        if(x==0&&z==0)out.put(4,Part.LAMP);
        if(x==-width+1&&z==3){
            out.put(1,Part.STOVE);
            for(int y=2;y<=11;y++)out.put(y,Part.CHIMNEY);
        }
        if(x==-width+1&&z==2)out.put(1,Part.WORKBENCH);
        if(x==-width+1&&z==1)out.put(1,Part.BARREL);
        if(x==width-2&&z==3)out.put(1,Part.BED_FOOT);
        if(x==width-1&&z==3)out.put(1,Part.BED_HEAD);
        if(x==width-1&&z==1){out.put(1,Part.BOOKS);out.put(2,Part.BOOKS);}
        if(x==width-1&&z==-2)out.put(2,Part.SHELF);
        if(x==-2&&z==-1)out.put(1,Part.TABLE);
        if(x==-3&&z==-1)out.put(1,Part.SEAT_E);
        if(x==-1&&z==-1)out.put(1,Part.SEAT_W);
        if(x>=1&&x<=3&&z>=-2&&z<=0)out.put(1,Part.CARPET);
    }
}
