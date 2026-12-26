package flightblocks;

import net.minecraft.core.BlockPos;
import ru.player.cruisemissiles.entity.Mavic3TEntity;

/** The native AMW entity remains the camera and pilot target for both variants. */
public interface DroneLink {
    static DroneLink of(Mavic3TEntity drone){return (DroneLink)drone;}
    BlockPos flightblocks$anchor();
    boolean flightblocks$cut();
    boolean flightblocks$static();
    void flightblocks$wire(BlockPos origin,boolean cut);
    void flightblocks$pulse();
    static boolean optical(Mavic3TEntity d){return d.isKvn() && of(d).flightblocks$anchor()!=null;}
    static boolean interference(Mavic3TEntity d){return d.isKvn() && !optical(d) && of(d).flightblocks$static();}
}
