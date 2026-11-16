package com.bannerclaim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent.Init.Post;
import net.neoforged.neoforge.network.PacketDistributor;

public final class UnifiedWheelInventory {
   private UnifiedWheelInventory() {
   }

   public static void add(Post var0) {
      Screen var1 = var0.getScreen();
      if (var1 instanceof InventoryScreen) {
         int var2 = (var1.width - 176) / 2;
         int var3 = (var1.height - 166) / 2;
         int var4 = Math.max(2, var3 - 24);
         var0.addListener(Button.builder(Component.literal("Kingdom Ledger"), var0x -> {
            Minecraft var1x = Minecraft.getInstance();
            var1x.setScreen(null);
            PacketDistributor.sendToServer(new UnifiedLedgerRequest());
         }).bounds(var2, var4, 86, 20).build());
         var0.addListener(Button.builder(Component.literal("Command View"), var0x -> {
            Minecraft var1x = Minecraft.getInstance();
            var1x.setScreen(null);
            RegimentLabClient.setCommandView(RegimentLabClient.enabled() ^ true);
         }).bounds(var2 + 90, var4, 86, 20).build());
      }
   }
}
