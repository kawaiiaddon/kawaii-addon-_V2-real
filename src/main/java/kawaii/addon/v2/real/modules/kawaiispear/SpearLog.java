package kawaii.addon.v2.real.modules.kawaiispear;

import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

final class SpearLog {
   private static final int MOST_LINES = 15000;
   private final Queue<String> lines = new ConcurrentLinkedQueue<>();
   private final Map<Integer, String> last = new HashMap<>();
   private final AtomicInteger size = new AtomicInteger();
   private volatile boolean on;
   private int ticks;
   private String name = "player";

   void start() {
      Minecraft mc = Minecraft.getInstance();
      this.last.clear();
      this.ticks = 0;
      if (mc.player != null) {
         this.name = mc.player.getName().getString();
      }

      this.on = true;
      this.add("start " + this.name + " id " + (mc.player == null ? -1 : mc.player.getId()));
   }

   void stop() {
      if (this.on) {
         this.on = false;
         this.save();
      }
   }

   void note(String line) {
      if (this.on) {
         this.add("spear " + line);
      }
   }

   private void add(String line) {
      this.lines.add(System.currentTimeMillis() + " " + line);
      if (this.size.incrementAndGet() > 15000 && this.lines.poll() != null) {
         this.size.decrementAndGet();
      }
   }

   private void save() {
      List<String> copy = new ArrayList<>(this.lines);
      Path file = Minecraft.getInstance().gameDirectory.toPath().resolve("spear-log-" + this.name + ".txt");
      CompletableFuture.runAsync(() -> {
         try {
            Files.write(file, copy);
         } catch (IOException var3) {
         }
      });
   }

   void tick() {
      Minecraft mc = Minecraft.getInstance();
      if (this.on && mc.player != null && mc.level != null) {
         for (Player player : mc.level.players()) {
            if (!(player.distanceTo(mc.player) > 60.0F)) {
               Vec3 pos = player == mc.player ? player.position() : player.getPositionCodec().decode(0L, 0L, 0L);
               String now = String.format(
                  "%.2f %.2f %.2f gliding %b ground %b health %.1f",
                  pos.x,
                  pos.y,
                  pos.z,
                  player.isFallFlying(),
                  player.onGround(),
                  player.getHealth() + player.getAbsorptionAmount()
               );
               if (!now.equals(this.last.put(player.getId(), now))) {
                  this.add("see " + player.getName().getString() + " id " + player.getId() + " " + now);
               }
            }
         }

         if (++this.ticks % 200 == 0) {
            this.save();
         }
      }
   }

   void sent(Packet<?> packet, boolean own) {
      if (this.on) {
         String who = own ? "send" : "other";
         if (packet instanceof ServerboundMovePlayerPacket move) {
            this.add(
               String.format(
                  "%s move %s %.2f %.2f %.2f look %b %.0f %.0f ground %b",
                  who,
                  move.hasPosition() ? "to" : "none",
                  move.getX(0.0),
                  move.getY(0.0),
                  move.getZ(0.0),
                  move.hasRotation(),
                  move.getYRot(0.0F),
                  move.getXRot(0.0F),
                  move.isOnGround()
               )
            );
         } else if (packet instanceof ServerboundInteractPacket) {
            this.add("send hit");
         } else if (packet instanceof ServerboundUseItemPacket) {
            this.add("send use");
         } else if (packet instanceof ServerboundPlayerActionPacket action) {
            this.add("send action " + action.getAction());
         } else if (packet instanceof ServerboundPlayerCommandPacket command) {
            this.add("send command " + command.getAction());
         } else if (packet instanceof ServerboundSetCarriedItemPacket slot) {
            this.add("send slot " + slot.getSlot());
         }
      }
   }

   void received(Packet<?> packet) {
      if (this.on) {
         Minecraft mc = Minecraft.getInstance();
         if (packet instanceof ClientboundDamageEventPacket damage) {
            if ((mc.level == null ? null : mc.level.getEntity(damage.entityId())) instanceof Player player) {
               this.add("damage to " + player.getName().getString() + " from " + damage.sourceType().getRegisteredName() + " cause " + damage.sourceCauseId());
            }
         } else if (packet instanceof ClientboundSetHealthPacket health) {
            this.add(String.format("my health %.1f", health.getHealth()));
         } else if (packet instanceof ClientboundPlayerPositionPacket look) {
            this.add("put back to " + look.change().position());
         } else if (packet instanceof ClientboundSetEntityDataPacket update && mc.player != null && update.id() == mc.player.getId()) {
            for (SynchedEntityData.DataValue<?> entry : update.packedItems()) {
               if (entry.id() == 0 && entry.value() instanceof Byte flags) {
                  this.add("my flags gliding " + ((flags & 128) != 0));
               }
            }
         }
      }
   }
}
