package kawaii.addon.v2.real.modules;

import kawaii.addon.v2.real.KawaiiAddon;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;

public class HUDCensor extends Module {

    public HUDCensor() {
        super(KawaiiAddon.CATEGORY, "hud-censor", "Hides the 2b2t.org message & boss-bars.");
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public final Setting<Boolean> ab = sgGeneral.add(new BoolSetting.Builder()
        .name("action-bar")
        .defaultValue(true)
        .build()
    );

    public final Setting<Boolean> bb = sgGeneral.add(new BoolSetting.Builder()
        .name("boss-bar")
        .defaultValue(true)
        .build()
    );

    String filter = "";

    public boolean shouldHide(String text) {
        if (!isActive()) return false;
        return text.contains(filter);
    }
}
