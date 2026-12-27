package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.network.PacketDistributor;

final class LaunchScreen extends Screen {
    private final Vehicle truck;
    private final EditBox[] fields=new EditBox[3];
    private Button launch;
    LaunchScreen(Vehicle truck){super(truck.getName());this.truck=truck;}
    private static Component tr(String key,Object... values){
        return Component.translatable("flightblocks.launch."+key,values);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        int x=width/2-108,y=height/2-68;
        var hit=minecraft.player.pick(Vehicle.GRID_RANGE,1,false);
        BlockPos at=hit instanceof BlockHitResult block&&hit.getType()==HitResult.Type.BLOCK
            ?block.getBlockPos():BlockPos.containing(truck.position().add(minecraft.player.getLookAngle().scale(64)));
        int[] values={at.getX(),at.getY(),at.getZ()};
        for(int i=0;i<3;i++){
            String saved=fields[i]==null?Integer.toString(values[i]):fields[i].getValue();
            var box=new EditBox(font,x+74*i,y+52,68,18,Component.literal("XYZ".substring(i,i+1)));
            box.setMaxLength(9);
            box.setFilter(v->v.matches("-?[0-9]*"));
            box.setValue(saved);
            fields[i]=addRenderableWidget(box);
        }
        launch=addRenderableWidget(Button.builder(tr("go"),b->{
            var atPos=mark();
            if(atPos==null||!truck.healthy()||truck.rounds()==0)return;
            PacketDistributor.sendToServer(new Fleet.Launch(truck.getId(),atPos));
            onClose();
        }).bounds(x,y+104,140,21).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),b->onClose()).bounds(x+144,y+104,72,21).build());
        tick();
    }
    private BlockPos mark(){
        try{
            var p=new BlockPos(Integer.parseInt(fields[0].getValue()),Integer.parseInt(fields[1].getValue()),Integer.parseInt(fields[2].getValue()));
            return truck.validMark(p)?p:null;
        }catch(NumberFormatException e){return null;}
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.player.getVehicle()!=truck||truck.isRemoved()){onClose();return;}
        launch.active=truck.healthy()&&truck.rounds()>0&&mark()!=null;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float t){
        int x=width/2-108,y=height/2-68;
        g.fill(0,0,width,height,0x77071219);
        g.fill(x-12,y-8,x+228,y+138,0xf00c1b27);
        g.fill(x-12,y-8,x+228,y-6,0xff85e5d6);
        g.drawString(font,title,x,y+3,0xff85e5d6);
        g.drawString(font,truck.rounds()+" / "+truck.slots(),x+184,y+3,0xfff0faff);
        g.drawString(font,tr("grid",Vehicle.GRID_RANGE),x,y+22,0xffb3c9d5);
        for(int i=0;i<3;i++)g.drawString(font,"XYZ".substring(i,i+1),x+74*i,y+39,0xff85e5d6);
        var p=mark();
        var msg=!truck.healthy()?tr("broken"):truck.rounds()==0?tr("empty"):p==null?tr("invalid"):
            tr("distance",Math.round(truck.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(p))));
        g.drawString(font,msg,x,y+82,launch.active?0xff85e5d6:0xffffb279);
    }
}
