package com.bannerclaim;

import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;

public final class UnifiedWheelScreen extends Screen {
   private final Entity specific;
   private String page = "main";
   private List<UnifiedWheelScreen.Entry> inner = List.<UnifiedWheelScreen.Entry>of();
   private List<UnifiedWheelScreen.Entry> outer = List.<UnifiedWheelScreen.Entry>of();
   private int lastHover = -1;
   private boolean releasedSinceOpen = false;
   private long openedAt = 0L;
   private static final String TEXBASE = "rf_unified_";
   private static final int PALE = -1253430;
   private static final int GOLD = -668803;
   private static final int MUTED = -6968923;
   private static final String[] UNIVERSAL = new String[]{"Guard", "Stay", "Follow", "Hunt", "Targets"};
   private static final String[] UNIVERSAL_ACTIONS = new String[]{"guard", "stay", "follow", "hunt", "v254_targets"};

   public UnifiedWheelScreen() {
      this(null);
   }

   public UnifiedWheelScreen(Entity var1) {
      super(Component.literal("Realmforge Commands"));
      this.specific = var1;
   }

   private boolean isDragon() {
      return this.specific instanceof DragonCompanion || this.specific == null && RegimentLabClient.hasSelectedDragon();
   }

   private boolean isRegiment() {
      return this.specific == null;
   }

   private boolean isFollower() {
      return this.specific != null && !(this.specific instanceof DragonCompanion);
   }

   private boolean isOwned() {
      Minecraft var1 = Minecraft.getInstance();
      if (this.specific == null) {
         return RegimentLabClient.selectedRegimentCount() > 0;
      } else if (var1.player == null) {
         return false;
      } else if (this.specific instanceof DragonCompanion var4) {
         return var4.belongsTo(var1.player.getUUID());
      } else {
         if (this.specific instanceof OwnableEntity var2 && var1.player.getUUID().equals(var2.getOwnerUUID())) {
            return true;
         }

         return false;
      }
   }

   private String unitName() {
      if (this.specific != null) {
         return this.specific.getName().getString();
      } else {
         RegimentSyncPayload.Entry var1 = RegimentLabClient.selectedEntry();
         return var1 != null ? var1.name() : "Selected Units";
      }
   }

   private String unitStatus() {
      if (this.specific instanceof DragonCompanion var3) {
         return "DRAGON  /  STAGE " + var3.stage();
      } else if (this.specific != null) {
         return "COMPANION";
      } else {
         int var1 = RegimentLabClient.selectedRegimentCount();
         return var1 == 1 ? "REGIMENT  /  1 SELECTED" : var1 + " UNITS SELECTED";
      }
   }

   private boolean isRanged() {
      RegimentSyncPayload.Entry var1 = RegimentLabClient.selectedEntry();
      if (var1 == null) {
         return false;
      } else {
         String var2 = (var1.role() + " " + var1.formation() + " " + var1.name()).toLowerCase(Locale.ROOT);
         return var2.contains("ranged")
            || var2.contains("archer")
            || var2.contains("bow")
            || var2.contains("crossbow")
            || var2.contains("cannon")
            || var2.contains("siege")
            || var2.contains("artillery")
            || var2.contains("gunner")
            || var2.contains("musketeer");
      }
   }

   private void rebuild() {
      ArrayList var1 = new ArrayList();
      ArrayList var2 = new ArrayList();
      if (this.page.equals("main")) {
         for (int var3 = 0; var3 < 5; var3++) {
            var1.add(new UnifiedWheelScreen.Entry(UNIVERSAL[var3], UNIVERSAL_ACTIONS[var3]));
         }

         if (this.isDragon()) {
            if (this.specific instanceof DragonCompanion var8 && var8.stage() >= 3 || this.specific == null) {
               var2.add(new UnifiedWheelScreen.Entry("Fly", "fly"));
               var2.add(new UnifiedWheelScreen.Entry("Land", "land"));
               if (this.specific != null) {
                  var2.add(new UnifiedWheelScreen.Entry("Mount", "mount"));
               }
            }
         } else if (this.isRegiment()) {
            if (this.isRanged()) {
               var2.add(new UnifiedWheelScreen.Entry("Attack Pos.", "attack_position"));
            }

            var2.add(new UnifiedWheelScreen.Entry("Formation", "formation"));
            var2.add(new UnifiedWheelScreen.Entry("Battalion", "battalion"));
         }
      } else if (this.page.equals("behavior")) {
         var1.add(new UnifiedWheelScreen.Entry("Passive", "behavior_passive"));
         var1.add(new UnifiedWheelScreen.Entry("Defensive", "behavior_defensive"));
         var1.add(new UnifiedWheelScreen.Entry("Aggressive", "behavior_aggressive"));
         if (this.isDragon() || this.isFollower()) {
            var1.add(new UnifiedWheelScreen.Entry("Targets", "targets"));
         }

         var1.add(new UnifiedWheelScreen.Entry("Back", "back"));
      } else if (this.page.equals("formation")) {
         String[][] var9 = new String[][]{
            {"Line", "line"},
            {"Square", "square"},
            {"Wedge", "wedge"},
            {"Shield Wall", "shield_wall"},
            {"Pike Hedge", "pike_hedge"},
            {"Loose Order", "loose_order"},
            {"Volley Line", "volley_line"}
         };

         for (String[] var7 : var9) {
            var1.add(new UnifiedWheelScreen.Entry(var7[0], "formation:" + var7[1]));
         }

         var2.add(new UnifiedWheelScreen.Entry("More Formations", "formation_extra"));
         var2.add(new UnifiedWheelScreen.Entry("Back", "back"));
      } else if (this.page.equals("formation_extra")) {
         for (String[] var18 : new String[][]{{"Schiltron", "schiltron"}, {"Box", "box"}, {"Split", "split"}, {"Circle", "circle"}, {"Column", "column"}}) {
            var1.add(new UnifiedWheelScreen.Entry(var18[0], "formation:" + var18[1]));
         }

         var1.add(new UnifiedWheelScreen.Entry("Back", "back_formation"));
      } else if (this.page.equals("battalion")) {
         for (String[] var19 : new String[][]{
            {"Set Battalion", "set"},
            {"Regroup This", "regroup"},
            {"Form Up This", "form_up"},
            {"Regroup All", "regroup_all"},
            {"Form Up All", "form_up_all"},
            {"Choose Slot", "slots"},
            {"Back", "back"}
         }) {
            var1.add(new UnifiedWheelScreen.Entry(var19[0], "battalion:" + var19[1]));
         }
      } else if (this.page.equals("slots")) {
         for (int var12 = 1; var12 <= 5; var12++) {
            var1.add(new UnifiedWheelScreen.Entry("Battalion " + var12, "slot:" + var12));
         }

         var1.add(new UnifiedWheelScreen.Entry("Back", "back_battalion"));
      }

      V254TargetsClient.addNameToWheel(var1, this.specific, this.page);
      this.inner = List.<UnifiedWheelScreen.Entry>copyOf(var1);
      this.outer = List.<UnifiedWheelScreen.Entry>copyOf(var2);
   }

   @Override
   protected void init() {
      this.rebuild();
      this.openedAt = System.currentTimeMillis();
   }

   private static ResourceLocation sprite(String var0) {
      return ResourceLocation.fromNamespaceAndPath("bannerclaim", "textures/gui/rf_unified_" + var0 + ".png");
   }

   private int size() {
      return Math.max(170, Math.min(540, Math.min(this.width - 10, this.height - 12)));
   }

   private double pixelsPerTexture() {
      return (double)this.size() / 640.0;
   }

   private int[] point(double var1, double var3) {
      double var5 = var1 * this.pixelsPerTexture();
      double var7 = Math.toRadians(var3);
      return new int[]{(int)Math.round((double)this.width / 2.0 + var5 * Math.cos(var7)), (int)Math.round((double)this.height / 2.0 + var5 * Math.sin(var7))};
   }

   private double outerAngle(int var1, int var2) {
      return -90.0 + (var2 >= 6 ? (double)var1 * 360.0 / (double)var2 : (double)var1 * Math.min(55.0, 320.0 / (double)var2));
   }

   private void image(GuiGraphics var1, String var2) {
      int var3 = this.size();
      var1.blit(sprite(var2), (this.width - var3) / 2, (this.height - var3) / 2, var3, var3, 0.0F, 0.0F, 2048, 2048, 2048, 2048);
   }

   private int hovered(int var1, int var2) {
      double var3 = ((double)var1 - (double)this.width / 2.0) / this.pixelsPerTexture();
      double var5 = ((double)var2 - (double)this.height / 2.0) / this.pixelsPerTexture();
      double var7 = Math.hypot(var3, var5);
      double var9 = (Math.toDegrees(Math.atan2(var5, var3)) + 360.0) % 360.0;
      if (var7 >= 86.0 && var7 <= 220.0 && !this.inner.isEmpty()) {
         double var15 = V251WheelLayout.sector(this.page);
         double var13 = (var9 + 90.0 + var15 / 2.0) % 360.0 / var15;
         return (int)var13 < this.inner.size() ? (int)var13 : -1;
      } else {
         if (var7 >= 239.0 && var7 <= 288.0 && !this.outer.isEmpty()) {
            for (int var11 = 0; var11 < this.outer.size(); var11++) {
               double var12 = ((var9 - this.outerAngle(var11, this.outer.size())) % 360.0 + 540.0) % 360.0 - 180.0;
               if (Math.abs(var12) <= Math.min(20.0, 160.0 / (double)this.outer.size())) {
                  return this.inner.size() + var11;
               }
            }
         }

         return -1;
      }
   }

   private void label(GuiGraphics var1, String var2, int var3, int var4, int var5) {
      V25WheelText.heading(var1, this.font, var2, var3, var4, this.width / 2, this.height / 2, var5, (float)this.pixelsPerTexture());
   }

   private void displayEntry(GuiGraphics var1, UnifiedWheelScreen.Entry var2, int var3, int var4, int var5) {
      V25WheelText.entry(var1, this.font, var2.name, var3, var4, this.width / 2, this.height / 2, var5, (float)this.pixelsPerTexture());
   }

   @Override
   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      if (this.isOwned() && (this.specific == null || this.specific.isAlive())) {
         this.lastHover = this.hovered(var2, var3);
         this.image(var1, V251WheelLayout.base(this.page));
         if (!this.outer.isEmpty()) {
            this.image(var1, "outer_" + this.outer.size());
         }

         if (this.lastHover >= 0) {
            if (this.lastHover < this.inner.size() && this.inner.size() == V251WheelLayout.hoverCount(this.page)) {
               this.image(var1, V251WheelLayout.hover(this.lastHover, this.page));
            } else if (this.lastHover >= this.inner.size() && !this.outer.isEmpty()) {
               this.image(var1, "outer_" + this.outer.size() + "_" + (this.lastHover - this.inner.size()));
            }
         }

         for (int var5 = 0; var5 < this.inner.size(); var5++) {
            double var6 = -90.0 + (double)var5 * V251WheelLayout.sector(this.page);
            int[] var8 = this.point(153.0, var6);
            this.displayEntry(var1, this.inner.get(var5), var8[0], var8[1], var5 == this.lastHover ? -668803 : -1253430);
         }

         for (int var9 = 0; var9 < this.outer.size(); var9++) {
            int[] var11 = this.point(261.0, this.outerAngle(var9, this.outer.size()));
            this.displayEntry(var1, this.outer.get(var9), var11[0], var11[1], this.lastHover == this.inner.size() + var9 ? -2859 : -668803);
         }

         String var10 = this.unitName();
         if (var10.length() > 18) {
            var10 = var10.substring(0, 16) + "..";
         }

         this.label(var1, var10, this.width / 2, this.height / 2 - 18, -668803);
         this.label(var1, this.page.equals("main") ? "ORDERS" : this.page.toUpperCase(Locale.ROOT), this.width / 2, this.height / 2 - 2, -1253430);
         this.label(var1, this.unitStatus(), this.width / 2, this.height / 2 + 14, -6968923);
         this.label(var1, "MMB RELEASE: ORDER  /  RMB: BACK", this.width / 2, this.height / 2 + this.size() / 2 - 4, -3361919);
         super.render(var1, var2, var3, var4);
      } else {
         this.onClose();
      }
   }

   @Override
   public void renderBackground(GuiGraphics var1, int var2, int var3, float var4) {
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private boolean choose(int var1) {
      UnifiedWheelScreen.Entry var2 = var1 < 0
         ? null
         : (var1 < this.inner.size() ? this.inner.get(var1) : (var1 - this.inner.size() < this.outer.size() ? this.outer.get(var1 - this.inner.size()) : null));
      if (var2 != null && var2.available) {
         String var3 = var2.action;
         if ("v254_targets".equals(var3)) {
            V254TargetsClient.next(this.specific);
            return true;
         } else {
            switch (var3) {
               case "behavior":
               case "formation":
               case "formation_extra":
               case "battalion":
               case "slots":
                  this.page = var3;
                  this.rebuild();
                  return true;
               case "back":
                  this.page = "main";
                  this.rebuild();
                  return true;
               case "back_formation":
                  this.page = "formation";
                  this.rebuild();
                  return true;
               case "back_battalion":
                  this.page = "battalion";
                  this.rebuild();
                  return true;
               default:
                  if (var3.startsWith("slot:")) {
                     int var7 = Integer.parseInt(var3.substring(5));
                     BattalionClientData.selectSlot(var7);
                     this.page = "battalion";
                     this.rebuild();
                     return true;
                  } else if (var3.startsWith("battalion:")) {
                     String var4 = var3.substring("battalion:".length());
                     if (!this.isRegiment()) {
                        return false;
                     } else {
                        int var8 = var4.endsWith("_all") ? 0 : BattalionClientData.activeSlot();
                        List var6 = var4.equals("set") ? RegimentLabClient.selectedBattalionNames() : List.of();
                        UnifiedWheelActions.battalion(var4, var8, var6);
                        this.onClose();
                        return true;
                     }
                  } else if (var3.startsWith("formation:")) {
                     if (!this.isRegiment()) {
                        return false;
                     } else {
                        RegimentLabClient.order(var3.substring(10));
                        this.onClose();
                        return true;
                     }
                  } else if (var3.equals("targets")) {
                     UnifiedWheelActions.command(this.specific, "targets", this.isRegiment());
                     this.onClose();
                     return true;
                  } else {
                     UnifiedWheelActions.command(this.specific, var3, this.isRegiment());
                     this.onClose();
                     return true;
                  }
            }
         }
      } else {
         return false;
      }
   }

   @Override
   public boolean mouseClicked(double var1, double var3, int var5) {
      if (var5 == 1) {
         if (!this.page.equals("main")) {
            this.page = "main";
            this.rebuild();
         } else {
            this.onClose();
         }

         return true;
      } else {
         return var5 == 0 ? this.choose(this.hovered((int)var1, (int)var3)) : true;
      }
   }

   @Override
   public boolean mouseReleased(double var1, double var3, int var5) {
      if (var5 == 2) {
         this.choose(this.hovered((int)var1, (int)var3));
         return true;
      } else {
         return true;
      }
   }

   @Override
   public boolean keyPressed(int var1, int var2, int var3) {
      if (var1 == 256) {
         if (!this.page.equals("main")) {
            this.page = "main";
            this.rebuild();
            return true;
         } else {
            this.onClose();
            return true;
         }
      } else {
         return super.keyPressed(var1, var2, var3);
      }
   }

   static final class Entry {
      final String name;
      final String action;
      final boolean available;

      Entry(String var1, String var2) {
         this(var1, var2, true);
      }

      Entry(String var1, String var2, boolean var3) {
         this.name = var1;
         this.action = var2;
         this.available = var3;
      }
   }
}
