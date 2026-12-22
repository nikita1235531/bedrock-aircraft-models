package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class AircraftEffects {
    static float aperture(int variant,float heat,float burn){
        if(variant==FlightBlocks.F22)return RaptorExhaust.opening(heat,burn);
        float range=switch(variant){case 0,1->.135f;case 2,3->.10f;case 7->.15f;default->.16f;};
        // Stay inside the original lip envelope at maximum opening.
        return 1-range*(1-EngineLights.ease(burn));
    }
    static float lip(int variant,float z,float pivot){
        if(variant==FlightBlocks.F22)return RaptorExhaust.travel(z-pivot);
        // Rafale's jet pivot is on the aft edge. Others are inside the bell.
        float end=variant==FlightBlocks.RAFALE?0:variant==2||variant==3?.34f:variant<2?.32f:.30f;
        return EngineLights.ease(1+(z-pivot-end)/.64f);
    }
    static boolean exterior(String n){
        return n.equals("airframe")||n.equals("pilot_shell_body")||n.equals("pilot_spine")
            ||n.startsWith("pilot_wing_")||n.startsWith("pilot_intake_")||n.startsWith("pilot_fairing_")
            ||n.startsWith("duct_")||n.startsWith("pilot_fin_")||n.startsWith("move_fb_tail_")
            ||n.startsWith("move_fb_rudder_")||n.startsWith("move_fb_ail")||n.startsWith("move_fb_flap_")
            ||n.startsWith("move_fb_canard_")||n.startsWith("move_fb_break_")||n.startsWith("move_fb_tip_")
            ||n.startsWith("move_fb_flex_")||n.startsWith("move_fb_midwing_")||n.startsWith("move_fb_sweep_")
            ||n.startsWith("move_fb_fold_")||n.startsWith("move_fb_brake_")||n.equals("move_fb_recess")
            ||n.startsWith("leading_edge_")||n.startsWith("aft_fairing_")||n.startsWith("strake_")
            ||n.equals("turtledeck")||n.equals("intake");
    }

    static boolean nozzle(String n){
        return n.startsWith("pilot_rim_")||n.startsWith("detail_pilot_rim_")||
            n.startsWith("move_fb_jet_")||n.startsWith("fine_exhaust_")||n.startsWith("rim_");
    }
    static int warm(int rgb,float glow){
        int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
        return 0xff000000|(r+(int)((255-r)*glow))<<16 | (int)(g+(152-g)*glow*.6f)<<8 | (int)(b*(1-.38f*glow));
    }
    static float mist(float speed,float g,boolean rain){
        return EngineLights.ease((speed-1.55f)/1.05f)*EngineLights.ease((Math.abs(g)-(rain?1.65f:2.8f))/3.1f);
    }
    // A soft translucent sheet starting at each leading edge. The reference
    // positions already include sweep, so it travels with the moving wing.
    static void condensation(Jet jet,PoseStack pose,VertexConsumer out,float time,float strength){
        if(strength<.01f||jet.systems.fold>.02f||jet.isInWater()||jet.onGround())return;
        WingDamage wing=WingDamage.layout(jet.variant);
        for(int side=0;side<2;side++){
            if(WingDamage.missing(jet.systems.wings,side))continue;
            double end=WingDamage.broken(jet.systems.wings,side)?wing.cut-.13:wing.span-.28;
            Vec3 from=jet.wingPoint(side,wing.root),to=jet.wingPoint(side,end);
            // Only 13 sections are needed. Reuse the shared rows of the sheet.
            float[] previous=new float[32],current=new float[32];
            for(int i=0;i<=12;i++){
                float u=i/12f;
                double r=wing.root+(end-wing.root)*u;
                double start=wing.leadingEdge(r);
                double sweep=wing==WingDamage.FENCER?from.z+u*(to.z-from.z)-(.38*r+1.85):0;
                for(int j=0;j<=7;j++){
                    float v=j/7f;
                    float cloud=(float)(Math.sin(u*Math.PI)*Math.sin(v*Math.PI));
                    float wave=(float)Math.sin(19*u+4*v-(jet.tickCount+time)*.37);
                    current[4*j]=(float)(from.x+u*(to.x-from.x));
                    current[4*j+1]=(float)from.y+(jet.load<0?-1:1)*(.18f+strength*cloud*(.32f+.05f*wave));
                    current[4*j+2]=(float)(start+sweep+.23+v*(.8+1.85*(1-u)));
                    current[4*j+3]=strength*cloud*(84+17*wave);
                    if(i==0||j==0)continue;
                    for(int k=0;k<4;k++){
                        float[] row=k==1||k==2?current:previous;
                        int index=4*(k>1?j:j-1);
                        out.addVertex(pose.last(),row[index],row[index+1],row[index+2])
                            .setColor(201,226,250,(int)row[index+3]);
                    }
                }
                float[] swap=previous;previous=current;current=swap;
            }
        }
    }

    // Additive projection onto visible, flat block tops only. No world edits.
    static void spill(Jet jet,JetRenderer.Part port,float time,float flame,PoseStack pose,MultiBufferSource buffers){
        if(flame<.02f||port==null)return;
        var level=jet.level();
        Vec3 origin=jet.getPosition(time);
        Vec3 center=origin.add(Jet.transform(new Vec3(port.x(),port.y(),port.z()+1.35),jet.rotation(time)));
        if(!level.hasChunkAt(BlockPos.containing(center)))return;
        var hit=level.clip(new ClipContext(center,center.add(0,-6,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,jet));
        if(hit.getType()!=HitResult.Type.BLOCK||hit.getDirection()!=Direction.UP)return;
        double floor=hit.getLocation().y;
        float gain=flame*EngineLights.ease((float)(6+floor-center.y)/4.3f);
        if(gain<.01f)return;
        var out=buffers.getBuffer(RenderType.lightning());
        var base=hit.getBlockPos();
        double radius=1.5+flame*1.35;
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            BlockPos block=base.offset(x,0,z);
            if(!level.hasChunkAt(block)||!level.getBlockState(block).isFaceSturdy(level,block,Direction.UP)
                ||!level.getBlockState(block.above()).isAir()||Math.abs(block.getY()+1-floor)>.01)continue;
            for(int i=0;i<4;i++){
                double px=block.getX()+(i>=2?1:0),pz=block.getZ()+(i==1||i==2?1:0);
                double dx=px-center.x,dz=pz-center.z;
                float mix=EngineLights.ease((float)(1-(dx*dx+dz*dz)/(radius*radius)));
                out.addVertex(pose.last(),(float)(px-origin.x),(float)(floor+.018-origin.y),(float)(pz-origin.z))
                    .setColor(255,131,55,(int)(gain*mix*103));
            }
        }
    }
}
