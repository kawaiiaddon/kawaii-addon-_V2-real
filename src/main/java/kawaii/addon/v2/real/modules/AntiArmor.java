package kawaii.addon.v2.real.modules;

import kawaii.addon.v2.real.KawaiiAddon;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.combat.AutoArmor;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public class AntiArmor extends Module {

    public AntiArmor() {
        super(KawaiiAddon.CATEGORY, "anti-armor", "Removes your armor.");
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> delay = sgGeneral.add(new IntSetting.Builder()
        .name("delay")
        .defaultValue(1)
        .min(0)
        .sliderMax(5)
        .build()
    );

    private final Setting<Boolean> disable = sgGeneral.add(new BoolSetting.Builder()
        .name("disable-auto-armor")
        .defaultValue(true)
        .build()
    );

    private final EquipmentSlot[] armorSlots = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET
    };

    private int timer;

    AutoArmor module = Modules.get().get(AutoArmor.class);

    @Override
    public void onActivate() {
        if (disable.get()) {
            if (module != null && module.isActive()) {
                module.disable();
            }
        }

        timer = 0;

        if (mc.player == null) return;

        for (EquipmentSlot slot : armorSlots) {
            unequip(slot);
        }

        toggle();
    }

    @SuppressWarnings("unused")
    @EventHandler
    private void onPreTick(TickEvent.Pre ignoredEvent) {
        if (mc.player == null) return;

        if (timer > 0) {
            timer--;
            toggle();
        }

        for (EquipmentSlot slot : armorSlots) {
            if (timer > 0) break;
            unequip(slot);
        }
    }

    private void unequip(EquipmentSlot slot) {
        assert mc.player != null;
        ItemStack equipped = mc.player.getItemBySlot(slot);
        if (equipped.isEmpty()) return;
        if (!isArmor(equipped)) return;

        int targetSlot = findEmptySlot();
        if (targetSlot == -1) return;

        InvUtils.move().fromArmor(slot.getIndex()).to(targetSlot);
        timer = delay.get();
    }

    private int findEmptySlot() {
        assert mc.player != null;
        int size = mc.player.getInventory().getNonEquipmentItems().size();
        for (int i = 0; i < size; i++) {
            if (mc.player.getInventory().getItem(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private boolean isArmor(ItemStack stack) {
        return stack.is(ItemTags.FOOT_ARMOR)
            || stack.is(ItemTags.LEG_ARMOR)
            || stack.is(ItemTags.CHEST_ARMOR)
            || stack.is(ItemTags.HEAD_ARMOR);
    }
}
