package flightblocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.shapes.*;

final class CartBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<CartBlock> CODEC=simpleCodec(CartBlock::new);
    private static final VoxelShape FRAME=box(1,0,1,15,7,15);
    CartBlock(Properties properties){super(properties);}
    @Override protected MapCodec<CartBlock> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        return defaultBlockState().setValue(FACING,context.getHorizontalDirection());
    }
    @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){
        return Shapes.or(FRAME,switch(state.getValue(FACING)){
            case NORTH -> box(3,7,14,13,14,16);
            case SOUTH -> box(3,7,0,13,14,2);
            case EAST -> box(0,7,3,2,14,13);
            default -> box(14,7,3,16,14,13);
        });
    }
}
