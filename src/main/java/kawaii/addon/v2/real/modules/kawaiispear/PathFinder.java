package kawaii.addon.v2.real.modules.kawaiispear;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;
import java.util.function.ToDoubleFunction;

final class PathFinder {
   private static final double GOAL_RADIUS = 2.6;
   private static final double GREED = 1.25;

   private PathFinder() {
   }

   static List<Vec3> find(PathFinder.Space space, Vec3 from, Vec3 to, double maxLength, int maxNodes, double step) {
      if (from.distanceTo(to) > maxLength) {
         return null;
      } else if (lineClear(space, from, to, step)) {
         return List.of(to);
      } else if (maxNodes > 0 && space.fits(to)) {
         Map<Long, PathFinder.Node> nodes = new HashMap<>();
         Map<Long, Boolean> fits = new HashMap<>();
         PriorityQueue<PathFinder.Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));

         for (PathFinder.Node node : around(space, fits, from, step)) {
            node.f = node.g + node.pos.distanceTo(to) * 1.25;
            nodes.put(node.key, node);
            open.add(node);
         }

         int expanded = 0;

         while (!open.isEmpty() && expanded < maxNodes) {
            PathFinder.Node node = open.poll();
            if (!node.closed) {
               node.closed = true;
               expanded++;
               if (node.pos.distanceTo(to) <= 2.6 && lineClear(space, node.pos, to, step)) {
                  List<Vec3> route = smooth(space, from, node, to, step);
                  return length(from, route) <= maxLength ? route : null;
               }

               for (int dx = -1; dx <= 1; dx++) {
                  for (int dy = -1; dy <= 1; dy++) {
                     for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 || dy != 0 || dz != 0) {
                           long key = key(node.x + dx, node.y + dy, node.z + dz);
                           PathFinder.Node next = nodes.get(key);
                           if (next == null || !next.closed) {
                              if (next == null) {
                                 next = new PathFinder.Node(node.x + dx, node.y + dy, node.z + dz);
                              }

                              double g = node.g + Math.sqrt(dx * dx + dy * dy + dz * dz);
                              if (!(g >= next.g)) {
                                 double left = next.pos.distanceTo(to);
                                 if (!(g * 0.9 + left > maxLength) && fits(space, fits, next) && passable(space, node.pos, next.pos)) {
                                    PathFinder.Node better = new PathFinder.Node(next.x, next.y, next.z);
                                    better.g = g;
                                    better.f = g + left * 1.25;
                                    better.parent = node;
                                    next.closed = true;
                                    nodes.put(key, better);
                                    open.add(better);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   static List<Vec3> escape(PathFinder.Space space, Vec3 from, ToDoubleFunction<Vec3> safety, double horizon, int maxNodes, double step) {
      Map<Long, PathFinder.Node> nodes = new HashMap<>();
      Map<Long, Boolean> fits = new HashMap<>();
      PriorityQueue<PathFinder.Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f, b.f));
      double start = safety.applyAsDouble(from);

      for (PathFinder.Node node : around(space, fits, from, step)) {
         node.f = node.g * 0.3 - safety.applyAsDouble(node.pos);
         nodes.put(node.key, node);
         open.add(node);
      }

      PathFinder.Node best = null;
      int expanded = 0;

      while (!open.isEmpty() && expanded < maxNodes) {
         PathFinder.Node node = open.poll();
         if (!node.closed) {
            node.closed = true;
            expanded++;
            if (best == null || node.f < best.f) {
               best = node;
            }

            if (node.g >= horizon && safety.applyAsDouble(node.pos) > start + horizon * 0.3) {
               best = node;
               break;
            }

            for (int dx = -1; dx <= 1; dx++) {
               for (int dy = -1; dy <= 1; dy++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     if ((dx != 0 || dy != 0 || dz != 0) && !nodes.containsKey(key(node.x + dx, node.y + dy, node.z + dz))) {
                        PathFinder.Node next = new PathFinder.Node(node.x + dx, node.y + dy, node.z + dz);
                        if (fits(space, fits, next) && passable(space, node.pos, next.pos)) {
                           next.g = node.g + Math.sqrt(dx * dx + dy * dy + dz * dz);
                           next.f = next.g * 0.3 - safety.applyAsDouble(next.pos);
                           next.parent = node;
                           nodes.put(next.key, next);
                           open.add(next);
                        }
                     }
                  }
               }
            }
         }
      }

      return best != null && !(safety.applyAsDouble(best.pos) < start + 2.0) ? smooth(space, from, best, best.pos, step) : null;
   }

   private static List<PathFinder.Node> around(PathFinder.Space space, Map<Long, Boolean> fits, Vec3 from, double step) {
      List<PathFinder.Node> found = new ArrayList<>();
      int x = floor(from.x);
      int y = floor(from.y);
      int z = floor(from.z);

      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               PathFinder.Node node = new PathFinder.Node(x + dx, y + dy, z + dz);
               if (fits(space, fits, node) && lineClear(space, from, node.pos, step)) {
                  node.g = from.distanceTo(node.pos);
                  found.add(node);
               }
            }
         }
      }

      return found;
   }

   static List<Vec3> split(Vec3 from, List<Vec3> route, double step) {
      return split(from, route, step, (a, b) -> false);
   }

   static List<Vec3> split(Vec3 from, List<Vec3> route, double step, BiPredicate<Vec3, Vec3> jump) {
      List<Vec3> points = new ArrayList<>();
      Vec3 at = from;

      for (Vec3 corner : route) {
         int steps = jump.test(at, corner) ? 1 : steps(at, corner, step);

         for (int i = 1; i < steps; i++) {
            points.add(at.add(corner.subtract(at).scale((double)i / steps)));
         }

         points.add(corner);
         at = corner;
      }

      return points;
   }

   static boolean lineClear(PathFinder.Space space, Vec3 from, Vec3 to, double step) {
      int steps = steps(from, to, step);
      Vec3 at = from;

      for (int i = 1; i <= steps; i++) {
         Vec3 next = i == steps ? to : from.add(to.subtract(from).scale((double)i / steps));
         if (!passable(space, at, next)) {
            return false;
         }

         at = next;
      }

      return true;
   }

   private static boolean passable(PathFinder.Space space, Vec3 from, Vec3 to) {
      return space.clear(from, to) && (!space.roundTrip() || space.clear(to, from));
   }

   static double length(Vec3 from, List<Vec3> route) {
      double length = 0.0;
      Vec3 at = from;

      for (Vec3 point : route) {
         length += at.distanceTo(point);
         at = point;
      }

      return length;
   }

   private static int steps(Vec3 from, Vec3 to, double step) {
      return Math.max(1, (int)Math.ceil(from.distanceTo(to) / step - 1.0E-6));
   }

   private static List<Vec3> smooth(PathFinder.Space space, Vec3 from, PathFinder.Node end, Vec3 to, double step) {
      List<Vec3> points = new ArrayList<>();
      if (to != end.pos) {
         points.add(to);
      }

      for (PathFinder.Node node = end; node != null; node = node.parent) {
         points.add(node.pos);
      }

      points.add(from);
      Collections.reverse(points);
      List<Vec3> route = new ArrayList<>();
      int at = 0;

      while (at < points.size() - 1) {
         int next = at + 1;

         while (next + 1 < points.size() && lineClear(space, points.get(at), points.get(next + 1), step)) {
            next++;
         }

         route.add(points.get(next));
         at = next;
      }

      return route;
   }

   private static boolean fits(PathFinder.Space space, Map<Long, Boolean> cache, PathFinder.Node node) {
      Boolean known = cache.get(node.key);
      if (known == null) {
         known = space.fits(node.pos);
         cache.put(node.key, known);
      }

      return known;
   }

   private static int floor(double value) {
      return (int)Math.floor(value);
   }

   private static long key(int x, int y, int z) {
      return (long)(x & 67108863) << 38 | (long)(z & 67108863) << 12 | y & 4095;
   }

   private static final class Node {
      final int x;
      final int y;
      final int z;
      final long key;
      final Vec3 pos;
      double g = Double.MAX_VALUE;
      double f;
      PathFinder.Node parent;
      boolean closed;

      Node(int x, int y, int z) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.key = PathFinder.key(x, y, z);
         this.pos = new Vec3(x + 0.5, y + 0.2, z + 0.5);
      }
   }

   interface Space {
      boolean fits(Vec3 var1);

      boolean clear(Vec3 var1, Vec3 var2);

      default boolean roundTrip() {
         return true;
      }
   }
}
