package fbc;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Stand extends Block {
    static final IntegerProperty PHASE=IntegerProperty.create("phase",0,50);
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("fb_campaign");
    static final java.util.function.Supplier<Stand> TYPE=BLOCKS.register("assembly_stand",Stand::new);
    private Stand(){
        super(BlockBehaviour.Properties.of().strength(-1,3600000).lightLevel(state->state.getValue(PHASE)>0?12:0));
        registerDefaultState(defaultBlockState().setValue(PHASE,0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(PHASE);
    }
}
