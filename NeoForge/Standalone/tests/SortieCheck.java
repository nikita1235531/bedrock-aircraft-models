package flightblocks;

import static flightblocks.Sortie.*;

final class SortieCheck {
    static void run(){
        Sortie r=new Sortie(),wing=new Sortie();
        assert !r.start(0)&&!r.start(4)&&r.start(INTERCEPT);
        assert !r.start(PATROL)&&r.joinable();
        r.tick();r.down();
        assert r.phase==READY&&r.secondsLeft==75&&r.kills==0;
        r.launch();
        for(int i=0;i<199;i++)r.tick();
        assert r.joinable();
        r.tick();
        assert !r.joinable()&&r.secondsLeft==65;
        wing.xp=480;
        wing.mirror(r);
        assert wing.phase==FLYING&&wing.secondsLeft==65&&wing.xp==480;
        r.down();r.down();
        wing.mirror(r);
        assert r.kills==1&&r.phase==WON&&wing.phase==WON;
        assert r.settle()&&!r.settle()&&r.xp==100;
        assert wing.settle()&&!wing.settle()&&wing.xp==580&&rank(wing.xp)==2;
        r.cancel();
        assert r.phase==IDLE&&r.xp==100&&!r.settle();
        assert r.start(PATROL);
        r.launch();r.down();r.down();
        assert r.busy()&&r.kills==2;
        r.down();
        assert r.settle()&&r.xp==400;
        for(int mode=1;mode<=3;mode++){
            r.cancel();assert r.start(mode);r.launch();
            for(int t=1;t<duration(mode)*20;t++)r.tick();
            assert r.secondsLeft==1&&r.phase==FLYING;
            r.tick();assert r.phase==(mode==BREAKAWAY?WON:LOST);
        }
        r.cancel();assert r.start(BREAKAWAY);r.launch();r.fail();
        assert !r.settle()&&r.phase==LOST;
        var camera=new Pursuit();
        camera.update(true,200,-90,90,450);
        assert camera.orbit==175&&camera.tilt==-70&&camera.zoom>0&&camera.bank>0;
        for(int i=0;i<50;i++)camera.update(false,0,0,0,0);
        assert Math.abs(camera.orbit)<.01&&Math.abs(camera.tilt)<.01&&camera.bank<.01;
        assert Pursuit.input(1,100,true)==1&&Pursuit.input(-1,-100,false)==-1;
        Pursuit.enabled=false;
        assert Pursuit.input(0,9,false)==.5f;
        Pursuit.enabled=true;
        System.out.println("Sortie clocks, wingman sync, one-time XP, camera return and classic input OK");
    }
}
