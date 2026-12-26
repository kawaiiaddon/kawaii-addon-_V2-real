package kawaii.addon.v2.real.modules.kawaiispear;

import net.minecraft.world.phys.Vec3;


final class FlightTracker {
   private static final double TICK = 50.0;
   private static final double TELEPORT = 24.0;
   private Vec3 last;
   private Vec3 smooth;
   private Vec3 heading = Vec3.ZERO;
   private Vec3 turn = Vec3.ZERO;
   private double pace;
   private boolean hasSpeed;
   private double seen;
   private double arrival;
   private double period = 105.0;
   private int steps = 1;

   void reset() {
      this.last = this.smooth = null;
      this.stop();
   }

   private void stop() {
      this.heading = this.turn = Vec3.ZERO;
      this.pace = 0.0;
      this.hasSpeed = false;
   }

   void update(double now, Vec3 pos) {
      if (this.last == null) {
         this.last = this.smooth = pos;
         this.seen = this.arrival = now;
      } else if (!(pos.distanceToSqr(this.last) < 1.0E-8)) {
         double passed = now - this.seen;
         Vec3 moved = pos.subtract(this.last);
         this.last = pos;
         this.seen = now;
         if (moved.length() > 24.0) {
            this.stop();
            this.smooth = pos;
            this.arrival = now;
         } else {
            if (passed > 20.0 && passed < 1.7 * this.period) {
               this.period = Math.max(45.0, Math.min(200.0, this.period + 0.08 * (passed - this.period)));
            }

            int count = Math.max(1, (int)Math.round(passed / this.period));
            boolean stood = count >= 3;
            if (stood) {
               count = 1;
            }

            double expected = this.arrival + count * this.period;
            this.arrival = !stood && !(Math.abs(now - expected) > this.period) ? Math.min(now, expected + 0.25 * (now - expected)) : now;
            double time = count * this.period;
            double newPace = moved.length() / time;
            Vec3 newHeading = moved.normalize();
            boolean steady = this.hasSpeed && !stood && newPace > this.pace * 0.55 && newPace < this.pace * 1.7;
            boolean curve = steady && newHeading.dot(this.heading) > 0.6;
            this.turn = curve
               ? this.turn.scale(0.5).add(newHeading.subtract(this.heading).scale(1.0 / (this.period * (count + this.steps))))
               : Vec3.ZERO;
            this.pace = steady ? this.pace + 0.2 * (newPace - this.pace) : newPace;
            if (curve) {
               double early = this.smooth.add(newHeading.scale(this.pace * time)).subtract(pos).dot(newHeading);
               double most = this.pace * 50.0;
               this.smooth = pos.add(newHeading.scale(0.6 * Math.max(-most, Math.min(most, early))));
            } else {
               this.smooth = pos;
            }

            this.heading = newHeading;
            this.steps = count;
            this.hasSpeed = true;
         }
      }
   }

   boolean ready() {
      return this.last != null && this.hasSpeed;
   }

   Vec3 predict(double now, double ahead) {
      if (this.isStill(now)) {
         return this.last;
      } else {
         double time = this.time(now, ahead);
         Vec3 pos = this.smooth;
         int parts = 6;

         for (int i = 0; i < parts; i++) {
            pos = pos.add(this.heading(time * (i + 0.5) / parts).scale(this.pace * time / parts));
         }

         return pos;
      }
   }

   Vec3 velocity(double now, double ahead) {
      return this.isStill(now) ? Vec3.ZERO : this.heading(this.time(now, ahead)).scale(this.pace * 50.0);
   }

   Vec3 bend() {
      return this.turn.length() * 50.0 < 0.02 ? Vec3.ZERO : this.turn.normalize();
   }

   private double time(double now, double ahead) {
      return Math.min(600.0, Math.max(0.0, now - this.arrival + ahead));
   }

   private Vec3 heading(double time) {
      return this.heading.add(this.turn.scale(this.period * this.steps / 2.0 + time)).normalize();
   }

   private boolean isStill(double now) {
      return !this.hasSpeed || now - this.seen > 2.4 * this.period;
   }
}
