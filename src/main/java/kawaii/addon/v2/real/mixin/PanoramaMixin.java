package kawaii.addon.v2.real.mixin;

import kawaii.addon.v2.real.modules.KawaiiTweaks;
import kawaii.addon.v2.real.util.BackGroundUtil;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PanoramaRenderer.class)
public class PanoramaMixin {

    @Inject(
        method = "render",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void kawaii$overridePanorama3Arg(GuiGraphics guiGraphics, int i, int j, boolean bl, CallbackInfo ci) {
        kawaii$applyOverride(guiGraphics, ci);
    }

    @Unique
    private void kawaii$applyOverride(GuiGraphics graphics, CallbackInfo ci) {
        Modules modules = Modules.get();
        if (modules == null) return;

        KawaiiTweaks t = modules.get(KawaiiTweaks.class);
        if (t == null || !t.bgToggle()) return;
        ci.cancel();
        BackGroundUtil.render(graphics, graphics.guiWidth(), graphics.guiHeight());
    }
}
