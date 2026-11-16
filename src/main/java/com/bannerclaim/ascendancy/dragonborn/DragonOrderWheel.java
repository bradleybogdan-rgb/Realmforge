package com.bannerclaim.ascendancy.dragonborn;

import com.bannerclaim.RegimentLabClient;
import com.bannerclaim.WheelV22Visual;
import com.bannerclaim.ascendancy.dragonborn.DragonPackets.CompanionAction;
import com.bannerclaim.ascendancy.dragonborn.DragonPackets.Order;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(
   modid = "bannerclaim",
   value = {Dist.CLIENT}
)
public final class DragonOrderWheel extends Screen {
   private static final int HOLD_TICKS = 9;
   private static DragonCompanion pressed;
   private static int held;
   private final DragonCompanion dragon;

   public DragonOrderWheel(DragonCompanion dragon) {
      super(dragon.getDisplayName());
      this.dragon = dragon;
   }

   @SubscribeEvent
   public static void use(InteractionKeyMappingTriggered var0) {
   }

   public static DragonCompanion aimedDragon(Minecraft mc) {
      if (mc.hitResult instanceof EntityHitResult direct) {
         return direct.getEntity() instanceof DragonCompanion dragon ? dragon : null;
      } else {
         LocalPlayer player = mc.player;
         int range = 32;
         Vec3 start = player.getEyePosition();
         Vec3 end = player.pick((double)range, 1.0F, false).getLocation();
         EntityHitResult hit = ProjectileUtil.getEntityHitResult(
            player,
            start,
            end,
            player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0),
            entity -> entity.isAlive() && entity.isPickable(),
            start.distanceToSqr(end)
         );
         return hit != null && hit.getEntity() instanceof DragonCompanion dragon && dragon.stage() == 3 ? dragon : null;
      }
   }

   @SubscribeEvent
   public static void tick(Post event) {
      if (pressed != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null
            && mc.screen == null
            && pressed.level() == mc.level
            && pressed.isAlive()
            && !(pressed.distanceToSqr(mc.player) > 1024.0)
            && !mc.player.isShiftKeyDown()
            && !RegimentLabClient.enabled()) {
            if (!mc.options.keyUse.isDown()) {
               if (pressed.stage() == 3) {
                  PacketDistributor.sendToServer(new Order(pressed.getId(), CompanionAction.MOUNT));
               }

               pressed = null;
            } else if (++held >= 9) {
               DragonCompanion dragon = pressed;
               pressed = null;
               mc.setScreen(new DragonOrderWheel(dragon));
            }
         } else {
            pressed = null;
         }
      }
   }

   @Override
   protected void init() {
      List<CompanionAction> actions = this.dragon.stage() == 3
         ? List.<CompanionAction>of(
            CompanionAction.FOLLOW,
            CompanionAction.FLY,
            CompanionAction.HUNT_ENEMIES,
            CompanionAction.HUNT_BOTH,
            CompanionAction.HUNT_NEUTRAL,
            CompanionAction.LAND,
            CompanionAction.STAY
         )
         : List.<CompanionAction>of(CompanionAction.FOLLOW, CompanionAction.STAY);
      int radiusX = Math.min(112, Math.max(52, this.width / 2 - 54));
      int radiusY = Math.min(66, Math.max(25, this.height / 2 - 20));

      for (int i = 0; i < actions.size(); i++) {
         CompanionAction action = actions.get(i);
         double angle = (-Math.PI / 2) + (double)i * (Math.PI * 2) / (double)actions.size();
         int x = this.width / 2 + (int)Math.round(Math.cos(angle) * (double)radiusX);
         int y = this.height / 2 + (int)Math.round(Math.sin(angle) * (double)radiusY);
         this.<Button>addRenderableWidget(Button.builder(Component.literal(DragonGameplayV21.label(this.dragon, action)), button -> {
            PacketDistributor.sendToServer(new Order(this.dragon.getId(), action));
            this.onClose();
         }).bounds(x - 46, y - 10, 92, 20).build());
      }
   }

   @Override
   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      if (this.dragon.isAlive() && this.dragon.level() == this.minecraft.level) {
         super.render(graphics, mouseX, mouseY, partialTick);
         WheelV22Visual.paintSpecialBorders(graphics, this.children());
      } else {
         this.onClose();
      }
   }

   @Override
   public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      WheelV22Visual.drawBackground(graphics, this.width / 2, this.height / 2);
      int x = this.width / 2;
      int y = this.height / 2;
      int half = Math.min(this.width / 3, Math.max(54, this.font.width(this.title) / 2 + 12));
      graphics.fillGradient(x - half, y - 17, x + half, y + 21, -618056650, -518709986);
      graphics.hLine(x - half, x + half - 1, y - 17, -3036812);
      graphics.hLine(x - half, x + half - 1, y + 20, -9739698);
      graphics.drawCenteredString(this.font, this.title, x, y - 9, -1720187);
      graphics.drawCenteredString(this.font, "Companion orders", x, y + 5, -2892848);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   public static void issue(DragonCompanion var0, String var1) {
      PacketDistributor.sendToServer(new Order(var0.getId(), CompanionAction.valueOf(var1)));
   }
}
