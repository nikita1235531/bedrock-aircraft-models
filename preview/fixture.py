from pathlib import Path
src=Path('src/flightblocks')
def add(name,key,s):
    p=src/(name+'.java')
    code=p.read_text()
    assert code.count(key)==1
    p.write_text(code.replace(key,key+s))
add('Jet','public void tick(){',"""
        if(!level().isClientSide){
            super.tick();
            float yaw=Shoot.angle;
            setRot(yaw,0);
            entityData.set(ATTITUDE,attitude(yaw,0,0));
            entityData.set(STATE,new Vector3f(0,0,.79f));
            entityData.set(MOTION,new Vector3f(0,3.8f,1));
            syncSystems();
            return;
        }
""")
add('Client','public static View view(Entity rider,boolean detached,boolean front,float t){',"""
        if(Shoot.wide && rider.getVehicle() instanceof Jet jet){
            if(Shoot.obj!=null){
                float yaw=Shoot.stage<4?136:106,pitch=Shoot.stage<4?24:8;
                var center=Shoot.obj.getPosition(t).add(0,0,Shoot.stage>=4?1:0);
                return new View(center.add(Vec3.directionFromRotation(pitch,yaw).scale(Shoot.stage==8?-13:Shoot.stage<4?-5.7:-6.6)),yaw,pitch,0);
            }
        }
""")
with open("build.gradle","a") as f:
    f.write("""
neoForge {
    mods {
        flightblocks { sourceSet sourceSets.main }
    }
    runs {
        client {
            client()
            programArguments.addAll('--width','1600','--height','900')
            jvmArgument '-Xmx4G'
        }
    }
}
""")




add('Missile','final class Missile extends Buk9M317MissileEntity {',"""
    void setFrame(int frame){tickCount=frame;entityData.set(LAUNCH_AGE,frame);}
""")
add('Missile','@Override public void tick(){',"""
        if(this==Shoot.obj){trail.sample(weapon,age(),position(),getYRot(),getXRot());return;}
""")
