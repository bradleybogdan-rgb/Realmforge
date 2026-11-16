package com.bannerclaim;

import com.bannerclaim.PatrolSnapshot.Marker;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent.Render.Post;
import net.neoforged.neoforge.client.event.ScreenEvent.Render.Pre;
import org.lwjgl.glfw.GLFW;
import xaero.map.gui.GuiMap;

@EventBusSubscriber(
   modid = "bannerclaim",
   value = {Dist.CLIENT}
)
public final class MapRegimentCommands {
   private static final Map<String, MapRegimentCommands.Icon> visible = new LinkedHashMap<String, MapRegimentCommands.Icon>();
   private static final Map<String, Marker> selection = new LinkedHashMap<String, Marker>();
   private static boolean commandMode = true;
   private static boolean dragging;
   private static double pressX;
   private static double pressY;
   private static double mouseX;
   private static double mouseY;
   private static Screen lastMap;
   private static MapRegimentCommands.PendingMove pending;
   private static MapRegimentOrdersScreen menu;
   private static final long DOUBLE_CLICK_MS = 285L;

   private MapRegimentCommands() {
   }

   private static String key(Marker marker) {
      return marker.dimension() + "|" + PatrolMapClick.stripPatrolLabel(marker.name());
   }

   static boolean commandMode() {
      return commandMode;
   }

   static void toggleMode() {
      commandMode = !commandMode;
      dragging = false;
      visible.clear();
      pending = null;
      menu = null;
   }

   static void clearSession() {
      selection.clear();
      visible.clear();
      dragging = false;
      lastMap = null;
      commandMode = true;
      pending = null;
      menu = null;
   }

   static void closeMenu() {
      menu = null;
   }

   static void refreshBattalionMenu() {
      if (menu != null) {
         menu.refreshBattalionLabels();
      }
   }

   static void clearSelection() {
      selection.clear();
      dragging = false;
      pending = null;
      menu = null;
   }

   static List<Marker> selectedMarkers() {
      return List.<Marker>copyOf(selection.values());
   }

   static int selectedCount() {
      return selection.size();
   }

   static boolean selected(Marker marker) {
      return commandable(marker) && selection.containsKey(key(marker));
   }

   static boolean commandable(Marker var0) {
      return V24MapFix.commandable(var0);
   }

   static void refreshMarkers(List<Marker> markers) {
      Map<String, Marker> current = new LinkedHashMap<String, Marker>();

      for (Marker m : markers) {
         if (commandable(m)) {
            current.put(key(m), m);
         }
      }

      selection.keySet().retainAll(current.keySet());
      selection.replaceAll((name, old) -> current.get(name));
      if (menu != null) {
         menu.refreshBattalionLabels();
      }
   }

   static void rendered(Marker marker, int left, int top, int right, int bottom) {
      if (commandMode && Minecraft.getInstance().screen instanceof GuiMap && commandable(marker)) {
         visible.put(key(marker), new MapRegimentCommands.Icon(marker, left, top, right, bottom));
      }
   }

   private static boolean modifier(int left, int right) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getWindow() == null) {
         return false;
      } else {
         long window = mc.getWindow().getWindow();
         return GLFW.glfwGetKey(window, left) == 1 || GLFW.glfwGetKey(window, right) == 1;
      }
   }

   static boolean ctrl() {
      return modifier(341, 345);
   }

   private static boolean shift() {
      return modifier(340, 344);
   }

   static boolean overWidget(Screen screen, double x, double y) {
      for (GuiEventListener child : screen.children()) {
         if (child instanceof AbstractWidget widget && widget.visible && widget.isMouseOver(x, y)) {
            return true;
         }
      }

      return false;
   }

   private static MapRegimentCommands.Icon at(double x, double y) {
      MapRegimentCommands.Icon nearest = null;
      double best = Double.MAX_VALUE;

      for (MapRegimentCommands.Icon icon : visible.values()) {
         if (icon.hit(x, y)) {
            double dx = icon.centerX() - x;
            double dy = icon.centerY() - y;
            double d = dx * dx + dy * dy;
            if (d < best) {
               best = d;
               nearest = icon;
            }
         }
      }

      return nearest;
   }

   private static void flushPending() {
      if (pending != null) {
         MapRegimentCommands.PendingMove move = pending;
         pending = null;
         PatrolMapClick.issueGroupAt(move.group(), "waypoint", move.x(), move.y(), move.z());
      }
   }

   @SubscribeEvent
   public static void beforeRender(Pre e) {
      if (e.getScreen() instanceof GuiMap) {
         if (lastMap != e.getScreen()) {
            lastMap = e.getScreen();
            dragging = false;
            pending = null;
            menu = null;
         }

         visible.clear();
      }
   }

   @SubscribeEvent
   public static void press(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre e) {
      if (!V24MapInput.press(e)) {
         Screen screen = e.getScreen();
         if (screen instanceof GuiMap map && commandMode && !PatrolMapClick.destinationPending() && !shift()) {
            double x = e.getMouseX();
            double y = e.getMouseY();
            if (menu != null) {
               menu.click(x, y, e.getButton());
               e.setCanceled(true);
               return;
            }

            if (overWidget(screen, x, y)) {
               return;
            }

            if (e.getButton() == 0) {
               flushPending();
               dragging = true;
               mouseX = x;
               pressX = x;
               mouseY = y;
               pressY = y;
               e.setCanceled(true);
            } else if (e.getButton() == 1 && !selection.isEmpty()) {
               e.setCanceled(true);
               MapRegimentCommands.Icon icon = at(x, y);
               if (icon != null) {
                  flushPending();
                  if (!selected(icon.marker())) {
                     selection.clear();
                     selection.put(key(icon.marker()), icon.marker());
                  }

                  menu = new MapRegimentOrdersScreen(screen, selectedMarkers(), (int)x, (int)y);
                  return;
               }

               int[] pos = PatrolMapClick.mapCoordinates(map);
               if (pos == null) {
                  return;
               }

               long now = System.currentTimeMillis();
               if (pending != null
                  && now - pending.at() <= 285L
                  && Math.hypot(x - pending.px(), y - pending.py()) <= 16.0
                  && pending.group()
                     .stream()
                     .<String>map(MapRegimentCommands::key)
                     .toList()
                     .equals(selectedMarkers().stream().<String>map(MapRegimentCommands::key).toList())) {
                  pending = null;
                  PatrolMapClick.issueGroupAt(selectedMarkers(), "attack_move", pos[0], pos[1], pos[2]);
               } else {
                  flushPending();
                  pending = new MapRegimentCommands.PendingMove(pos[0], pos[1], pos[2], x, y, now, selectedMarkers());
               }
            }

            return;
         }
      }
   }

   @SubscribeEvent
   public static void drag(net.neoforged.neoforge.client.event.ScreenEvent.MouseDragged.Pre e) {
      if (e.getScreen() instanceof GuiMap && dragging && e.getMouseButton() == 0) {
         mouseX = e.getMouseX();
         mouseY = e.getMouseY();
         e.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void release(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonReleased.Pre e) {
      if (e.getScreen() instanceof GuiMap && commandMode && !PatrolMapClick.destinationPending() && !shift()) {
         if (e.getButton() == 1 && !selection.isEmpty()) {
            e.setCanceled(true);
         } else if (dragging && e.getButton() == 0) {
            dragging = false;
            mouseX = e.getMouseX();
            mouseY = e.getMouseY();
            boolean additive = ctrl();
            if (!additive) {
               selection.clear();
            }

            double minX = Math.min(pressX, mouseX);
            double maxX = Math.max(pressX, mouseX);
            double minY = Math.min(pressY, mouseY);
            double maxY = Math.max(pressY, mouseY);
            boolean box = maxX - minX >= 8.0 || maxY - minY >= 8.0;
            if (box) {
               for (MapRegimentCommands.Icon icon : visible.values()) {
                  if (icon.overlaps(minX, minY, maxX, maxY)) {
                     selection.put(key(icon.marker()), icon.marker());
                  }
               }
            } else {
               MapRegimentCommands.Icon iconx = at(mouseX, mouseY);
               if (iconx != null) {
                  String name = key(iconx.marker());
                  if (additive && selection.containsKey(name)) {
                     selection.remove(name);
                  } else {
                     selection.put(name, iconx.marker());
                  }
               }
            }

            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && !selection.isEmpty()) {
               mc.player.displayClientMessage(Component.literal(selection.size() + " regiment(s) selected"), true);
            }

            e.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public static void afterRender(Post e) {
      V24MapInput.afterRender();
      if (e.getScreen() instanceof GuiMap && commandMode) {
         if (pending != null && System.currentTimeMillis() - pending.at() > 285L) {
            flushPending();
         }

         GuiGraphics g = e.getGuiGraphics();

         for (MapRegimentCommands.Icon icon : visible.values()) {
            if (selected(icon.marker())) {
               g.renderOutline(icon.left() - 2, icon.top() - 2, icon.right() - icon.left() + 4, icon.bottom() - icon.top() + 4, -1);
            }
         }

         if (dragging) {
            int x = (int)Math.floor(Math.min(pressX, mouseX));
            int y = (int)Math.floor(Math.min(pressY, mouseY));
            int w = Math.max(1, (int)Math.ceil(Math.abs(pressX - mouseX)));
            int h = Math.max(1, (int)Math.ceil(Math.abs(pressY - mouseY)));
            g.fill(x, y, x + w, y + h, 677427700);
            g.renderOutline(x, y, w, h, -6301953);
         }

         if (!selection.isEmpty()) {
            g.drawString(
               Minecraft.getInstance().font,
               selection.size() + " REGIMENT(S) | RMB MOVE | RMB x2 ATTACK | RMB ON LABEL: ORDERS",
               12,
               e.getScreen().height - 17,
               -8541,
               true
            );
         }

         if (menu != null) {
            menu.render(g, e.getMouseX(), e.getMouseY());
         }
      }
   }

   private static record Icon(Marker marker, int left, int top, int right, int bottom) {
      double centerX() {
         return (double)(this.left + this.right) * 0.5;
      }

      double centerY() {
         return (double)(this.top + this.bottom) * 0.5;
      }

      boolean hit(double x, double y) {
         return RegimentMapSelectionMath.labelHit(x, y, this.left, this.top, this.right, this.bottom, 3);
      }

      boolean overlaps(double a, double b, double c, double d) {
         return RegimentMapSelectionMath.labelOverlaps(a, b, c, d, this.left, this.top, this.right, this.bottom);
      }
   }

   private static record PendingMove(int x, int y, int z, double px, double py, long at, List<Marker> group) {
   }
}
