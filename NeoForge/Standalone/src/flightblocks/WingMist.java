package flightblocks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Soft layers in wing space. The render thread only needs two rows of the surface at a time. */
final class WingMist {
    private static final RenderType MIST=RenderType.entityTranslucent(FlightBlocks.id("textures/wing_mist.png"));
    private static final int STRIDE=6;
    private static final float[] A=new float[9*STRIDE],B=new float[9*STRIDE];

    private static void point(float[] row,int j,float x,float y,float z,float u,float v,float alpha){
        int i=j*STRIDE;
        row[i]=x;row[i+1]=y;row[i+2]=z;row[i+3]=u;row[i+4]=v;row[i+5]=alpha;
    }
    private static void strip(PoseStack pose,VertexConsumer out,int light,float[] prev,float[] row,int count){
        for(int j=0;j<count;j++)for(int k=0;k<4;k++){
            float[] a=k==1||k==2?row:prev;
            int n=(j+(k>1?1:0))*STRIDE;
            out.addVertex(pose.last(),a[n],a[n+1],a[n+2])
                .setColor(233,242,250,Math.clamp((int)a[n+5],0,255)).setUv(a[n+3],a[n+4])
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,1,0);
        }
    }
    static void draw(Jet jet,PoseStack pose,MultiBufferSource buffers,int light,float t,float mist,float shock,boolean close){
        if(jet.onGround()||jet.isInWater()||jet.systems.fold>.02f)return;
        var out=buffers.getBuffer(MIST);
        float time=(jet.tickCount%2000)+t;
        if(shock>0)cone(pose,out,light,shock,time,close?28:14);
        if(mist<=.01f)return;
        var wing=WingDamage.layout(jet.variant);
        int cols=close?12:6,rows=close?8:4;
        for(int side=0;side<2;side++){
            if(WingDamage.missing(jet.systems.wings,side))continue;
            double end=WingDamage.broken(jet.systems.wings,side)?wing.cut-.13:wing.span-.28;
            var root=jet.wingPoint(side,wing.root);
            var tip=jet.wingPoint(side,end);
            float sign=jet.load<0?-1:1;
            for(int layer=0;layer<(close?2:1);layer++){
                float[] prev=A,row=B;
                for(int i=0;i<=cols;i++){
                    float u=(float)i/cols;
                    double radius=wing.root+(end-wing.root)*u;
                    double edge=wing==WingDamage.FLANKER?.70*radius-1.95:wing.leadingEdge(radius);
                    if(wing==WingDamage.FENCER)edge+=root.z+u*(tip.z-root.z)-(.38*radius+1.85);
                    float x=(float)(root.x+u*(tip.x-root.x));
                    for(int j=0;j<=rows;j++){
                        float v=(float)j/rows;
                        float falloff=Mth.sin(u*Mth.PI)*Mth.sin(v*Mth.PI);
                        float wave=Mth.sin(u*19+v*5-time*.42f+layer);
                        float depth=.15f+mist*falloff*(.23f+.23f*layer+.07f*wave);
                        point(row,j,x,(float)root.y+sign*depth,(float)edge+.12f+v*(.94f+2.35f*(1-u)),
                            u+layer*.37f,v*.8f-time*(.055f+.015f*layer),mist*falloff*(close?112:152));
                    }
                    if(i>0)strip(pose,out,light,prev,row,rows);
                    float[] swap=prev;prev=row;row=swap;
                }
            }
            if(!close)continue;
            // Two crossing wisps dissolve down the wake without spawning cloud particles.
            for(int axis=0;axis<2;axis++){
                float[] prev=A,row=B;
                for(int i=0;i<=10;i++){
                    float f=i*.1f;
                    float curve=Mth.sin(7*f-time*.5f)*f*.1f;
                    for(int j=-1;j<=1;j++){
                        float width=(.048f+f*.23f)*j;
                        point(row,j+1,(float)tip.x+(axis==0?width:curve),(float)tip.y+sign*(.09f+curve)+(axis==1?width:0),
                            (float)tip.z+7*f,f-time*.1f,.5f+j*.14f,j==0?mist*(1-f)*Math.min(i,1)*145:0);
                    }
                    if(i>0)strip(pose,out,light,prev,row,2);
                    float[] swap=prev;prev=row;row=swap;
                }
            }
        }
    }
    private static void cone(PoseStack pose,VertexConsumer out,int light,float shock,float time,int count){
        float[] prev=A,row=B;
        for(int i=0;i<=count;i++){
            float u=(float)i/count,a=u*Mth.TWO_PI;
            for(int j=0;j<=6;j++){
                float v=j/6f,r=1.1f+(1-shock)*3.2f+v*3.1f;
                point(row,j,r*Mth.cos(a),(float)Jet.AXIS+r*Mth.sin(a),v*4.2f+3-5*shock,
                    u*2,v-time*.05f,172*Mth.sin(v*Mth.PI)*Mth.sin(shock*Mth.PI));
            }
            if(i>0)strip(pose,out,light,prev,row,6);
            float[] swap=prev;prev=row;row=swap;
        }
    }
}
