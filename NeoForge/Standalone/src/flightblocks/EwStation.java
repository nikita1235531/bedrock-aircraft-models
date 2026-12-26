package flightblocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

@net.neoforged.fml.common.EventBusSubscriber(modid="flightblocks")
public final class EwStation extends HorizontalDirectionalBlock {
    private static final MapCodec<EwStation> CODEC=simpleCodec(EwStation::new);
    private static final EnumProperty<DoubleBlockHalf> HALF=BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final BooleanProperty LIT=BlockStateProperties.LIT;
    private static final VoxelShape BASE=Shapes.or(box(0,0,7,16,3,9),box(7,0,0,9,3,16),
        box(6,0,6,10,16,10),box(1,12,6,15,16,10),box(6,12,1,10,16,15));
    private static final VoxelShape HEAD=Shapes.or(box(1,0,6,15,15,10),box(6,0,1,10,15,15));
    EwStation(Properties p){
        super(p);
        registerDefaultState(defaultBlockState().setValue(HALF,DoubleBlockHalf.LOWER).setValue(LIT,false));
    }
    static EwStation create(){
        return new EwStation(Properties.of().strength(1.6f).noOcclusion().sound(SoundType.METAL)
            .lightLevel(s->s.getValue(LIT)?4:0));
    }
    @Override protected MapCodec<EwStation> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,HALF,LIT);}
    private static boolean upper(BlockState s){return s.getValue(HALF)==DoubleBlockHalf.UPPER;}
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        var pos=c.getClickedPos();var level=c.getLevel();
        return pos.getY()+1<level.getMaxBuildHeight() && level.getBlockState(pos.above()).canBeReplaced(c)
            ?defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite()):null;
    }
    @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity entity,ItemStack stack){
        level.setBlock(pos.above(),state.setValue(HALF,DoubleBlockHalf.UPPER),3);
    }
    @Override protected boolean canSurvive(BlockState s,LevelReader l,BlockPos p){
        var below=l.getBlockState(p.below());
        return upper(s)?below.is(this)&&!upper(below):below.isFaceSturdy(l,p.below(),Direction.UP);
    }
    @Override protected BlockState updateShape(BlockState s,Direction face,BlockState other,LevelAccessor l,BlockPos p,BlockPos q){
        if(face==(upper(s)?Direction.DOWN:Direction.UP)){
            if(!other.is(this)||upper(s)==upper(other))return Blocks.AIR.defaultBlockState();
            return upper(s)?other.setValue(HALF,DoubleBlockHalf.UPPER):s;
        }
        if(face==Direction.DOWN && !canSurvive(s,l,p))return Blocks.AIR.defaultBlockState();
        return super.updateShape(s,face,other,l,p,q);
    }
    @Override public BlockState playerWillDestroy(Level l,BlockPos p,BlockState state,Player player){
        if(!l.isClientSide && player.isCreative() && upper(state) && l.getBlockState(p.below()).is(this))
            l.setBlock(p.below(),Blocks.AIR.defaultBlockState(),35);
        return super.playerWillDestroy(l,p,state,player);
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext ctx){return upper(s)?HEAD:BASE;}
    @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
        if(l instanceof ServerLevel server){
            var base=upper(s)?p.below():p;
            var lower=l.getBlockState(base);
            if(!lower.is(this))return InteractionResult.PASS;
            boolean on=!lower.getValue(LIT);
            if(server.setBlockAndUpdate(base,lower.setValue(LIT,on))){
                server.playSound(null,base,FlightBlocks.AUDIO.get("ew_power").get(),SoundSource.BLOCKS,.55f,on?1f:.65f);
                player.displayClientMessage(Component.translatable("flightblocks.ew."+(on?"on":"off")),true);
                if(on)server.scheduleTick(base,this,1);
                if(on)server.sendParticles(ParticleTypes.ELECTRIC_SPARK,base.getX()+.5,base.getY()+1.6,base.getZ()+.5,10,.4,.24,.4,.02);
            }
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(upper(state)||!state.getValue(LIT))return;
        var area=new net.minecraft.world.phys.AABB(pos).inflate(8);
        for(var drone:level.getEntitiesOfClass(ru.player.cruisemissiles.entity.Mavic3TEntity.class,area))
            DroneLink.of(drone).flightblocks$pulse();
        level.scheduleTick(pos,this,5);
    }
    // A lit station saved before 0.15.6 has no pending pulse in the chunk tick list.
    @net.neoforged.bus.api.SubscribeEvent
    public static void resume(net.neoforged.neoforge.event.level.ChunkEvent.Load event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var chunk=event.getChunk();
        var sections=chunk.getSections();
        for(int i=0;i<sections.length;i++){
            var section=sections[i];
            if(!section.maybeHas(s->s.getBlock() instanceof EwStation && !upper(s) && s.getValue(LIT)))continue;
            int y0=chunk.getSectionYFromSectionIndex(i)*16;
            for(int y=0;y<16;y++)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                var state=section.getBlockState(x,y,z);
                if(state.getBlock() instanceof EwStation station && !upper(state) && state.getValue(LIT))
                    level.scheduleTick(chunk.getPos().getBlockAt(x,y0+y,z),station,1);
            }
        }
    }
    @Override protected void onPlace(BlockState state,Level level,BlockPos pos,BlockState old,boolean moving){
        if(!level.isClientSide && !upper(state) && state.getValue(LIT))level.scheduleTick(pos,this,1);
    }
    @Override public void animateTick(BlockState s,Level l,BlockPos p,RandomSource random){
        if(upper(s)&&s.getValue(LIT)&&random.nextInt(3)==0){
            double t=random.nextDouble()*Math.PI*2;
            l.addParticle(ParticleTypes.ELECTRIC_SPARK,p.getX()+.5+.54*Math.sin(t),p.getY()+random.nextDouble()*.8,
                p.getZ()+.5+.54*Math.cos(t),0,.015,0);
        }
    }
}
