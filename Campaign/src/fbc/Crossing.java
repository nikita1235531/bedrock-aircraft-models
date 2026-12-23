package fbc;

final class Crossing {
    enum Material { DECK,MARK,CONCRETE,STEEL,LIGHT,RAIL }
    interface Writer { void put(int y, Material m); }
    static void column(int z,Terrain.Land land,Writer out){
        int a=Math.abs(land.lane()), p=z-Terrain.FIRST;
        if(!land.bridge())return;
        if(Math.floorMod(p+24,48)<5&&a>=3&&a<=6||Terrain.pier(z)&&a<=6)
            for(int y=land.y()+1;y<=94;y++)out.put(y,Material.CONCRETE);
        out.put(94,Material.STEEL);
        out.put(95,Material.CONCRETE);
        out.put(96,a==6||a==0&&p%16<7?Material.MARK:a>=7?Material.CONCRETE:Material.DECK);
        if(a==8){
            out.put(97,Material.RAIL);
            int h=Terrain.arch(z);
            if(p%8==0)for(int y=97;y<96+h;y++)out.put(y,Material.STEEL);
            for(int y=96+h;y<=97+h;y++)out.put(y,Material.STEEL);
            if(p%32==0)out.put(98+h,Material.LIGHT);
        }
        if(p%112==56)out.put(118,Material.STEEL);
    }
}
