package kawaii.addon.v2.real.mixin;

import kawaii.addon.v2.real.modules.HUDCensor;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {

    @Shadow @Final
    Map<UUID, LerpingBossEvent> events;

    @Unique
    private static boolean isTargetBoss(BossEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;

        if (event.getColor() == BossEvent.BossBarColor.PINK
            && event.getOverlay() == BossEvent.BossBarOverlay.PROGRESS
            && mc.level.dimension() == Level.END) {
            Component name = event.getName();
            if (name.getContents() instanceof TranslatableContents tc
                && tc.getKey().equals("entity.minecraft.ender_dragon")) {
                return true;
            }
            String text = name.getString();
            if (text.equals("Ender Dragon") || text.equals("末影龙")) return true;
        }

        if (event.getColor() == BossEvent.BossBarColor.PURPLE
            && event.getOverlay() == BossEvent.BossBarOverlay.PROGRESS) {
            String text = event.getName().getString();
            if (text.contains("Hotspot") || text.contains("hotspot")) return false;

            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof WitherBoss) return true;
            }
            Component name = event.getName();
            if (name.getContents() instanceof TranslatableContents tc
                && tc.getKey().equals("entity.minecraft.wither")) {
                return true;
            }
            return text.equals("Wither") || text.equals("凋灵");
        }
        return false;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void hideTargetBar(GuiGraphics guiGraphics, CallbackInfo ci) {
        Modules modules = Modules.get();
        if (modules == null) return;
        HUDCensor module = modules.get(HUDCensor.class);
        if (module == null || !module.bb.get() || !module.isActive()) return;

        for (LerpingBossEvent ev : this.events.values()) {
            if (isTargetBoss(ev)) {
                ci.cancel();
                return;
            }
        }
    }

    @Redirect(
        method = "render",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"
        )
    )
    private void skipTargetText(GuiGraphics g, Font font, Component str, int x, int y, int color) {
        Modules modules = Modules.get();
        if (modules != null) {
            HUDCensor module = modules.get(HUDCensor.class);
            if (module != null && module.bb.get() && module.isActive()) {
                for (LerpingBossEvent ev : this.events.values()) {
                    if (isTargetBoss(ev)
                        && ev.getName().getString().equals(str.getString())) {
                        return;
                    }
                }
            }
        }
        g.drawString(font, str, x, y, color); // 不再有 boolean 参数
    }
}
