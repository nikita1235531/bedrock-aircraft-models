package fbc;

import java.util.UUID;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class Quarry {
    static final BlockPos START=new BlockPos(-17,96,0);
    static boolean inside(BlockPos p){
        return Math.abs(p.getX())<=48&&Math.abs(p.getZ())<=48&&p.getY()>=84&&p.getY()<111;
    }
    static void build(ServerLevel w){
        for(int x=-17;x<=-7;x++)for(int y=89;y<96;y++)
            if((x+17)%5==0)Region.put(w,new BlockPos(x,y,0),Blocks.POLISHED_ANDESITE);
        BeltConnectorItem.createBelts(w,START,START.east(10));
        w.setBlock(START.north(),Region.create("creative_motor").defaultBlockState()
            .setValue(BlockStateProperties.FACING,Direction.SOUTH),3);
        if(w.getBlockEntity(START.north()) instanceof CreativeMotorBlockEntity m)m.generatedSpeed.setValue(0);
        for(int x=-17;x<=-9;x++)Region.put(w,new BlockPos(x,101,0),Blocks.YELLOW_CONCRETE);
        Region.put(w,START.east(11),Blocks.IRON_BLOCK);
    }
    static void tick(ServerLevel w,Campaign c){
        var pit=c.zones[0];
        boolean run=pit.owner>=0&&c.bases[pit.owner].stage>=2&&pit.stock<=504;
        if(c.pitLoaded!=run){
            for(int x=-2;x<=-1;x++)for(int z=-1;z<=0;z++)Events.TICKETS.forceChunk(w,START,x,z,run,true);
            c.pitLoaded=run;
        }
        if(!run&&!w.isPositionEntityTicking(START))return;
        if(!(w.getBlockEntity(START.north()) instanceof CreativeMotorBlockEntity m))return;
        int target=run?-64:0;
        if(m.generatedSpeed.getValue()!=target)m.generatedSpeed.setValue(target);
        if(!run||!(w.getBlockEntity(START) instanceof BeltBlockEntity b)||b.getSpeed()!=-64||!b.isController())return;
        var inv=b.getInventory();
        if(c.pitToken.isEmpty()){
            // Lower, scoop and lift. Finish one physical conveyor trip before starting the next.
            if(c.pitCycle%6==0){
                int y=Math.abs(6-c.pitCycle/6)+92;
                for(int h=92;h<=99;h++)Region.put(w,new BlockPos(-19,h,0),
                    h==y?Blocks.CAULDRON:h>y?Blocks.CHAIN:Blocks.AIR);
            }
            if(++c.pitCycle<73)return;
            c.pitCycle=0;
            c.pitToken=UUID.randomUUID().toString();
            var coal=new ItemStack(Items.COAL,8);
            coal.set(DataComponents.CUSTOM_NAME,Component.literal(c.pitToken));
            var part=new TransportedItemStack(coal);
            part.beltPosition=part.prevBeltPosition=.5f;part.insertedFrom=Direction.DOWN;
            inv.addItem(part);b.notifyUpdate();
        }else{
            var list=inv.getTransportedItems();
            var part=list.stream().filter(a->a.stack.is(Items.COAL)&&a.stack.getHoverName().getString().equals(c.pitToken)).findFirst().orElse(null);
            if(part!=null&&part.beltPosition>10){
                list.remove(part);b.notifyUpdate();c.pitToken="";
                pit.stock+=8;
            }
        }
    }
}
