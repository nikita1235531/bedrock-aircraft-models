package flightblocks;

import static flightblocks.Deck.*;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

final class Hangar {
    static void decorate(net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent event){
        for(String id:FlightBlocks.IDS)
            event.register(BuiltInRegistries.ITEM.get(FlightBlocks.id(id)),badge(ACCENT));
        for(var w:Weapon.values()){
            int color=w.ground()?GOLD:w.mode==Weapon.Mode.IR?RED:CYAN;
            event.register(BuiltInRegistries.ITEM.get(w.itemId()),badge(color));
        }
    }
    private static net.neoforged.neoforge.client.IItemDecorator badge(int color){
        return (g,font,stack,x,y)->{
            g.pose().pushPose();
            g.pose().translate(0,0,210);
            panel(g,x,y,4,1,color);
            panel(g,x,y+1,1,2,color);
            g.pose().popPose();
            return false;
        };
    }
    private static void line(ItemTooltipEvent event,ChatFormatting color,String key,Object... values){
        event.getToolTip().add(Component.translatable("flightblocks.ui."+key,values).withStyle(color));
    }
    static void tooltip(ItemTooltipEvent event){
        var id=BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        if(!id.getNamespace().equals("flightblocks")&&!id.equals(Weapon.KH59M.itemId()))return;
        for(int v=0;v<FlightBlocks.IDS.length;v++){
            if(!id.equals(FlightBlocks.id(FlightBlocks.IDS[v])))continue;
            var layout=Weapon.layout(v);
            int count=0;
            var names=new LinkedHashSet<String>();
            for(int i=0;i<layout.length;i++){
                count+=Weapon.capacity(v,i);
                names.add(name(layout[i]));
            }
            line(event,ChatFormatting.AQUA,"spec",Jet.seats(v),count);
            line(event,ChatFormatting.GRAY,"standard",String.join(" · ",names));
            return;
        }
        for(var w:Weapon.values()){
            if(!id.equals(w.itemId()))continue;
            var aircraft=new ArrayList<String>();
            for(int v=0;v<FlightBlocks.IDS.length;v++){
                var layout=Weapon.layout(v);
                for(int i=0;i<layout.length;i++)if(layout[i]==w||Weapon.alternate(v,i)==w){
                    aircraft.add(FlightBlocks.NAMES[v]);
                    break;
                }
            }
            if(aircraft.isEmpty())return;
            line(event,ChatFormatting.AQUA,w.ground()?"airGround":"air",w.seekerName());
            for(int i=0;i<aircraft.size();i+=3)
                line(event,ChatFormatting.GRAY,"fits",String.join(" · ",aircraft.subList(i,Math.min(i+3,aircraft.size()))));
            if(event.getEntity()!=null&&!event.getEntity().isCreative()&&!event.getEntity().isSpectator())
                event.getToolTip().add(Component.translatable("flightblocks.heavy_missile").withStyle(ChatFormatting.GOLD));
            return;
        }
    }
    static void inspect(GuiGraphics g,Jet j){
        int x=g.guiWidth()/2-78,y=g.guiHeight()/2+17;
        box(g,x,y,156,34,GLASS,SOFT);
        text(g,FlightBlocks.NAMES[j.variant],x+6,y+5,WHITE);
        right(g,j.getPassengers().size()+" / "+Jet.seats(j.variant),x+150,y+5,ACCENT);
        gauges(g,j.systems,x+6,y+17);
    }
    static void gauges(GuiGraphics g,Avionics s,int x,int y){
        for(int i=0;i<2;i++){
            int at=x+i*75;
            float value=i==0?s.hull:s.fuel;
            text(g,tr(i==0?"hull":"fuel"),at,y,GREY);
            right(g,Math.round(value)+"%",at+69,y,WHITE);
            bar(g,at,y+11,69,value/100,value<25?RED:i==0?ACCENT:GOLD);
        }
    }
}
