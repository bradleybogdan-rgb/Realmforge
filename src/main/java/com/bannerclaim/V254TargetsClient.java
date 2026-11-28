package com.bannerclaim;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.network.PacketDistributor;

public final class V254TargetsClient {
   private static final ArrayList<V254TargetsClient.Profile> CUSTOM = new ArrayList<V254TargetsClient.Profile>();
   private static final HashMap<UUID, Integer> SELECTED = new HashMap<UUID, Integer>();
   private static boolean loaded;
   private static int lastIndex;
   private static final String[] MODES = new String[]{"Hostile", "Neutral", "Hostile + Neutral"};

   private V254TargetsClient() {
   }

   private static File file() {
      return new File(new File(Minecraft.getInstance().gameDirectory, "config"), "realmforge_target_profiles.properties");
   }

   public static List<V254TargetsClient.Profile> profiles() {
      load();
      return CUSTOM;
   }

   public static void load() {
      if (!loaded) {
         loaded = true;

         try {
            File var0 = file();
            if (!var0.isFile()) {
               return;
            }

            Properties var1 = new Properties();

            try (FileInputStream var2 = new FileInputStream(var0)) {
               var1.load(var2);
            }

            int var16 = Math.min(24, Math.max(0, Integer.parseInt(var1.getProperty("count", "0"))));

            for (int var3 = 0; var3 < var16; var3++) {
               String var4 = var1.getProperty("profile." + var3, "Custom " + (var3 + 1)).trim();
                TargetProfileNameInput varName = new TargetProfileNameInput();
                varName.set(var4.isEmpty() ? "Custom " + (var3 + 1) : var4);
                V254TargetsClient.Profile var5 = new V254TargetsClient.Profile(varName.value());
               String var6 = "rule." + var3 + ".";

               for (String var8 : var1.stringPropertyNames()) {
                  if (var8.startsWith(var6)) {
                     try {
                        String var9 = new String(Base64.getUrlDecoder().decode(var8.substring(var6.length())), StandardCharsets.UTF_8);
                        String var10 = var1.getProperty(var8);
                        if (ResourceLocation.tryParse(var9) != null && Set.<String>of("o", "d", "i").contains(var10)) {
                           var5.overrides.put(var9, var10);
                        }
                     } catch (IllegalArgumentException var13) {
                     }
                  }
               }

               CUSTOM.add(var5);
            }

            lastIndex = Math.min(2 + CUSTOM.size(), Math.max(0, Integer.parseInt(var1.getProperty("lastIndex", "0"))));

            for (String var18 : var1.stringPropertyNames()) {
               if (var18.startsWith("selected.")) {
                  try {
                     UUID var19 = UUID.fromString(var18.substring("selected.".length()));
                     int var20 = Integer.parseInt(var1.getProperty(var18));
                     if (var20 >= 0 && var20 < 3 + CUSTOM.size()) {
                        SELECTED.put(var19, var20);
                     }
                  } catch (IllegalArgumentException var12) {
                  }
               }
            }
         } catch (Exception var15) {
         }
      }
   }

   public static void save() {
      load();
      Properties var0 = new Properties();
      var0.setProperty("count", Integer.toString(CUSTOM.size()));
      var0.setProperty("lastIndex", Integer.toString(lastIndex));

      for (Entry var2 : SELECTED.entrySet()) {
         var0.setProperty("selected." + var2.getKey(), Integer.toString((Integer)var2.getValue()));
      }

      for (int var9 = 0; var9 < CUSTOM.size(); var9++) {
         V254TargetsClient.Profile var11 = CUSTOM.get(var9);
         var0.setProperty("profile." + var9, var11.name);

         for (Entry var4 : var11.overrides.entrySet()) {
            String var5 = Base64.getUrlEncoder().withoutPadding().encodeToString(((String)var4.getKey()).getBytes(StandardCharsets.UTF_8));
            var0.setProperty("rule." + var9 + "." + var5, (String)var4.getValue());
         }
      }

      try {
         File var10 = file();
         File var12 = var10.getParentFile();
         if (!var12.exists()) {
            var12.mkdirs();
         }

         try (FileOutputStream var13 = new FileOutputStream(var10)) {
            var0.store(var13, "Realmforge target profiles");
         }
      } catch (IOException var8) {
      }
   }

   public static List<String> mobTypes(String var0) {
      ArrayList var1 = new ArrayList();

      for (EntityType var3 : BuiltInRegistries.ENTITY_TYPE) {
         if (var3.getCategory() != MobCategory.MISC) {
            String var4 = BuiltInRegistries.ENTITY_TYPE.getKey(var3).toString();
            if (V254TargetRules.classify(var4, var3.getCategory()).equals(var0)) {
               var1.add(var4);
            }
         }
      }

      Collections.sort(var1);
      return var1;
   }

   public static int index(Entity var0) {
      load();
      if (var0 != null) {
         return SELECTED.getOrDefault(var0.getUUID(), lastIndex);
      } else {
         List var1 = RegimentLabClient.selectedIds();
         return var1.isEmpty() ? lastIndex : SELECTED.getOrDefault(var1.get(0), lastIndex);
      }
   }

   public static String name(Entity var0) {
      int var1 = index(var0);
      if (var1 < 3) {
         return MODES[Math.max(0, var1)];
      } else {
         int var2 = var1 - 3;
         return var2 < CUSTOM.size() ? CUSTOM.get(var2).name : "Customize";
      }
   }

   public static void addNameToWheel(List<UnifiedWheelScreen.Entry> var0, Entity var1, String var2) {
      if ("main".equals(var2) && var0.size() == 5) {
         var0.set(4, new UnifiedWheelScreen.Entry("Targets: " + name(var1), "v254_targets"));
      }
   }

   public static void next(Entity var0) {
      int var1 = index(var0) + 1;
      int var2 = 4 + CUSTOM.size();
      if (var1 >= var2) {
         var1 = 0;
      }

      if (var1 == 3 + CUSTOM.size()) {
         Minecraft.getInstance().setScreen(new V254TargetsScreen(var0));
      } else {
         apply(var0, var1);
         Minecraft.getInstance().setScreen(null);
      }
   }

   public static void openEditor(Entity var0) {
      Minecraft.getInstance().setScreen(new V254TargetsScreen(var0));
   }

   public static void apply(Entity var0, int var1) {
      load();
      if (var1 < 3 + CUSTOM.size() && var1 >= 0) {
         lastIndex = var1;

         for (UUID var4 : var0 == null ? RegimentLabClient.selectedIds() : List.<UUID>of(var0.getUUID())) {
            SELECTED.put(var4, var1);
            String var5 = var1 < 3 ? new String[]{"hostile", "neutral", "mixed"}[var1] : "custom";
            send(var4, "tg:set:" + var5);
            if (var1 >= 3) {
               for (Entry var7 : CUSTOM.get(var1 - 3).overrides.entrySet()) {
                  String var8 = "tg:rule|" + (String)var7.getKey() + "|" + (String)var7.getValue();
                  if (var8.length() <= 180) {
                     send(var4, var8);
                  }
               }
            }
         }

         save();
      }
   }

   private static void send(UUID var0, String var1) {
      PacketDistributor.sendToServer(new RegimentCommandPayload(var0, var1, BlockPos.ZERO));
   }

   public static V254TargetsClient.Profile create(String var0, V254TargetsClient.Profile var1) {
      load();
      if (CUSTOM.size() >= 24) {
         return null;
      } else {
         V254TargetsClient.Profile var2 = new V254TargetsClient.Profile(var0);
         if (var1 != null) {
            var2.overrides.putAll(var1.overrides);
         }

         CUSTOM.add(var2);
         save();
         return var2;
      }
   }

   public static void delete(V254TargetsClient.Profile var0) {
      load();
      CUSTOM.remove(var0);
      SELECTED.clear();
      lastIndex = 0;
      save();
   }

   public static final class Profile {
      public String name;
      public final LinkedHashMap<String, String> overrides = new LinkedHashMap<String, String>();

      public Profile(String var1) {
         this.name = var1;
      }
   }
}
