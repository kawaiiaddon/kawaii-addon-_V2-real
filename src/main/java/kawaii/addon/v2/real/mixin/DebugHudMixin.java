package kawaii.addon.v2.real.mixin;

import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.client.gui.components.debug.DebugColumn;
import net.minecraft.client.gui.components.debug.DebugGroupContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import kawaii.addon.v2.real.modules.CoordSpoofer;
import kawaii.addon.v2.real.util.MathSecret;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Locale;

@Mixin(DebugScreenOverlay.class)
public class DebugHudMixin {

    @Unique
    private float spoof(float num, float multiplier) {
        CoordSpoofer spoofer = Modules.get().get(CoordSpoofer.class);
        if (spoofer == null) return num;

        int seed = spoofer.seed.get();
        float offset = 0;

        if (spoofer.SpoofMode.get() == CoordSpoofer.mode.Static) {
            offset = MathSecret.transform(seed, multiplier);
        } else if (spoofer.SpoofMode.get() == CoordSpoofer.mode.Random) {
            offset = MathSecret.RandomTransform(seed);
        }

        return seed >= 0 ? num + offset : num - offset;
    }

    @Unique
    private void kawaii$spoofLines(List<String> lines) {
        CoordSpoofer mod = Modules.get().get(CoordSpoofer.class);
        if (mod == null || !mod.isActive()) return;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (!line.contains("XYZ: ")) continue;

            String coords = line.substring(line.indexOf("XYZ: ") + 5);
            String[] pos = coords.split(" / ");
            if (pos.length < 3) continue;

            try {
                float x = Float.parseFloat(pos[0]);
                float y = Float.parseFloat(pos[1]);
                float z = Float.parseFloat(pos[2]);

                lines.set(i, String.format(
                    Locale.ROOT,
                    "XYZ: %.3f / %.5f / %.3f",
                    spoof(x, 0.75f),
                    y,
                    spoof(z, 1.25f)
                ));
            } catch (NumberFormatException ignored) {}
        }
    }

    @Redirect(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/debug/DebugColumn;add(Lnet/minecraft/client/gui/components/debug/DebugGroupContents;Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;I)V"
        ),
        require = 0
    )
    private void kawaii$spoofColumnAdd(DebugColumn column, DebugGroupContents contents, GuiGraphicsExtractor graphics, Font font, int scaledScreenWidth) {
        kawaii$spoofLines(contents.lines());
    }
}
