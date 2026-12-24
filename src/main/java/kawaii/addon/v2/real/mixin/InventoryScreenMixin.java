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

import java.lang.reflect.Method;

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

    //26.4 & 26.4.1
    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V",
        at = @At("TAIL"),
        require = 0
    )
    private void kawaii$renderBottomRightImage_26_4(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        kawaii$renderBottomRightImage(graphics);
    }

    //26.1.2, 26.2, 26.3
    @Inject(
        method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V",
        at = @At("TAIL"),
        require = 0
    )
    private void kawaii$renderBottomRightImage_26_3(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
        kawaii$renderBottomRightImage(graphics);
    }

    @Unique
    private void kawaii$renderBottomRightImage(GuiGraphicsExtractor graphics) {
        KawaiiTweaks tweaks = Modules.get().get(KawaiiTweaks.class);
        if (tweaks == null || tweaks.wmToggle()) return;

        InventoryScreen self = (InventoryScreen) (Object) this;

        int x = self.width  - IMAGE_WIDTH  - MARGIN;
        int y = self.height - IMAGE_HEIGHT - MARGIN;

        blitReflectively(graphics, getGuiTexturedPipeline(),
            x, y);
    }

    @Unique
    private static Object getGuiTexturedPipeline() {
        try {
            return Class.forName("net.minecraft.client.gui.GuiPipeline")
                .getField("TEXTURED")
                .get(null);
        } catch (Throwable ignored) { }

        String[] renderPipelineClasses = {
            "net.minecraft.client.renderer.RenderPipelines"
        };
        for (String className : renderPipelineClasses) {
            try {
                return Class.forName(className)
                    .getField("GUI_TEXTURED")
                    .get(null);
            } catch (Throwable ignored) { }
        }

        throw new RuntimeException("SHIT");
    }

    @Unique
    private static void blitReflectively(GuiGraphicsExtractor graphics, Object pipeline, int x, int y) {
        for (Method m : GuiGraphicsExtractor.class.getMethods()) {
            if (!m.getName().equals("blit")) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length != 10) continue;
            if (!params[0].isInstance(pipeline)) continue;
            if (!params[1].equals(Identifier.class)) continue;
            if (params[2] != int.class || params[3] != int.class) continue;
            if (params[4] != float.class || params[5] != float.class) continue;
            if (params[6] != int.class || params[7] != int.class) continue;
            if (params[8] != int.class || params[9] != int.class) continue;
            try {
                m.invoke(graphics, pipeline, InventoryScreenMixin.MY_IMAGE, x, y,
                    0.0F, 0.0F, InventoryScreenMixin.IMAGE_WIDTH, InventoryScreenMixin.IMAGE_HEIGHT, InventoryScreenMixin.IMAGE_WIDTH, InventoryScreenMixin.IMAGE_HEIGHT);
                return;
            } catch (Throwable ignored) { }
        }
        for (Method m : GuiGraphicsExtractor.class.getMethods()) {
            if (!m.getName().equals("blit")) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length != 8) continue;
            if (!params[0].isInstance(pipeline)) continue;
            if (!params[1].equals(Identifier.class)) continue;
            if (params[2] != int.class || params[3] != int.class) continue;
            if (params[4] != float.class || params[5] != float.class) continue;
            if (params[6] != int.class || params[7] != int.class) continue;
            try {
                m.invoke(graphics, pipeline, InventoryScreenMixin.MY_IMAGE, x, y,
                    0.0F, 0.0F, InventoryScreenMixin.IMAGE_WIDTH, InventoryScreenMixin.IMAGE_HEIGHT);
                return;
            } catch (Throwable ignored) { }
        }
        throw new RuntimeException("FUCK");
    }
}
