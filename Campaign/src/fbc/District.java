package fbc;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import static fbc.Region.*;

// Build surfaces before superstructures so the column pass never cuts through a roof.
final class District {
    static final int HALF=80, SIDE=HALF*2+1;
    static final int STEPS=4*SIDE;
    static final Block PAVING=Blocks.LIGHT_GRAY_CONCRETE, GLASS=Blocks.GRAY_STAINED_GLASS;
    static int hash(int x,int z){
        int n=(x*1327217885)^(z*16777619);
        n=(n^(n>>>16))*0x45d9f3b;
        return (n^(n>>>16))&0x7fffffff;
    }
    static void stripe(ServerLevel w,int n){
        if(n<2*SIDE){
            int x=n%SIDE-HALF, cz=n<SIDE?Terrain.MINE:Terrain.CITY;
            for(int z=-HALF;z<=HALF;z++){
                int a=Math.abs(x), b=Math.abs(z);
                boolean vertical=a<=5||Math.abs(a-54)<=4;
                boolean horizontal=b<=5||Math.abs(b-48)<=4;
                boolean dash=vertical?(a==0||a==54)&&Math.abs(z%12)<5:
                    (b==0||b==48)&&Math.abs(x%12)<5;
                boolean crossing=(a==8||a==9||b==8||b==9)&&(x+z)%2==0;
                Block tile=vertical||horizontal?
                    (crossing||dash&&!(vertical&&horizontal)?Blocks.WHITE_CONCRETE:
                    hash(x,z)%12==0?Blocks.SMOOTH_BASALT:Blocks.GRAY_CONCRETE):
                    a>61||b>56?Blocks.GRASS_BLOCK:
                    a<9||b<9||a>47||b>41?PAVING:
                    hash(x/4,z/4)%4==0?Blocks.COARSE_DIRT:cz<0?Blocks.GRAVEL:Blocks.GRASS_BLOCK;
                column(w,x,cz+z,Y,tile);
            }
            return;
        }
        n-=2*SIDE;
        int x=n%SIDE-HALF, cz=n<SIDE?Terrain.MINE:Terrain.CITY;
        if(x%7==0)for(int z:new int[]{-73,-63,62,73}){
            int k=hash(x,z+cz);
            if(Math.abs(x)>8&&k%6!=0)pine(w,new BlockPos(x,Y+1,cz+z+k%5-2),9+k%9);
        }
        if(Math.abs(x)==69)for(int z=-55;z<=55;z+=8)if(Math.abs(z)>7)
            pine(w,new BlockPos(x,Y+1,cz+z),11+hash(x,z)%6);
        if(Math.abs(x)==29)for(int z:new int[]{-26,26}){
            var p=new BlockPos(x,Y+1,cz+z);
            if(cz>0)apartment(w,p,(x<0?0:2)+(z<0?0:1));
            else if(z<0)house(w,p,17,13,9,Blocks.GREEN_TERRACOTTA,4);
            else if(x<0)headframe(w,p);
            else for(int i:new int[]{-10,0,10})silo(w,p.east(i),4,14+i/5);
        }
        if(x==HALF)yard(w,cz);
    }
    static void pine(ServerLevel w,BlockPos p,int h){
        for(int y=0;y<h;y++)put(w,p.above(y),Blocks.SPRUCE_LOG);
        var leaf=Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        for(int y=3;y<=h+1;y++){
            int r=y>=h?0:Math.max(1,Math.min(3,1+(h-y)/4)-(y%3==1?1:0));
            for(int i=-r;i<=r;i++)for(int j=-r;j<=r;j++){
                if(i*i+j*j>(r==0?0:r*r+1)||i==0&&j==0&&y<h)continue;
                var q=p.offset(i,y,j);
                if(w.getBlockState(q).is(Blocks.AIR))w.setBlock(q,leaf,2);
            }
        }
    }
    static void apartment(ServerLevel w,BlockPos p,int id){
        int floors=new int[]{6,3,5,4}[id], top=floors*5;
        Block wall=new Block[]{Blocks.WHITE_CONCRETE,Blocks.BRICKS,PAVING,Blocks.SMOOTH_SANDSTONE}[id];
        for(int x=-16;x<=16;x++)for(int z=-11;z<=11;z++){
            int a=Math.abs(x),b=Math.abs(z);
            boolean front=b==11, edge=front||a==16;
            int run=x+12;
            boolean stair=z==-8&&run>=0&&run<5;
            for(int y=0;y<=top+1;y++){
                int row=y%5;
                // Stepped breach in one corner exposes floor plates.
                if(id==3&&x+z>26-y/2-hash(x,z)%3)continue;
                if(row==0){
                    if(stair&&y>0&&y<top)continue;
                    put(w,p.offset(x,y-1,z),y==top?Blocks.POLISHED_ANDESITE:edge?PAVING:Blocks.SMOOTH_STONE);
                }
                Block block=null;
                if(y>=top){
                    if(edge&&y==top)block=wall;
                    if(y==top&&a<=4&&b<=2)block=Blocks.GRAY_CONCRETE;
                    if(y==top+1&&a<=3&&z==0)block=Blocks.IRON_BARS;
                }else if(edge&&row<4){
                    int u=front?a:b;
                    if(front&&a<=1&&row<3&&(z>0||y<5))continue;
                    boolean window=row>=1&&row<=3&&u%5!=0&&u<(front?15:10);
                    block=window?GLASS:u%5==0?Blocks.WHITE_CONCRETE:wall;
                }else if(stair&&y<top-5&&row==run)block=Blocks.SPRUCE_PLANKS;
                else if(z==0&&a>3&&a%8!=0&&row<4)block=wall;
                else if(row==3&&x%9==0&&b==5)block=Blocks.SEA_LANTERN;
                if(block!=null)put(w,p.offset(x,y,z),block);
            }
        }
        for(int floor=0;floor<floors;floor++){
            for(int side:new int[]{-1,1}){
                var room=p.offset(-7,5*floor,side*6);
                put(w,room,Blocks.CRAFTING_TABLE);
                put(w,room.east(1),Blocks.BARREL);
                put(w,room.west(1),Blocks.FURNACE);
                put(w,room.east(4),Blocks.OAK_PLANKS);
                put(w,room.east(5),Blocks.SPRUCE_SLAB);
                put(w,room.east(12),Blocks.BOOKSHELF);
                put(w,room.east(12).above(),Blocks.BOOKSHELF);
                put(w,room.east(9),Blocks.GREEN_CARPET);
                put(w,room.east(10),Blocks.GREEN_CARPET);
            }
        }
        for(int floor=1;floor<floors;floor++)for(int x=-6;x<=6;x++)for(int z=12;z<=14;z++){
            put(w,p.offset(x,5*floor-1,z),PAVING);
            if(z==14||Math.abs(x)==6)put(w,p.offset(x,5*floor,z),Blocks.IRON_BARS);
        }
        for(int x=-4;x<=4;x++)for(int z=-14;z<=-12;z++)put(w,p.offset(x,3,z),Blocks.GREEN_TERRACOTTA);
        for(int x:new int[]{-4,4})for(int y=0;y<3;y++)put(w,p.offset(x,y,-14),Blocks.IRON_BARS);
    }
    static void silo(ServerLevel w,BlockPos p,int r,int h){
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            int d=x*x+z*z;
            if(d>r*r+1)continue;
            for(int y=0;y<=h;y++)if(y==h||d>(r-1)*(r-1)-1)
                put(w,p.offset(x,y,z),y==h||y<2?Blocks.POLISHED_ANDESITE:
                    y==h-3||y==h-4?Blocks.RED_TERRACOTTA:Blocks.WHITE_CONCRETE);
        }
        put(w,p.above(h+1),Blocks.IRON_BLOCK);
    }
    static void headframe(ServerLevel w,BlockPos p){
        for(int y=0;y<=30;y++)for(int i:new int[]{-1,1})for(int j:new int[]{-1,1}){
            put(w,p.offset(i*6,y,j*6),Blocks.POLISHED_DEEPSLATE);
            int k=Math.abs(y%12-6);
            put(w,p.offset(i*k,y,j*6),Blocks.YELLOW_TERRACOTTA);
            put(w,p.offset(i*6,y,j*k),Blocks.YELLOW_TERRACOTTA);
        }
        for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
            put(w,p.offset(x,26,z),Blocks.GRAY_CONCRETE);
            put(w,p.offset(x,31,z),Blocks.RED_TERRACOTTA);
            if(Math.abs(x)==6||Math.abs(z)==6)for(int y=27;y<31;y++)
                put(w,p.offset(x,y,z),y==27?PAVING:GLASS);
        }
        for(int y=0;y<26;y++)put(w,p.above(y),y<4?Blocks.IRON_BLOCK:Blocks.CHAIN);
    }
    static void yard(ServerLevel w,int cz){
        for(int side:new int[]{-1,1}){
            for(int z:new int[]{-40,-13,13,40}){
                int x=side*8;
                var p=new BlockPos(x,Y+1,cz+z);
                for(int y=0;y<6;y++)put(w,p.above(y),Blocks.IRON_BARS);
                for(int k=0;k<4;k++)put(w,p.offset(-side*k,6,0),Blocks.POLISHED_ANDESITE);
                put(w,p.offset(-side*3,5,0),Blocks.SEA_LANTERN);
                pine(w,new BlockPos(46*side,Y+1,cz+z),10+hash(x,z)%5);
            }
            for(int x=13;x<40;x++){
                if(x%11<3)continue;
                for(int y=1;y<=(x%7==0?1:2);y++)
                    put(w,new BlockPos(side*x,Y+y,cz+side*7),hash(x,y)%3==0?Blocks.CRACKED_STONE_BRICKS:Blocks.STONE_BRICKS);
            }
        }
        if(cz>0){
            for(int side:new int[]{-1,1}){
                for(int z:new int[]{-33,-21,21,33}){
                    var tree=new BlockPos(side*10,Y+1,cz+z);
                    pine(w,tree,11+hash(z,side)%6);
                    for(int i=-2;i<=2;i++)for(int j=-1;j<=1;j++){
                        if(i==0&&j==0)continue;
                        put(w,tree.offset(j,0,i),Math.abs(i)==2||j!=0?Blocks.STONE_BRICKS:Blocks.MOSS_BLOCK);
                    }
                }
                // Leave the central five lanes and a path to the flag open.
                for(int z:new int[]{-28,-9,10,27})for(int i=3;i<=7;i++){
                    if((z<0?-1:1)*side<0&&Math.abs(z)>15)continue;
                    var q=new BlockPos(side*i,Y+1,cz+z);
                    put(w,q,Blocks.SMOOTH_SANDSTONE);
                    if(i>=5)put(w,q.above(),Blocks.SANDSTONE);
                    if(i==7)put(w,q.offset(0,0,1),Blocks.BARREL);
                }
            }
            for(int x=30;x<=47;x++)for(int z=30;z<=42;z++){
                int k=hash(x,z);
                if(k%3==0)put(w,new BlockPos(x,Y+1,cz+z),k%2==0?Blocks.COBBLESTONE:Blocks.CRACKED_STONE_BRICKS);
            }
        }else for(int x=-45;x<=45;x++)for(int z:new int[]{-19,-16})
            put(w,new BlockPos(x,Y+14,cz+z),Blocks.YELLOW_TERRACOTTA);
    }
}
