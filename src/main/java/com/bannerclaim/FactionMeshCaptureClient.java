package com.bannerclaim;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Client-only renderer-geometry capture for the LOCAL Realmforge editor.
 * The registered Minecraft entity renderer (including mod-provided renderers)
 * writes into a recording MultiBufferSource. Nothing is added to the world.
 * The browser rotates the captured triangles with WebGL; it never invents a body.
 *
 * Renderers which bypass MultiBufferSource cannot be captured this way and
 * produce a visible error, not a fabricated model.
 */
@OnlyIn(Dist.CLIENT)
public final class FactionMeshCaptureClient {
    private static final int MAX_VERTICES = 90000;
    private static final int MAX_TEXTURE_BYTES = 3 * 1024 * 1024;
    // RenderType texture state also identifies runtime-loaded skins (e.g.
    // minecraft:skins/<hash>) and other dynamic textures, not only PNGs in
    // resource packs. Restricting to :textures/...png made skin layers white.
    private static final Pattern TEXTURE_STATE = Pattern.compile("texture\\[Optional\\[([a-z0-9_.-]+:[a-z0-9_./-]+)\\]");
    private static final Pattern TEXTURE_FALLBACK = Pattern.compile("([a-z0-9_.-]+:(?:textures|skins|dynamic|entity)/[a-z0-9_./-]+)");
    private FactionMeshCaptureClient() {}

    public static CompletableFuture<String> capture(MinecraftServer server, JsonObject request) {
        CompletableFuture<String> result = new CompletableFuture<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != server || mc.level == null || mc.player == null) {
            result.completeExceptionally(new IllegalStateException("Open this workshop from a local single-player world. A dedicated-server rendering relay is not yet available."));
            return result;
        }
        mc.execute(() -> {
            try { result.complete(perform(mc, request).toString()); }
            catch (Throwable e) {
                BannerClaim.LOGGER.warn("Faction Workshop entity mesh capture failed", e);
                result.completeExceptionally(new IllegalStateException("Entity renderer capture failed: " + e.getClass().getSimpleName() + (e.getMessage()==null?"":" - "+e.getMessage()), e));
            }
        });
        return result;
    }

    private static void equip(LivingEntity mob, JsonObject equipment, String key, EquipmentSlot slot) {
        if (!equipment.has(key) || !equipment.get(key).isJsonPrimitive()) return;
        String value = equipment.get(key).getAsString();
        if (value.isBlank() || value.length() > 110) return; // retain original equipment
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
        Item item = BuiltInRegistries.ITEM.get(id);
        mob.setItemSlot(slot, new ItemStack(item));
    }

    private static JsonObject perform(Minecraft mc, JsonObject request) {
        if (!request.has("entity")) throw new IllegalArgumentException("Missing entity ID");
        ResourceLocation id = ResourceLocation.tryParse(request.get("entity").getAsString());
        if (id == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)) throw new IllegalArgumentException("Unknown entity type");
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
        Entity entity = type.create(mc.level);
        if (entity == null) throw new IllegalStateException("This entity cannot be created for the preview");
        try {
            entity.moveTo(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 0, 0);
            entity.tickCount = 40;
            if (entity instanceof LivingEntity mob) {
                mob.yBodyRot = mob.yBodyRotO = mob.yHeadRot = mob.yHeadRotO = 0;
                if (request.has("equipment") && request.get("equipment").isJsonObject()) {
                    JsonObject equipment = request.getAsJsonObject("equipment");
                    equip(mob, equipment, "mainHand", EquipmentSlot.MAINHAND);
                    equip(mob, equipment, "offHand", EquipmentSlot.OFFHAND);
                    equip(mob, equipment, "head", EquipmentSlot.HEAD);
                    equip(mob, equipment, "chest", EquipmentSlot.CHEST);
                    equip(mob, equipment, "legs", EquipmentSlot.LEGS);
                    equip(mob, equipment, "feet", EquipmentSlot.FEET);
                }
            }
            CaptureBuffers buffers = new CaptureBuffers();
            var dispatcher = mc.getEntityRenderDispatcher();
            dispatcher.setRenderShadow(false);
            try {
                // The renderer generates vertex positions, UVs and colors. Its own
                // layer renderers decide whether to show held gear or armor.
                RenderSystem.runAsFancy(() -> dispatcher.render(entity, 0, 0, 0, 0, 1,
                        new PoseStack(), buffers, LightTexture.FULL_BRIGHT));
            } finally { dispatcher.setRenderShadow(true); }
            JsonObject result = new JsonObject();
            result.addProperty("entity", id.toString());
            result.addProperty("name", entity.getType().getDescription().getString());
            JsonArray parts = new JsonArray();
            JsonObject textures = new JsonObject();
            JsonArray warnings = new JsonArray();
            int count = 0;
            for (Map.Entry<RenderType, VertexRecorder> entry : buffers.recorders.entrySet()) {
                VertexRecorder recorder = entry.getValue();
                recorder.finish();
                if (recorder.vertices.isEmpty()) continue;
                JsonArray triangles = recorder.triangles();
                if (triangles.size() == 0) continue;
                count += triangles.size() / 9;
                if (count > MAX_VERTICES) throw new IllegalStateException("Model exceeds 90,000 preview vertices; choose a simpler entity");
                String layerName = entry.getKey().toString();
                Matcher match = TEXTURE_STATE.matcher(layerName);
                String texture;
                if (match.find()) texture = match.group(1);
                else {
                    // Non-standard render types can stringify differently.
                    Matcher fallback = TEXTURE_FALLBACK.matcher(layerName);
                    texture = fallback.find() ? fallback.group(1) : "";
                }
                JsonObject part = new JsonObject();
                part.addProperty("texture", texture);
                part.addProperty("layer", layerName.length() > 160 ? layerName.substring(0,160) : layerName);
                part.add("data", triangles);
                parts.add(part);
                if (texture.isEmpty() && !layerName.contains("texture[Optional.empty]")) {
                    // An unrecognized texture layer should never silently become
                    // a plain white head/body. Report the layer for diagnosis.
                    if (warnings.size() < 24) warnings.add("Unresolved renderer texture layer: "
                            + (layerName.length() > 180 ? layerName.substring(0, 180) : layerName));
                }
                if (!texture.isEmpty() && !textures.has(texture)) {
                    try {
                        ResourceLocation textureId = ResourceLocation.parse(texture);
                        var resource = mc.getResourceManager().getResource(textureId);
                        if (resource.isPresent()) {
                            try (InputStream stream = resource.get().open()) {
                                byte[] bytes = stream.readNBytes(MAX_TEXTURE_BYTES + 1);
                                if (bytes.length <= MAX_TEXTURE_BYTES) textures.addProperty(texture, Base64.getEncoder().encodeToString(bytes));
                                else warnings.add("Texture too large: " + texture);
                            }
                        } else {
                            // Item/block atlases are generated at runtime rather than
                            // distributed as PNG files. Read the real GPU texture so
                            // held items keep their original in-game appearance.
                            byte[] gpuPng = readRuntimeTexture(mc, textureId);
                            if (gpuPng != null) textures.addProperty(texture, Base64.getEncoder().encodeToString(gpuPng));
                            else warnings.add("Could not read generated texture: " + texture);
                        }
                    } catch (Exception ex) { warnings.add("Could not read texture: " + texture); }
                }
            }
            if (count == 0) throw new IllegalStateException("The registered renderer emitted no capturable triangles for this entity");
            result.add("parts", parts);
            result.add("textures", textures);
            result.add("warnings", warnings);
            result.addProperty("vertices", count);
            return result;
        } finally {
            // This client-only entity was never added to the client or server world.
            entity.discard();
        }
    }

    /** GPU-backed atlases must be read on the Minecraft render thread. */
    private static byte[] readRuntimeTexture(Minecraft mc, ResourceLocation id) {
        final int GL_TEXTURE_2D=3553, GL_TEXTURE_WIDTH=4096, GL_TEXTURE_HEIGHT=4097;
        final int GL_TEXTURE_BINDING_2D=32873;
        int previous=GlStateManager._getInteger(GL_TEXTURE_BINDING_2D);
        try {
            var texture=mc.getTextureManager().getTexture(id);
            RenderSystem.bindTexture(texture.getId());
            int width=GlStateManager._getTexLevelParameter(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH);
            int height=GlStateManager._getTexLevelParameter(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT);
            if(width<1||height<1||width>4096||height>4096||((long)width*height)>16777216L)return null;
            try(NativeImage image=new NativeImage(width,height,false)){
                image.downloadTexture(0,false);
                byte[] png=image.asByteArray();
                return png.length <= 12*1024*1024 ? png : null;
            }
        } catch (Exception ex) {
            BannerClaim.LOGGER.debug("Runtime texture unavailable for {}", id, ex);
            return null;
        } finally { RenderSystem.bindTexture(previous); }
    }

    private static final class CaptureBuffers implements MultiBufferSource {
        private final Map<RenderType, VertexRecorder> recorders = new LinkedHashMap<>();
        @Override public VertexConsumer getBuffer(RenderType type) {
            return recorders.computeIfAbsent(type, key -> new VertexRecorder(key.mode()));
        }
    }

    private static final class VertexRecorder implements VertexConsumer {
        private final VertexFormat.Mode mode;
        private final List<float[]> vertices = new ArrayList<>();
        private float[] current;
        private float x, y, z, u, v;
        private int r=255, g=255, b=255, a=255;
        VertexRecorder(VertexFormat.Mode mode) { this.mode=mode; }
        @Override public VertexConsumer addVertex(float px, float py, float pz) {
            finish();
            x=px; y=py; z=pz; u=0; v=0; r=g=b=a=255;
            current=new float[9];
            return this;
        }
        @Override public VertexConsumer setColor(int red,int green,int blue,int alpha) {
            r=red;g=green;b=blue;a=alpha;return this;
        }
        @Override public VertexConsumer setUv(float texU,float texV) {u=texU;v=texV;return this;}
        @Override public VertexConsumer setUv1(int overlayU,int overlayV) {return this;}
        @Override public VertexConsumer setUv2(int lightU,int lightV) {return this;}
        @Override public VertexConsumer setNormal(float nx,float ny,float nz) {return this;}
        void finish() {
            if (current == null) return;
            current[0]=x; current[1]=y; current[2]=z;
            current[3]=u; current[4]=v;
            current[5]=r/255f; current[6]=g/255f; current[7]=b/255f; current[8]=a/255f;
            vertices.add(current);current=null;
        }
        private static void append(JsonArray out,float[] v) {
            for(float f:v) out.add(Math.round(f*100000.0f)/100000.0f);
        }
        JsonArray triangles() {
            JsonArray result=new JsonArray();
            String name=mode.toString();
            if ("QUADS".equals(name)) {
                for(int i=0;i+3<vertices.size();i+=4) {
                    append(result,vertices.get(i));append(result,vertices.get(i+1));append(result,vertices.get(i+2));
                    append(result,vertices.get(i));append(result,vertices.get(i+2));append(result,vertices.get(i+3));
                }
            } else if ("TRIANGLES".equals(name)) {
                for(int i=0;i+2<vertices.size();i+=3)
                    for(int j=0;j<3;j++) append(result,vertices.get(i+j));
            } else if ("TRIANGLE_STRIP".equals(name)) {
                for(int i=2;i<vertices.size();i++) {
                    append(result,vertices.get(i-2+(i%2))); append(result,vertices.get(i-1-(i%2)));append(result,vertices.get(i));
                }
            }
            return result;
        }
    }
}
