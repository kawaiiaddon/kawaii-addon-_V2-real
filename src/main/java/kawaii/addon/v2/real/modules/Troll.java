package kawaii.addon.v2.real.modules;

import kawaii.addon.v2.real.KawaiiAddon;
import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.events.meteor.KeyInputEvent;
import meteordevelopment.meteorclient.events.meteor.MouseClickEvent;
import meteordevelopment.meteorclient.events.meteor.MouseScrollEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

import static kawaii.addon.v2.real.util.FilePath.space;

public class Troll extends Module {
    public Troll() {
        super(KawaiiAddon.CATEGORY, "troll", "Changes some stuff. :)");
    }

    private int ticksSinceLastInput = 0;
    private static final int IDLE_THRESHOLD = 2400;

    private static final String CHAT_TRIGGER = "i like turtles";
    private static final String CHAT_REPLY = "nya";
    private static final int REPLY_COOLDOWN = 40;
    private int replyCooldown = 0;

    @SuppressWarnings("unused")
    @EventHandler
    private void onKeyInput(KeyInputEvent event) {
        ticksSinceLastInput = 0;
    }

    @SuppressWarnings("unused")
    @EventHandler
    private void onMouseClick(MouseClickEvent event) {
        ticksSinceLastInput = 0;
    }

    @SuppressWarnings("unused")
    @EventHandler
    private void onMouseScroll(MouseScrollEvent event) {
        ticksSinceLastInput = 0;
    }

    @SuppressWarnings("unused")
    @EventHandler
    private void onReceiveMessage(ReceiveMessageEvent event) {
        if (mc.player == null) return;
        if (replyCooldown > 0) return;

        String message = event.getMessage().getString();
        String lower = message.toLowerCase(Locale.ROOT);

        if (!lower.contains(CHAT_TRIGGER)) return;

        String ownName = mc.player.getName().getString().toLowerCase(Locale.ROOT);
        if (lower.startsWith("<" + ownName + ">") || lower.startsWith(ownName + ":")) return;

        ChatUtils.sendPlayerMsg(CHAT_REPLY);
        replyCooldown = REPLY_COOLDOWN;
    }

    public enum Sound {
        TAKING_TOO_LONG("your_taking_too_long_event"),
        YOUR_LONG("your_long_event");
        public final SoundEvent sound;
        Sound(String soundEventName) {
            Identifier id = Identifier.fromNamespaceAndPath(space, soundEventName);
            this.sound = SoundEvent.createVariableRangeEvent(id);
        }
    }

    @SuppressWarnings("unused")
    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null) return;

        if (replyCooldown > 0) replyCooldown--;

        ticksSinceLastInput++;

        if (ticksSinceLastInput > 0 && ticksSinceLastInput % IDLE_THRESHOLD == 0) {
            Sound[] values = Sound.values();
            Sound soundToPlay = values[ThreadLocalRandom.current().nextInt(values.length)];

            double volume = 1.0;
            double pitch = 1.0;

            mc.getSoundManager().play(
                SimpleSoundInstance.forUI(
                    soundToPlay.sound, //todo : 'forUI(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent>, float, float)' in 'net.minecraft.client.resources.sounds.SimpleSoundInstance' cannot be applied to '(net.minecraft.sounds.SoundEvent, float, float)'
                    (float) pitch,
                    (float) volume
                )
            );
        }
    }
}
