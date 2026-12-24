package flightblocks;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;

final class TrolleyCheck {
    private static com.google.gson.JsonObject read(String path)throws Exception{
        try(var stream=TrolleyCheck.class.getResourceAsStream("/"+path+".json")){
            return JsonParser.parseReader(new InputStreamReader(stream)).getAsJsonObject();
        }
    }
    static void run() throws Exception{
        var states=read("assets/flightblocks/blockstates/store_cart").getAsJsonObject("variants");
        for(String facing:new String[]{"north","east","south","west"})
            assert states.getAsJsonObject("facing="+facing).get("model").getAsString().equals("flightblocks:block/store_cart");
        var model=read("assets/flightblocks/models/block/store_cart");
        assert !model.getAsJsonArray("elements").isEmpty();
        for(var element:model.getAsJsonArray("elements")){
            var box=element.getAsJsonObject();
            for(int i=0;i<3;i++){
                double a=box.getAsJsonArray("from").get(i).getAsDouble(),b=box.getAsJsonArray("to").get(i).getAsDouble();
                assert 0<=a&&a<b&&b<=16;
            }
        }
        var pool=read("data/flightblocks/loot_table/blocks/store_cart").getAsJsonArray("pools").get(0).getAsJsonObject();
        assert pool.getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString().equals("flightblocks:store_cart");
        System.out.println("Decorative trolley facing, model bounds and drop OK");
    }
}
