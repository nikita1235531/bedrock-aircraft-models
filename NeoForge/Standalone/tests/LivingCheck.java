package flightblocks;

final class LivingCheck {
    static void run(){
        var profiles=new java.util.HashSet<Handling>();
        for(int i=0;i<10;i++)profiles.add(Handling.of(i));
        assert profiles.size()==8;
        assert Handling.pitchBoost(4,1,1)>Handling.pitchBoost(4,5,1);
        assert Handling.pitchBoost(2,6,1)<Handling.pitchBoost(2,2,1);
        for(int i=0;i<10;i++){
            assert Handling.chute(i,true,true,0,2)==(i==2||i==3||i==6);
            assert !Handling.chute(i,false,true,0,2);
            assert !Handling.chute(i,true,true,1,2);
        }
        for(var w:Weapon.values()){
            int load=0;
            for(int n=1;n<=4;n++){
                load=CartLoad.push(load,w);
                assert CartLoad.at(load,0)==w&&CartLoad.size(load)==n;
            }
            assert CartLoad.push(load,Weapon.R73)==load;
            var data=new net.minecraft.nbt.CompoundTag();
            data.putInt("Cargo",load);
            load=data.getInt("Cargo");
            for(int n=4;n>0;n--){
                assert CartLoad.at(load,0)==w&&CartLoad.size(load)==n;
                load>>>=8;
            }
            assert CartLoad.size(load)==0&&CartLoad.at(load,0)==null;
        }
        int mixed=CartLoad.push(CartLoad.push(0,Weapon.AIM9),Weapon.R73);
        assert CartLoad.at(mixed,0)==Weapon.R73&&CartLoad.at(mixed>>>8,0)==Weapon.AIM9;
        System.out.println("Eight handling profiles, drag chute and cargo round trips OK");
    }
}
