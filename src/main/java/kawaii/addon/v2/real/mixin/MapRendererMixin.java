package kawaii.addon.v2.real.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import kawaii.addon.v2.real.modules.MapCensor;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.renderer.MapRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.MapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MapRenderer.class)
public class MapRendererMixin {

    //26.4 & 26.4.1
    @Inject(
        method = "submit",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void kawaii$renderWithState(MapRenderState mapRenderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, boolean showOnlyFrame, int lightCoords, CallbackInfo ci) {
        kawaii$applyOverride(poseStack, submitNodeCollector, lightCoords, ci);
    }

    //26.1.2, 26.2, 26.3
    @Inject(
        method = "render",
        at = @At("HEAD"),
        cancellable = true,
        require = 0
    )
    private void kawaii$renderWithStateNoFrame(MapRenderState mapRenderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, boolean showOnlyFrame, int lightCoords, CallbackInfo ci) {
        kawaii$applyOverride(poseStack, submitNodeCollector, lightCoords, ci);
    }

    @Unique
    private void kawaii$applyOverride(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, CallbackInfo ci) {
        Modules modules = Modules.get();
        if (modules == null) return;

        MapCensor module = modules.get(MapCensor.class);
        if (module == null || !module.isActive()) return;

        // Cancel the real map so it doesn't leak coordinates
        ci.cancel();

        // Use submitCustomGeometry like the vanilla code does
        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.text(module.getTexture()), (pose, buffer) -> {
            buffer.addVertex(pose, 0.0F, 128.0F, -0.01F).setColor(-1).setUv(0.0F, 1.0F).setLight(lightCoords);
            buffer.addVertex(pose, 128.0F, 128.0F, -0.01F).setColor(-1).setUv(1.0F, 1.0F).setLight(lightCoords);
            buffer.addVertex(pose, 128.0F, 0.0F, -0.01F).setColor(-1).setUv(1.0F, 0.0F).setLight(lightCoords);
            buffer.addVertex(pose, 0.0F, 0.0F, -0.01F).setColor(-1).setUv(0.0F, 0.0F).setLight(lightCoords);
        });
    }
}
