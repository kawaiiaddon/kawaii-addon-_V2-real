package kawaii.addon.v2.real.util;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;

import java.lang.reflect.Method;

public final class SoundUtils {

    private SoundUtils() {}

    private static Method forUIMethod;

    private static Method holderDirectMethod;

    private static boolean usesHolder;

    private static void resolve() {
        if (forUIMethod != null) return;

        Class<?> holderClass = null;
        try {
            holderClass = Class.forName("net.minecraft.core.Holder");
        } catch (Throwable ignored) { }

        Method soundEventVariant = null;
        Method holderVariant = null;

        for (Method m : SimpleSoundInstance.class.getMethods()) {
            if (!m.getName().equals("forUI")) continue;
            Class<?>[] params = m.getParameterTypes();
            if (params.length != 3) continue;
            if (params[1] != float.class || params[2] != float.class) continue;

            if (params[0] == SoundEvent.class) {
                soundEventVariant = m;
            } else if (holderClass != null && params[0].isAssignableFrom(holderClass)) {
                holderVariant = m;
            }
        }

        if (holderVariant != null) {
            forUIMethod = holderVariant;
            usesHolder = true;
            try {
                holderDirectMethod = holderClass.getMethod("direct", Object.class);
            } catch (Throwable ignored) { }
        } else if (soundEventVariant != null) {
            forUIMethod = soundEventVariant;
            usesHolder = false;
        } else {
            throw new RuntimeException("SHIT");
        }
    }

    public static SimpleSoundInstance createUISound(SoundEvent sound, float pitch, float volume) {
        resolve();
        try {
            if (usesHolder) {
                Object holder = holderDirectMethod.invoke(null, sound);
                return (SimpleSoundInstance) forUIMethod.invoke(null, holder, pitch, volume);
            }
            return (SimpleSoundInstance) forUIMethod.invoke(null, sound, pitch, volume);
        } catch (Throwable t) {
            throw new RuntimeException("FUCK", t);
        }
    }
}
