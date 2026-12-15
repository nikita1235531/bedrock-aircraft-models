package flightblocks;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Sample the solid brown core of the AMW shard sprite, excluding its transparent border. */
record DebrisUV(VertexConsumer out) implements VertexConsumer {
    static float coordinate(float value){
        return (6.5f+2f*Math.clamp(value,0f,1f))/16f;
    }
    public VertexConsumer addVertex(float x,float y,float z){out.addVertex(x,y,z);return this;}
    public VertexConsumer setColor(int r,int g,int b,int a){out.setColor(r,g,b,a);return this;}
    public VertexConsumer setUv(float u,float v){out.setUv(coordinate(u),coordinate(v));return this;}
    public VertexConsumer setUv1(int u,int v){out.setUv1(u,v);return this;}
    public VertexConsumer setUv2(int u,int v){out.setUv2(u,v);return this;}
    public VertexConsumer setNormal(float x,float y,float z){out.setNormal(x,y,z);return this;}
}
