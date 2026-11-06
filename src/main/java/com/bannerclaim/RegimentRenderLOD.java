package com.bannerclaim;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import com.mojang.math.Axis;

/**
 * Experimental, opt-in, entirely client-side impostor LOD. Uses actual living
 * entity renderers off-screen, caching one small RGBA snapshot per appearance
 * and view direction. Never modifies game entities or requires a mod API.
 *
 * Safety: normal rendering is cancelled ONLY when a successfully validated
 * cached replacement is already available. Captures happen after normal
 * entity rendering, with a bounded frame budget. All captures can fail open.
 */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class RegimentRenderLOD {
    private RegimentRenderLOD(){}
    private static final int ANGLES=32; // canonical azimuth slots; F8 chooses 4, 8, 16 or 32 active directions
    static int captureDirections=16,elevationVariants=3; // level, looking down, looking up
    private static final Set<UUID> MEMBERS=new HashSet<>();
    private static final LinkedHashMap<String,Appearance> CACHE=new LinkedHashMap<>(64,.75f,true);
    private static final Set<String> QUEUED=new HashSet<>();
    private static final ArrayDeque<Job> PENDING=new ArrayDeque<>();
    private static final Set<String> UNSUPPORTED=new HashSet<>();
    private static final Map<UUID,AppearanceSignature> SIGNATURES=new HashMap<>();
    // Client-only state: each visible entity retains a stable detail mode and
    // capture direction while the camera moves around threshold boundaries.
    private static final Map<UUID,VisualState> VISUAL_STATES=new HashMap<>();
    // Keep an appearance learned while a physical entity was in tracking range.
    // Untracked distant soldiers use class silhouettes when captured art is absent.
    private static final LinkedHashMap<UUID,String> LAST_APPEARANCES=new LinkedHashMap<>();
    private static final Map<UUID,DistantSample> DISTANT=new HashMap<>();
    private static long lastDistantPacketNanos;
    private static Object lastClientLevel;
    private static int distantSprites, remotePhysical, remoteVirtual;
    private static int culledOffscreen,groupedRemote,groupedVirtual;
    static boolean distantSpritesEnabled=false;
    // Scale remote billboards and their position uniformly into the camera
    // frustum, retaining perspective screen size even beyond vanilla far plane.
    // This cannot integrate distant-terrain depth from DH/Voxy; optional.
    static boolean beyondViewDistance=true;
    static int distantRenderDistance=1024;
    static boolean virtualRegimentsEnabled=false;
    static int virtualDensity=1;
    // Cull remote/virtual impostors before any atlas lookup or vertex submission.
    // Native entity sprites already go through Minecraft's entity frustum.
    static boolean frontFovOnly=true;
    static int fovMarginDegrees=12;
    // One formation icon instead of a billboard for every soldier beyond this range.
    static boolean farGroupEnabled=true;
    static int farGroupDistance=768;
    private static final Map<String,VirtualSample> VIRTUAL=new HashMap<>();
    private static long lastVirtualPacketNanos;
    // Shared, persistent 128px master library: independent display resolution per tier.
    static int physicalResolution=128,remoteResolution=64,virtualResolution=64;
    static boolean irisShaderLighting=true,autoCaptureRoster=false;
    // Manual capture mode collects loaded regiment members from live renderers.
    // In ordinary play the renderer is strictly cache-first (no new GPU readback jobs).
    private static boolean manualCaptureSession=false;
    // Explicit, one-shot full registry sweep. Never runs during ordinary play.
    // Each registered EntityType is instantiated locally for image capture only:
    // prototypes are never added to the level, ticked, or sent to the server.
    private static boolean registryCaptureActive=false;
    private static final List<EntityType<?>> REGISTRY_CAPTURE_TYPES=new ArrayList<>();
    private static int registryCaptureIndex,registrySkipped,registryCreationErrors,registryRenderErrors,registryCapturedJobs;
    private static final Map<String,String> REGISTRY_RESULTS=new LinkedHashMap<>();
    private static final Map<String,String> REGISTRY_KEYS=new LinkedHashMap<>();
    private static Mob registryPrototype;
    private static String registryPrototypeKey;
    private static int registryNextView,registryNextElevation;
    private static final int REGISTRY_QUEUE_WINDOW=8;
    static boolean registryCapturing(){return registryCaptureActive;}
    static int registryInspected(){return registryCaptureIndex;}
    static int registryTotal(){return REGISTRY_CAPTURE_TYPES.size();}
    static int registrySkipped(){return registrySkipped;}
    static int registryErrors(){return registryCreationErrors+registryRenderErrors;}
    static int registryCaptureCount(){return registryCapturedJobs;}
    static boolean startRegistryCapture(){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.getEntityRenderDispatcher()==null)return false;
        if(registryCaptureActive)return true;
        // A registry sweep is a bounded, explicit workload, not an idle detector.
        manualCaptureSession=false;
        PENDING.clear();QUEUED.clear();UNSUPPORTED.clear();
        REGISTRY_CAPTURE_TYPES.clear();
        for(EntityType<?> type:BuiltInRegistries.ENTITY_TYPE)REGISTRY_CAPTURE_TYPES.add(type);
        REGISTRY_CAPTURE_TYPES.sort(Comparator.comparing(t->BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()));
        registryCaptureIndex=registrySkipped=registryCreationErrors=registryRenderErrors=registryCapturedJobs=0;
        REGISTRY_RESULTS.clear();REGISTRY_KEYS.clear();
        registryPrototype=null;registryPrototypeKey=null;
        registryNextView=registryNextElevation=0;
        if(capturePerFrame<1)capturePerFrame=1;
        registryCaptureActive=true;
        return true;
    }
    static void stopRegistryCapture(){
        if(registryCaptureActive)writeRegistryCaptureReport();
        registryCaptureActive=false;
        registryPrototype=null;registryPrototypeKey=null;
        PENDING.clear();QUEUED.clear();
    }
    // Keep a per-registered-type manifest, including failures, so the library
    // can be audited before it is bundled into a future JAR.
    private static void writeRegistryCaptureReport(){
        if(REGISTRY_CAPTURE_TYPES.isEmpty())return;
        Path output=RegimentSpriteLibrary.directory().resolve("registry-capture-report.csv");
        try{
            Files.createDirectories(output.getParent());
            StringBuilder csv=new StringBuilder("entity_type,status,captured_views,expected_views\n");
            int expected=captureDirections*elevationVariants;
            for(EntityType<?> type:REGISTRY_CAPTURE_TYPES){
                String id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                String key=REGISTRY_KEYS.get(id);
                int views=0;
                if(key!=null)for(int elev=0;elev<elevationVariants;elev++){
                    int mask=RegimentSpriteLibrary.mask(elevationKey(key,elev));
                    for(int view=0;view<ANGLES;view+=ANGLES/captureDirections)
                        if((mask&(1<<view))!=0)views++;
                }
                String status=REGISTRY_RESULTS.getOrDefault(id,"not_inspected");
                if(key!=null){status=views==expected?"complete":views==0?"no_usable_capture":"partial";}
                csv.append(id).append(',').append(status).append(',').append(views).append(',').append(expected).append('\n');
            }
            Files.writeString(output,csv.toString());
        }catch(Exception e){BannerClaim.LOGGER.warn("Could not write mob registry capture report",e);}
    }
    // Called only in the ordinary world render pass, not shader shadow passes.
    // At most two new entity constructors and eight pending captures each frame.
    private static void pumpRegistryCapture(){
        if(!registryCaptureActive)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null){stopRegistryCapture();return;}
        int spawned=0;
        while(PENDING.size()<REGISTRY_QUEUE_WINDOW){
            if(registryPrototype==null){
                if(registryCaptureIndex>=REGISTRY_CAPTURE_TYPES.size()){
                    if(PENDING.isEmpty()){
                        writeRegistryCaptureReport();
                        registryCaptureActive=false;
                        BannerClaim.LOGGER.info("LOD registry capture completed: {} types inspected, {} skipped, {} construction/render failures, {} new views",registryCaptureIndex,registrySkipped,registryCreationErrors,registryCapturedJobs);
                    }
                    return;
                }
                if(spawned++>=2)return;
                EntityType<?> type=REGISTRY_CAPTURE_TYPES.get(registryCaptureIndex++);
                String id=BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
                try{
                    Entity sample=type.create(mc.level);
                    if(!(sample instanceof Mob mob)){
                        registrySkipped++;REGISTRY_RESULTS.put(id,"not_a_mob_or_unavailable");continue;
                    }
                    var renderer=mc.getEntityRenderDispatcher().getRenderer(mob);
                    if(!(renderer instanceof LivingEntityRenderer<?,?> livingRenderer)){
                        registrySkipped++;REGISTRY_RESULTS.put(id,"no_living_renderer");continue;
                    }
                    // Some modded renderers expect an established position and
                    // initial animation age even for an unspawned preview.
                    mob.moveTo(mc.player!=null?mc.player.getX():0,
                        mc.player!=null?mc.player.getY():64,
                        mc.player!=null?mc.player.getZ():0,0,0);
                    mob.tickCount=40;
                    mob.yBodyRot=mob.yBodyRotO=mob.yHeadRot=mob.yHeadRotO=0;
                    registryPrototype=mob;
                    registryPrototypeKey=appearanceKey(mob,livingRenderer);
                    REGISTRY_KEYS.put(id,registryPrototypeKey);
                    REGISTRY_RESULTS.put(id,"inspected");
                    registryNextView=registryNextElevation=0;
                }catch(Throwable ex){
                    registryCreationErrors++;REGISTRY_RESULTS.put(id,"creation_error");
                    BannerClaim.LOGGER.debug("Cannot instantiate mob type {} for LOD library",id,ex);
                    continue;
                }
            }
            if(registryNextElevation>=elevationVariants){
                registryPrototype=null;registryPrototypeKey=null;
                continue;
            }
            int elevation=registryNextElevation;
            int angle=registryNextView;
            registryNextView+=ANGLES/captureDirections;
            if(registryNextView>=ANGLES){registryNextView=0;registryNextElevation++;}
            String key=elevationKey(registryPrototypeKey,elevation);
            if(UNSUPPORTED.contains(key)||(RegimentSpriteLibrary.mask(key)&(1<<angle))!=0)continue;
            // Stable type-based alias ensures future recruitment integrations can
            // resolve a sprite without ever spawning a physical regiment.
            String alias=entityTypeAlias(registryPrototype,elevation);
            if(RegimentSpriteLibrary.mask(key)!=0)RegimentSpriteLibrary.bindAlias(key,alias);
            String jobKey=key+"/"+angle;
            if(QUEUED.add(jobKey))PENDING.addLast(new Job(key,registryPrototype,angle,elevation,alias,true));
        }
    }
    private static String entityTypeAlias(Mob mob,int elevation){
        return aliasFor("entity:"+BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()),elevation);
    }
    private static int manualSessionStartCount=0;
    static boolean capturingSession(){return manualCaptureSession;}
    static int captureQueueSize(){return PENDING.size();}
    static int captureProgress(){return Math.max(0,RegimentSpriteLibrary.storedCount()-manualSessionStartCount);}
    static void setCaptureSession(boolean active){
        if(active && registryCaptureActive)stopRegistryCapture();
        if(active && !manualCaptureSession)manualSessionStartCount=RegimentSpriteLibrary.storedCount();
        manualCaptureSession=active;
        if(!active){PENDING.clear();QUEUED.clear();}
    }
    private static boolean capturePermitted(){return autoCaptureRoster || manualCaptureSession || registryCaptureActive;}
    // All LODs are regiment-only. The three distance bands further limit the
    // per-category quality caps (physical/remote/virtual) without re-capturing.
    static int distanceNearLimit=96,distanceMidLimit=384;
    static int distanceNearResolution=128,distanceMidResolution=64,distanceFarResolution=32;
    private static int lastInterestFlags=-1;
    private static long nextInterestTick;
    private static final Map<UUID,String> UNIT_ALIASES=new HashMap<>();
    // ONE quality choice for captured entity art and every fallback sprite,
    // including virtual NPCs and physical soldiers outside entity tracking.
    // Fallback PNGs are square, transparent and nearest-neighbour downscaled
    // from the existing 32x64 silhouettes without changing their proportions.
    private static final int[] QUALITY_SIZES={128,64,32,16,8};
    private static final String[] FALLBACK_KINDS={"soldier","archer","cavalry","artillery"};
    private static final ResourceLocation[][] FALLBACK_TEXTURES=new ResourceLocation[QUALITY_SIZES.length][FALLBACK_KINDS.length];
    static{
        for(int quality=0;quality<QUALITY_SIZES.length;quality++)
            for(int kind=0;kind<FALLBACK_KINDS.length;kind++)
                FALLBACK_TEXTURES[quality][kind]=ResourceLocation.fromNamespaceAndPath(
                    BannerClaim.MODID,"textures/gui/virtual_"+FALLBACK_KINDS[kind]+"_"+QUALITY_SIZES[quality]+".png");
    }
    private static int qualityIndex(int size){
        for(int i=0;i<QUALITY_SIZES.length;i++)if(size==QUALITY_SIZES[i])return i;
        return 0;
    }
    private static ResourceLocation fallbackTexture(int kind,int size){
        return FALLBACK_TEXTURES[qualityIndex(size)][Math.max(0,Math.min(FALLBACK_KINDS.length-1,kind))];
    }
    static int nextResolution(int value){return QUALITY_SIZES[(qualityIndex(value)+1)%QUALITY_SIZES.length];}
    // The legacy resolution property still loads, but captures always use a 128px master.
    static void setResolution(int value){setTierResolution(0,value);}
    static void setTierResolution(int tier,int value){
        boolean valid=false;for(int size:QUALITY_SIZES)if(size==value){valid=true;break;}
        if(!valid)throw new IllegalArgumentException("Unsupported LOD size: "+value);
        if(tier==0)physicalResolution=value;
        else if(tier==1)remoteResolution=value;
        else if(tier==2)virtualResolution=value;
        else throw new IllegalArgumentException("LOD tier " + tier);
        resetTransitionStates();
    }
    private static final long SNAPSHOT_NANOS=1_000_000_000L; // 20 server ticks
    private static final class DistantSample {
        RegimentDistantRenderPayload.Entry current;
        float previousX,previousY,previousZ;
        long receivedAt;
        DistantSample(RegimentDistantRenderPayload.Entry now,long received){
            current=now;previousX=now.x();previousY=now.y();previousZ=now.z();receivedAt=received;
        }
        float progress(long t){return Math.max(0,Math.min(1,(t-receivedAt)/(float)SNAPSHOT_NANOS));}
        void update(RegimentDistantRenderPayload.Entry newer,long now){
            float alpha=progress(now);
            previousX=previousX+(current.x()-previousX)*alpha;
            previousY=previousY+(current.y()-previousY)*alpha;
            previousZ=previousZ+(current.z()-previousZ)*alpha;
            current=newer;receivedAt=now;
        }
    }
    public static void receiveDistant(RegimentDistantRenderPayload payload){
        long now=System.nanoTime();lastDistantPacketNanos=now;
        Set<UUID> ids=new HashSet<>();
        for(RegimentDistantRenderPayload.Entry entry:payload.soldiers()){
            ids.add(entry.id());
            DistantSample existing=DISTANT.get(entry.id());
            if(existing==null)DISTANT.put(entry.id(),new DistantSample(entry,now));
            else existing.update(entry,now);
        }
        DISTANT.keySet().retainAll(ids);
        UNIT_ALIASES.keySet().retainAll(ids);
        for(RegimentDistantRenderPayload.Entry entry:payload.soldiers())
            if(!entry.unitId().isBlank())UNIT_ALIASES.put(entry.id(),entry.unitId());
    }

    private static final class VirtualSample {
        RegimentVirtualLODTransfer.Company current;
        float oldX,oldY,oldZ;
        long received;
        VirtualSample(RegimentVirtualLODTransfer.Company c,long t){current=c;oldX=c.x();oldY=c.y();oldZ=c.z();received=t;}
        void update(RegimentVirtualLODTransfer.Company c,long t){
            float alpha=Math.min(1f,Math.max(0f,(t-received)/1_000_000_000f));
            oldX+=(current.x()-oldX)*alpha;oldY+=(current.y()-oldY)*alpha;oldZ+=(current.z()-oldZ)*alpha;
            current=c;received=t;
        }
    }
    public static void receiveVirtual(RegimentVirtualLODTransfer packet){
        long now=System.nanoTime();lastVirtualPacketNanos=now;
        Set<String> ids=new HashSet<>();
        for(var c:packet.companies()){
            ids.add(c.id());VirtualSample sample=VIRTUAL.get(c.id());
            if(sample==null)VIRTUAL.put(c.id(),new VirtualSample(c,now));else sample.update(c,now);
        }
        VIRTUAL.keySet().retainAll(ids);
    }
    private static final class VisualState {
        boolean proxy;
        int angle=-1,displayedAngle=-1;
    }
    private record AppearanceSignature(String value,int validUntilTick){}
    private static final int MAX_PENDING=96;
    private static TextureTarget captureTarget;
    private static int targetResolution;
    private static boolean capturing,previousF8,loaded;
    static boolean enabled=false, debug=true, impostorShadows=false;
    // Exact same class silhouettes for tracked, untracked and virtual LODs.
    // OFF retains the actual per-entity model snapshots whenever available.
    static boolean uniformSilhouettes=false;
    static int nearDistance=28, farDistance=76, capturePerFrame=1, maxAppearances=96, resolution=128;
    // 0 restores the old sharp transitions. Default buffers cost no extra draws.
    static int transitionMargin=6, angleMargin=12;
    private static int captures,failures,proxies,originals,cacheEvictions,angleFallbacks,modeTransitions,shadowSkips;
    // Iris is an OPTIONAL client mod. Resolve its public API once, reflectively,
    // so neither the common mod nor the client has a class-loading dependency.
    // The public API (not an internal Iris class) reports whether the current
    // render call is the shadow-map pass. Missing API => normal rendering.
    private static boolean irisApiChecked;
    private static Object irisApi;
    private static Method irisShadowPass;
    private static boolean isIrisShadowPass(){
        if(!irisApiChecked){
            irisApiChecked=true;
            try{
                Class<?> api=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi=api.getMethod("getInstance").invoke(null);
                irisShadowPass=api.getMethod("isRenderingShadowPass");
            }catch(ReflectiveOperationException | LinkageError unavailable){
                irisApi=null;irisShadowPass=null;
            }
        }
        if(irisShadowPass==null)return false;
        try{return Boolean.TRUE.equals(irisShadowPass.invoke(irisApi));}
        catch(ReflectiveOperationException | LinkageError unavailable){
            // Fail open if a future Iris version changes its API: leave the
            // normal rendering path intact rather than hiding any entities.
            irisShadowPass=null;irisApi=null;
            return false;
        }
    }
    private static final class Appearance {
        final ResourceLocation[] texture=new ResourceLocation[ANGLES];
        final double height,width;
        Appearance(double width,double height){this.width=width;this.height=height;}
    }
    private record Job(String key,LivingEntity entity,int view,int elevation,String alias,boolean registry){}
    private static String elevationKey(String key,int elevation){
        return elevation==0?key:key+"|bannerclaim-view-elevation="+elevation;
    }
    private static int elevationFor(Vec3 camera,double x,double y,double z,double height){
        if(elevationVariants==1)return 0;
        double horizontal=Math.hypot(camera.x-x,camera.z-z);
        double degrees=Math.toDegrees(Math.atan2(camera.y-(y+height*.6),Math.max(.1,horizontal)));
        return degrees>15?1:degrees< -15?2:0;
    }
    private static String aliasFor(String alias,int elevation){
        return alias==null?null:elevationKey(alias,elevation);
    }

    public static void receiveRoster(RegimentRenderRosterPayload payload){
        MEMBERS.clear();MEMBERS.addAll(payload.soldierIds());
        PENDING.removeIf(job->!job.registry() && !manualCaptureSession && !MEMBERS.contains(job.entity().getUUID()));
        SIGNATURES.keySet().retainAll(MEMBERS);
        VISUAL_STATES.keySet().retainAll(MEMBERS);
        QUEUED.clear();for(Job job:PENDING)QUEUED.add(job.key()+"/"+job.view());
    }
    public static void clear(){
        stopRegistryCapture();REGISTRY_CAPTURE_TYPES.clear();
        MEMBERS.clear();PENDING.clear();QUEUED.clear();manualCaptureSession=false;UNSUPPORTED.clear();SIGNATURES.clear();VISUAL_STATES.clear();
        DISTANT.clear();VIRTUAL.clear();UNIT_ALIASES.clear();lastVirtualPacketNanos=0;LAST_APPEARANCES.clear();lastDistantPacketNanos=0;
        remotePhysical=remoteVirtual=distantSprites=0;culledOffscreen=groupedRemote=groupedVirtual=0;
        clearCache();previousF8=false;captures=failures=proxies=originals=cacheEvictions=angleFallbacks=modeTransitions=shadowSkips=0;
        if(captureTarget!=null){captureTarget.destroyBuffers();captureTarget=null;}
    }
    static void resetTransitionStates(){VISUAL_STATES.clear();}
    static void clearCache(){
        Minecraft mc=Minecraft.getInstance();
        for(Appearance app:CACHE.values())for(ResourceLocation id:app.texture)
            if(id!=null)mc.getTextureManager().release(id);
        CACHE.clear();UNSUPPORTED.clear();PENDING.clear();QUEUED.clear();
        RegimentSpriteLibrary.clearGpu();
    }
    private static Path settingsFile(){return Minecraft.getInstance().gameDirectory.toPath().resolve("config/bannerclaim-render-lod.properties");}
    static void loadSettings(){
        if(loaded)return;loaded=true;
        Properties p=new Properties();
        try{if(Files.isRegularFile(settingsFile()))try(var in=Files.newInputStream(settingsFile())){p.load(in);}}catch(Exception ignored){}
        enabled=Boolean.parseBoolean(p.getProperty("enabled","false"));
        debug=Boolean.parseBoolean(p.getProperty("debug","true"));
        impostorShadows=Boolean.parseBoolean(p.getProperty("impostorShadows","false"));
        uniformSilhouettes=Boolean.parseBoolean(p.getProperty("uniformSilhouettes","false"));
        distantSpritesEnabled=Boolean.parseBoolean(p.getProperty("distantSpritesEnabled","false"));
        beyondViewDistance=Boolean.parseBoolean(p.getProperty("beyondViewDistance","true"));
        virtualRegimentsEnabled=Boolean.parseBoolean(p.getProperty("virtualRegimentsEnabled","false"));
        virtualDensity=read(p,"virtualDensity",1,0,2);
        frontFovOnly=Boolean.parseBoolean(p.getProperty("frontFovOnly","true"));
        fovMarginDegrees=read(p,"fovMarginDegrees",12,0,35);
        farGroupEnabled=Boolean.parseBoolean(p.getProperty("farGroupEnabled","true"));
        farGroupDistance=read(p,"farGroupDistance",768,256,2048);
        distantRenderDistance=read(p,"distantRenderDistance",1024,256,2048);
        nearDistance=read(p,"near",28,8,128);
        farDistance=read(p,"far",76,32,192);
        farDistance=Math.max(farDistance,nearDistance+8);
        capturePerFrame=read(p,"capturesPerFrame",1,0,4);
        maxAppearances=read(p,"maxAppearances",96,16,256);
        int quality=read(p,"resolution",128,8,128);
        resolution=RegimentSpriteLibrary.MASTER;
        physicalResolution=qualityValue(read(p,"physicalResolution",quality,8,128));
        remoteResolution=qualityValue(read(p,"remoteResolution",64,8,128));
        virtualResolution=qualityValue(read(p,"virtualResolution",64,8,128));
        irisShaderLighting=Boolean.parseBoolean(p.getProperty("irisShaderLighting","true"));
        // Older installations may have autoCaptureRoster=true from when it was
        // the default. Require an explicit new opt-in to avoid background captures.
        autoCaptureRoster=Boolean.parseBoolean(p.getProperty("autoCaptureExplicitOptIn","false"))
            && Boolean.parseBoolean(p.getProperty("autoCaptureRoster","false"));
        captureDirections=validDirections(read(p,"captureDirections",16,4,32));
        elevationVariants=read(p,"elevationVariants",3,1,3)==1?1:3;
        distanceNearLimit=read(p,"distanceNearLimit",96,32,512);
        distanceMidLimit=read(p,"distanceMidLimit",384,64,2048);
        normalizeDistanceLimits();
        distanceNearResolution=qualityValue(read(p,"distanceNearResolution",128,8,128));
        distanceMidResolution=qualityValue(read(p,"distanceMidResolution",64,8,128));
        distanceFarResolution=qualityValue(read(p,"distanceFarResolution",32,8,128));
        RegimentSpriteLibrary.initialize();
        transitionMargin=read(p,"transitionMargin",6,0,16);
        angleMargin=read(p,"angleMargin",12,0,24);
    }
    static void normalizeDistanceLimits(){
        distanceNearLimit=Math.max(32,Math.min(512,distanceNearLimit));
        distanceMidLimit=Math.max(distanceNearLimit+32,Math.min(2048,distanceMidLimit));
    }
    // This is a cap, not a second independent texture library: 128px master
    // images are resampled on demand and shared by all three renderer paths.
    static int distanceQuality(int categoryCap,double distanceSquared){
        return RegimentLODDistanceQuality.choose(categoryCap,distanceSquared,
            distanceNearLimit,distanceMidLimit,
            distanceNearResolution,distanceMidResolution,distanceFarResolution);
    }
    private static void syncInterest(Minecraft mc){
        // One small heartbeat per five seconds, or immediately on a setting
        // change. No C2S request is needed when outside a world.
        if(mc.level==null || mc.player==null){lastInterestFlags=-1;nextInterestTick=0;return;}
        long tick=mc.level.getGameTime();
        int flags=(enabled && distantSpritesEnabled?1:0)|(enabled && virtualRegimentsEnabled?2:0);
        if(flags!=lastInterestFlags || tick>=nextInterestTick){
            PacketDistributor.sendToServer(new RegimentLODInterestPayload(flags));
            lastInterestFlags=flags;nextInterestTick=tick+100;
        }
        if((flags&1)==0 && !DISTANT.isEmpty()){DISTANT.clear();UNIT_ALIASES.clear();}
        if((flags&2)==0 && !VIRTUAL.isEmpty())VIRTUAL.clear();
    }
    static int nextDirections(int value){return value==4?8:value==8?16:value==16?32:4;}
    static void setCaptureDirections(int value){
        captureDirections=validDirections(value);resetTransitionStates();
    }
    static void setElevationVariants(int value){
        elevationVariants=value==1?1:3;resetTransitionStates();
    }
    private static int validDirections(int v){return v>=32?32:v>=16?16:v>=8?8:4;}
    private static int qualityValue(int candidate){
        return candidate>=128?128:candidate>=64?64:candidate>=32?32:candidate>=16?16:8;
    }
    private static int read(Properties p,String name,int defaultValue,int min,int max){
        try{return Math.max(min,Math.min(max,Integer.parseInt(p.getProperty(name,""+defaultValue))));}
        catch(NumberFormatException bad){return defaultValue;}
    }
    static void saveSettings(){
        Properties p=new Properties();
        p.setProperty("enabled",Boolean.toString(enabled));p.setProperty("debug",Boolean.toString(debug));
        p.setProperty("impostorShadows",Boolean.toString(impostorShadows));
        p.setProperty("uniformSilhouettes",Boolean.toString(uniformSilhouettes));
        p.setProperty("distantSpritesEnabled",Boolean.toString(distantSpritesEnabled));
        p.setProperty("beyondViewDistance",Boolean.toString(beyondViewDistance));
        p.setProperty("virtualRegimentsEnabled",Boolean.toString(virtualRegimentsEnabled));
        p.setProperty("virtualDensity",Integer.toString(virtualDensity));
        p.setProperty("frontFovOnly",Boolean.toString(frontFovOnly));
        p.setProperty("fovMarginDegrees",Integer.toString(fovMarginDegrees));
        p.setProperty("farGroupEnabled",Boolean.toString(farGroupEnabled));
        p.setProperty("farGroupDistance",Integer.toString(farGroupDistance));
        p.setProperty("distantRenderDistance",Integer.toString(distantRenderDistance));
        p.setProperty("near",Integer.toString(nearDistance));p.setProperty("far",Integer.toString(farDistance));
        p.setProperty("capturesPerFrame",Integer.toString(capturePerFrame));
        p.setProperty("maxAppearances",Integer.toString(maxAppearances));p.setProperty("resolution",Integer.toString(physicalResolution));
        p.setProperty("physicalResolution",Integer.toString(physicalResolution));
        p.setProperty("remoteResolution",Integer.toString(remoteResolution));
        p.setProperty("virtualResolution",Integer.toString(virtualResolution));
        p.setProperty("irisShaderLighting",Boolean.toString(irisShaderLighting));
        p.setProperty("autoCaptureRoster",Boolean.toString(autoCaptureRoster));
        p.setProperty("autoCaptureExplicitOptIn",Boolean.toString(autoCaptureRoster));
        p.setProperty("captureDirections",Integer.toString(captureDirections));
        p.setProperty("elevationVariants",Integer.toString(elevationVariants));
        p.setProperty("distanceNearLimit",Integer.toString(distanceNearLimit));
        p.setProperty("distanceMidLimit",Integer.toString(distanceMidLimit));
        p.setProperty("distanceNearResolution",Integer.toString(distanceNearResolution));
        p.setProperty("distanceMidResolution",Integer.toString(distanceMidResolution));
        p.setProperty("distanceFarResolution",Integer.toString(distanceFarResolution));
        p.setProperty("transitionMargin",Integer.toString(transitionMargin));
        p.setProperty("angleMargin",Integer.toString(angleMargin));
        try{Files.createDirectories(settingsFile().getParent());
            try(var out=Files.newOutputStream(settingsFile())){p.store(out,"Realmforge experimental client-side dynamic impostor LOD; F8 to edit");}}
        catch(Exception e){BannerClaim.LOGGER.warn("Could not save render LOD settings",e);}
    }
    // Read-only workload counters for validating that LOD A/B benchmarks actually
    // contain physical regiments instead of comparing 3D empty space to remote sprites.
    static int benchmarkRegisteredMembers(){return MEMBERS.size();}
    static boolean benchmarkHasMember(java.util.UUID id){return MEMBERS.contains(id);}
    static int benchmarkRemoteSnapshots(){return DISTANT.size();}
    static int benchmarkVirtualSnapshots(){return VIRTUAL.size();}
    static int benchmarkDrawnDistantSprites(){return distantSprites;}
    static int benchmarkRemoteDraws(){return remotePhysical;}
    static int benchmarkVirtualDraws(){return remoteVirtual;}
    static int benchmarkFovRejected(){return culledOffscreen;}
    static int benchmarkRemoteSpritesSaved(){return groupedRemote;}
    static int benchmarkVirtualSpritesSaved(){return groupedVirtual;}
    static int benchmarkPhysicalImpostors(){return proxies;}
    static int benchmarkPhysicalModels(){return originals;}
    static String stats(){return "LOD "+(enabled?"ON":"OFF")+" | sprites "+proxies+" / full "+originals+
        " | capture "+captures+" (failed "+failures+") | cached appearances "+CACHE.size()+
        " | queued "+PENDING.size()+" | registered members "+MEMBERS.size()+
        " | distant "+distantSprites+" | captured library "+RegimentSpriteLibrary.storedCount()+
        " | quality "+physicalResolution+"/"+remoteResolution+"/"+virtualResolution+"px"+" | distance tiers "+distanceNearResolution+"/"+distanceMidResolution+"/"+distanceFarResolution+"px"+" | angles "+captureDirections+"x"+elevationVariants+
        (uniformSilhouettes?" | uniform silhouettes":" | captured models");}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        loadSettings();
        Minecraft mc=Minecraft.getInstance();
        if(lastClientLevel!=mc.level){
            clear();lastClientLevel=mc.level;
            lastInterestFlags=-1;nextInterestTick=0;
        }
        syncInterest(mc);
        if(mc.getWindow()==null)return;
        boolean f8=GLFW.glfwGetKey(mc.getWindow().getWindow(),GLFW.GLFW_KEY_F8)==GLFW.GLFW_PRESS;
        if(f8&&!previousF8 && mc.screen==null)mc.setScreen(new RegimentLODSettingsScreen());
        previousF8=f8;
    }
    private static String appearanceKey(LivingEntity mob,LivingEntityRenderer<?,?> renderer){
        AppearanceSignature saved=SIGNATURES.get(mob.getUUID());
        if(saved!=null && mob.tickCount<saved.validUntilTick())return saved.value();
        StringBuilder b=new StringBuilder(180);
        b.append(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())).append('|');
        b.append(renderer.getClass().getName()).append('|');
        try{
            @SuppressWarnings({"rawtypes","unchecked"})
            ResourceLocation tex=((LivingEntityRenderer)renderer).getTextureLocation(mob);
            b.append(tex);
        }catch(Exception e){b.append("unknown-texture");}
        b.append('|').append(mob.isBaby());
        for(EquipmentSlot slot:EquipmentSlot.values()){
            var stack=mob.getItemBySlot(slot);
            b.append('|').append(stack.isEmpty()?"empty":BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if(!stack.isEmpty())b.append(':').append(stack.getComponents().hashCode());
        }
        // Distinct display sizes require different capture framing.
        b.append('|').append(Math.round(mob.getBbHeight()*10)).append(':').append(Math.round(mob.getBbWidth()*10));
        String value=b.toString();
        LAST_APPEARANCES.put(mob.getUUID(),value);
        // Avoid unbounded client metadata when thousands of distinct soldiers
        // have been observed in different dimensions.
        if(LAST_APPEARANCES.size()>4096)LAST_APPEARANCES.remove(LAST_APPEARANCES.keySet().iterator().next());
        SIGNATURES.put(mob.getUUID(),new AppearanceSignature(value,mob.tickCount+20));
        return value;
    }
    private static double viewingBearing(LivingEntity mob,Vec3 camera){
        double cameraAzimuth=Math.toDegrees(Math.atan2(camera.x-mob.getX(),camera.z-mob.getZ()));
        return (cameraAzimuth-mob.getYRot()+3600)%360;
    }
    private static void request(String key,LivingEntity mob,int view,int elevation){
        if(!RegimentCapturePolicy.mayQueue(autoCaptureRoster,manualCaptureSession,capturePerFrame,PENDING.size(),MAX_PENDING))return;
        String jobKey=key+"/"+view;
        if(QUEUED.add(jobKey))PENDING.addLast(new Job(key,mob,view,elevation,
            aliasFor(UNIT_ALIASES.get(mob.getUUID()),elevation),false));
    }
    @SubscribeEvent public static void renderLiving(RenderLivingEvent.Pre<?,?> event){
        if((!enabled && !capturePermitted()) || capturing || !(event.getEntity() instanceof net.minecraft.world.entity.Mob mob))return;
        boolean regimentMember=MEMBERS.contains(mob.getUUID());
        // A deliberately started manual session may capture any loaded mob,
        // including un-recruited HYW horses and future recruitable types.
        if(!regimentMember && !manualCaptureSession)return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || !mob.isAlive() || mob.isInvisible())return;
        Vec3 camera=mc.gameRenderer.getMainCamera().getPosition();
        double d2=mob.distanceToSqr(camera);
        if(d2>192.0*192.0){originals++;return;}
        // Learn every loaded unit at master quality (4-32 viewing angles), even when the
        // native model is still within the near threshold. This is essential
        // for collecting a complete exportable HYW unit library.
        if((manualCaptureSession || (regimentMember && autoCaptureRoster)) && !isIrisShadowPass()){
            LivingEntityRenderer<?,?> nativeRenderer=event.getRenderer();
            String masterKey=appearanceKey(mob,nativeRenderer);
            for(int elev=0;elev<elevationVariants;elev++){
                String ek=elevationKey(masterKey,elev);
                RegimentSpriteLibrary.bindAlias(ek,regimentMember
                    ?aliasFor(UNIT_ALIASES.get(mob.getUUID()),elev):entityTypeAlias(mob,elev));
                if(UNSUPPORTED.contains(ek))continue;
                int capturedMask=RegimentSpriteLibrary.mask(ek);
                for(int a=0;a<ANGLES;a+=ANGLES/captureDirections)
                    if((capturedMask&(1<<a))==0)request(ek,mob,a,elev);
            }
        }
        // A deliberate cache-building session can run with LOD drawing OFF.
        // Never replace the native entity model unless LOD rendering is enabled.
        if(!enabled || !regimentMember)return;
        // Iris renders entities twice: once into its sun/moon shadow map and
        // once into the visible scene. A camera-facing impostor has no useful
        // depth silhouette from the sun and casts a distracting giant flat
        // shadow. Never draw the sprite in the shadow pass. If the *visible*
        // rendering will use a cached impostor, omit that entity from the
        // shadow pass entirely. Actual nearby full-detail entities keep their
        // real shadows; unsupported/un-captured entities keep native rendering.
        // Do not mutate LOD state, queue captures, or allocate sprites during
        // the shadow pass: it may occur before the visible frame.
        if(!impostorShadows && isIrisShadowPass()){
            VisualState current=VISUAL_STATES.get(mob.getUUID());
            if(current!=null && RegimentLODTransitionPolicy.useProxy(
                    current.proxy,d2,nearDistance,transitionMargin)){
                if(uniformSilhouettes){
                    event.setCanceled(true);shadowSkips++;return;
                }
                var renderer=event.getRenderer();
                String appearance=appearanceKey(mob,renderer);
                if(!UNSUPPORTED.contains(appearance)){
                    if(RegimentSpriteLibrary.mask(appearance)!=0){event.setCanceled(true);shadowSkips++;return;}
                }
            }
            return; // Normal shadow rendering for non-impostors.
        }
        VisualState visual=VISUAL_STATES.computeIfAbsent(mob.getUUID(),id->new VisualState());
        boolean desiredProxy=RegimentLODTransitionPolicy.useProxy(visual.proxy,d2,nearDistance,transitionMargin);
        if(desiredProxy!=visual.proxy){visual.proxy=desiredProxy;modeTransitions++;}
        if(!desiredProxy){originals++;return;}
        // Test the real world-space position before any projected sprite quad
        // is drawn. Voxy's own depth buffer need not match Minecraft's one.
        int physicalPx=distanceQuality(physicalResolution,d2);
        // A class silhouette uses exactly the same texture at any distance,
        // even on machines that have never received the physical entity.
        if(uniformSilhouettes){
            if(drawImpostor(event,mob,null,fallbackTexture(RegimentDistantRenderPayload.classify(mob),physicalPx))){
                event.setCanceled(true);proxies++;
            }else originals++;
            return;
        }
        LivingEntityRenderer<?,?> renderer=event.getRenderer();
        String base=appearanceKey(mob,renderer);
        int elev=elevationFor(camera,mob.getX(),mob.getY(),mob.getZ(),mob.getBbHeight());
        String key=elevationKey(base,elev);
        if(UNSUPPORTED.contains(key)){originals++;return;}
        int angle=RegimentLODTransitionPolicy.stableAngle(visual.angle,viewingBearing(mob,camera),angleMargin,captureDirections);
        visual.angle=angle;
        int wanted=angle*(ANGLES/captureDirections);
        int mask=RegimentSpriteLibrary.mask(key);
        int chosen=RegimentLODTransitionPolicy.capturedAngle(wanted,visual.displayedAngle,mask);
        // Capture the exact perspective as the player approaches, but use a
        // prior level-height sprite while a high/low elevation is missing.
        if(capturePermitted() && (mask&(1<<wanted))==0 && (d2<=(double)farDistance*farDistance || mask==0))
            request(key,mob,wanted,elev);
        RegimentSpriteLibrary.Sprite stored=chosen<0?null:RegimentSpriteLibrary.forKey(key,chosen,physicalPx);
        if(stored==null && elev!=0){
            int baseAngle=RegimentLODTransitionPolicy.capturedAngle(wanted,visual.displayedAngle,RegimentSpriteLibrary.mask(base));
            if(baseAngle>=0){stored=RegimentSpriteLibrary.forKey(base,baseAngle,physicalPx);chosen=baseAngle;}
        }
        if(stored==null){originals++;return;} // No capture: fail open.
        ResourceLocation texture=stored.texture();
        Appearance dimensions=new Appearance(stored.width(),stored.height());
        if(texture==null || !drawImpostor(event,mob,dimensions,texture)){
            UNSUPPORTED.add(key);originals++;return;
        }
        if(chosen!=wanted)angleFallbacks++;
        visual.displayedAngle=chosen;
        event.setCanceled(true);
        proxies++;
    }
    private static boolean drawImpostor(RenderLivingEvent.Pre<?,?> event,LivingEntity mob,Appearance app,ResourceLocation texture){
        try{
            PoseStack pose=event.getPoseStack();
            pose.pushPose();
            pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
            // A real capture includes its transparent margins; size is matched to
            // original entity bounding height, with a modest weapon allowance.
            float h=app==null?2.1f:(float)app.height*1.38f;
            float half=app==null?1.05f:(float)app.height*.7f;
            VertexConsumer buffer=event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(texture));
            var matrix=pose.last().pose();
            int light=irisShaderLighting?event.getPackedLight():0x00F000F0;
            buffer.addVertex(matrix,-half,0,0).setColor(255,255,255,255).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            buffer.addVertex(matrix,half,0,0).setColor(255,255,255,255).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            buffer.addVertex(matrix,half,h,0).setColor(255,255,255,255).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            buffer.addVertex(matrix,-half,h,0).setColor(255,255,255,255).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            pose.popPose();
            return true;
        }catch(RuntimeException problem){BannerClaim.LOGGER.warn("LOD sprite rendering failed, using native entity renderer",problem);return false;}
    }
    /** Optional far-plane-safe impostor projection. The projection preserves
     * angular position and apparent pixel size by scaling both the offset and
     * the quad dimensions. It does not create entities or modify terrain.
     * Distant terrain depth buffers are not uniformly exposed by DH or Voxy:
     * in this mode hidden-by-mountain occlusion may be wrong. */
    private static double projectionScale(Minecraft mc,double dx,double dy,double dz){
        if(!beyondViewDistance)return 1.0;
        double cameraDistance=Math.sqrt(dx*dx+dy*dy+dz*dz);
        // Stay comfortably inside vanilla's potential far plane.  A small
        // minimum prevents collapsing entire armies onto the camera at tiny
        // client view distances.
        double safe=Math.max(24.0,mc.options.renderDistance().get()*16.0*0.60);
        return cameraDistance>safe?safe/cameraDistance:1.0;
    }
    /** Render real, server-loaded soldiers even if Minecraft has never
     * network-tracked them to this client. The generic sprite is the required
     * fallback when a captured modded model doesn't exist locally. The fallback
     * selection shares quality and artwork with nearby uniform/virtual LODs. */
    /** Conservative circumscribed view cone, wide enough to include corners of
     * the camera rectangle.  The margin prevents sprites popping at screen edges.
     * No Voxy/depth calls, allocations, or resource lookups are necessary here. */
    private record ViewCone(double fx,double fy,double fz,double halfAngle,double margin){}
    private static ViewCone viewCone(net.minecraft.client.Camera camera,Minecraft mc){
        if(!frontFovOnly)return null;
        var look=camera.getLookVector();
        double width=Math.max(1,mc.getWindow().getWidth());
        double height=Math.max(1,mc.getWindow().getHeight());
        double vertical=Math.toRadians(mc.options.fov().get());
        double horizontal=2*Math.atan(Math.tan(vertical*.5)*width/height);
        double half=Math.atan(Math.hypot(Math.tan(vertical*.5),Math.tan(horizontal*.5)));
        return new ViewCone(look.x(),look.y(),look.z(),half,Math.toRadians(fovMarginDegrees));
    }
    private static boolean visibleAhead(ViewCone cone,double dx,double dy,double dz,double radius){
        if(cone==null)return true;
        double distance2=dx*dx+dy*dy+dz*dz;
        if(distance2<=radius*radius)return true;
        return RegimentLODVisibilityPolicy.insideViewCone(dx,dy,dz,
            cone.fx(),cone.fy(),cone.fz(),cone.halfAngle(),cone.margin(),radius);
    }
    private static final ResourceLocation[] GROUP_ICONS=new ResourceLocation[4];
    static{
        for(int i=0;i<GROUP_ICONS.length;i++)GROUP_ICONS[i]=ResourceLocation.fromNamespaceAndPath(
            BannerClaim.MODID,"textures/gui/lod_formation_"+FALLBACK_KINDS[i]+".png");
    }
    private static ResourceLocation groupIcon(int kind){return GROUP_ICONS[Math.max(0,Math.min(3,kind))];}
    /** Single quad representing a whole company, not a 50-sprite marching grid. */
    private static void drawFormationIcon(RenderLevelStageEvent event,Minecraft mc,
             MultiBufferSource.BufferSource buffers,Vec3 camera,double x,double y,double z,int kind){
        double dx=x-camera.x,dy=y-camera.y,dz=z-camera.z;
        double scale=projectionScale(mc,dx,dy,dz);
        PoseStack pose=event.getPoseStack();pose.pushPose();
        pose.translate(dx*scale,dy*scale,dz*scale);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        VertexConsumer v=buffers.getBuffer(RenderType.entityCutoutNoCull(groupIcon(kind)));
        var m=pose.last().pose();
        // Compact formation silhouette; fixed world dimensions, not scaled by
        // the regiment's soldier count.  Angle size remains consistent.
        float half=(float)(4.5*scale),height=(float)(5.0*scale);
        int light=remoteLight(mc,x,y,z);
        v.addVertex(m,-half,0,0).setColor(255,255,255,255).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
        v.addVertex(m,half,0,0).setColor(255,255,255,255).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
        v.addVertex(m,half,height,0).setColor(255,255,255,255).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
        v.addVertex(m,-half,height,0).setColor(255,255,255,255).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
        pose.popPose();
    }
    private record RemotePosition(DistantSample sample,double x,double y,double z,double distance2){}
    private static void drawDistant(RenderLevelStageEvent event){
        Minecraft mc=Minecraft.getInstance();
        remotePhysical=0;
        if(!enabled||!distantSpritesEnabled||mc.level==null||mc.player==null||DISTANT.isEmpty()
            ||event.getPoseStack()==null)return;
        long now=System.nanoTime();
        if(now-lastDistantPacketNanos>3_000_000_000L){DISTANT.clear();return;}
        Vec3 camera=event.getCamera().getPosition();
        ViewCone cone=viewCone(event.getCamera(),mc);
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        int shown=0;
        Map<String,List<RemotePosition>> farGroups=new LinkedHashMap<>();
        List<RemotePosition> individuals=new java.util.ArrayList<>();
        for(DistantSample sample:DISTANT.values()){
            var point=sample.current;
            float t=sample.progress(now);
            double x=sample.previousX+(point.x()-sample.previousX)*t;
            double y=sample.previousY+(point.y()-sample.previousY)*t;
            double z=sample.previousZ+(point.z()-sample.previousZ)*t;
            double dx=x-camera.x,dy=y-camera.y,dz=z-camera.z;
            double d2=dx*dx+dy*dy+dz*dz;
            if(d2>(double)distantRenderDistance*distantRenderDistance)continue;
            // Conservative early rejection. A 48-block safety radius keeps
            // formation members near the view edge from disappearing; the
            // precise test below still handles final per-sprite culling.
            if(!visibleAhead(cone,dx,dy,dz,48)){culledOffscreen++;continue;}
            // A client-tracked entity inside the normal view range already has
            // its own 3D/LOD path; never draw a second remote copy.
            Entity local=mc.level.getEntity(point.entityId());
            if(local!=null && local.getUUID().equals(point.id()) && d2<192.0*192.0)continue;
            RemotePosition pos=new RemotePosition(sample,x,y,z,d2);
            if(RegimentLODVisibilityPolicy.grouped(farGroupEnabled,point.regimentId(),d2,farGroupDistance))
                farGroups.computeIfAbsent(point.regimentId(),unused->new java.util.ArrayList<>()).add(pos);
            else individuals.add(pos);
        }
        // Render one billboard per *real* regiment; no spatially adjacent
        // regiments are merged together.  The packet includes a stable regiment ID.
        for(List<RemotePosition> group:farGroups.values()){
            if(group.size()==1){individuals.add(group.get(0));continue;}
            double x=0,y=0,z=0;
            int[] types=new int[4];
            for(RemotePosition pos:group){
                x+=pos.x();y+=pos.y();z+=pos.z();
                types[Math.max(0,Math.min(3,pos.sample().current.kind()))]++;
            }
            x/=group.size();y/=group.size();z/=group.size();
            double dx=x-camera.x,dy=y-camera.y,dz=z-camera.z;
            if(!visibleAhead(cone,dx,dy,dz,12)){culledOffscreen++;continue;}
            int kind=0;for(int k=1;k<types.length;k++)if(types[k]>types[kind])kind=k;
            drawFormationIcon(event,mc,buffers,camera,x,y,z,kind);
            shown++;groupedRemote+=group.size()-1;
        }
        for(RemotePosition pos:individuals){
            var point=pos.sample().current;
            double x=pos.x(),y=pos.y(),z=pos.z();
            double dx=x-camera.x,dy=y-camera.y,dz=z-camera.z;
            double d2=pos.distance2();
            if(!visibleAhead(cone,dx,dy,dz,2.5)){culledOffscreen++;continue;}
            int remotePx=distanceQuality(remoteResolution,d2);
            String key=uniformSilhouettes?null:LAST_APPEARANCES.get(point.id());
            ResourceLocation texture=null;
            // Square fallback PNGs have transparent margins; billboard geometry
            // is square too, matching the nearby optional silhouette mode.
            float h=2.1f,half=1.05f;
            if(!uniformSilhouettes){
                double bearing=(Math.toDegrees(Math.atan2(camera.x-x,camera.z-z))-point.yaw()+3600)%360;
                int wanted=RegimentLODTransitionPolicy.slotFor(bearing,captureDirections);
                int elev=elevationFor(camera,x,y,z,2.0);
                RegimentSpriteLibrary.Sprite stored=null;
                if(key!=null){
                    String perspective=elevationKey(key,elev);
                    int chosen=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,RegimentSpriteLibrary.mask(perspective));
                    if(chosen>=0)stored=RegimentSpriteLibrary.forKey(perspective,chosen,remotePx);
                    if(stored==null && elev!=0){
                        int flat=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,RegimentSpriteLibrary.mask(key));
                        if(flat>=0)stored=RegimentSpriteLibrary.forKey(key,flat,remotePx);
                    }
                }
                if(stored==null && !point.unitId().isBlank()){
                    // Shared unit alias also names the elevation view when available.
                    String elevatedAlias=aliasFor(point.unitId(),elev);
                    String aliasKey=RegimentSpriteLibrary.aliasKey(elevatedAlias);
                    int aliasAngle=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,
                        aliasKey.isBlank()?0:RegimentSpriteLibrary.mask(aliasKey));
                    if(aliasAngle>=0)stored=RegimentSpriteLibrary.forAlias(elevatedAlias,aliasAngle,remotePx);
                    if(stored==null && elev!=0){
                        String flatKey=RegimentSpriteLibrary.aliasKey(point.unitId());
                        int flat=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,
                            flatKey.isBlank()?0:RegimentSpriteLibrary.mask(flatKey));
                        if(flat>=0)stored=RegimentSpriteLibrary.forAlias(point.unitId(),flat,remotePx);
                    }
                }
                if(stored!=null){texture=stored.texture();h=stored.height()*1.38f;half=stored.height()*.7f;}
            }
            // A remote entity may never have been inside client entity range.
            // Its absence from LAST_APPEARANCES must never hide its army LOD.
            if(texture==null)texture=fallbackTexture(point.kind(),remotePx);
            double s=projectionScale(mc,dx,dy,dz);
            PoseStack pose=event.getPoseStack();
            pose.pushPose();
            pose.translate(dx*s,dy*s,dz*s);
            pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
            // Use scaled geometry as well as position so sprites maintain their
            // *correct* apparent size when projected inside the far plane.
            float sh=(float)(h*s),sw=(float)(half*s);
            VertexConsumer vertex=buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
            var matrix=pose.last().pose();
            int light=remoteLight(mc,x,y,z);
            vertex.addVertex(matrix,-sw,0,0).setColor(255,255,255,255).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            vertex.addVertex(matrix,sw,0,0).setColor(255,255,255,255).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            vertex.addVertex(matrix,sw,sh,0).setColor(255,255,255,255).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            vertex.addVertex(matrix,-sw,sh,0).setColor(255,255,255,255).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
            pose.popPose();shown++;
        }
        if(shown>0)buffers.endBatch();
        remotePhysical=shown;
        distantSprites=remotePhysical+remoteVirtual;
    }
    private static int remoteLight(Minecraft mc,double x,double y,double z){
        if(!irisShaderLighting || mc.level==null)return 0x00F000F0;
        net.minecraft.core.BlockPos pos=net.minecraft.core.BlockPos.containing(x,y,z);
        // Avoid forcing a chunk read in the distant scene.
        if(!mc.level.hasChunkAt(pos))return 0x00F000F0;
        return net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,pos);
    }
    private static RegimentVirtualLODTransfer.Unit pickUnit(List<RegimentVirtualLODTransfer.Unit> units,int slot,int density){
        int total=0;for(var unit:units)total+=Math.max(0,unit.count());
        if(total<=0)return null;
        int chosen=Math.min(total-1,(int)((slot+.5)*total/Math.max(1,density)));
        for(var unit:units){chosen-=Math.max(0,unit.count());if(chosen<0)return unit;}
        return units.get(units.size()-1);
    }
    private static void drawVirtual(RenderLevelStageEvent event){
        Minecraft mc=Minecraft.getInstance();
        remoteVirtual=0;
        if(!enabled||!virtualRegimentsEnabled||mc.level==null||mc.player==null||VIRTUAL.isEmpty()||event.getPoseStack()==null)return;
        long now=System.nanoTime();
        if(now-lastVirtualPacketNanos>3_000_000_000L){VIRTUAL.clear();return;}
        Vec3 camera=event.getCamera().getPosition();
        ViewCone cone=viewCone(event.getCamera(),mc);
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();
        int drawn=0;
        for(VirtualSample s:VIRTUAL.values()){
            var c=s.current;
            float alpha=Math.min(1f,Math.max(0f,(now-s.received)/1_000_000_000f));
            double x=s.oldX+(c.x()-s.oldX)*alpha,y=s.oldY+(c.y()-s.oldY)*alpha,z=s.oldZ+(c.z()-s.oldZ)*alpha;
            double dx=x-camera.x,dz=z-camera.z,range2=dx*dx+dz*dz;
            if(range2> (double)distantRenderDistance*distantRenderDistance || range2< (double)nearDistance*nearDistance)continue;
            boolean group=farGroupEnabled && c.size()>1 && range2>=(double)farGroupDistance*farGroupDistance;
            if(!visibleAhead(cone,dx,y-camera.y,dz,group?12:Math.max(3.0,Math.sqrt(Math.max(1,c.size()))*2.0))){
                culledOffscreen++;continue;
            }
            int density=virtualDensity==0?Math.min(24,c.size()):virtualDensity==2?1:
                range2>512*512?Math.min(3,c.size()):range2>256*256?Math.min(8,c.size()):Math.min(20,c.size());
            if(group){
                drawFormationIcon(event,mc,buffers,camera,x,y,z,c.kind());
                drawn++;groupedVirtual+=Math.max(0,density-1);
                continue;
            }
            int virtualPx=distanceQuality(virtualResolution,range2);
            int columns=(int)Math.ceil(Math.sqrt(density));
            double a=Math.toRadians(c.yaw());
            for(int i=0;i<density;i++){
                double right=(i%columns-(columns-1)*.5)*1.7;
                double back=(i/columns)*1.7;
                double px=dx+right*Math.cos(a)-back*Math.sin(a);
                double pz=dz-right*Math.sin(a)-back*Math.cos(a);
                double sFactor=projectionScale(mc,px,y-camera.y,pz);
                PoseStack pose=event.getPoseStack();pose.pushPose();
                pose.translate(px*sFactor,(y-camera.y)*sFactor,pz*sFactor);
                pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                RegimentVirtualLODTransfer.Unit unit=pickUnit(c.units(),i,density);
                RegimentSpriteLibrary.Sprite stored=null;
                if(unit!=null&&!uniformSilhouettes){
                    double bearing=(Math.toDegrees(Math.atan2(camera.x-x,camera.z-z))-c.yaw()+3600)%360;
                    int wanted=RegimentLODTransitionPolicy.slotFor(bearing,captureDirections);
                    int elev=elevationFor(camera,x,y,z,2.0);
                    String elevatedAlias=aliasFor(unit.id(),elev);
                    String aliasKey=RegimentSpriteLibrary.aliasKey(elevatedAlias);
                    int mask=aliasKey.isBlank()?0:RegimentSpriteLibrary.mask(aliasKey);
                    int angle=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,mask);
                    if(angle>=0)stored=RegimentSpriteLibrary.forAlias(elevatedAlias,angle,virtualPx);
                    if(stored==null && elev!=0){
                        String flatKey=RegimentSpriteLibrary.aliasKey(unit.id());
                        int flat=RegimentLODTransitionPolicy.capturedAngle(wanted,-1,
                            flatKey.isBlank()?0:RegimentSpriteLibrary.mask(flatKey));
                        if(flat>=0)stored=RegimentSpriteLibrary.forAlias(unit.id(),flat,virtualPx);
                    }
                }
                ResourceLocation sprite=stored==null?fallbackTexture(c.kind(),virtualPx):stored.texture();
                VertexConsumer v=buffers.getBuffer(RenderType.entityCutoutNoCull(sprite));
                var m=pose.last().pose();
                float sh=(float)((stored==null?2.1:stored.height()*1.38)*sFactor);
                float sw=(float)((stored==null?1.05:stored.height()*.7)*sFactor);
                int light=remoteLight(mc,x,y,z);
                v.addVertex(m,-sw,0,0).setColor(255,255,255,255).setUv(0,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
                v.addVertex(m,sw,0,0).setColor(255,255,255,255).setUv(1,1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
                v.addVertex(m,sw,sh,0).setColor(255,255,255,255).setUv(1,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
                v.addVertex(m,-sw,sh,0).setColor(255,255,255,255).setUv(0,0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,0,1);
                pose.popPose();drawn++;
            }
        }
        if(drawn>0)buffers.endBatch();
        remoteVirtual=drawn;
        distantSprites=remotePhysical+remoteVirtual;
    }
    private static int availableMask(Appearance app){
        int mask=0;for(int i=0;i<ANGLES;i++)if(app.texture[i]!=null)mask|=1<<i;
        return mask;
    }
    @SubscribeEvent public static void afterEntities(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        // Never capture models or allocate off-screen textures during Iris's
        // shadow-map pass. Captures must run in the ordinary scene pass.
        if(isIrisShadowPass())return;
        RegimentBenchmarkRunner.frame();
        distantSprites=0;
        remotePhysical=remoteVirtual=0;
        culledOffscreen=groupedRemote=groupedVirtual=0;
        RegimentLODProfiler.begin();
        try{
        if(enabled && virtualRegimentsEnabled){
            try{drawVirtual(event);}catch(RuntimeException problem){virtualRegimentsEnabled=false;BannerClaim.LOGGER.warn("Disabled virtual LOD after error",problem);}
        }
        if(enabled && distantSpritesEnabled){
            try{drawDistant(event);}
            catch(RuntimeException renderProblem){
                distantSpritesEnabled=false;
                BannerClaim.LOGGER.warn("Disabled experimental distant regiment sprites after render failure",renderProblem);
            }
        }
        }finally{
            RegimentLODProfiler.finishRender(remotePhysical,remoteVirtual);
        }
        pumpRegistryCapture();
        // A running explicit sweep cannot be stranded by moving the F8 jobs
        // slider to zero midway through its work. Idle auto capture stays off.
        int permittedJobs=registryCaptureActive?Math.max(1,capturePerFrame):capturePerFrame;
        if(!RegimentCapturePolicy.mayProcess(autoCaptureRoster,manualCaptureSession || registryCaptureActive,permittedJobs,PENDING.size())){
            RegimentLODProfiler.finishCapture(0L,0,PENDING.size());
            return;
        }
        long captureStart=RegimentLODProfiler.beginCapture();
        int count=0;
        while(count<permittedJobs && !PENDING.isEmpty()){
            Job job=PENDING.removeFirst();QUEUED.remove(job.key()+"/"+job.view());
            if(job.entity()==null || job.entity().isRemoved())continue;
            if(!job.registry() && !manualCaptureSession && !MEMBERS.contains(job.entity().getUUID()))continue;
            Appearance app=CACHE.get(job.key());
            if((RegimentSpriteLibrary.mask(job.key())&(1<<job.view()))!=0)continue;
            if(app!=null && app.texture[job.view()]!=null)continue;
            if(UNSUPPORTED.contains(job.key()))continue;
            count++;
            if(!capture(job)){
                failures++;UNSUPPORTED.add(job.key());
                if(job.registry())registryRenderErrors++;
            }else {captures++;if(job.registry())registryCapturedJobs++;}
        }
        evict();
        RegimentLODProfiler.finishCapture(captureStart,count,PENDING.size());
    }
    private static boolean capture(Job job){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.getEntityRenderDispatcher()==null)return false;
        LivingEntity entity=job.entity();
        NativeImage img=null;
        boolean bound=false,projectionSaved=false,modelViewSaved=false;
        int previousFbo=GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        int[] previousViewport=new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT,previousViewport);
        try{
            if(captureTarget==null || targetResolution!=resolution){
                if(captureTarget!=null)captureTarget.destroyBuffers();
                captureTarget=new TextureTarget(resolution,resolution,true,Minecraft.ON_OSX);
                captureTarget.setClearColor(0,0,0,0);
                targetResolution=resolution;
            }
            RenderSystem.backupProjectionMatrix();projectionSaved=true;
            RenderSystem.getModelViewStack().pushMatrix();modelViewSaved=true;
            RenderSystem.getModelViewStack().identity();
            RenderSystem.applyModelViewMatrix();
            captureTarget.clear(Minecraft.ON_OSX);
            captureTarget.bindWrite(true);bound=true;
            float height=Math.max(.6f,entity.getBbHeight());
            // Center the entity above the ground plane in an orthographic
            // snapshot. Angles reuse the mod's real renderer and layers.
            float half=height*.7f;
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-half,half,-height*.12f,height*1.25f,-32,32),VertexSorting.DISTANCE_TO_ORIGIN);
            PoseStack ps=new PoseStack();
            // Tilt the model around its own centre to capture the view from a
            // camera above/below it. Level variants remain backwards compatible.
            if(job.elevation()!=0){
                ps.translate(0,height*.55,0);
                ps.mulPose(Axis.XP.rotationDegrees(job.elevation()==1?27f:-24f));
                ps.translate(0,-height*.55,0);
            }
            ps.mulPose(Axis.YP.rotationDegrees(job.view()*360f/ANGLES));
            MultiBufferSource.BufferSource buffer=mc.renderBuffers().bufferSource();
            capturing=true;
            // Dispatcher uses the original, dynamically loaded renderer for
            // vanilla/other mods, including armor/held items and model layers.
            mc.getEntityRenderDispatcher().render(entity,0,0,0,0,0,ps,buffer,0x00F000F0);
            buffer.endBatch();
            capturing=false;
            img=new NativeImage(resolution,resolution,true);
            GlStateManager._bindTexture(captureTarget.getColorTextureId());
            img.downloadTexture(0,false);
            img.flipY();
            // Fixed 8px sampling rejected every 8x8 capture (one sample only).
            // Scale inspection to capture size and allow sparse 8/16px shapes.
            int nonempty=0;
            int sampleStep=Math.max(1,resolution/32);
            for(int y=0;y<resolution;y+=sampleStep)for(int x=0;x<resolution;x+=sampleStep)
                if((img.getPixelRGBA(x,y)>>>24)!=0)nonempty++;
            if(nonempty<(resolution<=16?1:3))return false;
            // Save the unscaled 128px master *before* transferring ownership of
            // the NativeImage to DynamicTexture. It persists across launches and
            // can be bundled into every future Realmforge JAR.
            RegimentSpriteLibrary.capture(job.key(),job.alias(),job.view(),img,
                entity.getBbWidth(),entity.getBbHeight());
            // Persistent library owns the GPU LRU; don't retain 32 full-size
            // duplicate textures per model in the temporary per-frame cache.
            // The next render loads the just-captured sprite via forKey().
            return true;
        }catch(Throwable error){
            // Fail open: one bad renderer must never make a troop invisible.
            BannerClaim.LOGGER.warn("Unable to capture dynamic LOD for {}",BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()),error);
            return false;
        }finally{
            capturing=false;
            if(img!=null)img.close();
            if(bound){
                captureTarget.unbindWrite();
                // Restore the caller's actual framebuffer (which may belong to
                // Iris or another compositor), not blindly Minecraft's main FBO.
                GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,previousFbo);
                RenderSystem.viewport(previousViewport[0],previousViewport[1],previousViewport[2],previousViewport[3]);
            }
            if(modelViewSaved){RenderSystem.getModelViewStack().popMatrix();RenderSystem.applyModelViewMatrix();}
            if(projectionSaved)RenderSystem.restoreProjectionMatrix();
        }
    }
    private static void evict(){
        Minecraft mc=Minecraft.getInstance();
        while(CACHE.size()>maxAppearances){
            var iterator=CACHE.entrySet().iterator();
            if(!iterator.hasNext())break;
            var entry=iterator.next();
            for(ResourceLocation texture:entry.getValue().texture)if(texture!=null)mc.getTextureManager().release(texture);
            iterator.remove();cacheEvictions++;
        }
    }
    @SubscribeEvent public static void overlay(RenderGuiEvent.Post event){
        if(!enabled){proxies=0;originals=0;return;}
        if(!debug){proxies=0;originals=0;return;}
        Minecraft mc=Minecraft.getInstance();if(mc.options.hideGui || mc.player==null)return;
        var gui=event.getGuiGraphics();
        gui.fill(5,5,Math.min(mc.getWindow().getGuiScaledWidth()-5,420),47,0x990B1823);
        gui.drawString(mc.font,"BannerAI dynamic LOD | F8 settings",10,9,0xC6E7FF);
        gui.drawString(mc.font,"Sprites "+proxies+" Native "+originals+" Saved "+RegimentSpriteLibrary.storedCount()+" Queue "+PENDING.size()+" Captures "+captures+"  "+physicalResolution+"/"+remoteResolution+"/"+virtualResolution+"px",10,21,0xEEEEEE);
        gui.drawString(mc.font,"Angle fallback "+angleFallbacks+"  Switches "+modeTransitions+"  Shadow skips "+shadowSkips+"  Far P:"+remotePhysical+" V:"+remoteVirtual+" packets:"+DISTANT.size(),10,33,0xC3D9E3);
        gui.drawString(mc.font,"FOV culled "+culledOffscreen+" | remote sprites saved "+groupedRemote+" | virtual draws saved "+groupedVirtual,10,45,0xB6E8B6);
        // Frame counters are only for on-screen comparison, not accumulated ticks.
        proxies=0;originals=0;angleFallbacks=0;modeTransitions=0;shadowSkips=0;
    }
}
