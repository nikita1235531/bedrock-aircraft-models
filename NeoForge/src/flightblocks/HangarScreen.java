package flightblocks;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;

/** Local showroom. Creative inventory changes use vanilla's server-checked slot protocol. */
final class HangarScreen extends Screen {
    private static final String[] FLEET={"su_34","su_30","su_33","mig_29","mig_29_ua","su_24m","su_24m_ua"};
    private final ModelCard card=new ModelCard();
    private String plane=FLEET[0], preview=plane;
    private int rail;
    private Component status=Component.empty();

    HangarScreen(){super(Component.translatable("key.flightblocks.hangar"));}
    private static Component name(String id){return Component.translatable("item.flightblocks."+id);}
    private static Component tr(String id){return Component.translatable("flightblocks.hangar."+id);}
    private void show(String id){
        preview=id;
        card.reset();
        status=Component.empty();
        rebuildWidgets();
    }
    private void button(int x,int y,int w,Component label,Runnable action,boolean enabled){
        var b=Button.builder(label,ignored->action.run()).bounds(x,y,w,19).build();
        b.active=enabled;
        addRenderableWidget(b);
    }
    @Override protected void init(){
        rail=Math.clamp(width/4,112,160);
        int y=32;
        for(String id:FLEET){
            button(6,y,rail-12,name(id),()->{plane=id;show(id);},!id.equals(preview));
            y+=21;
        }
        int x=rail+6;
        var stores=Hangar.stores(plane);
        int span=(width-x-3)/stores.size();
        for(String id:stores){
            button(x,height-29,span-3,name(id),()->show(id),!id.equals(preview));
            x+=span;
        }
        boolean creative=minecraft.player.getAbilities().instabuild && !minecraft.player.isSpectator();
        button(6,height-49,rail-12,tr(creative?"take":"view"),this::take,creative);
        button(6,height-27,rail-12,Component.translatable("gui.done"),this::onClose,true);
    }
    private void take(){
        var player=minecraft.player;
        if(!player.isCreative() || minecraft.gameMode==null)return;
        var items=new ArrayList<String>();
        items.add(plane);
        items.addAll(Hangar.stores(plane));
        var slots=new ArrayList<Integer>();
        for(int i=0;i<36;i++)if(player.getInventory().getItem(i).isEmpty())slots.add(i);
        if(slots.size()<items.size()){status=tr("full");return;}
        for(int j=0;j<items.size();j++){
            int i=slots.get(j);
            String id=items.get(j);
            int count=j==0?1:plane.startsWith("mig_") && id.equals("r27")?4:2;
            var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("flightblocks",id)),count);
            player.getInventory().setItem(i,stack);
            minecraft.gameMode.handleCreativeModeItemAdd(stack,i<9?36+i:i);
        }
        status=tr("ready");
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        g.fill(0,0,width,height,0xff0d1922);
        g.fill(0,0,width,2,0xffffbf63);
        g.fill(rail-1,2,rail,height,0xff345164);
        g.drawString(font,title,9,12,0xffffbf63,false);
        g.drawString(font,name(preview),rail+8,12,0xffe6f4ff,false);
        if(!card.render(g,rail,26,width-rail,height-84,minecraft.player.tickCount%120+partial,preview))
            g.drawCenteredString(font,tr("missing"),(width+rail)/2,height/2,0xffffbd72);
        g.drawString(font,status.getString().isEmpty()?tr("help"):status,rail+6,height-51,0xffaccad6,false);
        g.drawString(font,tr("stores"),rail+6,height-39,0xffffbf63,false);
        super.render(g,mx,my,partial);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float partial){}
    private boolean over(double x,double y){return x>=rail && y>=26 && y<height-58;}
    @Override public boolean mouseClicked(double x,double y,int b){
        if(!over(x,y))return super.mouseClicked(x,y,b);
        if(b==0)card.press();
        if(b==1)card.reset();
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(!card.held)return super.mouseDragged(x,y,b,dx,dy);
        card.rotate(dx,dy);
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(!card.held)return super.mouseReleased(x,y,b);
        card.release();
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(!over(x,y))return super.mouseScrolled(x,y,dx,dy);
        card.zoom(dy);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(!FlightMap.HANGAR.matches(key,scan))return super.keyPressed(key,scan,mods);
        onClose();
        return true;
    }
}
