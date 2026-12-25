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
            float yaw=Shoot.second?111:180,pitch=Shoot.second?5:12;
            Vec3 center=jet.getPosition(t).add(0,1.4,Shoot.second?-5:6);
            return new View(center.add(Vec3.directionFromRotation(pitch,yaw).scale(Shoot.second?-16:-22)),yaw,pitch,0);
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


add('CombatParticles','if(particle!=null){','\n            if(mc.level.getGameTime()%73==0) System.out.println("PREVIEW particle "+particle.getClass()+" "+size);')
