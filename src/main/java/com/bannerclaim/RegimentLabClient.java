package com.bannerclaim;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import java.util.Comparator;
import java.util.UUID;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Rebindable double-tap Commander view: middle-click banners to select,
 * right-click to move, R to open orders; hold Browse to navigate the roster.
 * No HYW dependency or free camera.
 */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class RegimentLabClient {
    // Heraldry cloth is now rendered from shape-masked textures. The old
    // red/gold fantasy shield sprite is no longer used by troop banners.
    private static final ResourceLocation TACTICAL_PANEL=ResourceLocation.fromNamespaceAndPath(BannerClaim.MODID,"textures/gui/regiment_tactical_panel.png");
    private static boolean enabled,prevRight,prevMiddle,prevR,prevLeft,prevBrowse;
    private static final RegimentCommanderDoubleTap COMMAND_TAPS=new RegimentCommanderDoubleTap();
    private static final Map<Integer,LinkedHashSet<UUID>> controlGroups=new HashMap<>();
    private static final boolean[] previousNumpad=new boolean[10];
    private static boolean draggingLeft,draggingRight,draggingMiddle;
    private static boolean middleBoxMoved;
    private static int rosterIndex;
    private static float animatedRosterRow=-1;
    private static final int ROSTER_ROWS=8;
    private static BlockPos dragAnchor,dragEnd;
    private static Vec3 dragAnchorPoint,dragSmoothPoint;
    private static boolean dragReverseFacing;
    private static final List<Ghost> dragGhosts=new ArrayList<>();
    // Render-only floats: column counts are integers in the actual issued orders,
    // but the blue footprint is allowed to interpolate as the drag widens.
    private static final Map<UUID,GhostVisual> ghostVisuals=new HashMap<>();
    private static final class GhostVisual {
        double x,y,z,heading,columns,rows;
        GhostVisual(RegimentSyncPayload.Entry p){
            x=p.x();y=p.y();z=p.z();heading=p.heading();columns=p.columns();rows=p.rows();
        }
        void follow(RegimentSyncPayload.Entry p){
            double smoothing=.30;
            x+=(p.x()-x)*smoothing;y+=(p.y()-y)*smoothing;z+=(p.z()-z)*smoothing;
            heading+=wrappedAngle(p.heading()-heading)*smoothing;
            columns+=(p.columns()-columns)*smoothing;
            rows+=(p.rows()-rows)*smoothing;
        }
    }
    private record Ghost(RegimentSyncPayload.Entry member,RegimentSyncPayload.Entry preview,BlockPos target,int columns,double heading){}
    private static double startYaw,startPitch,endYaw,endPitch;
    private static double pressX,pressY,cursorX,cursorY;
    private static BlockPos pendingMove;
    private static boolean pendingQueue,pendingAttackMove;
    private static long lastRightOrderMillis;
    private static BlockPos lastRightOrderPoint;
    private static final Set<UUID> lastRightOrderSelection=new LinkedHashSet<>();
    private static final Map<UUID,BlockPos> patrolStartPoints=new HashMap<>();
    private static double dragHeading;
    private static boolean hasDragHeading;
    private static final Map<UUID,ArrayList<BlockPos>> previewRoutes=new HashMap<>();
    private static final Set<UUID> completedPatrolLoops=new LinkedHashSet<>();
    // Oculus is Iris' NeoForge port. Its world shader can recolor marker
    // materials; the post-world HUD path preserves kingdom's sRGB dyes.
    private static boolean shaderSafeBanners(){
        return net.neoforged.fml.ModList.get().isLoaded("oculus")
            ||net.neoforged.fml.ModList.get().isLoaded("iris");
    }
    private static final Map<UUID,Vec3> groupOffsets=new HashMap<>();
    private static final Set<UUID> lastMoveSelection=new LinkedHashSet<>();
    private static int middleCommandHold,middleBrowseHold;
    private static boolean middleCommandOpened,middleBrowseAll;
    private static UUID selected;
    private static final Set<UUID> selection=new LinkedHashSet<>();
    private static volatile List<RegimentSyncPayload.Entry> companies=List.of();
    private static BlockPos lastDestination;
    public static boolean enabled(){return enabled;}
    static boolean commandTapPending(){
        return COMMAND_TAPS.shortPress(System.currentTimeMillis());
    }
    static UUID selected(){return selected;}
    static RegimentSyncPayload.Entry selectedEntry(){
        for(var e:companies)if(e.id().equals(selected))return e;
        return null;
    }
    public static void receive(RegimentSyncPayload data){
        companies=List.copyOf(data.companies());
        for(var company:companies)if(company.followingDragon()){
            previewRoutes.remove(company.id());
            patrolStartPoints.remove(company.id());
            completedPatrolLoops.remove(company.id());
        }
        trimReachedWaypoints();
        selection.removeIf(id->companies.stream().noneMatch(c->c.id().equals(id)));
        for(var group:controlGroups.values())group.removeIf(id->companies.stream().noneMatch(c->c.id().equals(id)));
        if(selected!=null && !selection.contains(selected))selected=selection.stream().findFirst().orElse(null);
        rosterIndex=Math.min(rosterIndex,Math.max(0,nearbyCommandable().size()-1));
    }
    /** The server sends only regiments the player is allowed to command. The
     * hostile test opponent is excluded from the command roster. */
    static List<RegimentSyncPayload.Entry> nearbyCommandable(){
        return companies.stream().filter(c->!c.name().startsWith("Hostile"))
            .toList();
    }
    static boolean isSelected(UUID id){return selection.contains(id);}
    private static List<RegimentSyncPayload.Entry> orderedRoster(Minecraft mc){
        List<RegimentSyncPayload.Entry> sorted=new ArrayList<>(nearbyCommandable());
        if(mc.player!=null)sorted.sort(Comparator.comparingDouble(c->mc.player.distanceToSqr(c.x(),c.y(),c.z())));
        return sorted;
    }
    private static void selectAllRoster(Minecraft mc){
        List<RegimentSyncPayload.Entry> roster=orderedRoster(mc);
        if(roster.isEmpty())return;
        selection.clear();
        for(var unit:roster)selection.add(unit.id());
        selected=roster.get(Math.floorMod(rosterIndex,roster.size())).id();
        lastDestination=null;
        if(mc.player!=null)mc.player.displayClientMessage(Component.literal(
            selection.size()+" regiments selected"),true);
    }
    private static void toggleRoster(Minecraft mc){
        List<RegimentSyncPayload.Entry> roster=orderedRoster(mc);
        if(roster.isEmpty())return;
        rosterIndex=Math.floorMod(rosterIndex,roster.size());
        UUID id=roster.get(rosterIndex).id();
        if(!selection.add(id))selection.remove(id);
        selected=selection.contains(id)?id:selection.stream().findFirst().orElse(null);
        lastDestination=null;
    }
    @SubscribeEvent public static void rosterWheel(InputEvent.MouseScrollingEvent event){
        Minecraft mc=Minecraft.getInstance();
        if(!enabled || mc.screen!=null || mc.player==null || mc.getWindow()==null)return;
        if(!RegimentCommanderKeys.browseDown(mc.getWindow().getWindow()))return;
        List<RegimentSyncPayload.Entry> roster=orderedRoster(mc);
        if(!roster.isEmpty()){
            int step=event.getScrollDeltaY()>0?-1:1;
            if (event.getScrollDeltaY() != 0) {
                rosterIndex = Math.floorMod(rosterIndex + step, roster.size());
                selectRosterEntry(roster.get(rosterIndex).id(), false);
            }
        }
        event.setCanceled(true); // Don't swap hotbar slots while browsing regiments.
    }
    static void selectRosterEntry(UUID id,boolean append){
        if(companies.stream().noneMatch(c->c.id().equals(id) && !c.name().startsWith("Hostile")))return;
        if(!append)selection.clear();
        selection.add(id);selected=id;lastDestination=null;
    }
    /** Selected physical company names are advisory only; the battalion
     * server validates each name against the player's saved roster. */
    public static List<UUID> selectedIds() {
        return List.copyOf(selection);
    }

    public static void setCommandView(boolean commandViewEnabled) {
        enabled = commandViewEnabled;
    }

    static List<String> selectedBattalionNames(){
        List<String> names=new ArrayList<>();
        for(var company:companies)if(selection.contains(company.id())
            &&!company.isDragon()&&!company.name().startsWith("Hostile")){
            names.add(company.name());
        }
        return names;
    }
    static int selectedRegimentCount(){return selection.size();}
    static boolean hasSelectedDragon(){
        return companies.stream().anyMatch(c->c.isDragon()&&selection.contains(c.id()));
    }
    static void order(String command){
        if(selection.isEmpty())return;
        Minecraft mc=Minecraft.getInstance();
        BlockPos pos=mc.player==null?BlockPos.ZERO:mc.player.blockPosition();
        for(var company:companies){
            if(selection.contains(company.id())&&(!command.startsWith("dragon_")||company.isDragon()))
                PacketDistributor.sendToServer(new RegimentCommandPayload(company.id(),command,pos));
        }
    }
    public static void clear(){
        patrolStartPoints.clear();lastRightOrderSelection.clear();
        lastRightOrderPoint=null;lastRightOrderMillis=0;pendingAttackMove=false;
        ghostVisuals.clear();enabled=false;selected=null;selection.clear();companies=List.of();lastDestination=null;draggingLeft=draggingRight=draggingMiddle=false;dragAnchor=dragEnd=null;dragGhosts.clear();animatedRosterRow=-1;previewRoutes.clear();completedPatrolLoops.clear();RegimentHeraldryTextureCache.clear();SHAPE_CACHE.clear();groupOffsets.clear();lastMoveSelection.clear();controlGroups.clear();COMMAND_TAPS.reset();
        prevRight=prevMiddle=prevR=prevLeft=prevBrowse=false;
        middleBrowseHold=0;middleBrowseAll=false;}
    static RegimentSyncPayload.Entry lookAtBanner(Minecraft mc){
        Vec3 eye=mc.player.getEyePosition(),look=mc.player.getLookAngle();
        RegimentSyncPayload.Entry closest=null;double best=-1.0;
        for(var c:companies){
            Vec3 delta=new Vec3(c.x(),c.bannerAimY(),c.z()).subtract(eye);
            double d=delta.length();if(d<1||d>128)continue;
            double dot=look.dot(delta.scale(1/d));
            // A marker has an angular selection radius, wider at long range.
            double threshold=1.0-Math.min(.12,36.0/(d*d));
            if(dot>Math.max(.88,threshold) && dot>best){closest=c;best=dot;}
        }
        return closest;
    }
    /** A dedicated long-range raycast is essential: mc.hitResult is limited to vanilla reach. */
    private static BlockPos pointedGround(Minecraft mc){
        if(mc.player==null || mc.level==null)return null;
        Vec3 eye=mc.player.getEyePosition();
        Vec3 end=eye.add(mc.player.getLookAngle().scale(192.0));
        BlockHitResult hit=mc.level.clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()!=HitResult.Type.BLOCK)return null;
        // Target the top of the clicked ground rather than the player's feet.
        BlockPos pos=hit.getBlockPos().relative(hit.getDirection());
        return mc.level.hasChunkAt(pos)?pos:null;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        V24SingleSelect.tick();
        UnifiedWheelQuick.tick();
        Minecraft mc=Minecraft.getInstance();if(mc.getWindow()==null)return;
        long window=mc.getWindow().getWindow();
        boolean toggleKey=RegimentCommanderKeys.toggleDown(window);
        boolean right=GLFW.glfwGetMouseButton(window,GLFW.GLFW_MOUSE_BUTTON_RIGHT)==GLFW.GLFW_PRESS;
        boolean middle=GLFW.glfwGetMouseButton(window,GLFW.GLFW_MOUSE_BUTTON_MIDDLE)==GLFW.GLFW_PRESS;
        boolean r=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_R)==GLFW.GLFW_PRESS;
        boolean browseKey=RegimentCommanderKeys.browseDown(window);
        boolean left=GLFW.glfwGetMouseButton(window,GLFW.GLFW_MOUSE_BUTTON_LEFT)==GLFW.GLFW_PRESS;
        boolean ctrl=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_LEFT_CONTROL)==GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_CONTROL)==GLFW.GLFW_PRESS;
        if(draggingRight && (mc.player==null || mc.screen!=null || !mc.isWindowActive())){
            draggingRight=false;dragAnchor=dragEnd=null;dragGhosts.clear();ghostVisuals.clear();mc.mouseHandler.grabMouse();
        }
        if(mc.player!=null && mc.screen==null && mc.isWindowActive()){
            // A quick double-tap toggles Commander; a long hold browses.
            if(COMMAND_TAPS.update(toggleKey,System.currentTimeMillis())){
                enabled=!enabled;selected=null;selection.clear();
                if(!enabled && (draggingLeft||draggingRight)){draggingLeft=draggingRight=false;mc.mouseHandler.grabMouse();}draggingMiddle=false;
                dragGhosts.clear();ghostVisuals.clear();dragAnchor=dragEnd=null;
                mc.player.displayClientMessage(Component.literal("Realmforge Commander: "
                    +(enabled?"ON — hold "+RegimentCommanderKeys.browseName()
                        +" + wheel to browse, middle-click to select, right-drag to deploy"
                        :"OFF — double-tap "+RegimentCommanderKeys.toggleName()+" to enable")),true);
            }
            if(enabled){
                for(int i=0;i<10;i++){
                    boolean down=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_KP_0+i)==GLFW.GLFW_PRESS;
                    if(down&&!previousNumpad[i]){
                        if(ctrl){controlGroups.put(i,new LinkedHashSet<>(selection));
                            mc.player.displayClientMessage(Component.literal("Control group "+i+" saved ("+selection.size()+" regiments)"),true);}
                        else if(controlGroups.containsKey(i)){
                            selection.clear();selection.addAll(controlGroups.get(i));
                            selected=selection.stream().findFirst().orElse(null);
                            mc.player.displayClientMessage(Component.literal("Control group "+i+" selected"),true);
                        }
                    }
                    previousNumpad[i]=down;
                }
                // Ctrl + middle-hold: angular world-selection while the player
                // turns the camera. No fixed mouse-range or released cursor.
                if(middle&&!prevMiddle && browseKey){
                    // A quick click toggles the focused roster entry; holding
                    // selects EVERY commandable regiment in the Tab roster.
                    middleBrowseHold=1;middleBrowseAll=false;
                }else if(middle&&!prevMiddle && ctrl && !draggingRight){
                    draggingMiddle=true;middleBoxMoved=false;
                    startYaw=Math.atan2(mc.player.getLookAngle().x,mc.player.getLookAngle().z);
                    startPitch=Math.asin(-mc.player.getLookAngle().y);
                    endYaw=startYaw;endPitch=startPitch;
                }
                if(middleBrowseHold>0){
                    if(middle&&browseKey&&!middleBrowseAll && ++middleBrowseHold>=9){
                        selectAllRoster(mc);
                        middleBrowseAll=true;
                    }else if(!middle){
                        if(!middleBrowseAll&&browseKey)toggleRoster(mc);
                        middleBrowseHold=0;middleBrowseAll=false;
                    }else if(!browseKey){
                        middleBrowseHold=0;middleBrowseAll=false;
                    }
                }
                if(draggingMiddle && middle && !browseKey){
                    endYaw=Math.atan2(mc.player.getLookAngle().x,mc.player.getLookAngle().z);
                    endPitch=Math.asin(-mc.player.getLookAngle().y);
                    if(Math.abs(wrappedAngle(endYaw-startYaw))>.015 ||Math.abs(endPitch-startPitch)>.015)
                        middleBoxMoved=true;
                }
                if(draggingMiddle && !middle){
                    if(middleBoxMoved)selectViewSweep(mc);
                    else toggleBanner(mc);
                    draggingMiddle=false;
                }else if(middle&&!prevMiddle && !ctrl && !browseKey && !draggingRight){
                    middleCommandHold=0;middleCommandOpened=false;
                }
                if(middle && !ctrl && !browseKey && !draggingRight && !selection.isEmpty() && !middleCommandOpened){
                    if(++middleCommandHold>=9){
                        middleCommandOpened=true;
                        mc.setScreen(new UnifiedWheelScreen());
                    }
                }
                if(!middle && prevMiddle && !ctrl && !browseKey && !draggingMiddle && !middleCommandOpened){
                    var c=lookAtBanner(mc);
                    selection.clear();if(c!=null)selection.add(c.id());
                    selected=c==null?null:c.id();lastDestination=null;
                }
                if(!middle)middleCommandHold=0;
                if(browseKey&&!prevBrowse){
                    List<RegimentSyncPayload.Entry> roster=orderedRoster(mc);
                    int found=-1;
                    for(int i=0;i<roster.size();i++)if(roster.get(i).id().equals(selected)){found=i;break;}
                    if(found>=0)rosterIndex=found;
                    else rosterIndex=Math.min(rosterIndex,Math.max(0,roster.size()-1));
                    animatedRosterRow=-1;
                }
                if(right&&!prevRight && !selection.isEmpty() && !browseKey){
                    BlockPos ground=pointedGround(mc);
                    if(ground!=null){
                        dragAnchor=dragEnd=ground;
                        dragAnchorPoint=new Vec3(ground.getX()+.5,ground.getY(),ground.getZ()+.5);
                        dragSmoothPoint=dragAnchorPoint;
                        pendingQueue=ctrl;
                        long clickedAt=System.currentTimeMillis();
                        pendingAttackMove=!ctrl && lastRightOrderPoint!=null
                            && clickedAt-lastRightOrderMillis<=380
                            && clickedAt>=lastRightOrderMillis
                            && lastRightOrderSelection.equals(selection)
                            && RegimentRouteMath.reached(ground.getX(),ground.getZ(),
                                lastRightOrderPoint.getX(),lastRightOrderPoint.getZ(),8);
                        dragReverseFacing=false;
                        draggingRight=true;
                        beginDrag(mc,window);
                        updateDragPreview(mc,false);
                    }
                }
                if(draggingRight){
                    if(right){
                        updateCursor(window);
                        BlockPos underCursor=cursorGround(mc);
                        if(underCursor!=null)dragEnd=underCursor;
                        dragReverseFacing=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_LEFT_SHIFT)==GLFW.GLFW_PRESS
                            || GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_SHIFT)==GLFW.GLFW_PRESS;
                        // Frame rendering handles smooth cursor projection and geometry.
                    }else{
                        if(dragAnchor!=null){
                            // Commit the actual cursor landing on release, not the
                            // slightly lagging interpolation used for visual polish.
                            updateCursor(window);
                            Vec3 released=cursorGroundPoint(mc);
                            if(released!=null){dragSmoothPoint=released;
                                updateDragPreview(mc,dragReverseFacing);}
                            if(dragGhosts.isEmpty())
                                issueGroupMove(mc,dragAnchor,pendingQueue,pendingAttackMove,null);
                            else for(Ghost ghost:dragGhosts){
                                String action=routeAction(ghost.member(),ghost.target(),
                                    pendingQueue,pendingAttackMove)
                                    +"@"+String.format(java.util.Locale.ROOT,"%.4f",ghost.heading())
                                    +"#"+ghost.columns();
                                // Patrol closure is a standalone intent, never a
                                // frontage/heading change or a fresh move.
                                if(action.startsWith("patrol_close@"))action="patrol_close";
                                PacketDistributor.sendToServer(new RegimentCommandPayload(
                                    ghost.member().id(),action,ghost.target()));
                                updatePreviewRoute(ghost.member(),ghost.target(),
                                    action,pendingQueue);
                            }
                            lastDestination=dragAnchor;
                            lastRightOrderMillis=System.currentTimeMillis();
                            lastRightOrderPoint=dragAnchor;
                            lastRightOrderSelection.clear();
                            lastRightOrderSelection.addAll(selection);
                        }
                        draggingRight=false;dragAnchor=dragEnd=null;dragGhosts.clear();ghostVisuals.clear();
                        mc.mouseHandler.grabMouse();
                    }
                }

            }
        }else COMMAND_TAPS.reset(); // Unfocused/screen input must not form a tap.
        prevRight=right;prevMiddle=middle;prevR=r;prevLeft=left;prevBrowse=browseKey;
    }
    /** Preserve the current world-space X/Z offsets of every selected company.
     * The clicked ground is the group centroid, not each regiment's individual destination.
     * The server still validates ownership, range and loaded destinations for every packet.
     */
    private static void beginDrag(Minecraft mc,long window){
        mc.mouseHandler.releaseMouse();
        double[] x=new double[1],y=new double[1];GLFW.glfwGetCursorPos(window,x,y);
        pressX=x[0];pressY=y[0];cursorX=pressX;cursorY=pressY;
    }
    private static void updateCursor(long window){
        double[] x=new double[1],y=new double[1];GLFW.glfwGetCursorPos(window,x,y);
        cursorX=x[0];cursorY=y[0];
    }
    /** Cast from the released cursor through the real camera, not from the center crosshair. */
    private static BlockPos cursorGround(Minecraft mc){
        if(mc.player==null||mc.level==null)return null;
        double sw=mc.getWindow().getScreenWidth(),sh=mc.getWindow().getScreenHeight();
        if(sw<=0||sh<=0)return null;
        Vec3 forward=mc.player.getLookAngle().normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        if(side.lengthSqr()<.000001){
            // Looking almost straight up/down should still allow a ground drag.
            double yaw=Math.toRadians(mc.player.getYRot());
            side=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        }else side=side.normalize();
        Vec3 up=side.cross(forward).normalize();
        double tan=Math.tan(Math.toRadians(mc.options.fov().get())*.5);
        Vec3 direction=forward.add(side.scale((cursorX/sw*2-1)*tan*sw/sh))
            .add(up.scale((1-cursorY/sh*2)*tan)).normalize();
        Vec3 start=mc.player.getEyePosition();
        BlockHitResult hit=mc.level.clip(new ClipContext(start,start.add(direction.scale(192)),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        if(hit.getType()!=HitResult.Type.BLOCK)return null;
        BlockPos pos=hit.getBlockPos().relative(hit.getDirection());
        return mc.level.hasChunkAt(pos)?pos:null;
    }
    /** Sub-block hit coordinates eliminate the one-block steps in the ghost. */
    private static Vec3 cursorGroundPoint(Minecraft mc){
        if(mc.player==null||mc.level==null)return null;
        double sw=mc.getWindow().getScreenWidth(),sh=mc.getWindow().getScreenHeight();
        if(sw<=0||sh<=0)return null;
        Vec3 forward=mc.player.getLookAngle().normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        if(side.lengthSqr()<.000001){
            double yaw=Math.toRadians(mc.player.getYRot());
            side=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        }else side=side.normalize();
        Vec3 up=side.cross(forward).normalize();
        double tan=Math.tan(Math.toRadians(mc.options.fov().get())*.5);
        Vec3 direction=forward.add(side.scale((cursorX/sw*2-1)*tan*sw/sh))
            .add(up.scale((1-cursorY/sh*2)*tan)).normalize();
        Vec3 start=mc.player.getEyePosition();
        BlockHitResult hit=mc.level.clip(new ClipContext(start,start.add(direction.scale(192)),
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
        return hit.getType()==HitResult.Type.BLOCK?hit.getLocation():null;
    }
    private static void updateDragPreview(Minecraft mc,boolean reverse){
        dragGhosts.clear();
        if(dragAnchorPoint==null||dragSmoothPoint==null ||
            Math.hypot(dragSmoothPoint.x-dragAnchorPoint.x,dragSmoothPoint.z-dragAnchorPoint.z)<2.5)return;
        List<RegimentSyncPayload.Entry> group=orderedRoster(mc).stream().filter(c->selection.contains(c.id())).toList();
        if(group.isEmpty())return;
        List<RegimentDeploymentMath.Unit> units=new ArrayList<>();
        for(var c:group)units.add(new RegimentDeploymentMath.Unit(c.soldiers(),RegimentTypes.Role.valueOf(c.role())));
        var plans=group.size()>1
            ?RegimentDeploymentMath.layoutSpread(units,dragAnchorPoint.x,dragAnchorPoint.z,
                dragSmoothPoint.x,dragSmoothPoint.z,reverse)
            :RegimentDeploymentMath.layout(units,dragAnchorPoint.x,dragAnchorPoint.z,
                dragSmoothPoint.x,dragSmoothPoint.z,reverse);
        for(int i=0;i<plans.size();i++){
            var c=group.get(i);var p=plans.get(i);
            int x=net.minecraft.util.Mth.floor(p.x()),z=net.minecraft.util.Mth.floor(p.z());
            int y=RegimentGroundHeight.near(mc.level,x,z,dragAnchor.getY());
            if(y==Integer.MIN_VALUE)y=dragAnchor.getY();
            BlockPos target=new BlockPos(x,y,z);
            if(!mc.level.hasChunkAt(target))continue;
            // Preview uses exactly the columns, rows and facing sent to the server.
            var fake=new RegimentSyncPayload.Entry(c.id(),c.name(),x+.5,y,z+.5,c.soldiers(),
                c.shared(),p.facing(),p.columns(),p.rows(),c.role(),c.formation(),c.heraldry());
            dragGhosts.add(new Ghost(c,fake,target,p.columns(),p.facing()));
        }
    }
    private static double wrappedAngle(double a){return Math.atan2(Math.sin(a),Math.cos(a));}
    private static void toggleBanner(Minecraft mc){
        var c=lookAtBanner(mc);
        if(c==null)return;
        if(!selection.add(c.id()))selection.remove(c.id());
        selected=selection.stream().findFirst().orElse(null);
    }
    private static void selectViewSweep(Minecraft mc){
        if(mc.player==null)return;
        double yawDiff=wrappedAngle(endYaw-startYaw);
        double loYaw=Math.min(0,yawDiff)-.025,hiYaw=Math.max(0,yawDiff)+.025;
        double loPitch=Math.min(startPitch,endPitch)-.035,hiPitch=Math.max(startPitch,endPitch)+.035;
        Vec3 eye=mc.player.getEyePosition();
        for(var c:companies){
            if(c.name().toLowerCase(java.util.Locale.ROOT).contains("hostile"))continue;
            Vec3 delta=new Vec3(c.x(),c.bannerAimY(),c.z()).subtract(eye);
            if(delta.lengthSqr()>192*192)continue;
            double yaw=Math.atan2(delta.x,delta.z);
            double pitch=Math.asin(-delta.y/delta.length());
            double relative=wrappedAngle(yaw-startYaw);
            if(relative>=loYaw&&relative<=hiYaw && pitch>=loPitch&&pitch<=hiPitch)
                selection.add(c.id());
        }
        selected=selection.stream().findFirst().orElse(null);
    }
    private static void selectRectangle(Minecraft mc,long window,boolean append){
        double left=Math.min(pressX,cursorX),right=Math.max(pressX,cursorX);
        double top=Math.min(pressY,cursorY),bottom=Math.max(pressY,cursorY);
        if(!append)selection.clear();
        Camera camera=mc.gameRenderer.getMainCamera();
        Vec3 eye=camera.getPosition(),forward=mc.player.getLookAngle().normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        if(side.lengthSqr()<.000001){
            // Looking almost straight up/down should still allow a ground drag.
            double yaw=Math.toRadians(mc.player.getYRot());
            side=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        }else side=side.normalize();
        Vec3 up=side.cross(forward).normalize();
        double fov=Math.toRadians(mc.options.fov().get());
        double scale=windowHeight(mc)/Math.max(.01,2*Math.tan(fov/2));
        for(var c:companies){
            if(c.name().startsWith("Hostile"))continue;
            Vec3 delta=new Vec3(c.x(),c.bannerAimY(),c.z()).subtract(eye);
            double depth=delta.dot(forward);if(depth<=.1||depth>192)continue;
            double x=mc.getWindow().getWidth()*.5+delta.dot(side)*scale/depth;
            double y=mc.getWindow().getHeight()*.5-delta.dot(up)*scale/depth;
            if(x>=left&&x<=right&&y>=top&&y<=bottom)selection.add(c.id());
        }
        selected=selection.stream().findFirst().orElse(null);
    }
    private static double windowHeight(Minecraft mc){return mc.getWindow().getHeight();}
    private static String routeAction(RegimentSyncPayload.Entry unit,BlockPos destination,
                                     boolean queue,boolean attackMove){
        if(queue){
            BlockPos origin=patrolStartPoints.get(unit.id());
            if(origin!=null && RegimentRouteMath.isLoopClosure(origin.getX(),origin.getZ(),
                destination.getX(),destination.getZ(),
                previewRoutes.getOrDefault(unit.id(),new ArrayList<>()).size()+1))
                return "patrol_close";
            return "queue";
        }
        return attackMove?"attack_move":"move";
    }
    private static void updatePreviewRoute(RegimentSyncPayload.Entry unit,BlockPos target,
                                            String action,boolean queue){
        ArrayList<BlockPos> route=previewRoutes.computeIfAbsent(unit.id(),id->new ArrayList<>());
        if(action.startsWith("patrol_close")){
            completedPatrolLoops.add(unit.id());
            return;
        }
        if(!queue){
            route.clear();
            completedPatrolLoops.remove(unit.id());
            patrolStartPoints.put(unit.id(),new BlockPos((int)unit.x(),(int)unit.y(),(int)unit.z()));
        }
        if(route.size()<RegimentRouteMath.MAX_WAYPOINTS)route.add(target);
    }
    private static void issueGroupMove(Minecraft mc,BlockPos destination,
                                       boolean queue,boolean attackMove,Double facing){
        List<RegimentSyncPayload.Entry> group=new ArrayList<>();
        for(var c:companies)if(selection.contains(c.id()))group.add(c);
        if(group.isEmpty())return;
        if(!queue || !lastMoveSelection.equals(selection)){
            groupOffsets.clear();lastMoveSelection.clear();lastMoveSelection.addAll(selection);
            double cx=0,cz=0;
            for(var c:group){cx+=c.x();cz+=c.z();}
            cx/=group.size();cz/=group.size();
            for(var c:group)groupOffsets.put(c.id(),new Vec3(c.x()-cx,0,c.z()-cz));
        }
        for(var c:group){
            Vec3 offset=groupOffsets.getOrDefault(c.id(),Vec3.ZERO);
            int dx=(int)Math.round(destination.getX()+offset.x);
            int dz=(int)Math.round(destination.getZ()+offset.z);
            BlockPos target=new BlockPos(dx,destination.getY(),dz);
            String intent=routeAction(c,target,queue,attackMove);
            String command=intent+(facing==null || intent.equals("patrol_close")?""
                :"@"+String.format(java.util.Locale.ROOT,"%.4f",facing));
            PacketDistributor.sendToServer(new RegimentCommandPayload(c.id(),command,target));
            updatePreviewRoute(c,target,intent,queue);
        }
    }
    /** Prevent the same click from picking a block or using an item in Minecraft. */
    @SubscribeEvent public static void suppressVanillaClicks(InputEvent.MouseButton.Pre e){
        Minecraft mc=Minecraft.getInstance();
        if(enabled && mc.player!=null && mc.screen==null &&
            (e.getButton()==GLFW.GLFW_MOUSE_BUTTON_MIDDLE || e.getButton()==GLFW.GLFW_MOUSE_BUTTON_RIGHT ))e.setCanceled(true);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
        Minecraft mc=Minecraft.getInstance();if(!enabled || mc.player==null || mc.options.hideGui || mc.screen!=null)return;
        if(shaderSafeBanners())renderShaderSafeHeraldry(e.getGuiGraphics(),mc);
        var g=e.getGuiGraphics();
        // Scale only the fixed commander panels, not the in-world order
        // preview, selection rectangle or shader-safe banner projections.
        g.pose().pushPose();
        g.pose().scale(.5f,.5f,1.0f);
        int x=24,y=24;
        var c=selectedEntry();
        // Compact commander HUD: explicit widths keep every label inside its panel.
        final int panelWidth=253,panelHeight=81;
        g.fill(x,y,x+panelWidth,y+panelHeight,0xE8172929);
        g.renderOutline(x,y,panelWidth,panelHeight,0xFFDAB46B);
        g.fill(x+5,y+22,x+panelWidth-5,y+23,0xFF715D39);
        g.drawString(mc.font,"REALMFORGE | COMMANDER",x+8,y+8,0xFFEAC988,false);
        if(c==null){
            g.drawString(mc.font,"Middle-click a banner to select",x+8,y+31,0xFFE9E1D0,false);
        }else{
            String full=c.name();
            String status=full.contains("Routed")?"ROUTED":full.contains("Withdrawing")?"WITHDRAWING":full.contains("Engaged")?"ENGAGED":full.contains("Regrouping")?"REGROUPING":full.contains("Reforming")?"REFORMING":"READY";
            String label=selection.size()>1?selection.size()+" REGIMENTS":
                (full.contains("Hostile")?"Hostile":"Friendly")+" Regiment  |  "+c.soldiers();
            g.drawString(mc.font,mc.font.plainSubstrByWidth(label,panelWidth-16),x+8,y+29,0xFFEEE2C6,false);
            String kind=c.formation().replace('_',' ').toUpperCase(java.util.Locale.ROOT);
            g.drawString(mc.font,mc.font.plainSubstrByWidth(""+status+"  |  "+kind,panelWidth-16),
                x+8,y+43,status.equals("ROUTED")?0xFFFF9385:0xFFEAC988,false);
        }
        String browseHelp="Hold "+RegimentCommanderKeys.browseName()
            +" Browse | RMB Move | RMB x2 Attack";
        g.drawString(mc.font,mc.font.plainSubstrByWidth(browseHelp,panelWidth-16),
            x+8,y+65,0xFFE9E1D0,false);
        // The top-right cards ARE the roster. Holding Browse expands it in place;
        // scrolling only changes the highlighted entry, never the hotbar.
        if(mc.getWindow().getGuiScaledWidth()>=440){
            boolean browsing=RegimentCommanderKeys.browseDown(mc.getWindow().getWindow());
            List<RegimentSyncPayload.Entry> roster=orderedRoster(mc);
            int count=browsing?Math.min(ROSTER_ROWS,roster.size()):Math.min(5,roster.size());
            int first=browsing?Math.max(0,Math.min(rosterIndex-ROSTER_ROWS/2,roster.size()-count)):0;
            int xx=mc.getWindow().getGuiScaledWidth()*2-211,yy=24;
            // Stable roster position whether Tab is held or released.
            int rowY=yy;
            for(int i=0;i<count;i++){
                var unit=roster.get(first+i);
                int cy=rowY+i*34;
                boolean chosen=selection.contains(unit.id());
                g.fill(xx,cy,xx+187,cy+30,chosen?0xE235493B:0xD2182925);
                g.renderOutline(xx,cy,187,30,chosen?0xFFBD9B50:0xFF736955);
                String label=mc.font.plainSubstrByWidth(unit.name(),163);
                g.drawString(mc.font,label,xx+7,cy+5,0xFFEDE1C8,false);
                int distance=(int)Math.sqrt(mc.player.distanceToSqr(unit.x(),unit.y(),unit.z()));
                g.drawString(mc.font,unit.soldiers()+" soldiers  |  "+distance+"m"+(chosen?"  ✓":""),xx+7,cy+17,
                    chosen?0xFFEAC988:0xFFBDB09C,false);
            }
            if(browsing && count>0){
                int target=rowY+(rosterIndex-first)*34;
                if(animatedRosterRow<0)animatedRosterRow=target;
                animatedRosterRow+=(target-animatedRosterRow)*.32f;
                g.renderOutline(xx-2,Math.round(animatedRosterRow)-2,191,34,0xFFF3D07B);
                g.drawString(mc.font,(rosterIndex+1)+"/"+roster.size()+
                    "  Wheel: browse | MMB: toggle | Hold: all",
                    xx+3,rowY+count*34+3,0xFFEAC988,false);
            }else{
                animatedRosterRow=-1;
                if(!roster.isEmpty())g.drawString(mc.font,
                    "Hold "+RegimentCommanderKeys.browseName()+" to browse | MMB: toggle/hold all",
                    xx+3,rowY+count*34+2,0xFFEAC988,false);
            }
        }
        g.pose().popPose();
        if(draggingRight && dragAnchor!=null){
            g.drawString(mc.font,dragGhosts.isEmpty()?"Release: Move | Drag: Draw battle line":
                "SPREAD "+dragGhosts.size()+" regiments | Drag farther: wider spacing | Shift: Reverse",
                mc.getWindow().getGuiScaledWidth()/2-110,mc.getWindow().getGuiScaledHeight()-42,0xFFBDEBF0,false);
        }
        if(draggingMiddle){
            // Angular selection rectangle: center crosshair is the current look
            // direction, opposite corner is where the sweep began. Unlike a
            // cursor-bound box, turning the player's head expands its extent.
            double sf=mc.getWindow().getGuiScale();
            double pixelsPerRad=mc.getWindow().getHeight()/(2.0*Math.tan(Math.toRadians(mc.options.fov().get())*.5));
            double dx=-wrappedAngle(endYaw-startYaw)*pixelsPerRad/sf;
            double dy=(endPitch-startPitch)*pixelsPerRad/sf;
            int cx=mc.getWindow().getGuiScaledWidth()/2,cy=mc.getWindow().getGuiScaledHeight()/2;
            g.renderOutline((int)Math.min(cx,cx+dx),(int)Math.min(cy,cy+dy),
                Math.max(1,(int)Math.abs(dx)),Math.max(1,(int)Math.abs(dy)),0xFFEAC988);
        }
        if(draggingLeft){
            double sf=mc.getWindow().getGuiScale();
            int ax=(int)(pressX/sf),ay=(int)(pressY/sf),bx=(int)(cursorX/sf),by=(int)(cursorY/sf);
            g.renderOutline(Math.min(ax,bx),Math.min(ay,by),Math.abs(ax-bx),Math.abs(ay-by),0xFFEAC988);
        }
    }
    @SubscribeEvent public static void world(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || !enabled)return;
        Minecraft mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.options.hideGui)return;
        // Update the dragged ghost at rendering frequency rather than the 20 Hz
        // client tick. Actual issued orders use the last preview seen by the player.
        if(draggingRight && dragAnchorPoint!=null){
            long window=mc.getWindow().getWindow();
            updateCursor(window);
            dragReverseFacing=GLFW.glfwGetKey(window,GLFW.GLFW_KEY_LEFT_SHIFT)==GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window,GLFW.GLFW_KEY_RIGHT_SHIFT)==GLFW.GLFW_PRESS;
            Vec3 cursor=cursorGroundPoint(mc);
            if(cursor!=null){
                dragSmoothPoint=dragSmoothPoint==null?cursor:dragSmoothPoint.lerp(cursor,.29);
                updateDragPreview(mc,dragReverseFacing);
            }
        }
        Camera cam=mc.gameRenderer.getMainCamera();Vec3 eye=cam.getPosition();
        boolean renderWorldBanners=!shaderSafeBanners();
        MultiBufferSource.BufferSource buffers=mc.renderBuffers().bufferSource();PoseStack pose=e.getPoseStack();
        for(var c:companies){
            Vec3 at=new Vec3(c.x(),c.bannerY(),c.z());
            if(at.distanceToSqr(eye)>128*128)continue;
            pose.pushPose();pose.translate(at.x-eye.x,at.y-eye.y,at.z-eye.z);
            pose.mulPose(cam.rotation());
            pose.scale(.045f,-.045f,.045f);
            boolean chosen=selection.contains(c.id());
            if(renderWorldBanners)bannerSprite(pose,buffers,c,chosen);
            pose.popPose();
            if(chosen){
                // World-space oriented perimeter: front edge and corners follow formation heading.
                PoseStack lines=e.getPoseStack();
                lines.pushPose();lines.translate(c.x()-eye.x,c.y()-eye.y,c.z()-eye.z);
                VertexConsumer vertices=buffers.getBuffer(RenderType.lines());
                drawPerimeter(lines,vertices,c);
                lines.popPose();
                if(previewRoutes.containsKey(c.id()) && !previewRoutes.get(c.id()).isEmpty()){
                    PoseStack route=e.getPoseStack();route.pushPose();
                    route.translate(-eye.x,-eye.y,-eye.z);
                    VertexConsumer routeOut=buffers.getBuffer(RenderType.lines());
                    // Connect from the *selection perimeter*, in the direction
                    // of the first waypoint, not from the banner in the middle.
                    BlockPos first=previewRoutes.get(c.id()).get(0);
                    BlockPos patrolStart = patrolStartPoints.get(c.id());
                    if (patrolStart != null) V254PatrolMarker.draw(patrolStart, route, routeOut);
                    Vec3 edge=routeEdge(c,first.getX()+.5,first.getZ()+.5);
                    float toX=(float)edge.x,toY=(float)edge.y,toZ=(float)edge.z;
                    for(BlockPos dest:previewRoutes.get(c.id())){
                        float nextX=dest.getX()+0.5f,nextY=dest.getY()+0.18f,nextZ=dest.getZ()+0.5f;
                        line(route,routeOut,toX,toY,toZ,nextX,nextY,nextZ);
                        toX=nextX;toY=nextY;toZ=nextZ;
                        if(RegimentVisualRoutePolicy.showMoveMarker(
                            completedPatrolLoops.contains(c.id()),true))
                            drawDestinationCross(route,routeOut,toX,toY,toZ);
                    }
                    if(completedPatrolLoops.contains(c.id())){
                        BlockPos start=patrolStartPoints.get(c.id());
                        if(start!=null)
                            line(route,routeOut,toX,toY,toZ,start.getX()+.5f,
                                start.getY()+.18f,start.getZ()+.5f);
                    }
                    route.popPose();
                }

            }
        }
        if(draggingRight && !dragGhosts.isEmpty()){
            // Smooth poses and dimensions every rendered frame. Orders still use
            // integer columns and the unsmoothed ground-validated destinations.
            VertexConsumer ghostLines=buffers.getBuffer(RenderType.lines());
            for(Ghost ghost:dragGhosts){
                var target=ghost.preview();
                GhostVisual v=ghostVisuals.computeIfAbsent(ghost.member().id(),id->new GhostVisual(target));
                v.follow(target);
                var p=new RegimentSyncPayload.Entry(target.id(),target.name(),v.x,v.y,v.z,
                    target.soldiers(),target.shared(),v.heading,target.columns(),target.rows(),
                    target.role(),target.formation(),target.heraldry());
                pose.pushPose();pose.translate(p.x()-eye.x,p.y()-eye.y,p.z()-eye.z);
                drawGhostPerimeter(pose,ghostLines,p,v.columns,v.rows);
                double fx=Math.sin(v.heading),fz=Math.cos(v.heading);
                float hy=terrainLineY(mc.level,p,0,0,0);
                float tipX=(float)(fx*4),tipZ=(float)(fz*4);
                ghostLine(pose,ghostLines,0,hy,0,tipX,hy,tipZ);
                float ax=(float)(tipX-fx*1.2),az=(float)(tipZ-fz*1.2);
                ghostLine(pose,ghostLines,tipX,hy,tipZ,ax+(float)(Math.cos(v.heading)*.7),hy,
                    az-(float)(Math.sin(v.heading)*.7));
                ghostLine(pose,ghostLines,tipX,hy,tipZ,ax-(float)(Math.cos(v.heading)*.7),hy,
                    az+(float)(Math.sin(v.heading)*.7));
                pose.popPose();
            }
        }
        buffers.endBatch();
    }
    private static void drawDestinationCross(PoseStack pose,VertexConsumer out,
                                            float x,float y,float z){
        float r=1.35f;
        line(pose,out,x-r,y,z,x+r,y,z);
        line(pose,out,x,y,z-r,x,y,z+r);
        line(pose,out,x-r,y,z-r,x+r,y,z-r);
        line(pose,out,x+r,y,z-r,x+r,y,z+r);
        line(pose,out,x+r,y,z+r,x-r,y,z+r);
        line(pose,out,x-r,y,z+r,x-r,y,z-r);
    }

    /** Drop reached waypoints from the client preview without erasing patrol
     * loops. Server remains sole movement authority. A completed MOVE yields
     * no old line and no stale movement icon on the next client tick. */
    private static void trimReachedWaypoints(){
        for(var company:companies){
            ArrayList<BlockPos> route=previewRoutes.get(company.id());
            if(route==null||route.isEmpty()
                ||completedPatrolLoops.contains(company.id()))continue;
            while(!route.isEmpty()){
                BlockPos next=route.get(0);
                if(!RegimentVisualRoutePolicy.reached(company.x(),company.z(),
                        next.getX(),next.getZ(),RegimentRouteMath.WAYPOINT_RADIUS))break;
                route.remove(0);
            }
            if(route.isEmpty()){
                previewRoutes.remove(company.id());
                patrolStartPoints.remove(company.id());
            }
        }
    }
    private static double[][] perimeterPoints(RegimentSyncPayload.Entry entry,int columns,int rows){
        var b=RegimentFormationGeometry.bounds(entry.formation(),Math.max(1,columns),
            Math.max(1,rows),Math.max(1,entry.soldiers()));
        double l=b.minAcross()-1.0,r=b.maxAcross()+1.0,f=b.minDepth()-1.0,d=b.maxDepth()+1.0;
        if("wedge".equals(entry.formation()))return new double[][]{{0,f},{r,d},{l,d}};
        if("schiltron".equals(entry.formation())||"circle".equals(entry.formation())){
            double[][] circle=new double[16][2];
            double cx=(l+r)*.5,cz=(f+d)*.5;
            for(int i=0;i<16;i++){
                double angle=i*2*Math.PI/16;
                circle[i][0]=cx+Math.cos(angle)*(r-l)*.5;
                circle[i][1]=cz+Math.sin(angle)*(d-f)*.5;
            }
            return circle;
        }
        return new double[][]{{l,f},{r,f},{r,d},{l,d}};
    }
    private static void drawGhostPerimeter(PoseStack pose,VertexConsumer out,RegimentSyncPayload.Entry p,double renderColumns,double renderRows){
        double cos=Math.cos(p.heading()),sin=Math.sin(p.heading());
        double[][] offsets=perimeterPoints(p,Math.max(1,(int)Math.round(renderColumns)),Math.max(1,(int)Math.round(renderRows)));
        float[][] corner=new float[offsets.length][2];
        for(int i=0;i<corner.length;i++){
            double a=offsets[i][0],d=offsets[i][1];
            corner[i][0]=(float)(a*cos-d*sin);
            corner[i][1]=(float)(-a*sin-d*cos);
        }
        for(int i=0;i<corner.length;i++){
            float[] a=corner[i],b=corner[(i+1)%corner.length];
            // Preview tessellation is bounded regardless of regiment width.
            int steps=Math.max(1,Math.min(8,(int)Math.ceil(Math.hypot(b[0]-a[0],b[1]-a[1])/3.0)));
            float x=a[0],z=a[1],y=terrainLineY(Minecraft.getInstance().level,p,x,z,0);
            for(int j=1;j<=steps;j++){
                float t=(float)j/steps;
                float nx=a[0]+(b[0]-a[0])*t,nz=a[1]+(b[1]-a[1])*t;
                float ny=terrainLineY(Minecraft.getInstance().level,p,nx,nz,y);
                ghostLine(pose,out,x,y,z,nx,ny,nz);
                x=nx;z=nz;y=ny;
            }
        }
    }
    private static void ghostLine(PoseStack pose,VertexConsumer out,float ax,float ay,float az,float bx,float by,float bz){
        var mat=pose.last();
        float dx=bx-ax,dy=by-ay,dz=bz-az;
        float inv=(float)(1.0/Math.max(.0001,Math.sqrt(dx*dx+dy*dy+dz*dz)));
        out.addVertex(mat.pose(),ax,ay,az).setColor(112,230,245,255).setNormal(mat,dx*inv,dy*inv,dz*inv);
        out.addVertex(mat.pose(),bx,by,bz).setColor(112,230,245,255).setNormal(mat,dx*inv,dy*inv,dz*inv);
    }
    // 64x96 studio source is 2:3. Both renderers must use identical proportions.
    // Shift the cloth upward to keep the decorative top clear of the rod.
    private static final float STANDARD_HALF_WIDTH=18.5f;
    private static final float STANDARD_HEIGHT=55.5f;
    private static final float SELECTED_HALF_WIDTH=20f;
    private static final float SELECTED_HEIGHT=60f;
    private static final float BANNER_LIFT=4f;
    private static final float BANNER_WORLD_SCALE=.045f;
    private static final ResourceLocation HERALDRY_GLOW=
        ResourceLocation.fromNamespaceAndPath(
            BannerClaim.MODID,"textures/gui/heraldry_glow.png");

    private static final ResourceLocation SELECT_LEFT=ResourceLocation.fromNamespaceAndPath(
        BannerClaim.MODID,"textures/gui/heraldry_select_left.png");
    private static final ResourceLocation SELECT_RIGHT=ResourceLocation.fromNamespaceAndPath(
        BannerClaim.MODID,"textures/gui/heraldry_select_right.png");
    private static final double[] SELECTION_LEVELS={.30,.62,.84};
    private static final Map<String,String> SHAPE_CACHE=new HashMap<>();
    private static final Map<String,float[][]> EDGE_CACHE=new HashMap<>();
    private static float[][] markerEdges(boolean studio,String shape){
        return EDGE_CACHE.computeIfAbsent((studio?"studio/":"legacy/")+shape,key->{
            float[][] edges=new float[SELECTION_LEVELS.length][];
            for(int i=0;i<edges.length;i++)
                edges[i]=RegimentBannerGeometry.edgeUv(studio,shape,SELECTION_LEVELS[i]);
            return edges;
        });
    }
    private static String bannerShape(String heraldry){
        if(!HeraldryStudioRecipe.isStudioId(heraldry))return "pointed";
        String cached=SHAPE_CACHE.get(heraldry);
        if(cached!=null)return cached;
        var recipe=HeraldryStudioRecipe.decode(heraldry);
        String shape=recipe==null?"pointed":recipe.shape();
        if(SHAPE_CACHE.size()>96)SHAPE_CACHE.clear();
        SHAPE_CACHE.put(heraldry,shape);
        return shape;
    }
    /** One premultiplied/tinted heraldry texture, with a separate contour
     * glow for selection. No stacked transparent field/symbol/trim polygons;
     * each banner submits exactly one cloth quad to the world renderer. */
    private static void bannerSprite(PoseStack pose,MultiBufferSource.BufferSource buffers,
                                     RegimentSyncPayload.Entry company,boolean selected){
        if(HeraldryStudioRecipe.isStudioId(company.heraldry())){
            studioBannerSprite(pose,buffers,company,selected);
            return;
        }
        var matrix=pose.last().pose();
        int light=15728880;
        int overlay=net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        float w=selected?SELECTED_HALF_WIDTH:STANDARD_HALF_WIDTH;
        float h=selected?SELECTED_HEIGHT:STANDARD_HEIGHT;
        if(selected)
            emitHeraldryQuad(buffers.getBuffer(RenderType.entityTranslucent(HERALDRY_GLOW)),
                matrix,-w-7,-h-BANNER_LIFT-8,w+7,8-BANNER_LIFT,-.035f,0xB27DDFFF,light,overlay);
        ResourceLocation texture=RegimentHeraldryTextureCache.banner(
            Minecraft.getInstance(),company.heraldry(),company.role());
        emitHeraldryQuad(buffers.getBuffer(RenderType.entityTranslucent(texture)),
            matrix,-w,-h-BANNER_LIFT,w,-BANNER_LIFT,0,0xFFFFFFFF,light,overlay);
    }
    private static void studioBannerSprite(PoseStack pose,MultiBufferSource.BufferSource buffers,
                                     RegimentSyncPayload.Entry company,boolean selected){
        var matrix=pose.last().pose();
        int light=15728880;
        int overlay=net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        float w=RegimentBannerGeometry.halfWidth(true);
        float h=RegimentBannerGeometry.HEIGHT;
        Minecraft mc=Minecraft.getInstance();
        double distanceSquared=mc.gameRenderer.getMainCamera().getPosition()
            .distanceToSqr(company.x(),company.y(),company.z());
        int lod=distanceSquared>90*90?64:distanceSquared>35*35?128:256;
        ResourceLocation texture=RegimentHeraldryTextureCache.banner(mc,company.heraldry(),company.role(),lod);
        emitHeraldryQuad(buffers.getBuffer(RenderType.entityTranslucent(texture)),
            matrix,-w,-h-RegimentBannerGeometry.LIFT,w,-RegimentBannerGeometry.LIFT,
            0,0xFFFFFFFF,light,overlay);
        if(!selected)return;
        String shape=bannerShape(company.heraldry());
        for(float[] edge:markerEdges(true,shape)){
            if(edge==null)continue;
            for(int side=0;side<2;side++){
                float cx=-w+2*w*edge[side]+(side==0?-1.65f:1.65f);
                float cy=-h-RegimentBannerGeometry.LIFT+h*edge[2];
                ResourceLocation marker=side==0?SELECT_LEFT:SELECT_RIGHT;
                emitHeraldryQuad(buffers.getBuffer(RenderType.entityTranslucent(marker)),
                    matrix,cx-3.2f,cy-3.7f,cx+3.2f,cy+3.7f,-.03f,
                    0xF7FFFFFF,light,overlay);
            }
        }
    }
    private static void emitHeraldryQuad(VertexConsumer out,org.joml.Matrix4f matrix,
                                         float x1,float y1,float x2,float y2,float z,
                                         int argb,int light,int overlay){
        int a=(argb>>>24)&255,r=(argb>>>16)&255,g=(argb>>>8)&255,b=argb&255;
        // The world banner transforms Y by -0.045. Local -h is its WORLD
        // TOP, so the PNG's v=0 MUST be at local -h. The previous UVs were
        // flipped, turning the heraldry upside down.
        out.addVertex(matrix,x1,y1,z).setColor(r,g,b,a).setUv(0,0)
            .setOverlay(overlay).setLight(light).setNormal(0,0,1);
        out.addVertex(matrix,x2,y1,z).setColor(r,g,b,a).setUv(1,0)
            .setOverlay(overlay).setLight(light).setNormal(0,0,1);
        out.addVertex(matrix,x2,y2,z).setColor(r,g,b,a).setUv(1,1)
            .setOverlay(overlay).setLight(light).setNormal(0,0,1);
        out.addVertex(matrix,x1,y2,z).setColor(r,g,b,a).setUv(0,1)
            .setOverlay(overlay).setLight(light).setNormal(0,0,1);
    }
    /** World-anchored screen projection, drawn in the HUD pass AFTER Iris'
     * world framebuffer has been composited. This avoids shader-pack vertex
     * recoloring. Raycast rejects banners obscured by solid terrain instead
     * of showing units through walls or trees. */
    private static void renderShaderSafeHeraldry(
            net.minecraft.client.gui.GuiGraphics graphics,Minecraft mc){
        if(mc.level==null || mc.player==null)return;
        Camera camera=mc.gameRenderer.getMainCamera();
        Vec3 eye=camera.getPosition();
        Vec3 forward=mc.player.getLookAngle().normalize();
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        if(side.lengthSqr()<.000001){
            double yaw=Math.toRadians(mc.player.getYRot());
            side=new Vec3(-Math.cos(yaw),0,-Math.sin(yaw));
        }else side=side.normalize();
        Vec3 up=side.cross(forward).normalize();
        double projection=mc.getWindow().getGuiScaledHeight()
            /Math.max(.01,2*Math.tan(Math.toRadians(mc.options.fov().get())/2));
        int gw=mc.getWindow().getGuiScaledWidth();
        int gh=mc.getWindow().getGuiScaledHeight();
        for(var company:companies){
            Vec3 at=new Vec3(company.x(),
                company.bannerY()+BANNER_LIFT*BANNER_WORLD_SCALE,company.z());
            Vec3 delta=at.subtract(eye);
            double depth=delta.dot(forward);
            if(depth<.3||delta.lengthSqr()>128.0*128||depth>128)continue;
            int screenX=(int)Math.round(gw*.5+delta.dot(side)*projection/depth);
            int screenY=(int)Math.round(gh*.5-delta.dot(up)*projection/depth);
            boolean chosen=selection.contains(company.id());
            boolean studio=HeraldryStudioRecipe.isStudioId(company.heraldry());
            float halfWidth=studio?RegimentBannerGeometry.halfWidth(true):chosen?SELECTED_HALF_WIDTH:STANDARD_HALF_WIDTH;
            float bannerHeight=studio?RegimentBannerGeometry.HEIGHT:chosen?SELECTED_HEIGHT:STANDARD_HEIGHT;
            double worldWidth=halfWidth*2*BANNER_WORLD_SCALE;
            double worldHeight=bannerHeight*BANNER_WORLD_SCALE;
            int width=Math.max(2,(int)Math.round(worldWidth*projection/depth));
            int height=Math.max(3,(int)Math.round(worldHeight*projection/depth));
            if(screenX+width/2<0 ||screenX-width/2>gw
                ||screenY<0 ||screenY-height>gh)continue;
            // A raycast is only necessary for a banner actually projected
            // onto the player's screen. Offscreen units cost no world probe.
            var hit=mc.level.clip(new ClipContext(
                eye,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            if(hit.getType()==HitResult.Type.BLOCK
                &&hit.getLocation().distanceToSqr(eye)+.5<at.distanceToSqr(eye))
                continue;
            // The world banner anchor is its LOWER edge; do not center a
            // HUD replacement around it or the shader fallback drifts down.
            int left=screenX-width/2,top=screenY-height;
            if(studio){
                int lod=width<24?64:width<62?128:256;
                ResourceLocation banner=RegimentHeraldryTextureCache.banner(mc,company.heraldry(),company.role(),lod);
                int texW=lod*HeraldryStudioTextureCache.TEX_W/HeraldryStudioRecipe.CANVAS_WIDTH;
                int texH=lod*HeraldryStudioTextureCache.TEX_H/HeraldryStudioRecipe.CANVAS_WIDTH;
                graphics.blit(banner,left,top,width,height,0,0,texW,texH,texW,texH);
                if(chosen){
                    String shape=bannerShape(company.heraldry());
                    for(float[] edge:markerEdges(true,shape)){
                        if(edge==null)continue;
                        int size=Math.max(4,Math.min(13,(int)Math.round(width*.12)));
                        for(int edgeSide=0;edgeSide<2;edgeSide++){
                            int mx=left+(int)Math.round(edge[edgeSide]*width)
                                +(edgeSide==0?-size/3:size/3)-size/2;
                            int my=top+(int)Math.round(edge[2]*height)-size/2;
                            graphics.blit(edgeSide==0?SELECT_LEFT:SELECT_RIGHT,mx,my,
                                size,size,0,0,64,64,64,64);
                        }
                    }
                }
                continue;
            }
            if(chosen){
                int gx=(int)Math.round(width*7.0/(2*SELECTED_HALF_WIDTH));
                int gy=(int)Math.round(height*8.0/SELECTED_HEIGHT);
                graphics.setColor(.49f,.87f,1f,.7f);
                graphics.blit(HERALDRY_GLOW,left-gx,top-gy,
                    width+2*gx,height+2*gy,0,0,96,128,96,128);
                graphics.setColor(1,1,1,1);
            }
            ResourceLocation banner=RegimentHeraldryTextureCache.banner(mc,company.heraldry(),company.role());
            graphics.blit(banner,left,top,width,height,0,0,64,96,64,96);
        }
    }
    /** Ray from formation center to the next commanded waypoint, intersected
     * with the same rotated rectangular perimeter drawn on the ground. */
    static Vec3 routeEdge(RegimentSyncPayload.Entry c,double targetX,double targetZ){
        double[] edge=RegimentOutlineMath.routeEdge(c.heading(),c.columns(),c.rows(),
            targetX-c.x(),targetZ-c.z());
        float localX=(float)edge[0],localZ=(float)edge[1];
        var level=Minecraft.getInstance().level;
        float localY=terrainLineY(level,c,localX,localZ,0);
        return new Vec3(c.x()+localX,c.y()+localY,c.z()+localZ);
    }
    private static void drawPerimeter(PoseStack pose,VertexConsumer out,RegimentSyncPayload.Entry c){
        double heading=c.heading(),cos=Math.cos(heading),sin=Math.sin(heading);
        double[][] coords=perimeterPoints(c,c.columns(),c.rows());
        float[][] corners=new float[coords.length][2];
        for(int i=0;i<corners.length;i++){
            double a=coords[i][0],d=coords[i][1];
            corners[i][0]=(float)(a*cos-d*sin);
            corners[i][1]=(float)(-a*sin-d*cos);
        }
        // Follow ground along every side, rather than drawing a rigid rectangle
        // at the center elevation (which can appear to float on hillsides).
        var level=Minecraft.getInstance().level;
        for(int i=0;i<corners.length;i++){
            float[] p=corners[i],q=corners[(i+1)%corners.length];
            int segments=Math.max(1,(int)Math.ceil(Math.hypot(q[0]-p[0],q[1]-p[1])/2.0));
            float lastX=p[0],lastZ=p[1];
            float lastY=terrainLineY(level,c,lastX,lastZ,0);
            for(int k=1;k<=segments;k++){
                float t=(float)k/segments;
                float x=p[0]+(q[0]-p[0])*t,z=p[1]+(q[1]-p[1])*t;
                float y=terrainLineY(level,c,x,z,lastY);
                line(pose,out,lastX,lastY,lastZ,x,y,z);
                lastX=x;lastY=y;lastZ=z;
            }
        }
    }
    private static float terrainLineY(net.minecraft.client.multiplayer.ClientLevel level,RegimentSyncPayload.Entry c,
            float localX,float localZ,float previousRelativeY){
        if(level==null)return previousRelativeY+.02f;
        int bx=net.minecraft.util.Mth.floor(c.x()+localX),bz=net.minecraft.util.Mth.floor(c.z()+localZ);
        // The server-synced center is at soldier elevation. Follow nearby
        // walkable ground from one perimeter segment to the next, never the
        // heightmap's highest snow-covered branch or village roof.
        int y=RegimentGroundHeight.near(level,bx,bz,c.y()+previousRelativeY);
        return y==Integer.MIN_VALUE?previousRelativeY:(float)(y-c.y()+.21);
    }
    static void line(PoseStack pose,VertexConsumer out,float ax,float ay,float az,float bx,float by,float bz){
        var mat=pose.last();
        float dx=bx-ax,dy=by-ay,dz=bz-az;
        float inv=(float)(1.0/Math.max(0.00001,Math.sqrt(dx*dx+dy*dy+dz*dz)));
        out.addVertex(mat.pose(),ax,ay,az).setColor(210,149,35,255).setNormal(mat,dx*inv,dy*inv,dz*inv);
        out.addVertex(mat.pose(),bx,by,bz).setColor(210,149,35,255).setNormal(mat,dx*inv,dy*inv,dz*inv);
    }
}
