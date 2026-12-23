package fbc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

final class Region {
    static final int Y=96, TOTAL=480+District.STEPS+1;
    static int center(int t){return Terrain.baseX(t);}
    static BlockPos at(int t,int x,int z){return new BlockPos(center(t)+x,Y+1,Terrain.baseZ(t)+z);}
    static BlockPos belt(int t,int i){return at(t,new int[]{-68,-36,4}[i],32);}
    static BlockPos pad(int t){return at(t,64,32);}
    static BlockPos depot(int t){return at(t,23,-31);}
    static Block color(int t){return t==0?Blocks.BLUE_CONCRETE:Blocks.ORANGE_CONCRETE;}
    static Block create(String name){
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("create",name)).orElseThrow();
    }
    static void put(ServerLevel w,BlockPos p,Block block){
        if(!w.getBlockState(p).is(block))w.setBlock(p,block.defaultBlockState(),2);
    }
    static void column(ServerLevel w,int x,int z,int h,Block surface){
        int ground=w.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
        var p=new BlockPos(x,h,z);
        for(int y=ground-1;y>h;y--)put(w,new BlockPos(x,y,z),Blocks.AIR);
        for(int y=Math.min(ground,h);y<h;y++)put(w,new BlockPos(x,y,z),y==h-1?Blocks.STONE:Blocks.ANDESITE);
        put(w,p,surface);
    }
    // One stripe per tick. The region is opt-in and intended only for a fresh test world.
    static boolean build(ServerLevel w,Campaign c){
        int n=c.build++;
        if(n<384){
            int a=n, t=a/192,x=a%192-96;
            for(int z=-59;z<76;z++)column(w,center(t)+x,Terrain.baseZ(t)+z,Y,paving(x,z));
            if(x==95)start(w,t);
        } else if(n<480){
            int x=n-384-48;
            for(int z=-48;z<48;z++){
                int r=Math.max(Math.abs(x),Math.abs(z));
                int h=Y-(r<40?2*(5-r/8):0);
                if(Math.abs(x)<=5)h=Y;
                column(w,x,z,h,Math.abs(x)<=5?Blocks.GRAY_CONCRETE:
                    ((x*23+z*13)&7)<2?Blocks.COAL_ORE:r%8==0?Blocks.POLISHED_ANDESITE:Blocks.STONE);
            }
        } else if(n<TOTAL-1){
            District.stripe(w,n-480);
        } else {
            for(var zone:c.zones){
                for(int y=1;y<=8;y++)put(w,new BlockPos(zone.x,Y+y,zone.z),Blocks.IRON_BARS);
                flag(w,zone);
            }
            for(int side:new int[]{-1,1}){
                for(int y=0;y<10;y++)put(w,new BlockPos(side*18,Y-5+y,0),Blocks.YELLOW_CONCRETE);
                for(int x=8;x<=18;x++)put(w,new BlockPos(side*x,Y+5,0),Blocks.YELLOW_CONCRETE);
                put(w,new BlockPos(side*8,Y+4,0),Blocks.CAULDRON);
            }
            Quarry.build(w);
            w.setDefaultSpawnPos(new BlockPos(0,Y+1,-28),0);
            return true;
        }
        return false;
    }
    static void flag(ServerLevel w,Campaign.Zone z){
        for(int i=1;i<=4;i++)for(int y=6;y<9;y++)
            put(w,new BlockPos(z.x+i,Y+y,z.z),z.owner<0?Blocks.WHITE_WOOL:color(z.owner));
    }
    static void start(ServerLevel w,int t){
        house(w,at(t,-20,-36),10,10,6,color(t),0);
        house(w,at(t,1,-36),8,10,5,Blocks.SPRUCE_PLANKS,1);
        house(w,at(t,23,-36),10,10,5,Blocks.CUT_COPPER,2);
        house(w,at(t,-48,-36),13,10,7,Blocks.POLISHED_ANDESITE,3);
        perimeter(w,t);
        put(w,depot(t),Blocks.BARREL);
        put(w,at(t,-20,-36),Blocks.CARTOGRAPHY_TABLE);
        put(w,at(t,-48,-36),Blocks.SMITHING_TABLE);
        put(w,at(t,-46,-36),Blocks.ANVIL);
        for(int i=-5;i<=5;i+=2){
            put(w,at(t,1+i,-41),Blocks.BARREL);
            put(w,at(t,1+i,-40),Blocks.SPRUCE_SLAB);
            put(w,at(t,23+i,-41),Blocks.BARREL);
        }
    }
    static Block paving(int x,int z){
        int d=(x+75)*(x+75)+(z+4)*(z+4);
        if(d<=144){
            boolean mark=d>=108&&d<=136||Math.abs(x+75)==3&&Math.abs(z+4)<6||z==-4&&Math.abs(x+75)<=3;
            return mark?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE;
        }
        if(Math.abs(x-64)<19)return Blocks.GRAY_CONCRETE;
        if(Math.abs(z+5)<5||Math.abs(x-37)<4||Math.abs(x+89)<4)
            return (z==-5||x==37||x==-89)&&Math.floorMod(x+z,10)<5?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE;
        if(x<-92||x>85||z>72||z<-55)return Blocks.GRASS_BLOCK;
        if(z>=-20&&z<=-12&&x>=-58&&x<28&&(x%6==0||z==-20))return Blocks.YELLOW_CONCRETE;
        return District.hash(x/3,z/3)%6==0?Blocks.ANDESITE:Blocks.POLISHED_ANDESITE;
    }
    static void perimeter(ServerLevel w,int t){
        for(int x=-94;x<=42;x++)for(int z:new int[]{Terrain.gateZ(1),Terrain.gateZ(0)}){
            if(Math.abs(x+89)<=4||Math.abs(x-37)<=4)continue;
            var p=at(t,x,z);
            put(w,p,Blocks.STONE_BRICKS);
            for(int y=1;y<=2;y++)put(w,p.above(y),x%6==0?Blocks.POLISHED_ANDESITE:Blocks.IRON_BARS);
        }
        for(int z=-51;z<72;z+=8){
            District.pine(w,at(t,-94,z),10+District.hash(z,t)%7);
            District.pine(w,at(t,90,z),9+District.hash(z,t)%7);
        }
        for(int x:new int[]{-83,29})for(int z:new int[]{-51,67}){
            var p=at(t,x,z);
            for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
                put(w,p.offset(i,7,j),Blocks.POLISHED_ANDESITE);
                put(w,p.offset(i,11,j),Blocks.GREEN_TERRACOTTA);
                if(Math.abs(i)==2&&Math.abs(j)==2)
                    for(int y=0;y<11;y++)put(w,p.offset(i,y,j),Blocks.SPRUCE_LOG);
                else if(Math.max(Math.abs(i),Math.abs(j))==2)
                    put(w,p.offset(i,8,j),Blocks.GREEN_TERRACOTTA);
            }
            put(w,p.above(10),Blocks.SEA_LANTERN);
        }
        for(int i=0;i<4;i++){
            var p=at(t,-12+i*9,60);
            for(int x=0;x<5;x++)for(int z=0;z<10;z++)for(int y=0;y<4;y++)
                if(y==3||x==0||x==4||z==0||z==9)
                    put(w,p.offset(x,y,z),z==9&&x%2==1?Blocks.IRON_BARS:z%3==0&&y<3?
                        Blocks.GRAY_CONCRETE:i%2==0?Blocks.GREEN_TERRACOTTA:Blocks.RED_TERRACOTTA);
        }
        var mast=at(t,-27,-41);
        for(int y=7;y<27;y++){
            put(w,mast.above(y),y==26?Blocks.SEA_LANTERN:(y/3)%2==0?Blocks.WHITE_CONCRETE:Blocks.RED_CONCRETE);
            if(y==18||y==22)for(int i:new int[]{-2,-1,1,2})put(w,mast.offset(i,y,0),Blocks.IRON_BARS);
        }
        for(int x:new int[]{-74,-63})District.silo(w,at(t,x,60),4,9);
    }
    static void house(ServerLevel w,BlockPos p,int a,int b,int height,Block trim,int kind){
        boolean hangar=kind==5, mill=kind==4, flat=kind==0||kind==3;
        for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
            var q=p.offset(x,0,z);
            int ax=Math.abs(x),az=Math.abs(z);
            int top=height+(hangar?(int)(8*Math.sqrt(1-z*z/(double)(b*b))):
                mill?Math.floorMod(x+a,10)/3:flat?0:(a-ax)/3);
            boolean edge=ax==a||az==b;
            Block roof=hangar?(x%7==0?Blocks.POLISHED_DEEPSLATE:Blocks.LIGHT_GRAY_CONCRETE):
                mill?((x+a)%10==9?District.GLASS:Blocks.GRAY_CONCRETE):
                flat?Blocks.POLISHED_ANDESITE:kind==1?Blocks.GREEN_TERRACOTTA:Blocks.DEEPSLATE_TILES;
            put(w,q.below(),kind==1?Blocks.SPRUCE_PLANKS:Blocks.POLISHED_ANDESITE);
            put(w,q.above(top),roof);
            if(flat&&edge)put(w,q.above(top+1),trim);
            if(flat&&ax<6&&az<4&&x%4==0)
                put(w,q.above(top+1),az==3?Blocks.IRON_BLOCK:Blocks.GRAY_CONCRETE);
            // Close the vertical step at the end of each sawtooth, and the hangar ribs.
            if(mill&&(x+a)%10==9&&x<a)for(int i=1;i<=3;i++)put(w,q.above(top-i),District.GLASS);
            if(hangar&&az<b){
                int next=height+(int)(8*Math.sqrt(1-(az+1)*(az+1)/(double)(b*b)));
                for(int y=next;y<top;y++)put(w,q.above(y),roof);
            }
            if(edge){
                boolean rib=ax==a&&az==b||(ax==a?z:x)%6==0;
                for(int y=0;y<top;y++){
                    boolean opening=(mill?z==-b:z==b)&&ax<=(kind>=3?4:kind==2?3:1)&&y<(kind>=3?5:3);
                    if(kind==3&&z==b&&Math.abs(ax-8)<=2&&y<5)opening=true;
                    if(opening||hangar&&x==a&&az<=12&&y<=9)continue;
                    boolean glass=y>=height-4&&y<=height-2&&!rib;
                    Block facade=mill?Blocks.BRICKS:kind==1||kind==3?Blocks.GREEN_TERRACOTTA:
                        kind==2?Blocks.SMOOTH_SANDSTONE:Blocks.LIGHT_GRAY_CONCRETE;
                    put(w,q.above(y),y==0||rib?Blocks.POLISHED_ANDESITE:y==height-1?trim:
                        glass?District.GLASS:facade);
                }
            }else if(x%7==0&&z%7==0)put(w,q.above(height-1),Blocks.SHROOMLIGHT);
        }
        if(kind==0){
            for(int x=-5;x<=6;x++)for(int z=-6;z<=3;z++){
                put(w,p.offset(x,12,z),Blocks.WHITE_CONCRETE);
                if(x==-5||x==6||z==-6||z==3)for(int y=7;y<12;y++)
                    put(w,p.offset(x,y,z),y==7?trim:x%5==0?Blocks.WHITE_CONCRETE:District.GLASS);
            }
            for(int x=-4;x<=4;x++)for(int z=b+1;z<=b+3;z++)
                put(w,p.offset(x,3,z),trim);
        }
    }
    static void stage(ServerLevel w,int t,int stage){
        if(stage==2){
            house(w,at(t,-48,61),10,10,8,Blocks.CUT_COPPER,4);
            for(int x:new int[]{-8,-4,0})put(w,at(t,x-44,60),Blocks.BLAST_FURNACE);
            for(int i:new int[]{-53,-47})for(int y=0;y<22;y++)put(w,at(t,i,68).above(y),y%6<3?Blocks.WHITE_CONCRETE:Blocks.RED_TERRACOTTA);
            factory(w,t,0);factory(w,t,1);
        }else if(stage==3){
            factory(w,t,2);
        }else if(stage==4){
            house(w,at(t,-73,-36),9,11,7,Blocks.IRON_BLOCK,3);
            put(w,at(t,-74,-33),Blocks.GRINDSTONE);
            put(w,at(t,-72,-33),Blocks.ANVIL);
        }
    }
    static void runway(ServerLevel w,int t,int z){
        for(int x=-18;x<=18;x++)column(w,center(t)+64+x,Terrain.baseZ(t)+z,Y,
            Math.abs(x)==17&&z%16==0?Blocks.SEA_LANTERN:
            (x==0&&Math.floorMod(z,16)<7 || Math.abs(x)==16 || Math.abs(z)>410&&Math.abs(z)<432&&Math.abs(x)<14&&x%3!=0)?Blocks.WHITE_CONCRETE:Blocks.GRAY_CONCRETE);
    }
    static void factory(ServerLevel w,int t,int i){
        var p=belt(t,i);
        house(w,p.east(i==2?17:5),i==2?22:14,i==2?19:14,i==2?12:8,Blocks.CUT_COPPER,i==2?5:4);
        if(i==2)put(w,p.east(23).below(),Stand.TYPE.get());
        put(w,p.west(2),Blocks.SMITHING_TABLE);
        put(w,p.east(11),Blocks.BARREL);
        BeltConnectorItem.createBelts(w,p,p.east(9));
        w.setBlock(p.north(),create("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING,Direction.SOUTH),3);
        if(w.getBlockEntity(p.north()) instanceof CreativeMotorBlockEntity m)m.generatedSpeed.setValue(0);
        for(int x=0;x<=1;x++)w.setBlock(p.offset(x,0,1),create("cogwheel").defaultBlockState()
            .setValue(BlockStateProperties.AXIS,Direction.Axis.Z),3);
        light(w,p,false,100);
    }
    static void light(ServerLevel w,BlockPos p,boolean running,int hp){
        for(int x=0;x<=10;x+=5){
            var q=p.offset(x,5,0);
            put(w,q,running&&(hp==100||x==0)?Blocks.SEA_LANTERN:Blocks.SHROOMLIGHT);
            put(w,q.above(),Blocks.IRON_BLOCK);
            boolean bright=running&&(hp==100||x==0);
            put(w,q.below(),bright?Blocks.YELLOW_STAINED_GLASS:Blocks.RED_STAINED_GLASS);
            for(Direction d:Direction.Plane.HORIZONTAL)put(w,q.relative(d),bright?Blocks.YELLOW_STAINED_GLASS:Blocks.RED_STAINED_GLASS);
        }
    }
    static boolean protectedAt(BlockPos p){
        if(Quarry.inside(p))return true;
        for(int t=0;t<2;t++)if(Math.abs(p.getX()-center(t))<=96&&Math.abs(p.getZ()-Terrain.baseZ(t))<=77
            &&p.getY()>=Y-3&&p.getY()<=Y+27)return true;
        return false;
    }
}
