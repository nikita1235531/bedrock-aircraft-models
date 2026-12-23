package fbc;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ValleyGenerator extends ChunkGenerator {
    static final DeferredRegister<MapCodec<? extends ChunkGenerator>> TYPES=
        DeferredRegister.create(Registries.CHUNK_GENERATOR,"fb_campaign");
    static final MapCodec<ValleyGenerator> CODEC=Biome.CODEC.fieldOf("biome").xmap(ValleyGenerator::new,g->g.biome);
    static { TYPES.register("valley",()->CODEC); }
    final Holder<Biome> biome;
    public ValleyGenerator(Holder<Biome> biome){
        super(new FixedBiomeSource(biome));
        this.biome=biome;
    }
    @Override protected MapCodec<? extends ChunkGenerator> codec(){return CODEC;}
    @Override public int getGenDepth(){return 384;}
    @Override public int getMinY(){return -64;}
    @Override public int getSeaLevel(){return Terrain.WATER;}
    @Override public int getSpawnHeight(LevelHeightAccessor l){return 97;}
    @Override public void buildSurface(WorldGenRegion w,StructureManager m,RandomState r,ChunkAccess c){}
    @Override public void applyCarvers(WorldGenRegion w,long seed,RandomState r,BiomeManager b,StructureManager m,ChunkAccess c,GenerationStep.Carving step){}
    @Override public void applyBiomeDecoration(WorldGenLevel w,ChunkAccess c,StructureManager m){}
    @Override public void spawnOriginalMobs(WorldGenRegion w){}
    @Override public void addDebugScreenInfo(List<String> l,RandomState r,BlockPos p){l.add("Watershed 16K");}
    static BlockState state(Block b){return b.defaultBlockState();}
    static BlockState leaves(Block b){return state(b).setValue(LeavesBlock.PERSISTENT,true);}
    static BlockState plant(){return state(Blocks.WHEAT).setValue(CropBlock.AGE,7);}
    static BlockState surface(Terrain.Land l,int x,int z){
        return state(switch(l.cover()){
            case Terrain.STONE->Terrain.hash(x,z)%6==0?Blocks.ANDESITE:Blocks.STONE;
            case Terrain.SAND,Terrain.RIVER->Blocks.SAND;
            case Terrain.SOIL->Math.floorMod(x+z/2,5)==0?Blocks.DIRT:Blocks.COARSE_DIRT;
            case Terrain.WHEAT->Blocks.FARMLAND;
            case Terrain.ROAD->Blocks.GRAY_CONCRETE;
            case Terrain.STRIPE->Blocks.WHITE_CONCRETE;
            case Terrain.SHOULDER->Blocks.GRAVEL;
            default->Blocks.GRASS_BLOCK;
        });
    }
    static BlockState furnishing(Hamlet.Part p){
        return switch(p){
            case DOOR_LOW_N,DOOR_HIGH_N,DOOR_LOW_S,DOOR_HIGH_S->
                state(Blocks.OAK_DOOR).setValue(DoorBlock.FACING,p.name().endsWith("N")?Direction.NORTH:Direction.SOUTH)
                    .setValue(DoorBlock.HALF,p.name().contains("LOW")?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
            case BED_HEAD,BED_FOOT->state(Blocks.RED_BED).setValue(BedBlock.FACING,Direction.EAST)
                .setValue(BedBlock.PART,p==Hamlet.Part.BED_HEAD?BedPart.HEAD:BedPart.FOOT);
            case SEAT_E,SEAT_W->state(Blocks.SPRUCE_STAIRS).setValue(StairBlock.FACING,
                p==Hamlet.Part.SEAT_E?Direction.WEST:Direction.EAST);
            case LEAVES->leaves(Blocks.OAK_LEAVES);
            case WHEAT->plant();
            case FENCE->state(Blocks.OAK_FENCE).setValue(FenceBlock.WEST,true).setValue(FenceBlock.EAST,true);
            case FENCE_NS->state(Blocks.OAK_FENCE).setValue(FenceBlock.NORTH,true).setValue(FenceBlock.SOUTH,true);
            case TABLE->state(Blocks.OAK_SLAB).setValue(SlabBlock.TYPE,SlabType.TOP);
            default->state(switch(p){
                case LAWN->Blocks.GRASS_BLOCK;case PATH->Blocks.COARSE_DIRT;
                case LOG->Blocks.OAK_LOG;case FARM->Blocks.FARMLAND;case HAY->Blocks.HAY_BLOCK;
                case PLANKS->Blocks.SPRUCE_PLANKS;case WHITE->Blocks.WHITE_CONCRETE;
                case BRICK,CHIMNEY->Blocks.BRICKS;case BEIGE->Blocks.SMOOTH_SANDSTONE;
                case GLASS->Blocks.GLASS;case GREEN_ROOF->Blocks.GREEN_TERRACOTTA;
                case RED_ROOF->Blocks.RED_TERRACOTTA;case GRAY_ROOF->Blocks.DEEPSLATE_TILES;
                case STOVE->Blocks.FURNACE;case BARREL->Blocks.BARREL;case BOOKS->Blocks.BOOKSHELF;
                case WORKBENCH->Blocks.CRAFTING_TABLE;case LAMP->Blocks.SHROOMLIGHT;
                case CARPET->Blocks.CYAN_CARPET;case SHELF->Blocks.OAK_SLAB;case STONE->Blocks.STONE_BRICKS;
                default->throw new IllegalArgumentException(p.name());
            });
        };
    }
    static BlockState bridge(Crossing.Material m){
        return state(switch(m){
            case DECK->Blocks.GRAY_CONCRETE;case MARK->Blocks.WHITE_CONCRETE;
            case CONCRETE->Blocks.LIGHT_GRAY_CONCRETE;case STEEL->Blocks.CYAN_TERRACOTTA;
            case LIGHT->Blocks.SEA_LANTERN;case RAIL->Blocks.STONE_BRICKS;
        });
    }
    interface Sink {void set(int y,BlockState s);}
    static void ground(int x,int z,Terrain.Land l,Sink out){
        out.set(-64,state(Blocks.BEDROCK));
        for(int y=-63;y<l.y();y++)out.set(y,state(y<0?Blocks.DEEPSLATE:
            y<l.y()-3||l.cover()==Terrain.STONE?Blocks.STONE:Blocks.DIRT));
        out.set(l.y(),surface(l,x,z));
        for(int y=l.y()+1;y<=Terrain.WATER;y++)out.set(y,state(Blocks.WATER));
        if(l.cover()==Terrain.WHEAT)out.set(l.y()+1,plant());
        if(l.cover()==Terrain.PASTURE&&Terrain.hash(x,z)%3==0)out.set(l.y()+1,state(Blocks.SHORT_GRASS));
        if(l.bridge())Crossing.column(z,l,(y,m)->out.set(y,bridge(m)));
        if(l.clear())Hamlet.column(x,z,(y,p)->out.set(96+y,furnishing(p)));
    }
    @Override public int getBaseHeight(int x,int z,Heightmap.Types t,LevelHeightAccessor a,RandomState r){
        NoiseColumn col=getBaseColumn(x,z,a,r);
        for(int y=a.getMaxBuildHeight()-1;y>=a.getMinBuildHeight();y--)
            if(t.isOpaque().test(col.getBlock(y)))return y+1;
        return a.getMinBuildHeight();
    }
    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor a,RandomState r){
        BlockState[] states=new BlockState[a.getHeight()];
        java.util.Arrays.fill(states,state(Blocks.AIR));
        ground(x,z,Terrain.at(x,z),(y,b)->{if(!a.isOutsideBuildHeight(y))states[y-a.getMinBuildHeight()]=b;});
        return new NoiseColumn(a.getMinBuildHeight(),states);
    }
    @Override public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender,RandomState r,StructureManager m,ChunkAccess c){
        int x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        Heightmap sea=c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap top=c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            final int i=x,j=z;
            ground(x,z,Terrain.at(x,z),(y,b)->{
                c.setBlockState(pos.set(i,y,j),b,false);
                sea.update(i&15,y,j&15,b);top.update(i&15,y,j&15,b);
            });
        }
        // Re-evaluate the neighbouring anchor cells. Only write the local part of each crown.
        for(int gx=(x0>>3)-1;gx<=(x0>>3)+2;gx++)for(int gz=(z0>>3)-1;gz<=(z0>>3)+2;gz++){
            int h=Terrain.hash(gx,gz),x=gx*8+1+h%6,z=gz*8+1+(h/6)%6;
            Terrain.Land l=Terrain.at(x,z);
            int height=Terrain.tree(x,z,l);
            if(height==0)continue;
            boolean pine=l.y()>120||h%4==0;
            for(int i=Math.max(x0,x-3);i<=Math.min(x0+15,x+3);i++)
                for(int j=Math.max(z0,z-3);j<=Math.min(z0+15,z+3);j++){
                    int d=(i-x)*(i-x)+(j-z)*(j-z);
                    for(int k=1;k<=height+1;k++){
                        int radius=pine?Math.max(0,Math.min(3,(height+2-k)/2)-(k%3==0?1:0)):3;
                        boolean trunk=d==0&&k<height;
                        if(!trunk&&(pine?k<4||d>radius*radius:d+(k-height+2)*(k-height+2)>11))continue;
                        int y=l.y()+k;
                        pos.set(i,y,j);
                        if(!trunk&&!c.getBlockState(pos).isAir())continue;
                        BlockState b=trunk?state(pine?Blocks.SPRUCE_LOG:Blocks.OAK_LOG):leaves(pine?Blocks.SPRUCE_LEAVES:Blocks.OAK_LEAVES);
                        c.setBlockState(pos,b,false);sea.update(i&15,y,j&15,b);top.update(i&15,y,j&15,b);
                    }
                }
        }
        return CompletableFuture.completedFuture(c);
    }
}
