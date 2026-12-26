package flightblocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class EwDecor extends HorizontalDirectionalBlock {
    private static final MapCodec<EwDecor> CODEC=com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(
        b->b.group(propertiesCodec(),com.mojang.serialization.Codec.BOOL.fieldOf("panel").forGetter(v->v.panel))
            .apply(b,EwDecor::new));
    private final boolean panel;
    private static final VoxelShape BASE=box(1,0,2,15,7,14);
    private static final VoxelShape STEM=box(6,7,6,10,12,10);
    private static final VoxelShape MAST=Shapes.or(BASE,STEM,box(4,11,4,12,15,12),box(7,15,7,9,16,9));
    private static final VoxelShape WIDTH=Shapes.or(BASE,STEM,box(1,9,6,15,16,10));
    private static final VoxelShape DEPTH=Shapes.or(BASE,STEM,box(6,9,1,10,16,15));

    EwDecor(Properties properties,boolean panel){
        super(properties);
        this.panel=panel;
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(BlockStateProperties.LIT,false));
    }
    static EwDecor create(boolean panel){
        return new EwDecor(Properties.of().strength(1.2f).sound(SoundType.METAL).noOcclusion()
            .lightLevel(s->s.getValue(BlockStateProperties.LIT)?5:0),panel);
    }
    @Override protected MapCodec<EwDecor> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(FACING,BlockStateProperties.LIT);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c){
        return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
        return !panel?MAST:state.getValue(FACING).getAxis()==Direction.Axis.Z?WIDTH:DEPTH;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level instanceof ServerLevel server){
            var next=state.cycle(BlockStateProperties.LIT);
            boolean on=next.getValue(BlockStateProperties.LIT);
            if(server.setBlockAndUpdate(pos,next)){
                server.playSound(null,pos,on?SoundEvents.STONE_BUTTON_CLICK_ON:SoundEvents.STONE_BUTTON_CLICK_OFF,
                    SoundSource.BLOCKS,.45f,on?1.35f:.85f);
                if(on)server.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.getX()+.5,pos.getY()+1.04,pos.getZ()+.5,5,.12,.04,.12,.015);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
