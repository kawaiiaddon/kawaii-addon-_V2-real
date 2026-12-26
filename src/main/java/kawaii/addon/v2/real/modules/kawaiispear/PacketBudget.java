package kawaii.addon.v2.real.modules.kawaiispear;

import net.minecraft.world.phys.Vec3;

import java.util.List;

final class PacketBudget {
   private static final double MAX = 120.0;
   private static final double SAFE_GLIDE_LIMIT = 270.0;
   private static final int SLACK = 2;
   private double allowed;

   void reset() {
      this.allowed = 10.0;
   }

   void tick() {
      this.allowed = Math.min(120.0, this.allowed + 1.0);
   }

   void sentMove() {
      this.allowed = Math.max(0.0, this.allowed - 1.0);
   }

   void sentNothingMove() {
      this.allowed = 20.0;
   }

   double left() {
      return this.allowed;
   }

   boolean allows(Vec3 start, List<Vec3> out, List<Vec3> back, boolean careful) {
      double left = this.allowed - 2.0;
      int count = 2;
      if (careful && out.size() + back.size() > this.allowed) {
         return false;
      } else {
         for (int i = 0; i < out.size() + back.size(); i++) {
            Vec3 point = i < out.size() ? out.get(i) : back.get(i - out.size());
            count++;
            int factor = count > Math.max(left, 5.0) ? 1 : count;
            if (point.distanceToSqr(start) > 270.0 * factor) {
               return false;
            }

            left--;
         }

         return true;
      }
   }

   boolean allowsAfter(int spent, Vec3 start, List<Vec3> moves, boolean careful) {
      double saved = this.allowed;
      this.allowed = Math.max(0.0, this.allowed - spent);
      boolean allows = this.allows(start, moves, List.of(), careful);
      this.allowed = saved;
      return allows;
   }
}
