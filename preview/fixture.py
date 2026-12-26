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
            entityData.set(MOTION,new Vector3f(0,0,1));
            syncSystems();
            return;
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
            programArguments.addAll('--width','1280','--height','720')
            jvmArgument '-Xmx4G'
        }
    }
}
""")



add('Missile','final class Missile extends Entity {','\n    void setFrame(int frame){entityData.set(AGE,frame);}')
