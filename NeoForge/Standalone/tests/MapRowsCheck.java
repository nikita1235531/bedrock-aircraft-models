package flightblocks;

import java.util.*;

public final class MapRowsCheck {
    record D(int id,int kind,int distance){}
    static MapRows<D> rows(List<D> server,Set<Integer> local,List<D> foreign){
        return MapRows.merge(server,local,foreign,D::id,D::kind,Comparator.comparingInt(D::distance));
    }
    public static void main(String[] args) {
        for(int k=1;k<=6;k++){
            D own=new D(31,-k,30),other=new D(32,k,25),near=new D(32,k,13);
            var shot=List.of(own,other,own,new D(12,0,80));
            var loaded=rows(shot,Set.of(31),List.of(near));
            assert loaded.remoteOwn().isEmpty();
            assert loaded.foreign().equals(List.of(near));
            var unloaded=rows(shot,Set.of(),List.of());
            assert unloaded.remoteOwn().equals(List.of(own));
            assert unloaded.foreign().equals(List.of(other));
            var expired=rows(List.of(),Set.of(),List.of(near));
            assert expired.remoteOwn().isEmpty();
            assert expired.foreign().equals(List.of(near));
            assert rows(shot,Set.of(32),List.of()).foreign().isEmpty();
            assert rows(shot,Set.of(),List.of(new D(31,k,2))).foreign().equals(List.of(other));
        }
        var a=new D(1,-1,50);var b=new D(2,-2,8);var c=new D(3,-3,20);
        assert rows(List.of(a,b,c),Set.of(),List.of()).remoteOwn().equals(List.of(b,c,a));
        System.out.println("Map rows OK");
    }
}
