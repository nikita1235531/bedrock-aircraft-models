package flightblocks;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Intersectionf;
import org.joml.Vector3f;
import java.util.*;

/** Project local impact points onto the nearest exterior triangle once, outside the draw loop. */
final class Scorch {
    private static final ResourceLocation WHITE=ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");
    private static final int[] TONES={0,0xff5d5660,0xff38363a,0xff19181c,0xff090b12,0xffb6ada2};
    private static final String[] STAMP={"0010100","0122010","1223521","0134432","1234320","0023210","0101001"};
    private record Patch(JetRenderer.Part part,Vector3f at,Vector3f normal,Vector3f u,Vector3f v){}
    private final Map<Integer,Patch> cached=new LinkedHashMap<>();
    private static Vector3f get(float[] v,int i,Vector3f p){return p.set(v[i],v[i+1],v[i+2]);}
    private static Patch project(int mark,Collection<JetRenderer.Part> skin){
        var hit=new Vector3f(AirframeDamage.coordinate(mark,0),AirframeDamage.coordinate(mark,1),AirframeDamage.coordinate(mark,2));
        Vector3f a=new Vector3f(),b=new Vector3f(),c=new Vector3f(),point=new Vector3f(),best=new Vector3f(),normal=new Vector3f();
        JetRenderer.Part closest=null;
        float min=5;
        for(var part:skin){
            String name=part.name();
            if(!AircraftEffects.exterior(name)||name.contains("breakcap")||part.material()!=0)continue;
            float[] data=part.vertices();
            for(int i=0;i<data.length;i+=36){
                get(data,i,a);
                for(int k=9;k<=18;k+=9){
                    get(data,i+k,b);get(data,i+k+9,c);
                    Intersectionf.findClosestPointOnTriangle(a,b,c,hit,point);
                    float d=point.distanceSquared(hit);
                    if(!(d<min))continue;
                    b.sub(a).cross(c.sub(a));
                    if(b.lengthSquared()<1e-10f)continue;
                    normal.set(b).normalize();
                    if(normal.dot(data[i+5],data[i+6],data[i+7])<0)normal.negate();
                    best.set(point);min=d;closest=part;
                }
            }
        }
        if(min==5)return null;
        var u=new Vector3f(0,1,0);
        if(Math.abs(normal.y)>.9f)u.set(0,0,1);
        u.cross(normal).normalize().rotateAxis((mark&3)*1.5707963f,normal.x,normal.y,normal.z);
        var v=new Vector3f(normal).cross(u);
        float size=.035f+(mark>>>30)*.013f;
        return new Patch(closest,best.fma(.012f,normal),normal,u.mul(size),v.mul(size));
    }
    void render(Jet j,JetRenderer renderer,float time,PoseStack pose,MultiBufferSource buffers,int light){
        if(j.systems.damage.marks.length==0)return;
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for(int mark:j.systems.damage.marks){
            if(!cached.containsKey(mark)){
                if(cached.size()>=256)cached.remove(cached.keySet().iterator().next());
                cached.put(mark,project(mark,renderer.parts.values()));
            }
            Patch p=cached.get(mark);
            if(p==null)continue;
            pose.pushPose();
            if(!renderer.apply(pose,p.part,j,time,0)){pose.popPose();continue;}
            for(int y=0;y<7;y++)for(int x=0;x<7;x++){
                int color=TONES[STAMP[y].charAt(x)-'0'];
                if(color==0)continue;
                for(int i=0;i<4;i++){
                    float a=x-3.5f+(i==1||i==2?1:0),b=y-3.5f+(i>1?1:0);
                    out.addVertex(pose.last(),p.at.x+a*p.u.x+b*p.v.x,p.at.y+a*p.u.y+b*p.v.y,p.at.z+a*p.u.z+b*p.v.z)
                        .setColor(color).setUv(.5f,.5f).setLight(light).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setNormal(pose.last(),p.normal.x,p.normal.y,p.normal.z);
                }
            }
            pose.popPose();
        }
    }
}
