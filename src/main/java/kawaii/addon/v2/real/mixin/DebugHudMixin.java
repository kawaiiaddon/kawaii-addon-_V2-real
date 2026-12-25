package kawaii.addon.v2.real.mixin;

import kawaii.addon.v2.real.modules.CoordSpoofer;
import kawaii.addon.v2.real.util.MathSecret;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.components.debug.DebugEntryPosition;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(DebugEntryPosition.class)
public class DebugHudMixin {

    @Unique
    private static float spoof(float num, float multiplier) {
        CoordSpoofer spoofer = Modules.get().get(CoordSpoofer.class);
        if (spoofer == null || !spoofer.isActive()) return num;

        int seed = spoofer.seed.get();
        float offset;

        if (spoofer.SpoofMode.get() == CoordSpoofer.mode.Static) {
            offset = MathSecret.transform(seed, multiplier);
        } else {
            offset = MathSecret.RandomTransform(seed);
        }

        return seed >= 0 ? num + offset : num - offset;
    }

    @Redirect(
        method = "lambda$display$0",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getX()D"),
        require = 0
    )
    private static double kawaii$spoofX(Entity entity) {
        return spoof((float) entity.getX(), 0.75f);
    }

    @Redirect(
        method = "lambda$display$0",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getZ()D"),
        require = 0
    )
    private static double kawaii$spoofZ(Entity entity) {
        return spoof((float) entity.getZ(), 1.25f);
    }
}
