package flightblocks;

import static flightblocks.Deck.tr;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.nbt.CompoundTag;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Renders a private preview entity, never the player's camera or a live world entity. */
final class ImpactView {
    private static ImpactView active;
    private final Jet preview;
    private final int[] poses,marks;
    private final String label;
    private final Vector3f point,direction;
    private long started;

    private ImpactView(Jet j,CompoundTag t,int[] frames){
        preview=j;
        poses=frames;
        marks=t.getIntArray("marks");
        label=tr("replay_"+t.getString("part"));
        point=t.contains("x")?new Vector3f(t.getFloat("x"),t.getFloat("y"),t.getFloat("z")):null;
        direction=new Vector3f(t.getFloat("dx"),t.getFloat("dy"),t.getFloat("dz"));
        j.systems.fold=j.systems.oldFold=t.getFloat("fold");
        java.util.Arrays.fill(j.systems.racks,0);
        java.util.Arrays.fill(j.systems.ammo,0);
    }
    static void start(CompoundTag t){
        var level=Minecraft.getInstance().level;
        int variant=t.getInt("model");
        int[] frames=t.getIntArray("poses");
        if(level==null||variant<0||variant>=FlightBlocks.types.size()||frames.length==0||
            frames.length%PoseTape.STRIDE!=0||frames.length>PoseTape.STRIDE*PoseTape.CAPACITY)return;
        var j=FlightBlocks.types.get(variant).get().create(level);
        if(j!=null)active=new ImpactView(j,t,frames);
    }
    static void clear(){active=null;}
    static void draw(GuiGraphics g,boolean flying){
        if(active==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level!=active.preview.level()){clear();return;}
        if(mc.screen!=null||Tactical.follow)return;
        if(active.started==0)active.started=Util.getMillis();
        float seconds=(Util.getMillis()-active.started)*.001f;
        int last=active.poses.length/PoseTape.STRIDE-1;
        if(seconds>last*.2f+1.6f){clear();return;}
        active.render(g,flying,Math.min(seconds*5,last),last);
    }
    private Quaternionf attitude(int i){
        return Jet.attitude(poses[i]*.01f,poses[i+1]*.01f,poses[i+2]*.01f);
    }
    private void render(GuiGraphics g,boolean flying,float frame,int last){
        int stride=PoseTape.STRIDE,i=(int)frame*stride,next=Math.min(i+stride,last*stride);
        float blend=frame-(int)frame;
        float progress=last==0?1:frame/last;
        preview.oldGear=preview.gear=(poses[i+3]+blend*(poses[next+3]-poses[i+3]))*.01f;
        preview.systems.wings=PoseTape.wings(poses,i);
        preview.systems.damage.previewTail(poses[i+7]);
        if(frame>=last)preview.systems.damage.marks=marks;
        var pose=attitude(i).slerp(attitude(next),blend);
        var q=new Quaternionf().rotateX(.63f).rotateY(1.03f+.38f*progress)
            .mul(attitude(last*stride).invert()).mul(pose);
        int width=Math.min(flying?g.guiWidth()/4:g.guiWidth()/2,200);
        int height=Math.min(width*2/3,g.guiHeight()/3);
        int left=5,top=flying?(g.guiHeight()-height)/2:8;
        float scale=Math.min(width/28f,height/23f);
        float cx=left+width*.5f,cy=top+height*.5f;
        var stack=g.pose();
        g.flush();
        g.enableScissor(left,top,left+width,top+height);
        stack.pushPose();
        try{
            g.fill(left,top,left+width,top+height,0xdb101e29);
            g.fill(left,top,left+width,top+1,0xff6694a7);
            g.flush();
            stack.pushPose();
            try{
                stack.translate(cx,cy,160);
                stack.scale(scale,-scale,scale);
                stack.mulPose(q);
                stack.translate(0,-Jet.AXIS,0);
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(preview)
                    .render(preview,0,1,stack,g.bufferSource(),LightTexture.FULL_BRIGHT);
                g.flush();
            }finally{stack.popPose();}
            stack.translate(0,0,320);
            var p=new HudInk(g);
            if(point!=null&&frame>=last-4){
                var pos=new Vector3f(point).rotate(q).mul(scale,-scale,scale);
                var from=new Vector3f(direction).rotate(q).mul(scale,-scale,scale);
                float x=cx+pos.x,y=cy+pos.y,remaining=last-frame;
                if(remaining>0)p.line(x+from.x*remaining*2,y+from.y*remaining*2,
                    x+from.x*(remaining+1)*2,y+from.y*(remaining+1)*2,1.8f,0xffffc075);
                else{
                    p.ring(x,y,5,0xffff674d);
                    p.ring(x,y,2,0xffffd383);
                }
            }
            float font=Math.min(.92f,width/152f);
            p.label(tr("replay")+"  ×0.25    "+poses[i+4]+"%",cx,top+3,font,0xffb5e3ee);
            if(frame>=last)p.label(label,cx,top+height-11,font,0xffffb377);
            g.fill(left,top+height-2,left+Math.round(width*progress),top+height,0xfff89e5e);
            g.flush();
        }finally{stack.popPose();g.disableScissor();}
    }
}
