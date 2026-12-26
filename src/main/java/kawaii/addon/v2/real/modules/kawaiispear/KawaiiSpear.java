package kawaii.addon.v2.real.modules.kawaiispear;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;
import meteordevelopment.meteorclient.events.entity.player.PlayerMoveEvent;
import meteordevelopment.meteorclient.events.game.GameLeftEvent;
import meteordevelopment.meteorclient.events.packets.PacketEvent.Receive;
import meteordevelopment.meteorclient.events.packets.PacketEvent.Send;
import meteordevelopment.meteorclient.events.packets.PacketEvent.Sent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent.Post;
import meteordevelopment.meteorclient.events.world.TickEvent.Pre;
import meteordevelopment.meteorclient.mixininterface.IVec3d;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.EnumSetting.Builder;
import meteordevelopment.meteorclient.systems.friends.Friends;
// Phantom Spear 1.10.0 by Arsonist-567, decompiled from the released jar
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.utils.entity.EntityUtils;
import meteordevelopment.meteorclient.utils.entity.SortPriority;
import meteordevelopment.meteorclient.utils.entity.TargetUtils;
import meteordevelopment.meteorclient.utils.misc.Keybind;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.meteorclient.utils.world.TickRate;
import meteordevelopment.orbit.EventHandler;

public class KawaiiSpear extends Module {
   private static final List<Item> TRICK_ITEMS = List.of(
      Items.ENCHANTED_GOLDEN_APPLE,
      Items.GOLDEN_APPLE,
      Items.SHIELD,
      Items.SPYGLASS,
      Items.HONEY_BOTTLE,
      Items.CHORUS_FRUIT,
      Items.POTION
   );
   private static final double SPEAR_PACKET_REACH = 7.0;
   private static final double MIN_REACH = 2.1;
   private static final double EXACT_MIN_REACH = 2.0;
   private static final double HALF_WIDTH = 0.3;
   private static final double MAX_REACH = 4.35;
   private static final double CRYSTAL_RANGE = 12.0;
   private static final int AIM_TICKS = 3;
   private static final double[] LEADS = new double[]{0.0, 0.3, -0.3, 0.6, -0.6, 1.0};
   private static final double[] LEAD_START = new double[]{0.6, 0.45, 0.45, 0.35, 0.3, 0.3};
   private static final double FAST = 0.35;
   private static final double LINE_REACH = 3.3;
   private static final double FREE_TRIP = 15.5;
   private static final double LONGEST_TRIP = 16.4;
   private static final double CHASE_FAST = 9.5;
   private static final double CHASE_FAST_START = 12.0;
   private static final double CHASE_SLOW_START = 17.5;
   private static final double NEAR = 13.0;
   private static final double QUEUE = 25.0;
   private static final double EARLY = 60.0;
   private static final double MOVES_PER_SECOND = 55.0;
   private static final int[] PITCHES = new int[]{0, 30, -30, 60, -60, 85, -85};
   private final SettingGroup sgGeneral = this.settings.getDefaultGroup();
   private final SettingGroup sgSpeed = this.settings.createGroup("Hit Speed");
   private final SettingGroup sgRange = this.settings.createGroup("Range");
   private final SettingGroup sgWalls = this.settings.createGroup("Through Blocks");
   private final SettingGroup sgFlight = this.settings.createGroup("W and S Flight");
   private final SettingGroup sgServer = this.settings.createGroup("Server Limits");
   private final SettingGroup sgTarget = this.settings.createGroup("Targeting");
   private final SettingGroup sgRender = this.settings.createGroup("Render");
   private final Setting<KawaiiSpear.Mode> mode = this.sgGeneral
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("mode"))
                  .description(
                     "Ghost: you float in place and only the spear goes to the target. HitAndRun: hold W to fly in, hit, back off and come in again. StayClose: hold W to stay right next to the target."
                  ))
               .defaultValue(KawaiiSpear.Mode.Ghost))
            .build()
      );
   private final Setting<Keybind> modeKey = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)new meteordevelopment.meteorclient.settings.KeybindSetting.Builder()
                     .name("swap-mode-key"))
                  .description("Swaps between Ghost and HitAndRun while you fight."))
               .defaultValue(Keybind.none()))
            .action(this::swapMode)
            .build()
      );
   private final Setting<KawaiiSpear.Attack> attack = this.sgGeneral
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("attack"))
                  .description(
                     "For Ghost and StayClose. Jab: there and back inside one server tick. Charged: far more damage, but the server has you next to the target for about one tick."
                  ))
               .defaultValue(KawaiiSpear.Attack.Charged))
            .build()
      );
   private final Setting<Boolean> autoSwap = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("auto-swap"))
                  .description("Swaps to the right weapon in your hotbar when there is a target."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> autoCharge = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("auto-charge"))
                     .description("Holds right click for you and recharges when the charge runs out."))
                  .defaultValue(true))
               .visible(() -> this.attackType() == KawaiiSpear.Attack.Charged))
            .build()
      );
   private final Setting<Boolean> onlyOnClick = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("only-on-click"))
                  .description("Only hits while you hold left click."))
               .defaultValue(false))
            .build()
      );
   private final Setting<Boolean> hover = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("hover"))
                  .description("Holds you still in the air whenever you are not pressing a movement key."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> autoGlide = this.sgGeneral
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("auto-glide"))
                     .description("Opens your elytra when you are hovering and it is not open yet."))
                  .defaultValue(true))
               .visible(this.hover::get))
            .build()
      );
   private final Setting<Integer> earlyTicks = this.sgSpeed
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                     .name("early-ticks"))
                  .description("Jabs this many ticks before the cooldown is full. The server allows up to 5. Earlier is faster, but each jab is a bit weaker."))
               .defaultValue(4))
            .range(0, 5)
            .sliderRange(0, 5)
            .build()
      );
   private final Setting<Boolean> retryMisses = this.sgSpeed
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("retry-misses"))
                  .description("Jabs again right away when the server did not confirm the last one, instead of waiting for the whole cooldown."))
               .defaultValue(true))
            .build()
      );
   private final Setting<KawaiiSpear.FastSwap> fastSwap = this.sgSpeed
      .add(
         ((Builder)((Builder)((Builder)((Builder)new Builder().name("fast-swap"))
                     .description(
                        "Holds your sword and only swaps to the spear for the jab itself, which uses the sword's shorter cooldown. Auto tests whether the server allows it."
                     ))
                  .defaultValue(KawaiiSpear.FastSwap.Auto))
               .visible(() -> this.attackType() == KawaiiSpear.Attack.Jab))
            .build()
      );
   private final Setting<Integer> minDelay = this.sgSpeed
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                     .name("min-delay"))
                  .description(
                     "Fewest ticks between two hits that land. Players can't take normal damage again for 10 ticks, so lower rarely helps. Misses are tried again right away."
                  ))
               .defaultValue(10))
            .min(1)
            .sliderRange(1, 30)
            .build()
      );
   private final Setting<Integer> stabsPerTrip = this.sgSpeed
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                        .name("stabs-per-trip"))
                     .description(
                        "For Charged. The spear stays at a fast target and stabs again every tick, up to this many times, and comes back as soon as one lands. More hits more often, but the server has you there for longer. Slow targets get at most 2."
                     ))
                  .defaultValue(4))
               .range(1, 8)
               .sliderRange(1, 8)
               .visible(() -> this.attackType() == KawaiiSpear.Attack.Charged))
            .build()
      );
   private final Setting<Double> range = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("range"))
               .description("How far away a target can be. The server only shows you players inside its own tracking distance."))
            .defaultValue(200.0)
            .min(5.0)
            .sliderRange(5.0, 200.0)
            .build()
      );
   private final Setting<Double> hiddenRange = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("hidden-range"))
               .description(
                  "Longest trip made inside one tick, which nobody can see. Past about 24 blocks the hits get slower, because the server's move allowance has to fill up first."
               ))
            .defaultValue(40.0)
            .min(4.0)
            .sliderRange(5.0, 60.0)
            .build()
      );
   private final Setting<Boolean> chase = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("chase"))
                  .description(
                     "Follows the target by itself when it gets away, about 10 blocks behind someone who flies, and keeps hitting on the way. For Ghost mode while you press no movement key. You float in place again as soon as the target stays close."
                  ))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> stayNear = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("stay-near"))
                     .description(
                        "For targets past about 16 blocks: waits about 13 blocks away from them between hits instead of coming all the way back, which is twice as fast. Your screen stays put, but other players see you there. Moving brings you back."
                     ))
                  .defaultValue(true))
               .visible(() -> !(Boolean)this.chase.get()))
            .build()
      );
   private final Setting<Boolean> park = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("long-range-park"))
                  .description(
                     "For targets past hidden-range: your screen stays put, but the server flies you to a spot near the target and you hit from there. Other players can see that. This is the one thing VolytraFly can't fly for you."
                  ))
               .defaultValue(false))
            .build()
      );
   private final Setting<Double> parkDistance = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                     .name("park-distance"))
                  .description("How far from the target to park. Crystals hurt up to 12 blocks away."))
               .defaultValue(17.0)
               .min(4.0)
               .sliderRange(12.0, 40.0)
               .visible(this.park::get))
            .build()
      );
   private final Setting<Double> parkSpeed = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                     .name("park-speed"))
                  .description("How fast long-range-park flies, in blocks per tick."))
               .defaultValue(4.0)
               .min(0.1)
               .sliderRange(0.5, 6.0)
               .visible(this.park::get))
            .build()
      );
   private final Setting<Double> strikeDistance = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("strike-distance"))
               .description("How far from the target the spear hits from."))
            .defaultValue(3.5)
            .range(2.5, 4.3)
            .sliderRange(2.5, 4.3)
            .build()
      );
   private final Setting<Boolean> reachBoost = this.sgRange
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("reach-boost"))
                  .description(
                     "When there is no normal spot, hits from up to 2 blocks further out by moving at the target on the last step. Spears reach further the faster you move."
                  ))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> findGaps = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("find-gaps"))
                  .description("Goes around, over and under blocks and tries every angle on every part of the target that sticks out."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> clipThrough = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("clip-through"))
                  .description("When the target is sealed in, the spear goes in through the solid roof or floor, hits, and is back out in the same tick."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Integer> maxClip = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                        .name("max-clip"))
                     .description(
                        "How many solid blocks the roof or floor may be thick. It lowers itself until you turn the module off when the server refuses the jump."
                     ))
                  .defaultValue(4))
               .range(1, 12)
               .sliderRange(1, 12)
               .visible(this.clipThrough::get))
            .build()
      );
   private final Setting<Boolean> offhandTrick = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("offhand-trick"))
                     .description(
                        "Lets the spear hit in holes too small for its 2 block minimum. Starts using a golden apple, shield, spyglass, honey, chorus fruit or potion in your offhand for the jab itself. Nothing gets used up and your totem goes right back."
                     ))
                  .defaultValue(true))
               .visible(this.clipThrough::get))
            .build()
      );
   private final Setting<Boolean> cornerHits = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("corner-hits"))
                     .description(
                        "Charged hits on someone with a block right on top of their head. The spear drops into the corner under the roof and hits the feet across from it. Someone standing in the middle gets pushed into a corner first, with the offhand trick."
                     ))
                  .defaultValue(true))
               .visible(this.clipThrough::get))
            .build()
      );
   private final Setting<Boolean> spearPacket = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("spear-packet"))
                  .description(
                     "Hits straight through blocks from up to 7 blocks away with the spear itself. Only works when the server has no fix for it. The wall test turns this on by itself when it works."
                  ))
               .defaultValue(false))
            .build()
      );
   private final Setting<Keybind> wallTestKey = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)new meteordevelopment.meteorclient.settings.KeybindSetting.Builder()
                     .name("wall-test-key"))
                  .description("Tries every way through blocks 3 times on your current target and tells you in chat which ones the server lets through."))
               .defaultValue(Keybind.fromButton(3)))
            .action(this::startWallTest)
            .build()
      );
   private final Setting<Boolean> throughSolid = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("through-solid"))
                  .description(
                     "When the spear has no way in at all, hits straight through the blocks with your sword or mace. Leave it off on 6b6t: those hits never land there, and the spear can't hit while the sword is out."
                  ))
               .defaultValue(false))
            .build()
      );
   private final Setting<Double> solidReach = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                     .name("solid-reach"))
                  .description("How far the sword or mace may hit from. Lower it to 3 if those hits don't land."))
               .defaultValue(3.0)
               .range(1.0, 6.0)
               .sliderRange(2.0, 6.0)
               .visible(this.throughSolid::get))
            .build()
      );
   private final Setting<Boolean> avoidWebs = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("avoid-webs"))
                  .description("Never flies you or the spear through cobwebs, powder snow, berry bushes, lava or end portals."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Double> webMargin = this.sgWalls
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                     .name("web-margin"))
                  .description("Extra space to keep from cobwebs."))
               .defaultValue(0.5)
               .range(0.0, 1.0)
               .sliderRange(0.0, 1.0)
               .visible(this.avoidWebs::get))
            .build()
      );
   private final Setting<Boolean> steering = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("steer-to-target"))
                  .description(
                     "With a target: W goes for it, S finds a way out, A and D circle, jump and sneak go up and down. VolytraFly sets the speed, this only steers. Turn off to steer yourself."
                  ))
               .defaultValue(true))
            .build()
      );
   private final Setting<Double> turnLimit = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("turn-limit"))
               .description(
                  "Most your speed may change in one tick, in blocks. When flying faster than this it stops for one tick before turning around. Same as in Arson Spear V2. 30 turns it off."
               ))
            .defaultValue(5.95)
            .range(1.0, 30.0)
            .sliderRange(2.0, 30.0)
            .build()
      );
   private final Setting<Double> safeDistance = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("safe-distance"))
               .description("In Ghost mode, W never takes you closer than this. Crystals hurt up to 12 blocks away."))
            .defaultValue(13.0)
            .min(4.0)
            .sliderRange(6.0, 30.0)
            .build()
      );
   private final Setting<KawaiiSpear.Attack> runAttack = this.sgFlight
      .add(
         ((Builder)((Builder)((Builder)((Builder)new Builder().name("hit-and-run-attack"))
                     .description(
                        "Charged: rams the spear in at full flying speed, the faster you fly the more it hurts. Jab: normal hits with a full cooldown."
                     ))
                  .defaultValue(KawaiiSpear.Attack.Charged))
               .visible(() -> this.mode.get() == KawaiiSpear.Mode.HitAndRun))
            .build()
      );
   private final Setting<Double> backOff = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                     .name("back-off-distance"))
                  .description(
                     "How far HitAndRun backs off after a hit. It goes further by itself when you need more room to get up to full speed. Crystals hurt up to 12 blocks away."
                  ))
               .defaultValue(16.0)
               .min(6.0)
               .sliderRange(8.0, 40.0)
               .visible(() -> this.mode.get() == KawaiiSpear.Mode.HitAndRun))
            .build()
      );
   private final Setting<Double> escapeRange = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("escape-range"))
               .description("S flies away from every player inside this distance, not just your target. Friends don't count."))
            .defaultValue(50.0)
            .min(8.0)
            .sliderRange(16.0, 128.0)
            .build()
      );
   private final Setting<Boolean> autoBackOff = this.sgFlight
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("auto-back-off"))
                  .description("In Ghost mode, backs away by itself when an enemy or an end crystal gets inside safe-distance."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Double> stepSize = this.sgServer
      .add(
         ((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)((meteordevelopment.meteorclient.settings.DoubleSetting.Builder)new meteordevelopment.meteorclient.settings.DoubleSetting.Builder()
                  .name("step-size"))
               .description("Hidden trips are split into steps this long. 6b6t rejects steps over about 2.7 blocks."))
            .defaultValue(2.6)
            .min(0.5)
            .sliderRange(1.0, 5.0)
            .build()
      );
   private final Setting<KawaiiSpear.Packets> packets = this.sgServer
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("packets"))
                  .description(
                     "Fast: hits as often as the server lets players take damage, at least within 16 blocks. Careful: never sends more move packets than ticks that passed, which is slower. Auto: Fast, until that gets you rubberbanded."
                  ))
               .defaultValue(KawaiiSpear.Packets.Auto))
            .build()
      );
   private final Setting<Boolean> record = this.sgServer
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("record"))
                  .description(
                     "Keeps the last minute of movement and hits in spear-log-(your name).txt in the game folder, to find out why hits don't land. No chat and no account data."
                  ))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> keepMomentum = this.sgServer
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("keep-momentum"))
                     .description("Holds back the tick-end packet at the target so the server keeps your speed. Try it if charged hits land with no damage."))
                  .defaultValue(true))
               .visible(() -> this.attackType() == KawaiiSpear.Attack.Charged))
            .build()
      );
   private final Setting<Set<EntityType<?>>> entities = this.sgTarget
      .add(
         ((meteordevelopment.meteorclient.settings.EntityTypeListSetting.Builder)((meteordevelopment.meteorclient.settings.EntityTypeListSetting.Builder)new meteordevelopment.meteorclient.settings.EntityTypeListSetting.Builder()
                  .name("entities"))
               .description("What to spear."))
            .onlyAttackable()
            .defaultValue(new EntityType[]{EntityType.PLAYER})
            .build()
      );
   private final Setting<Keybind> targetKey = this.sgTarget
      .add(
         ((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)((meteordevelopment.meteorclient.settings.KeybindSetting.Builder)new meteordevelopment.meteorclient.settings.KeybindSetting.Builder()
                     .name("swap-target-key"))
                  .description("Swaps to the next target in range and stays on it until it dies, leaves your range, or you swap again."))
               .defaultValue(Keybind.fromButton(4)))
            .action(this::swapTarget)
            .build()
      );
   private final Setting<SortPriority> priority = this.sgTarget
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("priority"))
                  .description("Which target goes first. It stays on that target until it is gone or can't be reached."))
               .defaultValue(SortPriority.LowestDistance))
            .build()
      );
   private final Setting<Integer> extraLead = this.sgTarget
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                     .name("extra-lead"))
                  .description(
                     "The lead on moving targets comes from your ping by itself. This adds to it, in milliseconds. Raise it if the spear lands behind flying players, lower it if it lands in front."
                  ))
               .defaultValue(0))
            .range(-300, 300)
            .sliderRange(-150, 150)
            .build()
      );
   private final Setting<Integer> flyerJabs = this.sgTarget
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                     .name("flyer-jabs"))
                  .description(
                     "Extra jabs right next to, in front of and behind the first one in the same tick, for targets that fly fast. Uses a few more packets, so it does fewer of them when there is no room for that."
                  ))
               .defaultValue(4))
            .range(0, 4)
            .sliderRange(0, 4)
            .build()
      );
   private final Setting<Boolean> autoPredict = this.sgTarget
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("auto-predict"))
                  .description("Tries slightly more and less lead when hits on a moving target miss, and keeps what lands."))
               .defaultValue(true))
            .build()
      );
   private final Setting<Boolean> render = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("render"))
                  .description("Shows where the server thinks you are and the way the spear took."))
               .defaultValue(true))
            .build()
      );
   private final Setting<ShapeMode> shapeMode = this.sgRender
      .add(
         ((Builder)((Builder)((Builder)((Builder)new Builder().name("shape-mode")).description("How the box is drawn.")).defaultValue(ShapeMode.Both))
               .visible(this.render::get))
            .build()
      );
   private final Setting<SettingColor> sideColor = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)new meteordevelopment.meteorclient.settings.ColorSetting.Builder()
                     .name("side-color"))
                  .description("Side color."))
               .defaultValue(new SettingColor(218, 203, 196, 50))
               .visible(this.render::get))
            .build()
      );
   private final Setting<SettingColor> lineColor = this.sgRender
      .add(
         ((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)((meteordevelopment.meteorclient.settings.ColorSetting.Builder)new meteordevelopment.meteorclient.settings.ColorSetting.Builder()
                     .name("line-color"))
                  .description("Line color."))
               .defaultValue(new SettingColor(241, 241, 241, 255))
               .visible(this.render::get))
            .build()
      );
   private final PathFinder.Space space = new PathFinder.Space() {
      @Override
      public boolean fits(Vec3 feet) {
         AABB box = KawaiiSpear.this.boxAt(feet);
         return feet.y > KawaiiSpear.this.mc.level.getMinY()
            && KawaiiSpear.this.mc.level.noCollision(KawaiiSpear.this.mc.player, box.inflate(-1.0E-4))
            && !KawaiiSpear.this.touchesWeb(box);
      }

      @Override
      public boolean clear(Vec3 from, Vec3 to) {
         return KawaiiSpear.this.isClear(from, to);
      }
   };
   private final PacketBudget budget = new PacketBudget();
   private final List<Entity> candidates = new ArrayList<>();
   private final AtomicInteger confirmed = new AtomicInteger();
   private final Set<Integer> swappedAway = new HashSet<>();
   private KawaiiSpear.State state = KawaiiSpear.State.Home;
   private Vec3 ghost;
   private KawaiiSpear.Plan holdPlan;
   private Vec3 holdBase = Vec3.ZERO;
   private List<Vec3> holdTrail = List.of();
   private int stabsLeft;
   private boolean chargedTrip;
   private int slowDown;
   private int lastSetback;
   private boolean outOfPackets;
   private int nearTicks;
   private int nearIdle;
   private int nearPause;
   private boolean lastWasClose;
   private int closeMisses;
   private int closeOffUntil;
   private int overBudgetTick = -1000;
   private double refusedFast;
   private KawaiiSpear.State holdReturn = KawaiiSpear.State.Home;
   private Entity target;
   private boolean pinned;
   private KawaiiSpear.Plan plan;
   private int unreachable;
   private int noSpearLine;
   private int spearAgain;
   private int sinceClip = 100;
   private KawaiiSpear.Kind wayIn;
   private int searchPause;
   private int parkPause;
   private float sentYaw;
   private float sentPitch;
   private int aimAge;
   private boolean aiming;
   private int sinceHit;
   private int hits;
   private int misses;
   private int confirmedBefore;
   private boolean waitingForConfirm;
   private double[] leadScores = (double[])LEAD_START.clone();
   private int lead;
   private boolean targetMoved;
   private final FlightTracker tracker = new FlightTracker();
   private double tickTime;
   private boolean linedUp;
   private int turnedAway;
   private int ticksSinceBurst;
   private int swapTests;
   private boolean swapJab;
   private boolean swapWorks;
   private boolean swapFails;
   private List<Vec3> travel = List.of();
   private int travelTicks;
   private int returnFails;
   private List<Vec3> flyPath = List.of();
   private Vec3 flyGoal;
   private int flyPathAge;
   private Vec3 lastRetreat = Vec3.ZERO;
   private boolean backingOff;
   private boolean wasRunning;
   private boolean runIn;
   private boolean lunging;
   private boolean lungeReady;
   private int runPhaseTicks;
   private int confirmedAtRunStart;
   private Vec3 runDirection;
   private int runDirectionAge;
   private List<Vec3> escapePath = List.of();
   private int escapeAge;
   private Vec3 escapeHeading;
   private int sinceTrip;
   private int sinceHold;
   private double hitReadyAt;
   private volatile double landedAt;
   private double busy;
   private int noWayTicks;
   private boolean chasing;
   private List<Vec3> chasePath = List.of();
   private int chasePathUntil;
   private int chaseSearch;
   private int chasePause;
   private int slowChaseUntil;
   private int lastChaseTick = -1000;
   private Vec3 chasedFrom = Vec3.ZERO;
   private final SpearLog log = new SpearLog();
   private double clipLimit = 100.0;
   private int clipLimitUntil;
   private int countedJumpTick = -1000;
   private double provenJump;
   private double lastJump;
   private int lastJumpTick = -1000;
   private int refusedJumps;
   private KawaiiSpear.WallTest wallTest;
   private int testTicks;
   private int testHits;
   private int testConfirmed;
   private int testRubber;
   private int rubberbands;
   private static final String FLY = "volytra-fly";
   private static final String[] FLY_KEYS = new String[]{"auto-pilot", "minimum-height", "overdrive", "player-avoidance"};
   private final Object[] flyOld = new Object[FLY_KEYS.length];
   private double flySpeed;
   private Vec3 flown = Vec3.ZERO;
   private int ticks;
   private int lastMoveTick;
   private int noSpeedTicks;
   private int noSpeedWarning;
   private boolean selfFlying;
   private boolean escapeWithS;
   private float savedYaw;
   private boolean yawSwapped;
   private int hoverTicks;
   private int elytraWarning;
   private int flash;
   private Vec3 flashSpot;
   private List<Vec3> flashRoute = List.of();
   private boolean pressedUse;
   private boolean sendingOwn;
   private volatile boolean rubberbanded;
   private volatile int targetId = -1;
   private volatile int ownId = -1;

   public KawaiiSpear() {
      super(kawaii.addon.v2.real.KawaiiAddon.CATEGORY, "kawaii-spear", "Long range spear that goes around, under and through blocks while you float in place.");
   }

   public void onActivate() {
      this.reset();
      this.sinceHit = 1000;
      this.hits = 0;
      this.confirmed.set(0);
      this.confirmedBefore = 0;
      this.leadScores = (double[])LEAD_START.clone();
      this.lead = 0;
      this.swapTests = 0;
      this.swapWorks = this.swapFails = false;
      this.clipLimit = 100.0;
      this.refusedJumps = 0;
      this.slowDown = 0;
      this.refusedFast = 0.0;
      this.hitReadyAt = this.busy = 0.0;
      this.budget.reset();
      if ((Boolean)this.record.get()) {
         this.log.start();
      }
   }

   public void onDeactivate() {
      if (this.mc.player != null && this.mc.getConnection() != null) {
         if (this.isAway() && !this.rubberbanded) {
            this.comeHomeNow();
         }

         this.releaseUse();
      }

      this.restoreYaw();
      this.driveFly(false, false);
      this.reset();
      this.log.stop();
   }

   @EventHandler
   private void onGameLeft(GameLeftEvent event) {
      this.restoreYaw();
      this.driveFly(false, false);
      this.reset();
   }

   private void reset() {
      this.state = KawaiiSpear.State.Home;
      this.ghost = null;
      this.holdTrail = this.travel = this.flyPath = this.flashRoute = List.of();
      this.holdPlan = null;
      this.chargedTrip = this.outOfPackets = this.chasing = false;
      this.chasePath = List.of();
      this.flyGoal = this.flashSpot = null;
      this.lastRetreat = Vec3.ZERO;
      this.backingOff = this.wasRunning = this.runIn = this.lunging = this.lungeReady = false;
      this.runDirection = null;
      this.escapePath = List.of();
      this.escapeHeading = null;
      this.target = null;
      this.targetId = -1;
      this.pinned = false;
      this.wallTest = null;
      this.swappedAway.clear();
      this.plan = null;
      this.aiming = false;
      this.waitingForConfirm = false;
      this.aimAge = this.travelTicks = this.hoverTicks = this.flash = this.misses = 0;
      this.unreachable = this.noSpearLine = this.spearAgain = this.searchPause = this.parkPause = this.returnFails = 0;
      this.sinceClip = 100;
      this.wayIn = null;
      this.sinceTrip = 1000;
      this.noSpeedTicks = 0;
      this.flown = Vec3.ZERO;
      this.escapeWithS = false;
      this.rubberbanded = false;
   }

   private void swapMode() {
      this.mode.set(this.isGhost() ? KawaiiSpear.Mode.HitAndRun : KawaiiSpear.Mode.Ghost);
      this.plan = null;
      this.aiming = false;
      this.info(this.isGhost() ? "Ghost: float in place, only the spear moves." : "HitAndRun: hold W to fly in, hit and back off.", new Object[0]);
   }

   private boolean isGhost() {
      return this.mode.get() == KawaiiSpear.Mode.Ghost;
   }

   private KawaiiSpear.Attack attackType() {
      if (this.wallTest != null) {
         return this.wallTest == KawaiiSpear.WallTest.Charged ? KawaiiSpear.Attack.Charged : KawaiiSpear.Attack.Jab;
      } else {
         return this.mode.get() == KawaiiSpear.Mode.HitAndRun ? (KawaiiSpear.Attack)this.runAttack.get() : (KawaiiSpear.Attack)this.attack.get();
      }
   }

   private boolean isAway() {
      return this.state != KawaiiSpear.State.Home;
   }

   private Vec3 serverPos() {
      return this.isAway() && this.ghost != null ? this.ghost : this.mc.player.position();
   }

   @EventHandler
   private void onTick(Pre event) {
      if (this.mc.player != null && this.mc.level != null) {
         if (this.mc.player.isAlive() && !this.mc.player.isPassenger()) {
            this.ownId = this.mc.player.getId();
            this.tickTime = now();
            this.budget.tick();
            this.sinceHit++;
            this.ticksSinceBurst++;
            this.sinceTrip = this.isAway() ? 0 : this.sinceTrip + 1;
            this.sinceHold = this.state == KawaiiSpear.State.Hold ? 0 : this.sinceHold + 1;
            this.busy *= 0.98;
            if (this.clipLimit < 100.0 && this.ticks > this.clipLimitUntil && this.wallTest == null) {
               this.clipLimit = 100.0;
               this.refusedJumps = 0;
            }

            if (this.elytraWarning > 0) {
               this.elytraWarning--;
            }

            if (this.noSpeedWarning > 0) {
               this.noSpeedWarning--;
            }

            if (this.searchPause > 0) {
               this.searchPause--;
            }

            if (this.parkPause > 0) {
               this.parkPause--;
            }

            if (this.flash > 0) {
               this.flash--;
            }

            this.flyPathAge++;
            this.escapeAge++;
            this.ticks++;
            this.sinceClip++;
            this.runDirectionAge++;
            if (this.nearPause > 0) {
               this.nearPause--;
            }

            if (this.slowDown > 0 && this.ticks - this.lastSetback > 300) {
               this.slowDown--;
               this.lastSetback = this.ticks;
            }

            if (this.rubberbanded) {
               this.onRubberband();
            }

            this.checkConfirm();
            this.openElytra();
            if (this.state == KawaiiSpear.State.Hold && (this.confirmed.get() > this.confirmedBefore || this.stabsLeft <= 0 || !this.stabAgain())) {
               List<Vec3> home = this.chaseHome();
               if (home == null) {
                  home = this.homePoints();
               }

               if (home.size() > this.budget.left()) {
                  this.overBudgetTick = this.ticks;
               }

               this.burst(home, this.sentYaw, this.sentPitch);
               this.state = this.holdReturn;
               if (this.state == KawaiiSpear.State.Home) {
                  this.ghost = null;
               }
            }

            this.pickTarget();
            this.tickWallTest();
            this.prepareFly();
            switch (this.state) {
               case Home:
                  this.tickHome();
               case Hold:
               default:
                  break;
               case Near:
                  this.tickNear();
                  break;
               case Travel:
                  this.tickTravel();
                  break;
               case Parked:
                  this.tickParked();
                  break;
               case Return:
                  this.tickReturn();
            }
         } else {
            this.releaseUse();
            this.driveFly(false, false);
            this.reset();
         }
      }
   }

   private void tickHome() {
      if (this.target == null) {
         this.stopFighting();
      } else {
         this.lunging = false;
         boolean running = this.isRunning();
         if (running && !this.updateRun(!this.wasRunning)) {
            this.wasRunning = true;
         } else {
            this.wasRunning = running;
            if (this.isEscaping() && !this.isGhost()) {
               this.stopFighting();
            } else {
               this.fight(
                  this.mc.player.position(),
                  !this.isGhost() ? Math.min(6.0, this.hiddenRange()) : (this.chase.get() ? Math.min(18.0, this.hiddenRange()) : this.hiddenRange())
               );
               this.tickChase();
               if (!this.outOfPackets || this.state != KawaiiSpear.State.Home || this.nearPause != 0 || !this.goNear()) {
                  boolean canPark = (Boolean)this.park.get()
                     && this.isGhost()
                     && this.state == KawaiiSpear.State.Home
                     && !this.isSteering()
                     && this.mc.player.isFallFlying();
                  double distance = this.mc.player.position().distanceTo(this.target.position());
                  if (canPark && this.plan == null && this.unreachable >= 5 && this.parkPause == 0 && distance > this.hiddenRange() - 4.0) {
                     this.parkPause = 20;
                     if (this.startTravel(this.mc.player.position())) {
                        this.unreachable = 0;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean goNear() {
      if (!(Boolean)this.chase.get()
         && (Boolean)this.stayNear.get()
         && this.isGhost()
         && this.plan != null
         && this.target != null
         && !this.isSteering()
         && this.wallTest == null) {
         Vec3 base = this.mc.player.position();
         Vec3 center = this.predictedBox(this.target).getCenter();
         List<Vec3> points = new ArrayList<>();
         Vec3 at = base;

         for (Vec3 point : PathFinder.split(base, this.plan.route, this.step(), (from, to) -> this.isJump(this.plan, from, to))) {
            if (point.distanceTo(base) > 15.5 || point.distanceTo(center) < 13.0 || !this.isClear(at, point)) {
               break;
            }

            points.add(point);
            at = point;
         }

         boolean good = !points.isEmpty() && at.distanceTo(center) <= 18.5 && this.nearestThreat(at) >= 11.0;
         if (good && this.budget.allows(base, points, List.of(), false)) {
            this.ghost = base;
            this.burst(points, this.sentYaw, this.sentPitch);
            this.state = KawaiiSpear.State.Near;
            this.nearTicks = this.nearIdle = 0;
            this.outOfPackets = false;
            this.plan = null;
            this.aiming = false;
            return true;
         } else {
            this.nearPause = 10;
            return false;
         }
      } else {
         return false;
      }
   }

   private void tickNear() {
      this.nearTicks++;
      Vec3 body = this.mc.player.position();
      boolean leave = this.target == null
         || !this.isGhost()
         || (Boolean)this.chase.get()
         || !(Boolean)this.stayNear.get()
         || this.isSteering()
         || this.wallTest != null
         || this.ghost.distanceTo(body) > 15.5
         || this.nearestThreat(this.ghost) < 10.0
         || this.nearIdle > 15;
      if (leave) {
         this.nearPause = 10;
         this.startReturn();
      } else if (this.nearTicks >= 2) {
         this.fight(this.ghost, this.hiddenRange());
         this.nearIdle = this.state != KawaiiSpear.State.Near || this.plan != null && !this.outOfPackets ? 0 : this.nearIdle + 1;
      }
   }

   private boolean canChase() {
      return (Boolean)this.chase.get()
         && this.isGhost()
         && (Boolean)this.hover.get()
         && this.target != null
         && this.wallTest == null
         && !this.isSteering()
         && this.mc.player.isFallFlying();
   }

   private double chaseDistance() {
      if (this.isFast()) {
         return 9.5;
      } else {
         return this.outOfPackets ? 13.6 : Math.max(13.6, Math.min(15.0, (Double)this.safeDistance.get()));
      }
   }

   private void tickChase() {
      if (!this.canChase()) {
         this.chasing = false;
      } else if (this.state == KawaiiSpear.State.Home && this.sinceHit != 0 && this.ticks >= this.chasePause) {
         Vec3 body = this.mc.player.position();
         Vec3 feet = this.predictedPos(this.target);
         boolean fast = this.isFast();
         double distance = body.distanceTo(feet);
         double keep = this.chaseDistance();
         double start = this.outOfPackets ? keep + 0.5 : (fast ? 12.0 : 17.5);
         if (this.chasing || !(distance <= start)) {
            if (distance <= keep + (this.outOfPackets ? 0.2 : (fast ? 1.0 : 0.3))) {
               if (!fast) {
                  this.chasing = false;
               }
            } else {
               if (!this.chasing) {
                  this.log.note(String.format("chases %s, %.0f blocks away", EntityUtils.getName(this.target), distance));
               }

               this.chasing = true;
               Vec3 goal = this.chaseSpot(body, body, feet, keep);
               if (goal != null) {
                  List<Vec3> way;
                  if (PathFinder.lineClear(this.space, body, goal, this.step())) {
                     way = List.of(goal);
                  } else {
                     if (this.chasePath.isEmpty() || this.ticks > this.chasePathUntil) {
                        if (this.ticks < this.chaseSearch) {
                           return;
                        }

                        this.chaseSearch = this.ticks + 4;
                        List<Vec3> found = PathFinder.find(this.space, body, goal, distance * 2.0 + 20.0, 600, this.step());
                        this.chasePath = found == null ? List.of() : found;
                        this.chasePathUntil = this.ticks + 5;
                     }

                     if (this.chasePath.isEmpty()) {
                        return;
                     }

                     way = this.chasePath;
                  }

                  List<Vec3> points = PathFinder.split(body, way, this.step());
                  boolean close = PathFinder.length(body, way) < this.step() * 1.3;
                  int count = Math.min(points.size(), !close && this.ticks >= this.slowChaseUntil ? 2 : 1);
                  if (count != 0) {
                     List<Vec3> moves = new ArrayList<>(points.subList(0, count));
                     this.chasePath = new ArrayList<>(points.subList(count, points.size()));
                     if (!PathFinder.lineClear(this.space, body, moves.getFirst(), this.step())) {
                        this.chasePath = List.of();
                     } else if (this.budget.allows(body, moves, List.of(), false)) {
                        float[] look = this.aiming
                           ? new float[]{this.sentYaw, this.sentPitch}
                           : this.look(moves.getLast(), this.predictedBox(this.target).getCenter());
                        this.burst(moves, look[0], look[1]);
                        this.ghost = null;
                        this.moveBody(moves.getLast());
                     }
                  }
               }
            }
         }
      }
   }

   private List<Vec3> chaseHome() {
      if (this.holdReturn == KawaiiSpear.State.Home && this.canChase() && !this.target.isRemoved() && this.isFast()) {
         Vec3 feet = this.predictedPos(this.target);
         if (this.holdBase.distanceTo(feet) <= 12.0) {
            return null;
         } else {
            Vec3 goal = this.chaseSpot(this.holdBase, this.ghost, feet, 9.5);
            if (goal != null && !(this.ghost.distanceTo(goal) > 16.4) && PathFinder.lineClear(this.space, this.ghost, goal, this.step())) {
               this.chasing = true;
               this.moveBody(goal);
               return PathFinder.split(this.ghost, List.of(goal), this.step());
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private void moveBody(Vec3 to) {
      if (this.lastChaseTick != this.ticks) {
         this.chasedFrom = this.mc.player.position();
      }

      this.mc.player.setPos(to.x, to.y, to.z);
      this.mc.player.setDeltaMovement(0.0, 0.0, 0.0);
      this.lastChaseTick = this.ticks;
   }

   private Vec3 chaseSpot(Vec3 side, Vec3 from, Vec3 feet, double distance) {
      Vec3 away = side.subtract(feet);
      Vec3 flat = new Vec3(away.x, 0.0, away.z);
      flat = flat.length() < 0.1 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
      double lift = Math.max(0.2, Math.min(0.9, away.y / Math.max(0.1, away.length())));
      Vec3 best = null;

      for (double up : new double[]{lift, 0.5, 0.75, 0.97}) {
         if (!(up < lift)) {
            double out = Math.sqrt(1.0 - up * up);
            Vec3 spot = feet.add(new Vec3(flat.x * out, up, flat.z * out).scale(distance));
            if (this.space.fits(spot)) {
               if (PathFinder.lineClear(this.space, from, spot, this.step())) {
                  return spot;
               }

               if (best == null) {
                  best = spot;
               }
            }
         }
      }

      return best;
   }

   private void tickParked() {
      if (!this.isSteering() && this.target != null && this.isGhost() && (Boolean)this.park.get()) {
         boolean unsafe = this.nearestThreat(this.ghost) < Math.min((Double)this.safeDistance.get(), (Double)this.parkDistance.get()) - 3.0;
         if ((unsafe || this.plan == null && this.unreachable >= 10) && this.parkPause == 0) {
            this.parkPause = 10;
            this.unreachable = 0;
            if (unsafe) {
               Vec3 move = this.retreat(this.ghost, (Double)this.parkSpeed.get());
               if (move.lengthSqr() > 0.01) {
                  this.travel = new ArrayList<>(List.of(this.ghost.add(move)));
                  this.travelTicks = 0;
                  this.state = KawaiiSpear.State.Travel;
                  this.tickTravel();
                  return;
               }
            } else if (!this.startTravel(this.ghost)) {
               this.startReturn();
               this.parkPause = 60;
               return;
            }

            if (this.state != KawaiiSpear.State.Parked) {
               return;
            }
         }

         this.fight(this.ghost, this.hiddenRange());
      } else {
         this.startReturn();
      }
   }

   private void stopFighting() {
      this.plan = null;
      this.aiming = false;
      this.releaseUse();
   }

   private void pickTarget() {
      Entity before = this.target;
      if (this.target != null && (this.target.isRemoved() || !this.isTarget(this.target))) {
         this.target = null;
      }

      if (this.target == null) {
         this.pinned = false;
      }

      boolean giveUp = this.target != null && !this.pinned && this.unreachable >= 40 && this.state == KawaiiSpear.State.Home;
      if (this.target == null || giveUp) {
         this.candidates.clear();
         TargetUtils.getList(this.candidates, this::isTarget, (SortPriority)this.priority.get(), 8);
         int next = giveUp ? this.candidates.indexOf(this.target) + 1 : 0;
         this.target = this.candidates.isEmpty() ? null : this.candidates.get(next % this.candidates.size());
         this.unreachable = 0;
      }

      if (this.target != before) {
         this.plan = null;
         this.noSpearLine = this.spearAgain = this.searchPause = 0;
         this.sinceClip = 100;
         this.wayIn = null;
      }

      if (this.target != before) {
         this.tracker.reset();
         this.hitReadyAt = 0.0;
      }

      this.trackTarget();
      this.targetId = this.target == null ? -1 : this.target.getId();
   }

   private void swapTarget() {
      if (this.mc.player != null && this.mc.level != null && this.mc.screen == null) {
         this.candidates.clear();
         TargetUtils.getList(this.candidates, this::isTarget, (SortPriority)this.priority.get(), 100);
         if (this.target != null) {
            this.swappedAway.add(this.target.getId());
         }

         Entity next = this.nextTarget();
         if (next == null) {
            this.swappedAway.clear();
            next = this.nextTarget();
         }

         if (next == null) {
            this.info(this.candidates.isEmpty() ? "No targets in range." : "No other target in range.", new Object[0]);
         } else {
            this.target = next;
            this.targetId = next.getId();
            this.pinned = true;
            this.plan = null;
            this.aiming = this.waitingForConfirm = this.wasRunning = false;
            this.setRunPhase(false);
            this.unreachable = this.noSpearLine = this.spearAgain = this.searchPause = this.misses = 0;
            this.sinceClip = 100;
            this.wayIn = null;
            this.flyPath = List.of();
            this.flyGoal = null;
            this.runDirection = null;
            this.tracker.reset();
            this.info(
               "Target: "
                  + EntityUtils.getName(next)
                  + " ("
                  + Math.round(next.position().distanceTo(this.mc.player.position()))
                  + " blocks away).",
               new Object[0]
            );
         }
      }
   }

   private Entity nextTarget() {
      for (Entity entity : this.candidates) {
         if (entity != this.target && !this.swappedAway.contains(entity.getId())) {
            return entity;
         }
      }

      return null;
   }

   private boolean isTarget(Entity entity) {
      if (!(entity != this.mc.player && entity instanceof LivingEntity living) || !living.isAlive()) {
         return false;
      } else if (!((Set)this.entities.get()).contains(entity.getType())) {
         return false;
      } else {
         return entity.position().distanceTo(this.mc.player.position()) > this.range.get()
            ? false
            : !(entity instanceof Player player && !this.isEnemy(player));
      }
   }

   private boolean isEnemy(Player player) {
      GameType gameMode = EntityUtils.getGameMode(player);
      return gameMode != GameType.CREATIVE && gameMode != GameType.SPECTATOR && Friends.get().shouldAttack(player);
   }

   private static double now() {
      return System.nanoTime() / 1000000.0;
   }

   private Vec3 predictedPos(Entity entity) {
      if (this.isTracked(entity)) {
         Vec3 there = entity.getPositionCodec().decode(0L, 0L, 0L);
         Vec3 move = this.tracker.predict(this.tickTime, this.lead()).subtract(there);
         if (move.length() < 0.3) {
            return there.add(move);
         } else {
            AABB box = entity.getBoundingBox().move(there.subtract(entity.position()));
            return there.add(Entity.collideBoundingBox(entity, move, box, this.mc.level, List.of()));
         }
      } else {
         return entity.position().add(this.velocity(entity).scale(3.0));
      }
   }

   private Vec3 velocity(Entity entity) {
      return this.isTracked(entity)
         ? this.tracker.velocity(this.tickTime, this.lead())
         : new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
   }

   private boolean isTracked(Entity entity) {
      return entity == this.target && this.tracker.ready() && !entity.isPassenger();
   }

   private boolean isFast() {
      return this.target != null && this.isTracked(this.target) && this.velocity(this.target).length() > 0.35;
   }

   private double lead() {
      double lead = this.ping() + 25.0 + ((Integer)this.extraLead.get()).intValue();
      if ((Boolean)this.autoPredict.get()) {
         lead += LEADS[this.lead] * 50.0;
      }

      return lead;
   }

   private double ping() {
      PlayerInfo entry = this.mc.getConnection() == null ? null : this.mc.getConnection().getPlayerInfo(this.mc.player.getUUID());
      return entry != null && entry.getLatency() > 0 ? Math.min(400, entry.getLatency()) : 60.0;
   }

   private int pingTicks() {
      return (int)Math.round(this.ping() / 50.0);
   }

   private void trackTarget() {
      if (this.target != null && !this.target.isRemoved()) {
         this.tracker.update(now(), this.target.getPositionCodec().decode(0L, 0L, 0L));
      }
   }

   @EventHandler
   private void onFrame(Render3DEvent event) {
      if (this.mc.player != null && this.mc.level != null) {
         this.trackTarget();
      }
   }

   private AABB predictedBox(Entity entity) {
      return entity.getBoundingBox().move(this.predictedPos(entity).subtract(entity.position()));
   }

   private void fight(Vec3 base, double maxTrip) {
      KawaiiSpear.Kind kind = this.kind();
      boolean wall = kind == KawaiiSpear.Kind.Solid;
      boolean charged = this.attackType() == KawaiiSpear.Attack.Charged && kind == KawaiiSpear.Kind.Spear;
      boolean weapon = this.holdWeapon(wall);
      if (!this.mc.player.isFallFlying()) {
         if (this.elytraWarning == 0) {
            this.warning("Open your elytra and get in the air first.", new Object[0]);
         }

         this.elytraWarning = 200;
         this.stopFighting();
      } else {
         boolean ready = weapon
            && (charged ? this.charge() && this.sinceHit >= this.chargedWait() : this.jabReady(wall))
            && (!(Boolean)this.onlyOnClick.get() || this.mc.options.keyAttack.isDown());
         if (ready && this.plan != null && this.aiming && this.aimAge >= 1) {
            KawaiiSpear.Plan now = this.refresh(this.plan, base, maxTrip);
            if (now != null) {
               if (this.strike(now, base)) {
                  this.plan = now;
                  this.unreachable = 0;
               } else {
                  this.aim(now);
               }

               return;
            }

            this.plan = null;
         }

         KawaiiSpear.Plan now = this.plan == null ? null : this.refresh(this.plan, base, maxTrip);
         if (now == null) {
            if (this.searchPause == 0) {
               now = this.findPlan(base, maxTrip);
            }
         } else if ((now.kind != KawaiiSpear.Kind.Spear || now.clip != 0) && this.searchPause == 0 && this.wallTest == null) {
            this.searchPause = 5;
            KawaiiSpear.Plan spear = this.findSpearPlan(base, maxTrip);
            boolean open = spear != null;
            if (!open && now.kind != KawaiiSpear.Kind.Spear && this.canClip() && !this.isSpearPacket()) {
               spear = this.findClipPlan(base, this.clipTrip(maxTrip), KawaiiSpear.Kind.Spear);
            }

            this.spearAgain = spear == null ? 0 : this.spearAgain + 1;
            if (this.spearAgain >= 2) {
               now = spear;
               this.spearAgain = 0;
               if (open) {
                  this.noSpearLine = 0;
               }
            }
         }

         this.plan = now;
         this.noWayTicks = this.plan == null ? this.noWayTicks + 1 : 0;
         if (this.noWayTicks % 20 == 3) {
            this.log
               .note(
                  String.format(
                     "no way in to %s, on foot at %.2f %.2f %.2f, clip limit %.1f",
                     EntityUtils.getName(this.target),
                     this.target.getX(),
                     this.target.getY(),
                     this.target.getZ(),
                     this.clipLimit
                  )
               );
         }

         if (this.plan != null) {
            this.wayIn = this.plan.kind;
            if (this.plan.kind == KawaiiSpear.Kind.Spear && this.plan.clip != 0) {
               this.sinceClip = 0;
            }
         }

         if (this.plan == null) {
            this.unreachable++;
            this.aiming = this.outOfPackets = false;
         } else {
            this.unreachable = 0;
            int wait = this.attackType() == KawaiiSpear.Attack.Charged && this.plan.kind == KawaiiSpear.Kind.Spear
               ? this.chargedWait()
               : this.jabWait(this.plan.wall());
            if (this.sinceHit >= wait - 3) {
               this.aim(this.plan);
            } else {
               this.aiming = false;
            }
         }
      }
   }

   private void aim(KawaiiSpear.Plan plan) {
      boolean same = this.aiming && Math.abs(this.sentYaw - plan.yaw) < 0.01 && Math.abs(this.sentPitch - plan.pitch) < 0.01;
      if (same) {
         this.aimAge++;
      } else {
         this.aiming = true;
         this.aimAge = 1;
         this.sentYaw = plan.yaw;
         this.sentPitch = plan.pitch;
         this.send(new ServerboundMovePlayerPacket.Rot(this.sentYaw, this.sentPitch, this.mc.player.onGround(), false));
      }
   }

   private boolean strike(KawaiiSpear.Plan plan, Vec3 base) {
      double step = this.step();
      this.outOfPackets = false;
      List<Vec3> out = PathFinder.split(base, plan.route, step, (from, to) -> this.isJump(plan, from, to));
      List<Vec3> back = new ArrayList<>(out);
      Collections.reverse(back);
      if (!back.isEmpty()) {
         back.removeFirst();
         back.add(base);
      }

      Vec3 spot = out.isEmpty() ? base : out.getLast();
      if ((Boolean)this.chase.get() && this.isGhost()) {
         for (Vec3 point : out) {
            if (!(point.distanceTo(base) <= 16.4)) {
               this.outOfPackets = true;
               return false;
            }
         }
      }

      boolean charged = this.attackType() == KawaiiSpear.Attack.Charged && plan.kind == KawaiiSpear.Kind.Spear;
      List<Vec3> extras = this.extraSpots(plan, spot);
      List<List<Vec3>> extraMoves = new ArrayList<>();

      while (true) {
         extraMoves.clear();
         List<Vec3> all = new ArrayList<>(out);
         List<Vec3> home = new ArrayList<>();
         Vec3 at = spot;

         for (Vec3 extra : extras) {
            List<Vec3> moves = PathFinder.split(at, List.of(extra), step);
            extraMoves.add(moves);
            all.addAll(moves);
            at = extra;
         }

         if (at != spot) {
            home.addAll(PathFinder.split(at, List.of(spot), step));
         }

         home.addAll(back);
         boolean allowed = charged && !this.careful()
            ? this.budget.allowsAfter(this.spare(), base, all, false) && this.budget.allowsAfter(this.spare() + all.size(), spot, home, false)
            : this.budget.allows(base, all, home, this.careful());
         if (allowed) {
            if (all.size() + home.size() > this.budget.left()) {
               this.overBudgetTick = this.ticks;
            }

            if (plan.clip != 0) {
               this.lastJumpTick = this.ticks;
            }

            this.flash = 5;
            this.flashSpot = spot;
            this.flashRoute = out;
            KawaiiSpear.State before = this.state;
            this.ghost = base;
            this.burst(out, plan.yaw, plan.pitch);
            if (charged) {
               this.holdPlan = plan;
               this.holdBase = base;
               this.holdTrail = new ArrayList<>(out);
               this.stabsLeft = (this.isFast() && plan.clip == 0 ? (Integer)this.stabsPerTrip.get() : Math.min(2, (Integer)this.stabsPerTrip.get())) - 1;
               this.holdReturn = before;
               this.state = KawaiiSpear.State.Hold;
            } else {
               this.swapJab = false;
               if (plan.kind == KawaiiSpear.Kind.Close) {
                  this.closeStab(plan.yaw, plan.pitch);
               } else if (plan.wall()) {
                  this.mc.getConnection().send(ServerboundInteractPacket.createAttackPacket(plan.target, this.mc.player.isShiftKeyDown()));
                  this.mc.getConnection().send(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
               } else {
                  this.stab(extraMoves, plan.yaw, plan.pitch);
               }

               this.burst(home, plan.yaw, plan.pitch);
               if (before == KawaiiSpear.State.Home) {
                  this.ghost = null;
               }
            }

            this.log
               .note(
                  String.format(
                     "goes in, %s%s clip %d, %d moves, %.0f ms since it could, %d misses",
                     charged ? "charged " : "",
                     plan.kind,
                     plan.clip,
                     out.size(),
                     this.hitReadyAt == 0.0 ? 0.0 : this.tickTime - this.hitReadyAt,
                     this.misses
                  )
               );
            this.sinceTrip = 0;
            this.turnedAway = 0;
            this.countHit();
            this.chargedTrip = charged;
            this.lastWasClose = plan.kind == KawaiiSpear.Kind.Close;
            this.setRunPhase(false);
            return true;
         }

         if (extras.isEmpty()) {
            this.outOfPackets = true;
            return false;
         }

         extras.removeLast();
      }
   }

   private boolean stabAgain() {
      if (this.target != null && this.holdPlan != null && this.holdPlan.target == this.target && !this.target.isRemoved() && this.isTarget(this.target)) {
         this.trackTarget();
         if (this.holdPlan.clip != 0) {
            return this.clipAgain();
         } else {
            Vec3 feet = this.predictedPos(this.target);
            Vec3 spot = feet.add(this.holdPlan.spot);
            Vec3 aim = feet.add(this.holdPlan.aim);
            Vec3 direction = aim.subtract(this.eye(spot)).normalize();
            if (!(spot.distanceTo(this.ghost) > 10.0) && this.space.fits(spot)) {
               if (!this.canSpear(spot, aim, this.predictedBox(this.target), direction.scale(this.step()))) {
                  return false;
               } else {
                  for (double length = this.step() * 0.999; length >= 1.0; length *= 0.7) {
                     Vec3 start = spot.subtract(direction.scale(length));
                     if (this.space.fits(start)
                        && PathFinder.lineClear(this.space, this.ghost, start, this.step())
                        && PathFinder.lineClear(this.space, start, spot, this.step())) {
                        List<Vec3> moves = PathFinder.split(this.ghost, List.of(start, spot), this.step());
                        List<Vec3> home = PathFinder.split(spot, List.of(this.holdBase), this.step());
                        boolean allowed = this.budget.allowsAfter(this.spare(), this.ghost, moves, this.careful())
                           && this.budget.allowsAfter(this.spare() + moves.size(), spot, home, this.careful());
                        if (!allowed) {
                           return false;
                        }

                        this.stabsLeft--;
                        this.burst(moves, this.sentYaw, this.sentPitch);
                        this.holdTrail.addAll(moves);
                        this.flash = 5;
                        this.flashSpot = spot;
                        return true;
                     }
                  }

                  return false;
               }
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private boolean clipAgain() {
      if (this.holdTrail.size() < 2) {
         return false;
      } else {
         Vec3 spot = this.holdTrail.getLast();
         Vec3 outside = this.holdTrail.get(this.holdTrail.size() - 2);
         Vec3 aim = spot.subtract(this.holdPlan.spot).add(this.holdPlan.aim);
         AABB box = this.predictedBox(this.target);
         if (!this.canSpear(spot, aim, box, Vec3.ZERO) && !this.canSpearCorner(spot, aim, box)) {
            return false;
         } else if (this.isEmpty(outside) && this.isEmpty(spot)) {
            List<Vec3> moves = List.of(outside, spot);
            List<Vec3> home = this.homePoints();
            boolean allowed = this.budget.allowsAfter(this.spare(), this.ghost, moves, this.careful())
               && this.budget.allowsAfter(this.spare() + moves.size(), spot, home, this.careful());
            if (!allowed) {
               return false;
            } else {
               this.stabsLeft--;
               this.lastJumpTick = this.ticks;
               this.burst(moves, this.sentYaw, this.sentPitch);
               this.flash = 5;
               return true;
            }
         } else {
            return false;
         }
      }
   }

   private List<Vec3> homePoints() {
      List<Vec3> points;
      if (PathFinder.lineClear(this.space, this.ghost, this.holdBase, this.step())) {
         points = PathFinder.split(this.ghost, List.of(this.holdBase), this.step());
      } else {
         points = new ArrayList<>(this.holdTrail);
         Collections.reverse(points);
         if (!points.isEmpty()) {
            points.removeFirst();
         }

         points.add(this.holdBase);
      }

      if (this.holdReturn == KawaiiSpear.State.Home) {
         Vec3 body = this.mc.player.position();
         if (body.distanceTo(this.holdBase) > 0.01 && PathFinder.lineClear(this.space, this.holdBase, body, this.step())) {
            points.addAll(PathFinder.split(this.holdBase, List.of(body), this.step()));
         }
      }

      return points;
   }

   private boolean careful() {
      return this.packets.get() != KawaiiSpear.Packets.Auto ? this.packets.get() == KawaiiSpear.Packets.Careful : this.slowDown >= 2 && this.sinceHit < 20;
   }

   private int spare() {
      return this.packets.get() == KawaiiSpear.Packets.Auto && this.slowDown > 0 ? 8 : 0;
   }

   private List<Vec3> extraSpots(KawaiiSpear.Plan plan, Vec3 spot) {
      List<Vec3> spots = new ArrayList<>();
      if ((Integer)this.flyerJabs.get() != 0
         && plan.kind == KawaiiSpear.Kind.Spear
         && plan.clip == 0
         && this.attackType() == KawaiiSpear.Attack.Jab
         && this.isFast()) {
         Vec3 along = plan.aim.subtract(this.eye(plan.spot)).normalize();
         Vec3 bend = this.tracker.bend();
         boolean turning = bend.lengthSqr() > 0.5;
         Vec3 side = bend.subtract(along.scale(bend.dot(along)));
         if (side.length() < 0.3) {
            side = new Vec3(-along.z, 0.0, along.x);
         }

         if (side.length() < 0.1) {
            side = new Vec3(1.0, 0.0, 0.0);
         }

         side = side.normalize().scale(0.6);
         Vec3 further = along.scale(2.4);
         List<Vec3> offsets = turning
            ? List.of(side, side.scale(-1.0), further, further.scale(-1.0))
            : List.of(further, further.scale(-1.0), side, side.scale(-1.0));
         Vec3 at = spot;

         for (Vec3 offset : offsets) {
            if (spots.size() >= (Integer)this.flyerJabs.get()) {
               break;
            }

            Vec3 next = spot.add(offset);
            if (this.space.fits(next) && PathFinder.lineClear(this.space, at, next, this.step()) && PathFinder.lineClear(this.space, next, spot, this.step())) {
               spots.add(next);
               at = next;
            }
         }

         return spots;
      } else {
         return spots;
      }
   }

   private boolean isJump(KawaiiSpear.Plan plan, Vec3 from, Vec3 to) {
      if (plan.clip != 0 && !(Math.abs(from.x - to.x) + Math.abs(from.z - to.z) > 1.0E-6) && !this.isClear(from, to)) {
         this.lastJump = from.distanceTo(to);
         return true;
      } else {
         return false;
      }
   }

   private void countHit() {
      this.chargedTrip = this.lastWasClose = false;
      this.sinceHit = 0;
      this.hits++;
      this.confirmedBefore = this.confirmed.get();
      this.waitingForConfirm = true;
      this.targetMoved = this.velocity(this.target).length() > 0.1;
   }

   private void stab(List<List<Vec3>> extraMoves, float yaw, float pitch) {
      boolean swap = !isSpear(this.mc.player.getMainHandItem());
      int held = this.mc.player.getInventory().getSelectedSlot();
      if (swap) {
         FindItemResult spear = InvUtils.findInHotbar(KawaiiSpear::isSpear);
         if (!spear.found() || !spear.isHotbar()) {
            return;
         }

         this.mc.getConnection().send(new ServerboundSetCarriedItemPacket(spear.slot()));
         if (!this.isFast()) {
            this.swapTests++;
         }

         this.swapJab = true;
      }

      this.mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STAB, BlockPos.ZERO, Direction.DOWN));

      for (List<Vec3> moves : extraMoves) {
         this.burst(moves, yaw, pitch);
         this.mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STAB, BlockPos.ZERO, Direction.DOWN));
      }

      if (swap) {
         this.mc.getConnection().send(new ServerboundSetCarriedItemPacket(held));
      }
   }

   private void closeStab(float yaw, float pitch) {
      int slot = this.isTrickItem(this.mc.player.getOffhandItem()) ? -1 : this.trickSlot();
      if (slot >= 0) {
         this.swapOffhand(slot);
      }

      this.mc.getConnection().send(new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 0, yaw, pitch));
      this.mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STAB, BlockPos.ZERO, Direction.DOWN));
      this.mc.getConnection().send(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));
      if (slot >= 0) {
         this.swapOffhand(slot);
      }
   }

   private void swapOffhand(int slot) {
      int id = slot < 9 ? slot + 36 : slot;
      this.mc.gameMode.handleInventoryMouseClick(this.mc.player.inventoryMenu.containerId, id, 40, ClickType.SWAP, this.mc.player);
   }

   private boolean isTrickItem(ItemStack stack) {
      return TRICK_ITEMS.contains(stack.getItem()) && !this.mc.player.getCooldowns().isOnCooldown(stack);
   }

   private int trickSlot() {
      if (this.mc.player.containerMenu != this.mc.player.inventoryMenu) {
         return -1;
      } else {
         for (int slot = 0; slot < 36; slot++) {
            if (slot != this.mc.player.getInventory().getSelectedSlot() && this.isTrickItem(this.mc.player.getInventory().getItem(slot))) {
               return slot;
            }
         }

         return -1;
      }
   }

   private void checkConfirm() {
      if (this.waitingForConfirm) {
         if (this.confirmed.get() > this.confirmedBefore) {
            this.waitingForConfirm = false;
            this.misses = this.refusedJumps = 0;
            if (this.ticks - this.lastJumpTick <= this.pingTicks() + 5) {
               this.provenJump = Math.max(this.provenJump, this.lastJump);
            }

            double tps = Math.max(12.0F, Math.min(20.0F, TickRate.INSTANCE.getTickRate()));
            this.hitReadyAt = this.landedAt - this.ping() + Math.max(10, (Integer)this.minDelay.get()) * 1000 / tps - 60.0;
            this.log.note(String.format("landed, next one in %.0f ms", this.hitReadyAt - this.tickTime));
            if (this.lastWasClose) {
               this.closeMisses = 0;
            }

            this.refusedFast = Math.max(0.0, this.refusedFast - 0.25);
            if (this.chargedTrip) {
               this.sinceHit = Math.min(this.sinceHit, this.pingTicks());
            }

            this.scoreLead(true);
            if (this.swapJab && !this.swapWorks) {
               this.swapWorks = true;
               if (this.fastSwap.get() == KawaiiSpear.FastSwap.Auto) {
                  this.info("Fast swap works here, jabbing at sword speed.", new Object[0]);
               }
            }
         } else if (this.chargedTrip ? this.state != KawaiiSpear.State.Hold && this.sinceHold >= this.pingTicks() + 1 : this.sinceHit >= 8) {
            this.waitingForConfirm = false;
            this.misses++;
            this.log.note("missed, " + this.misses + " in a row");
            if (this.lastWasClose && this.wallTest == null && ++this.closeMisses >= 3) {
               this.closeMisses = 2;
               this.closeOffUntil = this.ticks + 1200;
               if (this.plan != null && this.plan.kind == KawaiiSpear.Kind.Close) {
                  this.plan = null;
               }

               this.wayIn = null;
               this.misses = 0;
            }

            if (this.confirmed.get() > 0 || this.misses >= 3) {
               this.scoreLead(false);
            }

            if (this.fastSwap.get() == KawaiiSpear.FastSwap.Auto && !this.swapWorks && !this.swapFails && this.swapTests >= 5) {
               this.swapFails = true;
               this.plan = null;
               this.info("Fast swap doesn't work here, using the normal spear speed.", new Object[0]);
            }
         }
      }
   }

   private void scoreLead(boolean hit) {
      if ((Boolean)this.autoPredict.get() && this.targetMoved) {
         this.leadScores[this.lead] = this.leadScores[this.lead] * 0.8 + (hit ? 0.2 : 0.0);

         for (int i = 0; i < this.leadScores.length; i++) {
            if (this.leadScores[i] > this.leadScores[this.lead]) {
               this.lead = i;
            }
         }
      }
   }

   private boolean usingFastSwap() {
      if (this.attackType() != KawaiiSpear.Attack.Jab
         || this.fastSwap.get() == KawaiiSpear.FastSwap.Off
         || !(Boolean)this.autoSwap.get()
         || this.wallTest != null) {
         return false;
      } else if (this.kind() == KawaiiSpear.Kind.Close || this.isSpearPacket()) {
         return false;
      } else {
         return this.fastSwap.get() == KawaiiSpear.FastSwap.Auto && this.swapFails
            ? false
            : InvUtils.findInHotbar(stack -> stack.is(ItemTags.SWORDS)).found();
      }
   }

   private KawaiiSpear.Kind kind() {
      if (this.wallTest != null) {
         return this.wallTest.kind;
      } else if (this.plan != null) {
         return this.plan.kind;
      } else if (this.noSpearLine < 2 || this.wayIn == KawaiiSpear.Kind.Spear || this.attackType() == KawaiiSpear.Attack.Charged) {
         return KawaiiSpear.Kind.Spear;
      } else if ((Boolean)this.spearPacket.get()) {
         return KawaiiSpear.Kind.Solid;
      } else {
         return this.canClip() && this.canGoClose() ? KawaiiSpear.Kind.Close : (this.canGoSolid() ? KawaiiSpear.Kind.Solid : KawaiiSpear.Kind.Spear);
      }
   }

   private boolean isSpearPacket() {
      return this.wallTest != null ? this.wallTest == KawaiiSpear.WallTest.Packet : (Boolean)this.spearPacket.get();
   }

   private boolean canClip() {
      return (Boolean)this.clipThrough.get() || this.wallTest != null;
   }

   private boolean canGoClose() {
      return this.wallTest == null && this.ticks < this.closeOffUntil
         ? false
         : (Boolean)this.offhandTrick.get() && (this.isTrickItem(this.mc.player.getOffhandItem()) || this.trickSlot() >= 0);
   }

   private boolean holdWeapon(boolean solid) {
      boolean wall = solid && !this.isSpearPacket();
      ItemStack held = this.mc.player.getMainHandItem();
      if (this.usingFastSwap()) {
         if (held.is(ItemTags.SWORDS)) {
            return InvUtils.findInHotbar(KawaiiSpear::isSpear).found() || wall;
         }
      } else if (wall ? isWallWeapon(held) : isSpear(held)) {
         return true;
      }

      if ((Boolean)this.autoSwap.get() && (!this.mc.player.isUsingItem() || this.pressedUse)) {
         this.releaseUse();
         FindItemResult slot;
         if (!this.usingFastSwap() && !wall) {
            slot = InvUtils.findInHotbar(KawaiiSpear::isSpear);
         } else {
            slot = InvUtils.findInHotbar(stack -> stack.is(ItemTags.SWORDS));
            if (!slot.found()) {
               slot = InvUtils.findInHotbar(KawaiiSpear::isWallWeapon);
            }
         }

         if (slot.found() && slot.isHotbar()) {
            InvUtils.swap(slot.slot(), false);
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean isSpear(ItemStack stack) {
      return stack.get(DataComponents.KINETIC_WEAPON) != null;
   }

   private static boolean isWallWeapon(ItemStack stack) {
      return stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES) || stack.is(Items.MACE);
   }

   private boolean jabReady(boolean wall) {
      this.releaseUse();
      if (this.mc.player.isUsingItem()) {
         return false;
      } else {
         double full = this.mc.player.getCurrentItemAttackStrengthDelay();
         int early = this.early(wall);
         return this.mc.player.getAttackStrengthScale(0.0F) * full + early < full ? false : this.sinceHit >= this.jabWait(wall);
      }
   }

   private int early(boolean wall) {
      return !wall && this.mode.get() != KawaiiSpear.Mode.HitAndRun ? (Integer)this.earlyTicks.get() : 0;
   }

   private int jabWait(boolean wall) {
      int early = this.early(wall);
      int wait = Math.max((Integer)this.minDelay.get(), (int)Math.ceil(this.mc.player.getCurrentItemAttackStrengthDelay()) - early);
      boolean missed = (Boolean)this.retryMisses.get() && !this.waitingForConfirm && this.misses > 0 && this.misses <= 3 && this.confirmed.get() > 0;
      return missed ? Math.min(8, wait) : wait;
   }

   private int chargedWait() {
      if (this.waitingForConfirm) {
         return this.sinceHit + 1;
      } else {
         double left = (this.hitReadyAt - this.tickTime) / 50.0;
         if (this.misses > 0) {
            left = Math.max(left, (double)(6 - this.sinceHit));
         }

         if (this.misses > 0 && this.busy > 137.5) {
            left = Math.max(left, 1.0);
         }

         return this.sinceHit + Math.max(0, (int)Math.ceil(left));
      }
   }

   private boolean charge() {
      if (!this.mc.player.isUsingItem()) {
         if ((Boolean)this.autoCharge.get()) {
            this.mc.options.keyUse.setDown(true);
            this.pressedUse = true;
            this.mc.gameMode.useItem(this.mc.player, InteractionHand.MAIN_HAND);
         }

         return false;
      } else {
         if (this.pressedUse) {
            this.mc.options.keyUse.setDown(true);
         }

         KineticWeapon weapon = (KineticWeapon)this.mc.player.getUseItem().get(DataComponents.KINETIC_WEAPON);
         if (weapon == null) {
            return false;
         } else {
            int used = this.mc.player.getTicksUsingItem();
            int last = weapon.computeDamageUseDuration() - 5;
            int next = Math.max(0, this.chargedWait() - this.sinceHit);
            boolean refill = this.chargedTrip && this.sinceHold <= 2 && used + next + 8 > last;
            if (used <= last && !refill) {
               return used >= weapon.delayTicks() + 2;
            } else {
               if ((Boolean)this.autoCharge.get()) {
                  this.mc.gameMode.releaseUsingItem(this.mc.player);
               }

               return false;
            }
         }
      }
   }

   private void releaseUse() {
      if (this.pressedUse) {
         this.mc.options.keyUse.setDown(false);
         this.pressedUse = false;
         if (this.mc.player != null && this.mc.player.isUsingItem() && isSpear(this.mc.player.getUseItem())) {
            this.mc.gameMode.releaseUsingItem(this.mc.player);
         }
      }
   }

   private double eyeHeight() {
      return this.mc.player.getEyeHeight();
   }

   private double step() {
      return (Double)this.stepSize.get();
   }

   private double hiddenRange() {
      return (Double)this.hiddenRange.get();
   }

   private KawaiiSpear.Plan refresh(KawaiiSpear.Plan old, Vec3 base, double maxTrip) {
      if (old.target != this.target) {
         return null;
      } else {
         Vec3 feet = this.predictedPos(this.target);
         Vec3 spot = feet.add(old.spot);
         Vec3 aim = feet.add(old.aim);
         AABB box = this.predictedBox(this.target);
         if (old.clip != 0) {
            if (old.kind == KawaiiSpear.Kind.Spear && !this.isMovable(old)) {
               KawaiiSpear.Plan same = this.stay(old, feet, box, base, maxTrip);
               if (same != null) {
                  return same;
               }
            }

            KawaiiSpear.Plan moved = this.moveAlong(old, feet, box, base, maxTrip);
            return moved == null && old.kind == KawaiiSpear.Kind.Spear ? this.stay(old, feet, box, base, maxTrip) : moved;
         } else {
            if (this.linedUp && old.kind == KawaiiSpear.Kind.Spear && this.isFast()) {
               double facing = Math.abs(old.aim.subtract(this.eye(old.spot)).normalize().dot(this.velocity(this.target).normalize()));
               if (facing < Math.cos(Math.toRadians(Math.min(90, 12 + 12 * this.turnedAway)))) {
                  this.turnedAway++;
                  return null;
               }
            }

            this.turnedAway = 0;
            List<Vec3> route = old.wall() ? this.route(base, spot, maxTrip, 0) : this.approach(base, spot, aim, maxTrip, 0);
            if (route == null && old.route.size() > 1) {
               route = old.wall() ? this.route(base, spot, maxTrip, 400) : this.approach(base, spot, aim, maxTrip, 400);
            }

            if (route == null) {
               return null;
            } else {
               boolean works = old.wall() ? this.canHitThroughSolid(spot, box) : this.canSpear(spot, aim, box, this.lastMove(base, route));
               return works ? new KawaiiSpear.Plan(this.target, old.spot, old.aim, old.yaw, old.pitch, old.kind, 0, route) : null;
            }
         }
      }
   }

   private boolean canGoSolid() {
      return (Boolean)this.throughSolid.get() && InvUtils.findInHotbar(KawaiiSpear::isWallWeapon).found();
   }

   private KawaiiSpear.Plan findPlan(Vec3 base, double maxTrip) {
      if (this.predictedBox(this.target).getCenter().distanceTo(base) > maxTrip + 8.0) {
         return null;
      } else if (this.wallTest != null) {
         this.searchPause = 4;

         return switch (this.wallTest) {
            case Packet, Sword -> this.findSolidPlan(base, this.clipTrip(maxTrip));
            case Offhand -> this.findClipPlan(base, this.clipTrip(maxTrip), KawaiiSpear.Kind.Close);
            case Charged -> this.findClipPlan(base, this.clipTrip(maxTrip), KawaiiSpear.Kind.Spear);
         };
      } else {
         KawaiiSpear.Plan found = this.findSpearPlan(base, maxTrip);
         if (found != null) {
            this.noSpearLine = 0;
            return found;
         } else {
            if (++this.noSpearLine >= 2) {
               if ((Boolean)this.spearPacket.get()) {
                  found = this.findSolidPlan(base, maxTrip);
               }

               if (found == null && this.canClip()) {
                  found = this.findClipPlan(base, this.clipTrip(maxTrip), KawaiiSpear.Kind.Spear);
               }

               if (found == null && this.sinceClip < 6) {
                  this.searchPause = 1;
                  return null;
               }

               if (found == null && this.canClip() && this.canGoClose()) {
                  found = this.findClipPlan(base, this.clipTrip(maxTrip), KawaiiSpear.Kind.Close);
               }

               if (found == null && !(Boolean)this.spearPacket.get() && this.canGoSolid()) {
                  found = this.findSolidPlan(base, maxTrip);
               }
            }

            this.searchPause = 4;
            return found;
         }
      }
   }

   private KawaiiSpear.Plan stay(KawaiiSpear.Plan old, Vec3 feet, AABB box, Vec3 base, double maxTrip) {
      Vec3 spot = old.route.getLast();
      Vec3 aim = spot.subtract(old.spot).add(old.aim);
      return !this.canSpear(spot, aim, box, Vec3.ZERO) && !this.canSpearCorner(spot, aim, box)
         ? null
         : this.clipPlan(old, feet, spot, aim, base, maxTrip);
   }

   private KawaiiSpear.Plan moveAlong(KawaiiSpear.Plan old, Vec3 feet, AABB box, Vec3 base, double maxTrip) {
      Vec3 spot = feet.add(old.spot);
      Vec3 aim = feet.add(old.aim);
      boolean works = old.kind == KawaiiSpear.Kind.Close
         ? this.canStabClose(spot, box)
         : this.canSpear(spot, aim, box, Vec3.ZERO) || this.canSpearCorner(spot, aim, box);
      return works ? this.clipPlan(old, feet, spot, aim, base, maxTrip) : null;
   }

   private KawaiiSpear.Plan clipPlan(KawaiiSpear.Plan old, Vec3 feet, Vec3 spot, Vec3 aim, Vec3 base, double maxTrip) {
      if (old.kind == KawaiiSpear.Kind.Spear && this.attackType() == KawaiiSpear.Attack.Charged) {
         KawaiiSpear.Clip clip = this.clipTo(spot, old.clip);
         if (clip == null || clip.inside.distanceTo(spot) > 0.05) {
            return null;
         }
      }

      List<Vec3> route = this.clipRoute(base, spot, old.clip, this.clipTrip(maxTrip), 0);
      if (route == null) {
         route = this.clipRoute(base, spot, old.clip, this.clipTrip(maxTrip), 400);
      }

      return route == null
         ? null
         : new KawaiiSpear.Plan(this.target, spot.subtract(feet), aim.subtract(feet), old.yaw, old.pitch, old.kind, old.clip, route);
   }

   private boolean isMovable(KawaiiSpear.Plan plan) {
      return this.eye(plan.spot).distanceTo(plan.aim) > 2.15;
   }

   private double clipTrip(double maxTrip) {
      return Math.max(maxTrip, Math.min(16.0, this.hiddenRange()));
   }

   private KawaiiSpear.Plan findClipPlan(Vec3 base, double maxTrip, KawaiiSpear.Kind kind) {
      Vec3 feet = this.predictedPos(this.target);
      AABB box = this.predictedBox(this.target);
      List<Vec3> aims = aimPoints(box);
      int searches = 3;
      if (kind == KawaiiSpear.Kind.Close && (Boolean)this.cornerHits.get() && (this.attackType() == KawaiiSpear.Attack.Charged || this.wallTest != null)) {
         KawaiiSpear.Plan corner = this.findCornerPlan(base, maxTrip, kind);
         if (corner != null) {
            return corner;
         }
      }

      for (Vec3 column : columns(box)) {
         for (double height = 0.0; height < box.maxY - box.minY + 0.61; height += 0.6) {
            Vec3 room = column.add(0.0, height, 0.0);
            if (this.space.fits(room)) {
               for (int side = 1; side >= -1; side -= 2) {
                  KawaiiSpear.Clip clip = this.clip(room, side);
                  if (clip != null) {
                     Vec3 spot = null;
                     Vec3 aim = box.getCenter();
                     if (kind == KawaiiSpear.Kind.Close) {
                        if (this.canStabClose(room, box)) {
                           spot = room;
                        }
                     } else {
                        for (Vec3 point : aims) {
                           Vec3 look = point.subtract(this.eye(clip.inside)).normalize();
                           if ((this.attackType() != KawaiiSpear.Attack.Charged || !(look.y * -side < 0.5))
                              && this.canSpear(clip.inside, point, box, Vec3.ZERO)) {
                              spot = clip.inside;
                              aim = point;
                              break;
                           }
                        }
                     }

                     if (spot != null) {
                        List<Vec3> route = this.clipRoute(base, spot, side, maxTrip, 0);
                        if (route == null && searches-- > 0) {
                           route = this.clipRoute(base, spot, side, maxTrip, 700);
                        }

                        if (route != null) {
                           float[] look = this.look(spot, aim);
                           return new KawaiiSpear.Plan(this.target, spot.subtract(feet), aim.subtract(feet), look[0], look[1], kind, side, route);
                        }
                     }
                  }
               }
            }
         }
      }

      return kind == KawaiiSpear.Kind.Spear && this.cornerHits.get() ? this.findCornerPlan(base, maxTrip, kind) : null;
   }

   private KawaiiSpear.Plan findCornerPlan(Vec3 base, double maxTrip, KawaiiSpear.Kind kind) {
      Vec3 feet = this.predictedPos(this.target);
      AABB box = this.predictedBox(this.target);
      int searches = 2;

      for (Vec3 corner : this.corners(box)) {
         for (int side = 1; side >= (kind == KawaiiSpear.Kind.Close ? -1 : 1); side -= 2) {
            KawaiiSpear.Clip clip = this.clip(corner, side);
            if (clip != null) {
               Vec3 spot = kind == KawaiiSpear.Kind.Close ? corner : clip.inside;
               Vec3 aim = kind == KawaiiSpear.Kind.Close ? box.getCenter() : this.cornerAim(this.eye(spot), this.openPart(box, corner));
               if (aim != null && (kind == KawaiiSpear.Kind.Close ? this.canStabClose(spot, box) : this.canSpearCorner(spot, aim, box))) {
                  List<Vec3> route = this.clipRoute(base, spot, side, maxTrip, 0);
                  if (route == null && searches-- > 0) {
                     route = this.clipRoute(base, spot, side, maxTrip, 700);
                  }

                  if (route != null) {
                     float[] look = this.look(spot, aim);
                     return new KawaiiSpear.Plan(this.target, spot.subtract(feet), aim.subtract(feet), look[0], look[1], kind, side, route);
                  }
               }
            }
         }
      }

      return null;
   }

   private List<Vec3> corners(AABB box) {
      List<Vec3> corners = new ArrayList<>();
      BlockPos last = null;
      int rooms = 0;

      for (Vec3 room : columns(box)) {
         BlockPos block = new BlockPos((int)Math.floor(room.x), 0, (int)Math.floor(room.z));
         if (!block.equals(last) && this.space.fits(room)) {
            last = block;

            for (int x = -1; x <= 1; x += 2) {
               for (int z = -1; z <= 1; z += 2) {
                  corners.add(this.slide(this.slide(room, x, 0), 0, z));
               }
            }

            if (++rooms >= 2) {
               break;
            }
         }
      }

      Vec3 center = box.getCenter();
      corners.sort(
         (a, b) -> Double.compare(
            Math.hypot(b.x - center.x, b.z - center.z),
            Math.hypot(a.x - center.x, a.z - center.z)
         )
      );
      return corners;
   }

   private Vec3 slide(Vec3 from, int x, int z) {
      double free = 0.0;
      double blocked = 0.7;
      if (this.isEmpty(from.add(x * blocked, 0.0, z * blocked))) {
         return from.add(x * blocked, 0.0, z * blocked);
      } else {
         for (int i = 0; i < 10; i++) {
            double middle = (free + blocked) / 2.0;
            if (this.isEmpty(from.add(x * middle, 0.0, z * middle))) {
               free = middle;
            } else {
               blocked = middle;
            }
         }

         free = Math.max(0.0, free - 0.002);
         return from.add(x * free, 0.0, z * free);
      }
   }

   private AABB openPart(AABB box, Vec3 corner) {
      Vec3 center = box.getCenter();
      int x = corner.x < center.x ? 1 : -1;
      int z = corner.z < center.z ? 1 : -1;
      Vec3 across = this.slide(this.slide(corner, x, 0), 0, z);
      double wallX = across.x + x * 0.301;
      double wallZ = across.z + z * 0.301;
      return new AABB(
         x > 0 ? box.minX : Math.max(box.minX, wallX),
         box.minY,
         z > 0 ? box.minZ : Math.max(box.minZ, wallZ),
         x > 0 ? Math.min(box.maxX, wallX) : box.maxX,
         box.maxY,
         z > 0 ? Math.min(box.maxZ, wallZ) : box.maxZ
      );
   }

   private Vec3 cornerAim(Vec3 eye, AABB box) {
      Vec3 center = box.getCenter();
      Vec3 best = null;
      double bestRoom = 0.003;
      double x = eye.x < center.x ? box.maxX : box.minX;
      double z = eye.z < center.z ? box.maxZ : box.minZ;

      for (int i = 0; i <= 10; i++) {
         for (int j = 0; j <= 10; j++) {
            for (int k = 0; k <= 10; k++) {
               Vec3 point = new Vec3(
                  x + Math.signum(center.x - x) * i * 0.015, box.minY + j * 0.015, z + Math.signum(center.z - z) * k * 0.015
               );
               double length = eye.distanceTo(point);
               if (!(length < 2.0)) {
                  Vec3 start = eye.add(point.subtract(eye).scale(2.0 / length));
                  double room = Math.min(
                     start.y - box.minY,
                     Math.min(
                        Math.min(start.x - box.minX, box.maxX - start.x),
                        Math.min(start.z - box.minZ, box.maxZ - start.z)
                     )
                  );
                  if (room > bestRoom) {
                     bestRoom = room;
                     best = point;
                  }
               }
            }
         }
      }

      return best;
   }

   private static List<Vec3> columns(AABB box) {
      Vec3 center = box.getCenter();
      List<Vec3> columns = new ArrayList<>();

      for (double x = -1.0; x <= 1.0; x += 0.25) {
         for (double z = -1.0; z <= 1.0; z += 0.25) {
            columns.add(new Vec3(center.x + x, box.minY + 0.001, center.z + z));
         }
      }

      columns.sort(
         (a, b) -> Double.compare(
            Math.hypot(a.x - center.x, a.z - center.z),
            Math.hypot(b.x - center.x, b.z - center.z)
         )
      );
      return columns;
   }

   private KawaiiSpear.Clip clip(Vec3 room, int side) {
      if (!this.isEmpty(room)) {
         return null;
      } else {
         double limit = Math.min(this.clipLimit, ((Integer)this.maxClip.get()).intValue() + this.mc.player.getBbHeight() + 0.05);
         Vec3 inside = null;
         Vec3 before = room;

         for (double distance = 0.2; distance < limit + 3.0; distance += 0.2) {
            Vec3 at = room.add(0.0, distance * side, 0.0);
            AABB box = this.boxAt(at);
            if (this.touchesWeb(box)) {
               return null;
            }

            boolean empty = this.isEmpty(at);
            if (inside == null && !empty) {
               inside = this.edge(before, at);
            } else if (inside != null && empty) {
               Vec3 outside = this.edge(at, before);
               if (!(at.y <= this.mc.level.getMinY()) && !(inside.distanceTo(outside) > limit)) {
                  Vec3 further = inside.add(0.0, Math.min(limit, this.step()) * side, 0.0);
                  boolean thin = inside.distanceTo(outside) < inside.distanceTo(further);
                  return new KawaiiSpear.Clip(thin && this.space.clear(outside, further) ? further : outside, inside);
               }

               return null;
            }

            if (inside != null && Math.abs(at.y - inside.y) > limit + 0.2) {
               return null;
            }

            before = at;
         }

         return null;
      }
   }

   private boolean isEmpty(Vec3 feet) {
      return this.mc.level.noCollision(this.mc.player, this.boxAt(feet).inflate(-1.0E-6));
   }

   private Vec3 edge(Vec3 free, Vec3 blocked) {
      double away = Math.signum(free.y - blocked.y) * 0.002;

      for (int i = 0; i < 10; i++) {
         Vec3 middle = free.add(blocked).scale(0.5);
         if (this.isEmpty(middle)) {
            free = middle;
         } else {
            blocked = middle;
         }
      }

      return free.add(0.0, away, 0.0);
   }

   private KawaiiSpear.Clip clipTo(Vec3 spot, int side) {
      KawaiiSpear.Clip clip = this.clip(spot, side);
      return clip != null ? clip : this.clip(spot.add(0.0, -0.01 * side, 0.0), side);
   }

   private List<Vec3> clipRoute(Vec3 base, Vec3 spot, int side, double maxTrip, int maxNodes) {
      KawaiiSpear.Clip clip = this.clipTo(spot, side);
      if (clip == null) {
         return null;
      } else {
         List<Vec3> way = this.route(base, clip.outside, maxTrip, maxNodes);
         if (way == null) {
            return null;
         } else {
            List<Vec3> route = new ArrayList<>(way);
            if (clip.inside.distanceTo(spot) > 0.05) {
               route.add(clip.inside);
            }

            route.add(spot);
            return PathFinder.length(base, route) <= maxTrip ? route : null;
         }
      }
   }

   private boolean canStabClose(Vec3 spot, AABB box) {
      Vec3 eye = this.eye(spot);
      if (box.inflate(-0.05).contains(eye)) {
         return true;
      } else {
         Vec3 aim = box.getCenter();
         Optional<Vec3> hit = box.clip(eye, aim);
         return hit.isPresent() && eye.distanceTo(hit.get()) <= 2.7 && this.isOpen(eye, hit.get());
      }
   }

   private void startWallTest() {
      if (this.mc.player != null && this.mc.level != null && this.mc.screen == null) {
         if (this.wallTest != null) {
            this.wallTest = null;
            this.info("Wall test stopped.", new Object[0]);
         } else if (this.target == null) {
            this.info("No target to test on.", new Object[0]);
         } else {
            this.clipLimit = 100.0;
            this.refusedJumps = 0;
            this.info("Wall test on " + EntityUtils.getName(this.target) + ". Stay near them and don't press any keys.", new Object[0]);
            this.nextWallTest(KawaiiSpear.WallTest.Packet);
         }
      }
   }

   private void nextWallTest(KawaiiSpear.WallTest next) {
      this.wallTest = next;
      this.plan = null;
      this.aiming = false;
      this.testTicks = this.searchPause = this.unreachable = 0;
      this.testHits = this.hits;
      this.testConfirmed = this.confirmed.get();
      this.testRubber = this.rubberbands;
      this.pinned = true;
   }

   private void tickWallTest() {
      if (this.wallTest != null) {
         if (this.target == null) {
            this.wallTest = null;
            this.info("Wall test stopped, the target is gone.", new Object[0]);
         } else {
            this.testTicks++;
            int tries = this.hits - this.testHits;
            int landed = this.confirmed.get() - this.testConfirmed;
            boolean done = tries >= 3 && this.sinceHit >= 9;
            if (done || this.testTicks >= (tries == 0 ? 100 : 260)) {
               String nothing = switch (this.wallTest) {
                  case Packet -> "couldn't get close enough";
                  case Offhand -> this.canGoClose() ? "found no way in" : "you need a golden apple, shield, spyglass, honey, chorus fruit or potion";
                  case Charged -> "no room for it, they have to stand in a corner or have 3 blocks of height";
                  case Sword -> "no sword, axe or mace in your hotbar, or not close enough";
               };
               String result = tries == 0 ? nothing : Math.min(landed, tries) + " of " + tries + " landed";
               int refused = this.rubberbands - this.testRubber;
               if (refused > 0) {
                  result = result + ", rubberbanded " + refused + "x";
               }

               this.info(this.wallTest.title + ": " + result + ".", new Object[0]);
               if (this.wallTest == KawaiiSpear.WallTest.Packet && tries > 0) {
                  this.spearPacket.set(landed > 0);
               }

               KawaiiSpear.WallTest[] all = KawaiiSpear.WallTest.values();
               if (this.wallTest.ordinal() + 1 < all.length) {
                  this.nextWallTest(all[this.wallTest.ordinal() + 1]);
               } else {
                  this.wallTest = null;
                  this.plan = null;
                  this.info(
                     "Wall test done." + (this.spearPacket.get() ? " The spear goes straight through blocks here, turned on spear-packet." : ""), new Object[0]
                  );
               }
            }
         }
      }
   }

   private KawaiiSpear.Plan findSpearPlan(Vec3 base, double maxTrip) {
      Vec3 feet = this.predictedPos(this.target);
      AABB box = this.predictedBox(this.target);
      List<Vec3> aims = aimPoints(box);
      int[] searches = new int[]{this.findGaps.get() ? 3 : 0};
      this.linedUp = false;
      if (this.isFast()) {
         KawaiiSpear.Plan line = this.findLinePlan(base, maxTrip, feet, box, searches);
         if (line != null) {
            this.linedUp = true;
            return line;
         }
      }

      KawaiiSpear.Plan found = this.trySpots(base, maxTrip, feet, box, aims, this.spots(base, box, (Double)this.strikeDistance.get(), 2.8), false, searches);
      if (found == null && (Boolean)this.reachBoost.get()) {
         found = this.trySpots(base, maxTrip, feet, box, aims, this.spots(base, box, 5.6, 5.0), true, searches);
      }

      return found;
   }

   private KawaiiSpear.Plan findLinePlan(Vec3 base, double maxTrip, Vec3 feet, AABB box, int[] searches) {
      Vec3 heading = this.tracker.velocity(this.tickTime, this.lead() + 50.0).normalize();
      if (heading.lengthSqr() < 0.5) {
         return null;
      } else {
         Vec3 center = box.getCenter();
         Vec3 down = new Vec3(0.0, this.eyeHeight(), 0.0);
         Vec3 front = center.add(heading.scale(3.3)).subtract(down);
         Vec3 behind = center.subtract(heading.scale(3.3)).subtract(down);
         List<Vec3> spots = new ArrayList<>();
         spots.add(front);
         if (this.attackType() == KawaiiSpear.Attack.Jab) {
            spots.add(behind);
         }

         spots.sort((a, b) -> Double.compare(a.distanceToSqr(base), b.distanceToSqr(base)));
         return this.trySpots(base, maxTrip, feet, box, List.of(center), spots, false, searches);
      }
   }

   private KawaiiSpear.Plan trySpots(
      Vec3 base, double maxTrip, Vec3 feet, AABB box, List<Vec3> aims, List<Vec3> spots, boolean boosted, int[] searches
   ) {
      label61:
      for (Vec3 spot : spots) {
         if (!(spot.distanceTo(base) > maxTrip)) {
            boolean here = spot.distanceToSqr(base) < 1.0E-6;
            if (here || this.space.fits(spot)) {
               for (Vec3 aim : aims) {
                  Vec3 hopeful = boosted ? aim.subtract(this.eye(spot)).normalize().scale(this.step()) : Vec3.ZERO;
                  if (this.canSpear(spot, aim, box, hopeful)) {
                     List<Vec3> route = this.approach(base, spot, aim, maxTrip, 0);
                     if (route == null && searches[0] > 0) {
                        searches[0]--;
                        route = this.approach(base, spot, aim, maxTrip, 700);
                     }

                     if (route == null) {
                        continue label61;
                     }

                     if (!boosted || this.canSpear(spot, aim, box, this.lastMove(base, route))) {
                        float[] look = this.look(spot, aim);
                        return new KawaiiSpear.Plan(
                           this.target, spot.subtract(feet), aim.subtract(feet), look[0], look[1], KawaiiSpear.Kind.Spear, 0, route
                        );
                     }
                  }
               }
            }
            continue;
         }
         break;
      }

      return null;
   }

   private KawaiiSpear.Plan findSolidPlan(Vec3 base, double maxTrip) {
      Vec3 feet = this.predictedPos(this.target);
      AABB box = this.predictedBox(this.target);
      int searches = 2;

      for (Vec3 spot : this.spots(base, box, this.isSpearPacket() ? 7.0 : (Double)this.solidReach.get(), 1.8)) {
         if (spot.distanceTo(base) > maxTrip) {
            break;
         }

         if ((!(spot.distanceToSqr(base) > 1.0E-6) || this.space.fits(spot)) && this.canHitThroughSolid(spot, box)) {
            List<Vec3> route = this.route(base, spot, maxTrip, 0);
            if (route == null && searches-- > 0) {
               route = this.route(base, spot, maxTrip, 700);
            }

            if (route != null) {
               Vec3 aim = box.getCenter();
               float[] look = this.look(spot, aim);
               return new KawaiiSpear.Plan(this.target, spot.subtract(feet), aim.subtract(feet), look[0], look[1], KawaiiSpear.Kind.Solid, 0, route);
            }
         }
      }

      return null;
   }

   private List<Vec3> spots(Vec3 base, AABB box, double far, double near) {
      Vec3 center = box.getCenter();
      List<Vec3> spots = new ArrayList<>();
      Vec3 straight = this.eye(base).subtract(center);
      Vec3 down = new Vec3(0.0, this.eyeHeight(), 0.0);

      for (double distance : new double[]{far, near}) {
         if (straight.lengthSqr() > 0.01) {
            spots.add(center.add(outward(straight.normalize(), box, distance)).subtract(down));
         }

         for (int pitch : PITCHES) {
            int turn = Math.abs(pitch) > 80 ? 90 : 30;

            for (int yaw = 0; yaw < 360; yaw += turn) {
               double p = Math.toRadians(pitch);
               double y = Math.toRadians(yaw);
               Vec3 direction = new Vec3(Math.cos(y) * Math.cos(p), Math.sin(p), Math.sin(y) * Math.cos(p));
               spots.add(center.add(outward(direction, box, distance)).subtract(down));
            }
         }
      }

      spots.sort((a, b) -> Double.compare(a.distanceToSqr(base), b.distanceToSqr(base)));
      spots.addFirst(base);
      return spots;
   }

   private static Vec3 outward(Vec3 direction, AABB box, double distance) {
      double x = (box.maxX - box.minX) / 2.0 / Math.max(1.0E-6, Math.abs(direction.x));
      double y = (box.maxY - box.minY) / 2.0 / Math.max(1.0E-6, Math.abs(direction.y));
      double z = (box.maxZ - box.minZ) / 2.0 / Math.max(1.0E-6, Math.abs(direction.z));
      return direction.scale(Math.min(x, Math.min(y, z)) + distance);
   }

   private static List<Vec3> aimPoints(AABB box) {
      List<Vec3> points = new ArrayList<>();
      double[] sides = new double[]{0.5, 0.07, 0.93};
      double[] heights = new double[]{0.5, 0.88, 0.12};

      for (double x : sides) {
         for (double z : sides) {
            for (double y : heights) {
               points.add(
                  new Vec3(
                     box.minX + (box.maxX - box.minX) * x,
                     box.minY + (box.maxY - box.minY) * y,
                     box.minZ + (box.maxZ - box.minZ) * z
                  )
               );
            }
         }
      }

      return points;
   }

   private Vec3 eye(Vec3 feet) {
      return feet.add(0.0, this.eyeHeight(), 0.0);
   }

   private boolean canSpear(Vec3 spot, Vec3 aim, AABB box, Vec3 lastMove) {
      Vec3 eye = this.eye(spot);
      Vec3 direction = aim.subtract(eye);
      if (direction.lengthSqr() < 1.0E-6) {
         return false;
      } else {
         direction = direction.normalize();
         Vec3 start = eye.add(direction.scale(2.1));
         if (box.contains(start)) {
            return this.isOpen(eye, start);
         } else if (box.contains(eye)) {
            return false;
         } else {
            Optional<Vec3> hit = box.clip(eye, eye.add(direction.scale(12.0)));
            if (hit.isEmpty()) {
               return false;
            } else {
               double distance = eye.distanceTo(hit.get());
               double boost = this.reachBoost.get() ? Math.max(0.0, lastMove.dot(direction) - 0.3) : 0.0;
               return !(distance < 2.1) && !(distance > 4.35 + boost) ? this.isOpen(eye, hit.get()) : false;
            }
         }
      }
   }

   private boolean canSpearCorner(Vec3 spot, Vec3 aim, AABB box) {
      Vec3 eye = this.eye(spot);
      Vec3 start = eye.add(aim.subtract(eye).normalize().scale(2.0));
      return box.inflate(-0.002).contains(start) && this.isOpen(eye, start);
   }

   private boolean canHitThroughSolid(Vec3 spot, AABB box) {
      double reach = (this.isSpearPacket() ? 7.0 : (Double)this.solidReach.get()) + 0.1;
      return box.distanceToSqr(this.eye(spot)) <= reach * reach;
   }

   private Vec3 lastMove(Vec3 base, List<Vec3> route) {
      if (route.isEmpty()) {
         return Vec3.ZERO;
      } else {
         List<Vec3> points = PathFinder.split(base, route, this.step());
         Vec3 before = points.size() > 1 ? points.get(points.size() - 2) : base;
         return points.getLast().subtract(before);
      }
   }

   private List<Vec3> route(Vec3 from, Vec3 to, double maxLength, int maxNodes) {
      return from.distanceToSqr(to) < 1.0E-6 ? List.of() : PathFinder.find(this.space, from, to, maxLength, maxNodes, this.step());
   }

   private List<Vec3> approach(Vec3 from, Vec3 spot, Vec3 aim, double maxLength, int maxNodes) {
      if (this.attackType() != KawaiiSpear.Attack.Charged) {
         return this.route(from, spot, maxLength, maxNodes);
      } else {
         Vec3 direction = aim.subtract(this.eye(spot)).normalize();

         for (double length = this.step() * 0.999; length >= 1.0; length *= 0.7) {
            Vec3 start = spot.subtract(direction.scale(length));
            if (this.isClear(start, spot) && this.isClear(spot, start) && this.space.fits(start)) {
               List<Vec3> route = this.route(from, start, maxLength, maxNodes);
               if (route == null) {
                  return null;
               }

               List<Vec3> withRunUp = new ArrayList<>(route);
               withRunUp.add(spot);
               return withRunUp;
            }
         }

         return null;
      }
   }

   private float[] look(Vec3 feet, Vec3 aim) {
      Vec3 d = aim.subtract(this.eye(feet));
      double flat = Math.sqrt(d.x * d.x + d.z * d.z);
      float yaw = (float)(Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(d.y, flat)));
      return new float[]{yaw, Math.max(-90.0F, Math.min(90.0F, pitch))};
   }

   private AABB boxAt(Vec3 feet) {
      return this.mc.player.getBoundingBox().move(feet.subtract(this.mc.player.position()));
   }

   private boolean isClear(Vec3 from, Vec3 to) {
      Vec3 movement = to.subtract(from);
      AABB box = this.boxAt(from);
      Vec3 allowed = Entity.collideBoundingBox(this.mc.player, movement, box, this.mc.level, List.of());
      if (allowed.distanceToSqr(movement) > 1.0E-5) {
         return false;
      } else if ((Boolean)this.avoidWebs.get() && !this.touchesWeb(box)) {
         int parts = Math.max(1, (int)Math.ceil(movement.length() / 0.4));

         for (int i = 1; i <= parts; i++) {
            if (this.touchesWeb(box.move(movement.scale((double)i / parts)))) {
               return false;
            }
         }

         return true;
      } else {
         return true;
      }
   }

   private boolean touchesWeb(AABB box) {
      if (!(Boolean)this.avoidWebs.get()) {
         return false;
      } else {
         AABB wide = box.inflate((Double)this.webMargin.get());

         for (BlockPos pos : BlockPos.betweenClosed(
            (int)Math.floor(wide.minX),
            (int)Math.floor(wide.minY),
            (int)Math.floor(wide.minZ),
            (int)Math.floor(wide.maxX),
            (int)Math.floor(wide.maxY),
            (int)Math.floor(wide.maxZ)
         )) {
            BlockState block = this.mc.level.getBlockState(pos);
            if (!block.isAir()
               && (
                  block.is(Blocks.COBWEB)
                     || block.is(Blocks.POWDER_SNOW)
                     || block.is(Blocks.SWEET_BERRY_BUSH)
                     || block.is(Blocks.LAVA)
                     || block.is(Blocks.END_PORTAL)
               )) {
               return true;
            }
         }

         return false;
      }
   }

   private boolean startTravel(Vec3 from) {
      Vec3 targetPos = this.predictedPos(this.target);
      Vec3 away = from.subtract(targetPos);
      double distance = away.length();
      double stop = Math.min((Double)this.parkDistance.get(), this.hiddenRange() - 1.0);
      if (distance < 0.1) {
         return false;
      } else {
         List<Vec3> found = null;

         for (int lift = 0; lift <= 60 && found == null; lift += 20) {
            double angle = Math.toRadians(lift);
            Vec3 flat = new Vec3(away.x, 0.0, away.z);
            flat = flat.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
            Vec3 direction = lift == 0
               ? away.normalize()
               : new Vec3(flat.x * Math.cos(angle), Math.sin(angle), flat.z * Math.cos(angle));
            Vec3 spot = targetPos.add(direction.scale(stop));
            if (!(from.distanceTo(spot) < 0.5) && this.space.fits(spot)) {
               found = PathFinder.find(this.space, from, spot, (Double)this.range.get() * 1.5 + 10.0, lift == 0 ? 1500 : 600, this.step());
            }
         }

         if (found == null) {
            return false;
         } else {
            this.ghost = from;
            this.travel = new ArrayList<>(found);
            this.travelTicks = 0;
            this.plan = null;
            this.aiming = false;
            this.state = KawaiiSpear.State.Travel;
            return true;
         }
      }
   }

   private void tickTravel() {
      if (!this.isSteering() && this.target != null && this.isGhost()) {
         if (this.travelTicks > 0 && this.travelTicks % 10 == 0) {
            int ticks = this.travelTicks;
            if (this.startTravel(this.ghost)) {
               this.travelTicks = ticks;
            }
         }

         if (!this.flyGhost()) {
            if (this.travel.isEmpty()) {
               this.state = KawaiiSpear.State.Parked;
               this.unreachable = 0;
            } else if (!this.startTravel(this.ghost)) {
               this.startReturn();
            }
         }
      } else {
         this.startReturn();
      }
   }

   private void startReturn() {
      this.plan = null;
      this.aiming = false;
      this.state = KawaiiSpear.State.Return;
      this.travelTicks = 0;
      this.travel = List.of();
      this.tickReturn();
   }

   private void tickReturn() {
      Vec3 home = this.mc.player.position();
      if (this.ghost.distanceTo(home) <= this.hiddenRange()) {
         List<Vec3> route = this.route(this.ghost, home, this.hiddenRange(), 700);
         if (route != null) {
            List<Vec3> points = PathFinder.split(this.ghost, route, this.step());
            if (this.budget.allows(this.ghost, points, List.of(), this.careful())) {
               this.burst(points, this.mc.player.getYRot(), this.mc.player.getXRot());
               this.state = KawaiiSpear.State.Home;
               this.ghost = null;
               return;
            }
         }
      }

      if (this.travel.isEmpty()) {
         List<Vec3> route = PathFinder.find(this.space, this.ghost, home, (Double)this.range.get() * 3.0 + 20.0, 2500, this.step());
         if (route == null) {
            this.moveBodyToGhost();
            return;
         }

         this.travel = new ArrayList<>(route);
      }

      if (this.flyGhost()) {
         this.returnFails = 0;
      } else {
         this.travel = List.of();
         if (++this.returnFails >= 5) {
            this.moveBodyToGhost();
            return;
         }
      }

      if (this.state == KawaiiSpear.State.Return && this.ghost.distanceTo(home) < 0.01) {
         this.state = KawaiiSpear.State.Home;
         this.ghost = null;
      }
   }

   private boolean flyGhost() {
      if (this.travel.isEmpty()) {
         return false;
      } else {
         Vec3 corner = this.travel.getFirst();
         double left = this.ghost.distanceTo(corner);
         double speed = left < 0.01 ? (Double)this.parkSpeed.get() : this.topSpeed(corner.subtract(this.ghost), (Double)this.parkSpeed.get());
         Vec3 next = null;

         for (double length = Math.min(speed, left); next == null; length /= 2.0) {
            Vec3 point = length >= left ? corner : this.ghost.add(corner.subtract(this.ghost).scale(length / left));
            if (this.isClear(this.ghost, point)) {
               next = point;
            } else if (length < 0.2) {
               return false;
            }
         }

         float[] look = this.target != null
            ? this.look(next, this.predictedBox(this.target).getCenter())
            : new float[]{this.mc.player.getYRot(), this.mc.player.getXRot()};
         this.moveGhost(next, look[0], look[1]);
         this.travelTicks++;
         if (next == corner) {
            this.travel.removeFirst();
         }

         return true;
      }
   }

   private void comeHomeNow() {
      if (this.state == KawaiiSpear.State.Hold) {
         this.burst(this.homePoints(), this.sentYaw, this.sentPitch);
         if (this.holdReturn == KawaiiSpear.State.Home) {
            return;
         }
      }

      Vec3 home = this.mc.player.position();
      List<Vec3> points = PathFinder.lineClear(this.space, this.ghost, home, this.step())
         ? PathFinder.split(this.ghost, List.of(home), this.step())
         : null;
      if (points != null && this.budget.allows(this.ghost, points, List.of(), false)) {
         this.burst(points, this.mc.player.getYRot(), this.mc.player.getXRot());
      } else {
         this.moveBodyToGhost();
      }

      this.state = KawaiiSpear.State.Home;
      this.ghost = null;
   }

   private void moveBodyToGhost() {
      this.mc.player.setPos(this.ghost.x, this.ghost.y, this.ghost.z);
      this.mc.player.setDeltaMovement(0.0, 0.0, 0.0);
      this.state = KawaiiSpear.State.Home;
      this.ghost = null;
      this.info("Could not get back in time, so you are now where the spear was.", new Object[0]);
   }

   private void burst(List<Vec3> points, float yaw, float pitch) {
      if (!points.isEmpty()) {
         this.ticksSinceBurst = 0;
      }

      for (Vec3 point : points) {
         this.moveGhost(point, yaw, pitch);
      }
   }

   private void moveGhost(Vec3 to, float yaw, float pitch) {
      this.busy++;
      this.send(new ServerboundMovePlayerPacket.PosRot(to.x, to.y, to.z, yaw, pitch, false, false));
      this.ghost = to;
      this.sentYaw = yaw;
      this.sentPitch = pitch;
   }

   private void send(ServerboundMovePlayerPacket packet) {
      this.sendingOwn = true;

      try {
         this.mc.getConnection().send(packet);
      } finally {
         this.sendingOwn = false;
      }
   }

   @EventHandler(
      priority = 200
   )
   private void onSendPacket(Send event) {
      if (this.mc.player != null) {
         if (event.packet instanceof ServerboundMovePlayerPacket move) {
            if (this.sendingOwn) {
               this.budget.sentMove();
            } else if (this.rubberbanded) {
               this.budget.sentMove();
            } else if (!this.isAway() && this.lastChaseTick != this.ticks) {
               if (!this.aiming && (move.hasPosition() || move.hasRotation()) && move.hasRotation()) {
                  this.budget.sentMove();
               } else {
                  event.cancel();
                  float yaw = this.aiming ? this.sentYaw : this.mc.player.getYRot();
                  float pitch = this.aiming ? this.sentPitch : this.mc.player.getXRot();
                  if (move.hasPosition()) {
                     Vec3 pos = this.mc.player.position();
                     this.send(
                        new ServerboundMovePlayerPacket.PosRot(
                           move.getX(pos.x),
                           move.getY(pos.y),
                           move.getZ(pos.z),
                           yaw,
                           pitch,
                           move.isOnGround(),
                           move.horizontalCollision()
                        )
                     );
                  } else {
                     this.send(new ServerboundMovePlayerPacket.Rot(yaw, pitch, move.isOnGround(), move.horizontalCollision()));
                  }
               }
            } else {
               event.cancel();
            }
         } else if (this.state == KawaiiSpear.State.Hold && (Boolean)this.keepMomentum.get() && event.packet instanceof ServerboundClientTickEndPacket) {
            event.cancel();
         }
      }
   }

   @EventHandler
   private void onReceivePacket(Receive event) {
      this.log.received(event.packet);
      if (event.packet instanceof ClientboundPlayerPositionPacket) {
         this.rubberbanded = true;
      } else if (event.packet instanceof ClientboundDamageEventPacket damage && damage.entityId() == this.targetId && damage.sourceDirectId() == this.ownId) {
         this.landedAt = now();
         this.confirmed.incrementAndGet();
      }
   }

   @EventHandler
   private void onPacketSent(Sent event) {
      this.log.sent(event.packet, this.sendingOwn);
   }

   private void onRubberband() {
      this.rubberbanded = false;
      this.rubberbands++;
      if (this.sinceHit <= this.pingTicks() + 6) {
         this.hitReadyAt = Math.max(this.hitReadyAt, this.tickTime + 200.0);
      }

      if (this.ticks - this.lastChaseTick <= this.pingTicks() + 4) {
         this.chasePause = this.ticks + 4;
         this.slowChaseUntil = this.ticks + 100;
      }

      this.chasePath = List.of();
      if (this.packets.get() == KawaiiSpear.Packets.Auto
         && this.slowDown < 2
         && this.ticks - this.overBudgetTick <= this.pingTicks() + 4
         && ++this.refusedFast >= 2.0) {
         this.slowDown++;
         this.refusedFast = 0.0;
         this.lastSetback = this.ticks;
      }

      boolean jumped = this.ticks - this.lastJumpTick <= this.pingTicks() + 6 && this.lastJumpTick != this.countedJumpTick;
      if (this.wallTest == null && jumped && !this.isSteering()) {
         this.countedJumpTick = this.lastJumpTick;
         if (++this.refusedJumps >= 3) {
            this.clipLimit = Math.max(this.provenJump + 0.01, Math.max(1.5, this.lastJump - 0.9));
            this.clipLimitUntil = this.ticks + 200;
            this.refusedJumps = 0;
            this.log.note(String.format("jumps up to %.1f for 10 seconds", this.clipLimit));
         }
      }

      this.budget.sentNothingMove();
      this.state = KawaiiSpear.State.Home;
      this.ghost = null;
      this.travel = List.of();
      this.plan = null;
      this.aiming = false;
      this.waitingForConfirm = false;
      this.flown = Vec3.ZERO;
      this.flyPath = this.escapePath = List.of();
      this.setRunPhase(false);
      this.sinceTrip = 1000;
   }

   private boolean isHeld(KeyMapping key) {
      return this.mc.screen == null ? Input.isPressed(key) : key.isDown();
   }

   private boolean isSteering() {
      return this.isHeld(this.mc.options.keyUp)
         || this.isHeld(this.mc.options.keyDown)
         || this.isHeld(this.mc.options.keyLeft)
         || this.isHeld(this.mc.options.keyRight)
         || this.isHeld(this.mc.options.keyJump)
         || this.isHeld(this.mc.options.keyShift);
   }

   private boolean isHovering() {
      return (Boolean)this.hover.get()
         && !this.isSteering()
         && !this.mc.player.onGround()
         && !this.mc.player.isInWater()
         && !this.mc.player.isInLava();
   }

   private boolean canSteer() {
      return (Boolean)this.steering.get()
         && this.mc.player.isFallFlying()
         && this.isSteering()
         && (this.target != null || this.isEscaping() && (this.escapeHeading != null || this.hasThreats()));
   }

   private void prepareFly() {
      boolean away = this.isAway();
      if (!this.isEscaping()) {
         this.escapeHeading = null;
      }

      boolean steer = !away && this.canSteer();
      boolean back = !away && this.isHovering() && this.mc.player.isFallFlying() && this.shouldBackOff();
      if (!back) {
         this.backingOff = false;
      }

      boolean self = back || steer && this.isEscaping() && !this.escapeWithS;
      this.driveFly(steer || back, self);
      if (steer && this.isEscaping()) {
         this.mc.options.keyDown.setDown(!self);
      }

      if (this.selfFlying && !self) {
         this.mc.options.keyUp.setDown(this.isHeld(this.mc.options.keyUp));
      }

      this.selfFlying = self;
      if ((steer || back) && this.flySpeed < 0.3) {
         this.noSpeedTicks++;
         if (this.isEscaping() && this.noSpeedTicks % 6 == 0) {
            this.escapeWithS = !this.escapeWithS;
         }

         boolean keys = this.isHeld(this.mc.options.keyUp) || this.isHeld(this.mc.options.keyDown);
         if (keys && this.noSpeedTicks > 20 && this.noSpeedWarning == 0) {
            this.warning("You are not getting any speed. Turn on VolytraFly.", new Object[0]);
            this.noSpeedWarning = 200;
         }
      } else {
         this.noSpeedTicks = 0;
      }
   }

   private void driveFly(boolean steer, boolean self) {
      Modules modules = Modules.get();
      Module fly = modules == null ? null : modules.get("volytra-fly");
      boolean on = steer && fly != null && fly.isActive();
      Object[] wanted = new Object[]{on && self ? Boolean.TRUE : null, on && self ? -128.0 : null, on ? Boolean.FALSE : null, on ? Boolean.FALSE : null};

      for (int i = 0; i < FLY_KEYS.length; i++) {
         Setting<?> setting = fly == null ? null : fly.settings.get(FLY_KEYS[i]);
         if (setting != null && setting.get() != null) {
            if (wanted[i] != null && setting.get().getClass() == wanted[i].getClass()) {
               if (this.flyOld[i] == null) {
                  this.flyOld[i] = setting.get();
               }

               change(setting, wanted[i]);
            } else if (this.flyOld[i] != null) {
               change(setting, this.flyOld[i]);
               this.flyOld[i] = null;
            }
         }
      }
   }

    @SuppressWarnings("unchecked")
    private static void change(Setting<?> setting, Object value) {
        if (!value.equals(setting.get())) {
            ((Setting<Object>) setting).set(value);
        }
    }

   private double maxClimb() {
      Modules modules = Modules.get();
      Module fly = modules == null ? null : modules.get("volytra-fly");
      Setting<?> vertical = fly != null && fly.isActive() ? fly.settings.get("maximum-vertical-speed") : null;
      return vertical != null && vertical.get() instanceof Double speed && speed > 0.1 ? Math.max(0.5, Math.min(5.0, speed * 0.5)) : 2.5;
   }

   @EventHandler(
      priority = 300
   )
   private void onPlayerMoveFirst(PlayerMoveEvent event) {
      if (this.mc.player != null && this.mc.level != null && event.type == MoverType.SELF && !this.isAway()) {
         if (this.canSteer() || this.backingOff) {
            double flat = Math.sqrt(this.flown.x * this.flown.x + this.flown.z * this.flown.z);
            if (!(flat < 0.05)) {
               double forward = this.selfFlying
                  ? 1.0
                  : (this.isHeld(this.mc.options.keyUp) ? 1 : 0) - (this.isHeld(this.mc.options.keyDown) ? 1 : 0);
               double right = this.selfFlying
                  ? 0.0
                  : (this.isHeld(this.mc.options.keyRight) ? 1 : 0) - (this.isHeld(this.mc.options.keyLeft) ? 1 : 0);
               if (!this.yawSwapped) {
                  this.savedYaw = this.mc.player.getYRot();
                  this.yawSwapped = true;
               }

               this.mc
                  .player
                  .setYRot(
                     (float)(Math.toDegrees(Math.atan2(this.flown.z, this.flown.x)) - 90.0 - Math.toDegrees(Math.atan2(right, forward)))
                  );
            }
         }
      }
   }

   private void restoreYaw() {
      if (this.yawSwapped) {
         this.yawSwapped = false;
         if (this.mc.player != null) {
            this.mc.player.setYRot(this.savedYaw);
         }
      }
   }

   @EventHandler(
      priority = -300
   )
   private void onPlayerMove(PlayerMoveEvent event) {
      this.restoreYaw();
      if (this.mc.player != null && this.mc.level != null && event.type == MoverType.SELF) {
         boolean again = this.lastMoveTick == this.ticks;
         this.lastMoveTick = this.ticks;
         if (this.isAway()) {
            this.setMovement(event, Vec3.ZERO);
         } else {
            double speed = Math.sqrt(event.movement.x * event.movement.x + event.movement.z * event.movement.z);
            if (!this.canSteer() && !this.backingOff) {
               this.escapePath = List.of();
               if (this.isHovering()) {
                  this.setMovement(event, Vec3.ZERO);
               } else {
                  this.flySpeed = speed;
                  this.flown = new Vec3(event.movement.x, event.movement.y, event.movement.z);
               }
            } else if (again) {
               if (event.movement != Vec3.ZERO) {
                  ((IVec3d)event.movement).meteor$set(0.0, 0.0, 0.0);
               }
            } else {
               this.flySpeed = speed;
               boolean trip = this.ticksSinceBurst < 1;
               if (trip) {
                  speed = Math.min(speed, this.step());
               }

               Vec3 pos = this.mc.player.position();
               Vec3 move = this.backingOff ? this.limit(pos, this.retreat(pos, speed), speed) : this.steer(pos, speed);
               if (trip && move.length() > this.step()) {
                  move = move.scale(this.step() / move.length());
               }

               this.setMovement(event, move);
            }
         }
      }
   }

   private void setMovement(PlayerMoveEvent event, Vec3 movement) {
      if (event.movement != Vec3.ZERO) {
         ((IVec3d)event.movement).meteor$set(movement.x, movement.y, movement.z);
      }

      this.mc.player.setDeltaMovement(movement.x, movement.y, movement.z);
      this.flown = movement;
   }

   private Vec3 cap(Vec3 move, double speed) {
      double flat = Math.sqrt(move.x * move.x + move.z * move.z);
      double climb = this.maxClimb();
      double scale = 1.0;
      if (flat > speed) {
         scale = speed / flat;
      }

      if (Math.abs(move.y) * scale > climb) {
         scale = climb / Math.abs(move.y);
      }

      return scale < 1.0 ? move.scale(scale) : move;
   }

   private double topSpeed(Vec3 direction, double speed) {
      return this.cap(direction.normalize().scale(1000.0), speed).length();
   }

   private Vec3 limit(Vec3 pos, Vec3 wanted, double speed) {
      Vec3 capped = this.cap(wanted, speed);
      Vec3 turned = this.turn(capped);
      if (this.isClear(pos, pos.add(turned))) {
         return turned;
      } else {
         for (double part = 1.0; part > 0.1; part /= 2.0) {
            if (this.isClear(pos, pos.add(capped.scale(part)))) {
               return capped.scale(part);
            }
         }

         return Vec3.ZERO;
      }
   }

   private Vec3 turn(Vec3 wanted) {
      double limit = (Double)this.turnLimit.get();
      if (wanted.distanceTo(this.flown) <= limit) {
         return wanted;
      } else {
         double before = this.flown.length();
         double along = before < 0.01 ? 0.0 : wanted.dot(this.flown) / before;
         if (before > limit / 2.0 && along < wanted.length() * 0.5) {
            return Vec3.ZERO;
         } else {
            Vec3 kept = before < 0.01 ? Vec3.ZERO : this.flown.scale(Math.max(0.0, Math.min(1.0, along / before)));
            Vec3 change = wanted.subtract(kept);
            return change.length() <= limit ? wanted : kept.add(change.scale(limit / change.length()));
         }
      }
   }

   private Vec3 steer(Vec3 pos, double speed) {
      if (this.target == null) {
         return this.limit(pos, this.escape(pos, speed), speed);
      } else {
         Vec3 targetPos = this.predictedPos(this.target);
         boolean w = this.isHeld(this.mc.options.keyUp);
         boolean s = this.isHeld(this.mc.options.keyDown);
         if (!s) {
            this.escapePath = List.of();
         }

         Vec3 main = Vec3.ZERO;
         if (w && !s) {
            if (this.isRunning()) {
               if (this.runIn && this.lunging) {
                  return this.lunge(pos, speed);
               }

               main = this.runIn ? this.follow(pos, targetPos, speed) : this.runOut(pos, speed);
            } else {
               main = this.follow(pos, targetPos, speed);
            }
         } else if (s && !w) {
            main = this.escape(pos, speed);
         }

         Vec3 side = Vec3.ZERO;
         Vec3 toTarget = new Vec3(targetPos.x - pos.x, 0.0, targetPos.z - pos.z);
         if (toTarget.lengthSqr() > 0.01) {
            Vec3 right = new Vec3(-toTarget.z, 0.0, toTarget.x).normalize();
            if (this.isHeld(this.mc.options.keyRight)) {
               side = side.add(right);
            }

            if (this.isHeld(this.mc.options.keyLeft)) {
               side = side.subtract(right);
            }
         }

         if (this.isHeld(this.mc.options.keyJump)) {
            side = side.add(0.0, 1.0, 0.0);
         }

         if (this.isHeld(this.mc.options.keyShift)) {
            side = side.add(0.0, -1.0, 0.0);
         }

         if (side.lengthSqr() < 0.01) {
            return this.limit(pos, main, speed);
         } else {
            boolean both = main.lengthSqr() > 0.01;
            side = side.normalize().scale(Math.max(speed, this.maxClimb()) * (both ? 0.6 : 1.0));
            Vec3 mixed = main.add(side);
            return this.limit(pos, both && !this.isClear(pos, pos.add(this.cap(mixed, speed))) ? main : mixed, speed);
         }
      }
   }

   private Vec3 follow(Vec3 pos, Vec3 targetPos, double speed) {
      Vec3 goal;
      if (this.isGhost()) {
         Vec3 away = pos.subtract(targetPos);
         double distance = away.length();
         if (distance <= (Double)this.safeDistance.get()) {
            return Vec3.ZERO;
         }

         goal = targetPos.add(away.scale((Double)this.safeDistance.get() / distance));
      } else {
         if (this.plan != null && this.plan.target == this.target && this.plan.clip != 0) {
            return Vec3.ZERO;
         }

         if (this.plan != null && this.plan.target == this.target) {
            goal = targetPos.add(this.plan.spot);
         } else {
            Vec3 center = this.predictedBox(this.target).getCenter();
            Vec3 away = this.eye(pos).subtract(center);
            if (away.lengthSqr() < 0.01) {
               away = new Vec3(0.0, 1.0, 0.0);
            }

            goal = center.add(outward(away.normalize(), this.predictedBox(this.target), (Double)this.strikeDistance.get()))
               .subtract(0.0, this.eyeHeight(), 0.0);
         }
      }

      return this.flyTo(pos, goal, speed);
   }

   private Vec3 flyTo(Vec3 pos, Vec3 goal, double speed) {
      double left = pos.distanceTo(goal);
      if (left < 0.01) {
         return Vec3.ZERO;
      } else {
         Vec3 straight = this.cap(goal.subtract(pos), speed);
         if (PathFinder.lineClear(this.space, pos, goal, 3.0)) {
            this.flyPath = List.of();
            if (this.isClear(pos, pos.add(straight))) {
               return straight;
            }
         }

         while (!this.flyPath.isEmpty() && this.flyPath.getFirst().distanceTo(pos) < 0.05) {
            this.flyPath.removeFirst();
         }

         boolean stale = this.flyPath.isEmpty() || this.flyGoal == null || this.flyGoal.distanceTo(goal) > 2.0 || this.flyPathAge > 10;
         if (stale && this.flyPathAge >= 3) {
            this.flyPathAge = 0;
            this.flyGoal = goal;
            List<Vec3> found = PathFinder.find(this.space, pos, goal, (Double)this.range.get() * 1.5 + 10.0, 1500, 3.0);
            this.flyPath = (List<Vec3>)(found == null ? List.of() : new ArrayList<>(found));
         }

         if (!this.flyPath.isEmpty()) {
            Vec3 corner = this.flyPath.getFirst();
            double distance = pos.distanceTo(corner);
            Vec3 move = this.cap(corner.subtract(pos), speed);
            if (distance > 0.01 && this.isClear(pos, pos.add(move))) {
               return move;
            }

            this.flyPath = List.of();
         }

         for (double part = 1.0; part > 0.1; part /= 2.0) {
            if (this.isClear(pos, pos.add(straight.scale(part)))) {
               return straight.scale(part);
            }
         }

         return Vec3.ZERO;
      }
   }

   private boolean isEscaping() {
      return this.isHeld(this.mc.options.keyDown) && !this.isHeld(this.mc.options.keyUp);
   }

   private boolean isRunning() {
      return this.mode.get() == KawaiiSpear.Mode.HitAndRun
         && (Boolean)this.steering.get()
         && this.target != null
         && this.state == KawaiiSpear.State.Home
         && this.mc.player.isFallFlying()
         && this.isHeld(this.mc.options.keyUp)
         && !this.isHeld(this.mc.options.keyDown);
   }

   private void setRunPhase(boolean in) {
      if (this.runIn != in) {
         this.runPhaseTicks = 0;
      }

      if (in && !this.runIn) {
         this.confirmedAtRunStart = this.confirmed.get();
      }

      this.runIn = in;
      if (in) {
         this.runDirection = null;
      } else {
         this.lunging = false;
      }
   }

   private boolean updateRun(boolean started) {
      Vec3 pos = this.mc.player.position();
      AABB box = this.predictedBox(this.target);
      double distance = Math.sqrt(box.distanceToSqr(this.eye(pos)));
      if (started) {
         this.runPhaseTicks = 0;
         this.runIn = false;
         this.runDirection = null;
         if (distance > this.runUp()) {
            this.setRunPhase(true);
         }
      }

      this.runPhaseTicks++;
      boolean lane = this.wallTest == null && this.hasLane(pos, box);
      if (lane) {
         this.noSpearLine = 0;
         if (this.plan != null && (this.plan.kind != KawaiiSpear.Kind.Spear || this.plan.clip != 0)) {
            this.plan = null;
         }
      }

      KawaiiSpear.Kind kind = this.kind();
      boolean solid = kind == KawaiiSpear.Kind.Solid;
      boolean charged = this.attackType() == KawaiiSpear.Attack.Charged && kind == KawaiiSpear.Kind.Spear;
      boolean weapon = this.holdWeapon(solid);
      if (charged) {
         this.lungeReady = weapon && this.charge();
      } else {
         this.releaseUse();
         this.lungeReady = weapon && !this.mc.player.isUsingItem();
      }

      int wait = charged ? Math.max((Integer)this.minDelay.get(), 11) : this.jabWait(solid);
      int flight = this.lungeTicks(distance, box.getCenter().subtract(this.eye(pos))) - 1;
      if (this.runIn && this.lunging && this.confirmed.get() > this.confirmedAtRunStart) {
         this.countHit();
         this.confirmedBefore = this.confirmedAtRunStart;
         this.setRunPhase(false);
      }

      if (!this.runIn) {
         boolean far = distance >= this.runUp() * 0.85 || this.runPhaseTicks > 25;
         if (far && this.lungeReady && this.sinceHit + flight >= wait) {
            this.setRunPhase(true);
         }
      } else if (!this.lungeReady && distance <= this.runUp()) {
         this.setRunPhase(false);
      }

      if (!this.runIn) {
         this.plan = null;
         this.aiming = false;
         return false;
      } else {
         this.lunging = charged && lane;
         if (!this.lunging) {
            return true;
         } else {
            this.plan = null;
            this.noSpearLine = 0;
            return false;
         }
      }
   }

   private double runUp() {
      double needed = 3.7;
      double step = 0.0;

      do {
         step = Math.min(this.flySpeed, step + (Double)this.turnLimit.get());
         needed += step;
      } while (step < this.flySpeed - 0.01);

      return Math.max((Double)this.backOff.get(), needed);
   }

   private int lungeTicks(double distance, Vec3 direction) {
      double top = Math.max(0.5, this.topSpeed(direction, this.flySpeed));
      double step = 0.0;

      int count;
      for (count = 0; distance > 4.2 && count < 60; count++) {
         step = Math.min(top, step + (Double)this.turnLimit.get());
         distance -= step;
      }

      return Math.max(1, count);
   }

   private boolean hasLane(Vec3 from, AABB box) {
      Vec3 eye = this.eye(from);
      Vec3 direction = box.getCenter().subtract(eye);
      if (direction.lengthSqr() < 0.01) {
         return false;
      } else {
         direction = direction.normalize();
         Optional<Vec3> surface = box.clip(eye, eye.add(direction.scale(300.0)));
         if (surface.isEmpty()) {
            return false;
         } else {
            double distance = eye.distanceTo(surface.get());
            Vec3 stop = from.add(direction.scale(Math.max(0.0, distance - 2.3)));
            return PathFinder.lineClear(this.space, from, stop, 3.0) && this.isOpen(this.eye(stop), surface.get());
         }
      }
   }

   private boolean isOpen(Vec3 from, Vec3 to) {
      return this.mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.mc.player)).getType()
         == HitResult.Type.MISS;
   }

   private Vec3 lunge(Vec3 pos, double speed) {
      AABB box = this.predictedBox(this.target);
      Vec3 eye = this.eye(pos);
      Vec3 direction = box.getCenter().subtract(eye).normalize();
      Optional<Vec3> surface = box.clip(eye, eye.add(direction.scale(300.0)));
      if (surface.isEmpty()) {
         this.setRunPhase(false);
         return this.runOut(pos, speed);
      } else {
         Vec3 targetMove = this.velocity(this.target);
         double top = this.topSpeed(direction, speed);
         double before = Math.max(0.0, this.flown.dot(direction));
         double length = this.lungeStep(eye.distanceTo(surface.get()), top, before, targetMove.dot(direction));
         if (!this.isClear(pos, pos.add(direction.scale(length)))) {
            this.lunging = false;
            return this.limit(pos, this.follow(pos, this.predictedPos(this.target), speed), speed);
         } else {
            Vec3 move = this.limit(pos, direction.scale(length), speed);
            Vec3 after = pos.add(move);
            double reached = Math.sqrt(box.distanceToSqr(this.eye(after)));
            float[] look = this.look(after, box.getCenter());
            float yawNow = this.aiming ? this.sentYaw : look[0];
            boolean aimed = this.aiming;
            Vec3 next = after.add(direction.scale(Math.max(0.0, Math.min(top, reached - 2.3))));
            float yawNext = this.look(next, box.getCenter().add(targetMove))[0];
            if (reached <= 4.35) {
               if (aimed && this.lungeReady && this.spearHits(after, yawNow, look[1], box)) {
                  this.countHit();
                  this.confirmedBefore = this.confirmedAtRunStart;
                  this.flash = 5;
                  this.flashSpot = after;
                  this.flashRoute = List.of();
               }

               this.setRunPhase(false);
            }

            this.aiming = true;
            this.aimAge = 1;
            this.sentYaw = yawNext;
            this.sentPitch = look[1];
            return move;
         }
      }
   }

   private double lungeStep(double distance, double top, double before, double targetAway) {
      double limit = (Double)this.turnLimit.get();
      double most = Math.min(top, before + limit);
      double best = most;
      double bestScore = -1.0;

      for (double first = most; first >= 0.0; first -= 0.2) {
         double step = first;
         double left = distance - first;

         for (int tick = 0; tick < 25 && left >= 2.3; tick++) {
            if (left <= 4.2) {
               double score = step * 10.0 - tick;
               if (score > bestScore) {
                  bestScore = score;
                  best = first;
               }
               break;
            }

            step = Math.min(top, step + limit);
            left -= step - targetAway;
         }
      }

      return best;
   }

   private boolean spearHits(Vec3 feet, float yaw, float pitch, AABB box) {
      double y = Math.toRadians(yaw);
      double p = Math.toRadians(pitch);
      Vec3 direction = new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
      Vec3 eye = this.eye(feet);
      Optional<Vec3> hit = box.clip(eye, eye.add(direction.scale(8.0)));
      return hit.isPresent() && eye.distanceTo(hit.get()) <= 4.5 && this.isOpen(eye, hit.get());
   }

   private Vec3 runOut(Vec3 pos, double speed) {
      AABB box = this.predictedBox(this.target);
      Vec3 center = box.getCenter().subtract(0.0, this.eyeHeight(), 0.0);
      this.aiming = pos.distanceTo(center) < 12.0;
      if (this.aiming) {
         this.sentYaw = this.look(center, this.eye(pos))[0];
         this.sentPitch = 0.0F;
      }

      if (this.runDirection == null || this.runDirectionAge >= 5) {
         Vec3 found = this.runDirection(pos, center, box);
         if (found == null) {
            return this.retreat(pos, speed);
         }

         this.runDirection = found;
         this.runDirectionAge = 0;
      }

      return this.flyTo(pos, center.add(this.runDirection.scale(this.runUp() + 0.5)), speed);
   }

   private Vec3 runDirection(Vec3 pos, Vec3 center, AABB box) {
      Vec3 away = pos.subtract(center);
      away = away.lengthSqr() < 0.01 ? new Vec3(0.0, 1.0, 0.0) : away.normalize();
      double distance = this.runUp() + 0.5;
      List<Vec3> others = this.threats(center, distance + 16.0);
      others.removeIf(threat -> threat.distanceTo(this.target.position()) < 0.5);
      Vec3 best = null;
      double bestScore = -1.0E9;

      for (Vec3 direction : directions(away)) {
         double facing = direction.dot(away);
         if (!(facing < -0.2)) {
            Vec3 spot = center.add(direction.scale(distance));
            if (this.space.fits(spot)) {
               double score = facing + 0.7 * this.topSpeed(direction, this.flySpeed) / Math.max(0.5, this.flySpeed);
               if (this.runDirection != null) {
                  score += 0.3 * direction.dot(this.runDirection);
               }

               if (PathFinder.lineClear(this.space, pos, spot, 3.0)) {
                  score++;
               }

               if (this.hasLane(spot, box)) {
                  score++;
               }

               for (Vec3 other : others) {
                  if (other.distanceTo(spot) < 12.0) {
                     score--;
                  }
               }

               if (score > bestScore) {
                  bestScore = score;
                  best = direction;
               }
            }
         }
      }

      return best;
   }

   private static List<Vec3> directions(Vec3 first) {
      List<Vec3> directions = new ArrayList<>();
      directions.add(first);

      for (int x = -1; x <= 1; x++) {
         for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
               if (x != 0 || y != 0 || z != 0) {
                  directions.add(new Vec3(x, y, z).normalize());
               }
            }
         }
      }

      return directions;
   }

   private boolean hasThreats() {
      return !this.threats(this.mc.player.position(), (Double)this.escapeRange.get()).isEmpty();
   }

   private Vec3 escape(Vec3 pos, double speed) {
      List<Vec3> players = new ArrayList<>();
      List<Vec3> crystals = new ArrayList<>();

      for (Entity entity : this.mc.level.entitiesForRendering()) {
         double distance = entity.position().distanceTo(pos);
         if (entity instanceof EndCrystal) {
            if (distance < 16.0) {
               crystals.add(entity.position());
            }
         } else if (distance <= (Double)this.escapeRange.get()
            && entity instanceof Player player
            && player != this.mc.player
            && player.isAlive()
            && this.isEnemy(player)) {
            players.add(entity.position());
            players.add(entity.position().add(this.velocity(entity).scale(5.0)));
         }
      }

      if (players.isEmpty() && this.target != null) {
         players.add(this.target.position());
      }

      if (this.flown.lengthSqr() > 0.25) {
         this.escapeHeading = this.flown.normalize();
      }

      if (players.isEmpty() && crystals.isEmpty()) {
         if (this.escapeHeading == null) {
            return Vec3.ZERO;
         }

         players.add(pos.subtract(this.escapeHeading.scale(20.0)));
      }

      while (!this.escapePath.isEmpty() && this.escapePath.getFirst().distanceTo(pos) < 0.05) {
         this.escapePath.removeFirst();
      }

      boolean again = this.escapePath.isEmpty()
         || PathFinder.length(pos, this.escapePath) < speed * 3.0 + 6.0
         || safety(this.escapePath.getLast(), players, crystals) < safety(pos, players, crystals) + 4.0
         || !staysAway(pos, this.escapePath.getFirst(), players, 3.0);
      if (again && this.escapeAge >= (this.escapePath.isEmpty() ? 2 : 5)) {
         this.escapeAge = 0;
         ToDoubleFunction<Vec3> score = spot -> safety(spot, players, crystals)
            - 0.5 * Math.max(0.0, pos.y - spot.y)
            - 0.15 * Math.max(0.0, spot.y - pos.y);
         double horizon = Math.max(40.0, Math.min(80.0, speed * 8.0));
         List<Vec3> found = PathFinder.escape(this.escapeSpace(players, 8.0), pos, score, horizon, 1200, 3.0);
         if (found == null || safety(found.getLast(), players, crystals) < 16.0) {
            List<Vec3> daring = PathFinder.escape(this.escapeSpace(players, 3.0), pos, score, horizon, 3000, 3.0);
            if (daring != null && (found == null || safety(daring.getLast(), players, crystals) > safety(found.getLast(), players, crystals) + 4.0)) {
               found = daring;
            }

            this.escapeAge = -10;
         }

         if (found != null) {
            this.escapePath = new ArrayList<>(found);
         }
      }

      if (!this.escapePath.isEmpty()) {
         Vec3 corner = this.escapePath.getFirst();
         Vec3 move = this.cap(corner.subtract(pos), speed);

         for (double part = 1.0; part > 0.05; part /= 2.0) {
            if (this.isClear(pos, pos.add(move.scale(part)))) {
               return move.scale(part);
            }
         }

         this.escapePath = List.of();
      }

      return this.retreat(pos, speed);
   }

   private static double safety(Vec3 spot, List<Vec3> players, List<Vec3> crystals) {
      double safety = 200.0;

      for (Vec3 player : players) {
         safety = Math.min(safety, player.distanceTo(spot));
      }

      for (Vec3 crystal : crystals) {
         safety -= Math.max(0.0, 13.0 - crystal.distanceTo(spot));
      }

      return safety;
   }

   private PathFinder.Space escapeSpace(List<Vec3> players, double keepAway) {
      return new PathFinder.Space() {
         @Override
         public boolean fits(Vec3 feet) {
            return KawaiiSpear.this.space.fits(feet);
         }

         @Override
         public boolean clear(Vec3 from, Vec3 to) {
            return KawaiiSpear.staysAway(from, to, players, keepAway) && KawaiiSpear.this.isClear(from, to);
         }

         @Override
         public boolean roundTrip() {
            return false;
         }
      };
   }

   private static boolean staysAway(Vec3 from, Vec3 to, List<Vec3> players, double keepAway) {
      for (Vec3 player : players) {
         double after = player.distanceTo(to);
         if (after < keepAway && after < player.distanceTo(from) - 0.01) {
            return false;
         }
      }

      return true;
   }

   private Vec3 retreat(Vec3 pos, double speed) {
      Vec3 away = Vec3.ZERO;

      for (Vec3 threat : this.threats(pos, (Double)this.escapeRange.get())) {
         Vec3 from = pos.subtract(threat);
         double distance = Math.max(0.5, from.length());
         away = away.add(from.scale(1.0 / (distance * distance)));
      }

      if (away.lengthSqr() < 1.0E-6 && this.target != null) {
         away = pos.subtract(this.target.position());
      }

      away = away.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 1.0, 0.0) : away.normalize();
      Vec3 best = Vec3.ZERO;
      double bestScore = -1.0E9;
      double look = Math.max(8.0, speed * 3.0);

      for (Vec3 direction : directions(away)) {
         double facing = direction.dot(away);
         if (!(facing < -0.3)) {
            double room = 0.0;

            for (Vec3 at = pos; room < look; room += 2.0) {
               Vec3 next = at.add(direction.scale(2.0));
               if (!this.isClear(at, next)) {
                  break;
               }

               at = next;
            }

            double length = speed;

            while (length > 0.2 && !this.isClear(pos, pos.add(direction.scale(length)))) {
               length /= 2.0;
            }

            if (!(length <= 0.2)) {
               double score = facing + 0.8 * Math.min(1.0, room / look) + 0.4 * length / Math.max(0.1, speed) + 0.15 * direction.dot(this.lastRetreat);
               if (score > bestScore) {
                  bestScore = score;
                  best = direction.scale(length);
               }
            }
         }
      }

      this.lastRetreat = best.lengthSqr() > 0.0 ? best.normalize() : Vec3.ZERO;
      return best;
   }

   private List<Vec3> threats(Vec3 pos, double within) {
      List<Vec3> threats = new ArrayList<>();

      for (Entity entity : this.mc.level.entitiesForRendering()) {
         double distance = entity.position().distanceTo(pos);
         if (!(distance > within)) {
            boolean crystal = entity instanceof EndCrystal && distance <= 13.0;
            boolean enemy = entity instanceof Player player && player != this.mc.player && player.isAlive() && this.isEnemy(player);
            if (crystal || enemy) {
               threats.add(entity.position());
            }
         }
      }

      return threats;
   }

   private double nearestThreat(Vec3 pos) {
      double nearest = Double.MAX_VALUE;

      for (Vec3 threat : this.threats(pos, 64.0)) {
         nearest = Math.min(nearest, threat.distanceTo(pos));
      }

      return nearest;
   }

   private boolean shouldBackOff() {
      if ((Boolean)this.autoBackOff.get()
         && this.isGhost()
         && this.target != null
         && !this.chasing
         && (!(Boolean)this.chase.get() || !this.isFast() && !this.outOfPackets)) {
         double nearest = this.nearestThreat(this.mc.player.position());
         this.backingOff = nearest < (Double)this.safeDistance.get() + (this.backingOff ? 1.0 : -1.5);
         return this.backingOff;
      } else {
         this.backingOff = false;
         return false;
      }
   }

   private void openElytra() {
      if ((Boolean)this.autoGlide.get() && this.isHovering() && !this.mc.player.isFallFlying()) {
         if (this.mc.player.tryToStartFallFlying()) {
            this.mc.getConnection().send(new ServerboundPlayerCommandPacket(this.mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
         }
      }
   }

   @EventHandler
   private void onTickPost(Post event) {
      this.log.tick();
      if (this.mc.player != null && this.mc.getConnection() != null) {
         if (this.lastChaseTick == this.ticks) {
            this.mc.player.xo = this.chasedFrom.x;
            this.mc.player.yo = this.chasedFrom.y;
            this.mc.player.zo = this.chasedFrom.z;
         }

         if (!this.isAway() && this.isHovering() && !this.mc.player.isFallFlying()) {
            this.hoverTicks++;
            Vec3 pos = this.mc.player.position();
            if (this.hoverTicks == 40) {
               this.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y - 0.04, pos.z, false, false));
            } else if (this.hoverTicks > 40) {
               this.send(new ServerboundMovePlayerPacket.Pos(pos.x, pos.y, pos.z, false, false));
               this.hoverTicks = 0;
            }
         } else {
            this.hoverTicks = 0;
         }
      }
   }

   public String getInfoString() {
      if (this.target == null) {
         return null;
      } else if (this.wallTest != null) {
         return EntityUtils.getName(this.target) + " Wall test " + (this.wallTest.ordinal() + 1) + "/" + KawaiiSpear.WallTest.values().length;
      } else {
         String how = this.isAway() && this.state != KawaiiSpear.State.Hold && this.state != KawaiiSpear.State.Near
            ? this.state.name()
            : (
               this.isEscaping()
                  ? "Escape"
                  : (
                     this.wasRunning && !this.runIn
                        ? "Back off"
                        : (
                           this.lunging
                              ? "Lunge"
                              : (
                                 this.plan == null
                                    ? (this.chasing ? "Chase" : "No way in")
                                    : (
                                       this.plan.kind == KawaiiSpear.Kind.Close
                                          ? "Offhand"
                                          : (this.plan.clip != 0 ? "Clip" : (this.plan.wall() ? "Solid" : "Spear"))
                                    )
                              )
                        )
                  )
            );
         return EntityUtils.getName(this.target) + " " + how + " " + this.confirmed.get() + "/" + this.hits;
      }
   }

   @EventHandler
   private void onRender(Render3DEvent event) {
      if ((Boolean)this.render.get() && this.mc.player != null) {
         if (this.isAway() && this.ghost != null) {
            event.renderer.box(this.boxAt(this.ghost), (Color)this.sideColor.get(), (Color)this.lineColor.get(), (ShapeMode)this.shapeMode.get(), 0);
         }

         if (this.flash > 0 && this.flashSpot != null) {
            event.renderer.box(this.boxAt(this.flashSpot), (Color)this.sideColor.get(), (Color)this.lineColor.get(), (ShapeMode)this.shapeMode.get(), 0);

            for (int i = 1; i < this.flashRoute.size(); i++) {
               Vec3 a = this.flashRoute.get(i - 1);
               Vec3 b = this.flashRoute.get(i);
               event.renderer.line(a.x, a.y + 0.3, a.z, b.x, b.y + 0.3, b.z, (Color)this.lineColor.get());
            }
         }
      }
   }

   public static enum Attack {
      Jab,
      Charged;
   }

   private record Clip(Vec3 outside, Vec3 inside) {
   }

   public static enum FastSwap {
      Auto,
      On,
      Off;
   }

   private static enum Kind {
      Spear,
      Close,
      Solid;
   }

   public static enum Mode {
      Ghost,
      HitAndRun,
      StayClose;
   }

   public static enum Packets {
      Auto,
      Careful,
      Fast;
   }

   private record Plan(Entity target, Vec3 spot, Vec3 aim, float yaw, float pitch, KawaiiSpear.Kind kind, int clip, List<Vec3> route) {
      boolean wall() {
         return this.kind == KawaiiSpear.Kind.Solid;
      }
   }

   private static enum State {
      Home,
      Hold,
      Near,
      Travel,
      Parked,
      Return;
   }

   private static enum WallTest {
      Packet("Spear attack packet, straight through", KawaiiSpear.Kind.Solid),
      Offhand("Clip in, jab with the offhand trick", KawaiiSpear.Kind.Close),
      Charged("Clip in, charged spear", KawaiiSpear.Kind.Spear),
      Sword("Sword or mace, straight through", KawaiiSpear.Kind.Solid);

      final String title;
      final KawaiiSpear.Kind kind;

      private WallTest(String title, KawaiiSpear.Kind kind) {
         this.title = title;
         this.kind = kind;
      }
   }
}
