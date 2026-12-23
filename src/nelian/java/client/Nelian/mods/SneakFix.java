package client.Nelian.mods;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;

/**
 * Vanilla bug: a short tap on sneak plays the camera animation twice. The server sends the local player's own pose
 * back, and with some ping "crouching" arrives when the player already stands again. The client works out standing and
 * crouching itself every tick, so that echo is dropped; every other pose (sleeping, dying ...) is still taken.
 */
public final class SneakFix {
    private SneakFix() { }

    public static List<SynchedEntityData.DataValue<?>> withoutOwnPose(Entity entity, List<SynchedEntityData.DataValue<?>> items) {
        if (entity != Minecraft.getInstance().player || !own(entity.getPose())) return items;
        List<SynchedEntityData.DataValue<?>> kept = null;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).value() instanceof Pose pose && own(pose)) {
                kept = new ArrayList<>(items);
                kept.remove(i);
                break;
            }
        }
        return kept == null ? items : kept;
    }

    private static boolean own(Pose pose) {
        return pose == Pose.STANDING || pose == Pose.CROUCHING;
    }
}
