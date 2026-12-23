package fbc;

import java.util.UUID;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

final class Industry {
    static void tick(ServerLevel w,Campaign c,int t,int i) {
        var b=c.bases[t]; var l=b.lines[i];var p=Region.belt(t,i);
        if(!b.open(i))return;
        if(l.pause>0)l.pause--;
        if(l.engineer!=null){
            var player=w.getPlayerByUUID(l.engineer);
            if(player==null||!player.isAlive()||player.distanceToSqr(Vec3.atCenterOf(p))>64){
                l.engineer=null;l.repairTicks=0;
            }else if(++l.repairTicks>=100){
                if(b.repair(l)){
                    c.members.get(l.engineer).xp+=5;
                    player.sendSystemMessage(Component.literal("Обслужено • "+l.hp+" HP"));
                }
                l.engineer=null;l.repairTicks=0;
            }
        }
        if(!(w.getBlockEntity(p.north()) instanceof CreativeMotorBlockEntity motor))return;
        int target=l.speed(b,i,b.stage==4?c.rpm*3/2:c.rpm);
        if(i==2&&b.runway<900)target=0;
        var belt=w.getBlockEntity(p) instanceof BeltBlockEntity be?be.getControllerBE():null;
        if(belt==null||belt.beltLength!=10||!belt.getBlockPos().equals(p))target=0;
        if(l.missing>40)target=0;
        if(motor.generatedSpeed.getValue()!=-target)motor.generatedSpeed.setValue(-target);
        boolean moving=target>0&&belt!=null&&belt.getDirectionAwareBeltMovementSpeed()>0
            &&Math.round(-belt.getSpeed())==target;
        if(c.ticks%20==0){
            Region.light(w,p,moving,l.hp);
            if(l.hp<100)w.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,p.getX()+5,p.getY()+2,p.getZ(),3,1,.1,.3,.03);
            if(l.ready(i)&&l.issue.isEmpty()&&l.pause==0&&l.hp>0){
                String product=l.queue.peek();
                if(deliver(w,t,i,l)){
                    l.finish(b,i);
                    if(i==2)preview(w,t,l,0);
                    Events.radio(w,c,t,"Готово • "+product);
                }
            }
        }
        if(!moving)return;
        var inv=belt.getInventory();
        if(l.token.isEmpty()){
            if(!inv.getTransportedItems().isEmpty())return;
            l.token=UUID.randomUUID().toString();
            var item=new ItemStack(Items.COPPER_INGOT);
            item.set(DataComponents.CUSTOM_NAME,Component.literal(l.token));
            var stack=new TransportedItemStack(item);
            stack.prevBeltPosition=stack.beltPosition=.5f;
            stack.insertedAt=0;stack.insertedFrom=Direction.DOWN;
            inv.addItem(stack);
            belt.notifyUpdate();
            l.transit=true;
            return;
        }
        if(l.transit){
            var list=inv.getTransportedItems();
            var part=list.stream().filter(s->s.stack.is(Items.COPPER_INGOT)&&
                l.token.equals(s.stack.getHoverName().getString())).findFirst().orElse(null);
            if(part==null){l.missing++;return;}
            l.missing=0;
            if(part.beltPosition>=9.1f){
                list.remove(part);
                belt.notifyUpdate();
                l.transit=false;
                l.received=true;
            }
        }
        l.advance(b,i,target,target);
        if(i==2)preview(w,t,l,1+Math.min(4,5*l.work/l.target(i)));
        if(c.ticks%30==0)w.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX()+9.5,p.getY()+1,p.getZ()+.5,4,.2,.1,.2,.05);
    }
    static boolean deliver(ServerLevel w,int t,int i,Campaign.Line l){
        if(!l.received)return false;
        String id=l.queue.peek();
        var item=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(null);
        if(item==null)return false;
        if(i!=2){
            if(!(w.getBlockEntity(Region.belt(t,i).east(11)) instanceof Container out))return false;
            for(int s=0;s<out.getContainerSize();s++)if(out.getItem(s).isEmpty()){
                out.setItem(s,new ItemStack(item,i==0?4:1));out.setChanged();return true;
            }
            return false;
        }
        var p=Region.pad(t);
        var bounds=new AABB(Vec3.atLowerCornerOf(p.offset(-14,0,-15)),Vec3.atLowerCornerOf(p.offset(15,10,16)));
        if(!w.getEntities((net.minecraft.world.entity.Entity)null,bounds).isEmpty())return false;
        for(var pos:BlockPos.betweenClosed(p.offset(-14,0,-15),p.offset(14,9,15))){
            if(!w.getBlockState(pos).isAir())return false;
            if(pos.getY()==p.getY()&&!w.getBlockState(pos.below()).isSolidRender(w,pos.below()))return false;
        }
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(p),Direction.UP,p.below(),false);
        var context=new UseOnContext(w,null,InteractionHand.MAIN_HAND,new ItemStack(item),hit){
            @Override public float getRotation(){return 0;}
        };
        l.issue="Проверка "+l.token;
        if(!item.useOn(context).consumesAction()){l.issue="";return false;}
        var jets=w.getEntities((net.minecraft.world.entity.Entity)null,bounds,e->BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals(id));
        if(jets.size()!=1)return false;
        var jet=jets.getFirst();
        jet.addTag("fb_order_"+l.token);
        jet.addTag("fb_side_"+t);
        l.issue=jet.getUUID().toString();
        return true;
    }
    // Vanilla chunk updates carry a compact model and stage index to late joiners.
    static void preview(ServerLevel w,int t,Campaign.Line l,int step){
        if(step==l.preview)return;
        var pos=Region.belt(t,2).east(23).below();
        int phase=0;
        if(step>0)for(int i=0;i<Campaign.AIR.length;i++)
            if(l.queue.peek().equals("flightblocks:"+Campaign.AIR[i]))phase=i*5+step;
        w.setBlock(pos,Stand.TYPE.get().defaultBlockState().setValue(Stand.PHASE,phase),3);
        l.preview=step;
    }
}
