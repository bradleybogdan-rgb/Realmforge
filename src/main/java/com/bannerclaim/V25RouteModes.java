package com.bannerclaim;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

public final class V25RouteModes {
   private static final ThreadLocal<Boolean> ATTACK_WAYPOINT = ThreadLocal.<Boolean>withInitial(() -> false);

   private V25RouteModes() {
   }

   public static boolean dispatchAttackWaypoint(ServerPlayer var0, PatrolPacket var1) {
      if (!"patrol_attack_waypoint".equals(var1.action())) {
         return false;
      } else {
         Boolean var2 = ATTACK_WAYPOINT.get();
         ATTACK_WAYPOINT.set(true);

         try {
            PatrolManager.action(var0, new PatrolPacket("patrol_waypoint", var1.name(), var1.dimension(), var1.x(), var1.y(), var1.z()));
         } finally {
            ATTACK_WAYPOINT.set(var2);
         }

         return true;
      }
   }

   public static String mapMarkerAction(String var0) {
      return "patrol_attack_waypoint".equals(var0) ? "patrol_waypoint" : var0;
   }

   static void begin(PatrolManager.Patrol var0, boolean var1) {
      var0.v25AttackMask = var1 ? 2 : 0;
   }

   static void afterCommand(PatrolManager.Patrol var0, String var1, boolean var2) {
      if (var2) {
         String var3 = var1.contains("@") ? var1.substring(0, var1.indexOf(64)) : var1;
         if ("queue".equals(var3)) {
            int var4 = var0.patrolRoute.size() - 1;
            if (var4 >= 1 && var4 < 32) {
               int var5 = 1 << var4;
               if (ATTACK_WAYPOINT.get()) {
                  var0.v25AttackMask |= var5;
               } else {
                  var0.v25AttackMask &= ~var5;
               }

               if (var0.patrolIndex == var4) {
                  apply(var0);
               }
            }
         }
      }
   }

   static void apply(PatrolManager.Patrol var0) {
      int var1 = var0.patrolIndex;
      if (var1 >= 1 && var1 < 32) {
         var0.attackMove = (var0.v25AttackMask & 1 << var1) != 0;
      } else {
         var0.attackMove = false;
      }

      if (var0.attackMove && var0.behavior == RegimentBehavior.HOLD) {
         var0.behavior = RegimentBehavior.OFFENSIVE;
      }
   }

   static void reset(PatrolManager.Patrol var0) {
      var0.v25AttackMask = 0;
   }

   static void load(PatrolManager.Patrol var0, CompoundTag var1) {
      if (var1.contains("rfWaypointModes")) {
         var0.v25AttackMask = var1.getInt("rfWaypointModes");
      } else {
         var0.v25AttackMask = var0.attackMove ? -2 : 0;
      }

      if (var0.patrolIndex >= 1 && var0.patrolRoute.size() > 1) {
         apply(var0);
      }
   }

   static void save(PatrolManager.Patrol var0, CompoundTag var1) {
      var1.putInt("rfWaypointModes", var0.v25AttackMask);
   }
}
