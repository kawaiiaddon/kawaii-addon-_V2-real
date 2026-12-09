package kawaii.addon.v2.real.mixin;

import kawaii.addon.v2.real.modules.KawaiiTweaks;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static kawaii.addon.v2.real.util.FilePath.space;

@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {

    @Unique
    private static final Identifier MY_IMAGE = Identifier.fromNamespaceAndPath(space, "/icon/watermark.png");
    @Unique
    private static final int IMAGE_WIDTH = 160;
    @Unique
    private static final int IMAGE_HEIGHT = 64;
    @Unique
    private static final int MARGIN = 8;

    //todo : add inject for 26.4
    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        at = @At("TAIL")
    )
    private void kawaii$renderBottomRightImage(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        KawaiiTweaks tweaks = Modules.get().get(KawaiiTweaks.class);
        if (tweaks == null || tweaks.wmToggle()) {
            return;
        }

        InventoryScreen self = (InventoryScreen) (Object) this;

        int x = self.width  - IMAGE_WIDTH  - MARGIN;
        int y = self.height - IMAGE_HEIGHT - MARGIN;

        graphics.blit(
            net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, //todo : fix in 26.4 is removed
            MY_IMAGE,
            x, y,
            0.0F, 0.0F,
            IMAGE_WIDTH, IMAGE_HEIGHT,
            IMAGE_WIDTH, IMAGE_HEIGHT,
            IMAGE_WIDTH, IMAGE_HEIGHT
        );
    }
}
