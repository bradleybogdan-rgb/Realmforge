package com.bannerclaim;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.renderer.MultiBufferSource;
import xaero.map.WorldMap;
import xaero.map.element.render.ElementReader;
import xaero.map.element.render.ElementRenderer;
import xaero.map.element.render.ElementRenderInfo;
import xaero.map.element.render.ElementRenderLocation;
import xaero.map.element.render.ElementRenderProvider;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.graphics.renderer.multitexture.MultiTextureRenderTypeRendererProvider;

/** Native Xaero World Map overlay. Claim snapshots are supplied by the server. */
public final class ClaimXaeroOverlay {
    private static boolean registered;
    private static final java.util.Properties iconSettings=loadIconSettings();
    private static boolean expandedLabels=Boolean.parseBoolean(iconSettings.getProperty("expanded","false"));
    private static boolean showClaims=Boolean.parseBoolean(iconSettings.getProperty("claims","false"));
    private static boolean showHolds=Boolean.parseBoolean(iconSettings.getProperty("holds","true"));
    private static boolean showCompanies=Boolean.parseBoolean(iconSettings.getProperty("companies","true"));
    private static boolean showBattles=Boolean.parseBoolean(iconSettings.getProperty("battles","true"));
    private static boolean showTerritory=Boolean.parseBoolean(iconSettings.getProperty("territory","true"));
    private static String cleanCompanyName(String label) {
        if(label==null)return "";
        String clean=label.replaceFirst("^NPC\\s+", "").replaceFirst("\\s*\\[[^\\]]*\\]\\s*$", "");
        clean=clean.replaceFirst("^(.+?)\\s+\\1-([0-9]+)$", "$1-$2");
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("^(.*?)-([0-9]+)$").matcher(clean);
        if(m.matches()) {
            int n=Integer.parseInt(m.group(2));int r=n%100;
            String suffix=(r>=11&&r<=13)?"th":switch(n%10){case 1->"st";case 2->"nd";case 3->"rd";default->"th";};
            return m.group(1)+" "+n+suffix;
        }
        return clean;
    }
    public static boolean expandedLabels(){return expandedLabels;}
    public static boolean enabled(String key){return switch(key){
        case "claims" -> showClaims; case "holds" -> showHolds;
        case "companies" -> showCompanies; case "battles" -> showBattles;case "territory" -> showTerritory;
        default -> false;};}
    public static void toggleSetting(String key){
        switch(key){
            case "expanded" -> expandedLabels=!expandedLabels;
            case "claims" -> showClaims=!showClaims;
            case "holds" -> showHolds=!showHolds;
            case "companies" -> showCompanies=!showCompanies;
            case "battles" -> showBattles=!showBattles;
            case "territory" -> showTerritory=!showTerritory;
            default -> {return;}
        }
        saveIconSettings();
    }
    public static void toggleExpandedLabels(){toggleSetting("expanded");}
    private static java.nio.file.Path settingsPath(){return net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("bannerclaim-map-labels.properties");}
    private static java.util.Properties loadIconSettings(){
        java.util.Properties p=new java.util.Properties();
        try{if(java.nio.file.Files.exists(settingsPath()))try(var in=java.nio.file.Files.newInputStream(settingsPath())){p.load(in);}}
        catch(Exception ex){BannerClaim.LOGGER.warn("Could not load Xaero icon settings",ex);}
        return p;
    }
    private static void saveIconSettings(){
        try{
            iconSettings.setProperty("expanded",Boolean.toString(expandedLabels));
            iconSettings.setProperty("claims",Boolean.toString(showClaims));
            iconSettings.setProperty("holds",Boolean.toString(showHolds));
            iconSettings.setProperty("companies",Boolean.toString(showCompanies));
            iconSettings.setProperty("battles",Boolean.toString(showBattles));
            iconSettings.setProperty("territory",Boolean.toString(showTerritory));
            java.nio.file.Files.createDirectories(settingsPath().getParent());
            try(var out=java.nio.file.Files.newOutputStream(settingsPath())){iconSettings.store(out,"Realmforge Xaero icon settings");}
        }catch(Exception ex){BannerClaim.LOGGER.warn("Could not save Xaero icon settings",ex);}
    }
    private static volatile List<PatrolSnapshot.Marker> patrolMarkers=List.of();
    private static volatile java.util.Map<String,PatrolSnapshot.Marker> markerInfo=java.util.Map.of();
    private static volatile java.util.Map<String,Integer> patrolMarkerColors=java.util.Map.of();
    private static volatile java.util.Map<String,String> patrolMarkerTypes=java.util.Map.of();
    private static volatile java.util.Set<String> crewedArtilleryMarkers=java.util.Set.of();
    private static String markerKey(String dimension,int x,int z,String label) {return dimension+"|"+x+"|"+z+"|"+label;}
    public static void updatePatrolMarkers(List<PatrolSnapshot.Marker> markers) {
        patrolMarkers=List.copyOf(markers);
        java.util.Map<String,Integer> colors=new java.util.HashMap<>();
        for(PatrolSnapshot.Marker marker:markers) colors.put(markerKey(marker.dimension(),marker.x(),marker.z(),marker.name()),marker.color());
        patrolMarkerColors=java.util.Map.copyOf(colors);
        java.util.Map<String,PatrolSnapshot.Marker> infos=new java.util.HashMap<>();
        for(PatrolSnapshot.Marker m:markers) infos.put(markerKey(m.dimension(),m.x(),m.z(),m.name()),m);
        markerInfo=java.util.Map.copyOf(infos);
        // Parse roster metadata only when the server sends a new snapshot,
        // never on each map render frame.
        java.util.Map<String,String> types=new java.util.HashMap<>();
        java.util.Set<String> artillery=new java.util.HashSet<>();
        for(PatrolSnapshot.Marker m:markers){
            String key=markerKey(m.dimension(),m.x(),m.z(),m.name());
            types.put(key,parseCompanyType(m.details()));
            for(String line:m.details().split("\n"))if(line.startsWith("Crewed artillery: ")){
                try{if(Integer.parseInt(line.substring("Crewed artillery: ".length()).trim())>0)artillery.add(key);}
                catch(NumberFormatException ignored){}
                break;
            }
        }
        patrolMarkerTypes=java.util.Map.copyOf(types);
        crewedArtilleryMarkers=java.util.Set.copyOf(artillery);
    }


    // The server publishes only the two actual combat endpoints in the existing
    // marker details field. No extra packets, entities or world/chunk queries.
    public static String engagementDetails(int ax, int az, int bx, int bz) {
        return "ENGAGEMENT:" + ax + "," + az + "," + bx + "," + bz;
    }

    /** Two distinct battlefield membership boundaries:
     * 8 chunks admits new regiments; 12 chunks is the withdrawal threshold.
     * A regiment still inside the latter can keep a real engagement active.
     * This is only map visualization; it never changes combat or membership. */
    private static void renderBattlefieldBoundary(GuiGraphics graphics,int x,int y,double scale){
        double entry=BattlefieldMath.ENTRY_RADIUS*scale;
        double withdrawal=BattlefieldMath.DEPARTURE_RADIUS*scale;
        if(entry<6 || entry>1600)return;
        // The dashed amber withdrawal ring uses 50% alpha. Its perimeter,
        // rather than an opaque filled circle, leaves terrain and claims legible.
        // Drawing it first keeps the brighter 8-chunk boundary easy to distinguish.
        if(withdrawal>=9 && withdrawal<=1800)
            renderBattlefieldRing(graphics,x,y,withdrawal,0x80FFBC72,96,true);
        // Preserve the existing soft bevel around the 8-chunk entry boundary.
        int[] colors={0x18FFE2B3,0x4CA97A42,0xA5FFD69B,0x56FFFFFF};
        int[] offsets={-3,-1,0,1};
        for(int layer=0;layer<offsets.length;layer++)
            renderBattlefieldRing(graphics,x,y,Math.max(1,entry+offsets[layer]),
                colors[layer],96,false);
        // Label the outer edge when there is enough screen space to read it.
        if(withdrawal>=48 && withdrawal<=1800){
            String label="RETREAT / 12 CHUNKS";
            var font=Minecraft.getInstance().font;
            int width=font.width(label);
            // South-east quadrant avoids the battlefield marker's center label.
            int lx=(int)Math.round(x+withdrawal*.7071)-width/2;
            int ly=(int)Math.round(y+withdrawal*.7071)-6;
            graphics.fill(lx-4,ly-2,lx+width+4,ly+font.lineHeight+2,0xA01A201C);
            graphics.drawString(font,label,lx,ly,0xFFFFE2B2,false);
        }
    }
    private static void renderBattlefieldRing(GuiGraphics graphics,int x,int y,
                                              double radius,int color,int segments,boolean dashed){
        for(int i=0;i<segments;i++){
            if(dashed && i%4>=2)continue;
            double a=(Math.PI*2*i)/segments,b=(Math.PI*2*(i+1))/segments;
            double x1=x+Math.cos(a)*radius,y1=y+Math.sin(a)*radius;
            double x2=x+Math.cos(b)*radius,y2=y+Math.sin(b)*radius;
            double dx=x2-x1,dy=y2-y1,length=Math.hypot(dx,dy);
            if(length<.5)continue;
            graphics.pose().pushPose();
            graphics.pose().translate(x1,y1,0);
            graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(
                (float)Math.toDegrees(Math.atan2(dy,dx))));
            graphics.fill(0,0,(int)Math.ceil(length)+1,1,color);
            graphics.pose().popPose();
        }
    }
    private static void renderEngagement(GuiGraphics graphics, OverlayElement element,
                                         int centerX, int centerY, double mapScale) {
        // 16 blocks must occupy at least 16 pixels: tactical zoom only.
        if (mapScale < 1.0) return;
        PatrolSnapshot.Marker marker = marker(element);
        if (marker == null || !marker.details().startsWith("ENGAGEMENT:")) return;
        try {
            String[] parts = marker.details().substring("ENGAGEMENT:".length()).split(",");
            if (parts.length != 4) return;
            double ax = Double.parseDouble(parts[0]), az = Double.parseDouble(parts[1]);
            double bx = Double.parseDouble(parts[2]), bz = Double.parseDouble(parts[3]);
            double x1 = centerX + (ax - element.x()) * mapScale;
            double y1 = centerY + (az - element.z()) * mapScale;
            double x2 = centerX + (bx - element.x()) * mapScale;
            double y2 = centerY + (bz - element.z()) * mapScale;
            double dx = x2 - x1, dy = y2 - y1;
            double length = Math.hypot(dx, dy);
            if (length < 3) return;
            // At high zoom the endpoints may be thousands of screen pixels apart.
            // Clip the visible segment to 120px either side of the battle marker
            // instead of suppressing the engagement entirely above 240px.
            // This keeps lines useful even at Xaero's 100x zoom without drawing
            // huge off-screen geometry or changing simulation state.
            double ux = dx / length, uy = dy / length;
            double projection = (centerX - x1) * ux + (centerY - y1) * uy;
            double start = Math.max(0.0, projection - 120.0);
            double end = Math.min(length, projection + 120.0);
            if (end <= start) return;
            graphics.pose().pushPose();
            graphics.pose().translate(x1 + ux * start, y1 + uy * start, 0);
            graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float)Math.toDegrees(Math.atan2(dy, dx))));
            graphics.fill(0, 0, (int)Math.ceil(end - start), 1, 0xA0FFB66D);
            graphics.pose().popPose();
        } catch (NumberFormatException ignored) {
            // A malformed or old marker must not break map rendering.
        }
    }

    private static PatrolSnapshot.Marker marker(OverlayElement e) {
        PatrolSnapshot.Marker direct=markerInfo.get(markerKey(e.dimension(),(int)e.x(),(int)e.z(),e.label()));
        if(direct!=null)return direct;
        for(PatrolSnapshot.Marker m:patrolMarkers)if(m.dimension().equals(e.dimension()) && m.name().equals(e.label()))return m;
        return null;
    }
    private static boolean isConstructionMarker(OverlayElement e){
        return !e.chunkTile() && e.label().startsWith("CONSTRUCTION: ");
    }
    /** Draws a hammer inside the same 25x27 badge as an established holding.
     *  This icon changes only presentation; an unclaimed construction site stays
     *  a patrol-snapshot marker, not a claim tile. */
    private static void drawConstructionIcon(GuiGraphics g,int cx,int cy,int color,int progress){
        // Iron hammer head and peen, centered at the holding's normal icon origin.
        g.fill(cx-5,cy-8,cx+6,cy-5,color);
        g.fill(cx-7,cy-7,cx-4,cy-4,color);
        g.fill(cx+4,cy-7,cx+8,cy-4,color);
        // Diagonal wooden shaft, readable at Xaero's normal zoom.
        for(int i=0;i<9;i++)
            g.fill(cx+2-i,cy-4+i,cx+4-i,cy-2+i,0xFFE5C38B);
        g.fill(cx-7,cy+5,cx-4,cy+9,0xFF9A683D);
        // Small in-badge completion bar, no larger than the normal holding icon.
        // Empty and completed states are drawn with the same footprint.
        int clamped=Math.max(0,Math.min(100,progress));
        g.fill(cx-9,cy+10,cx+9,cy+12,0xFF393939);
        int filled=(18*clamped+99)/100;
        if(filled>0)g.fill(cx-9,cy+10,cx-9+filled,cy+12,color);
    }
    private static int constructionProgress(OverlayElement e){
        String label=compactLabel(e);
        int end=label.indexOf('%');
        if(end<0)return 0;
        try{return Math.max(0,Math.min(100,Integer.parseInt(label.substring(0,end).trim())));}
        catch(NumberFormatException ignored){return 0;}
    }
    private static String compactLabel(OverlayElement e) {
        PatrolSnapshot.Marker m=marker(e);
        if(m==null)return "?";
        for(String line:m.details().split("\n")){
            if(line.startsWith("Progress: ")) return line.substring("Progress: ".length()).trim();
            if(line.startsWith("Troops: ")) return line.substring(8).trim();
        }
        return "?";
    }
    private static String battleNames(String raw) {
        String name = raw.startsWith("BATTLEFIELD:") ? raw.substring(12).trim() :
            (raw.startsWith("BATTLE:") ? raw.substring(7).trim() : raw);
        return name.isEmpty() ? "Battle" : name;
    }
    private static String companyType(OverlayElement e) {
        return patrolMarkerTypes.getOrDefault(markerKey(e.dimension(),(int)e.x(),(int)e.z(),e.label()),"mixed");
    }
    private static boolean hasCrewedArtillery(OverlayElement e){
        return crewedArtilleryMarkers.contains(markerKey(e.dimension(),(int)e.x(),(int)e.z(),e.label()));
    }
    private static String parseCompanyType(String details) {
        for(String line:details.split("\n"))if(line.startsWith("Composition: ")) {
            String c=line.substring(13).toUpperCase(java.util.Locale.ROOT);
            String[] tokens={"ARCH","CAV","HEAV","ARTILL","INFAN","MILIT","ELITE"};
            int hits=0;String type="mixed";
            String[] types={"archer","cavalry","heavy","artillery","infantry","militia","elite"};
            for(int i=0;i<tokens.length;i++)if(c.contains(tokens[i])){hits++;type=types[i];}
            return hits==1?type:"mixed";
        }
        return "mixed";
    }
    // Nine-by-nine monochrome glyphs. No font or texture dependency on Xaero.
    private static void drawCompanyIcon(GuiGraphics g,int cx,int cy,int color,String type) {
        String[] pixels=switch(type) {
            case "infantry" -> new String[]{"...##....","...##....","...##....","...##....","...##....","..####...","...##....","...##....","..####..."};
            case "archer" -> new String[]{"......#..",".....#...","....#....","...#.....","#########","...#.....","....#....",".....#...","......#.."};
            case "cavalry" -> new String[]{"..###....",".#####...",".##.##...",".####....","..####...","..#####..","..#..##..","..#..#...",".##..##.."};
            case "heavy" -> new String[]{"..#####..",".#######.","#########","#########",".#######.",".#######.","..#####..","...###...","....#...."};
            case "artillery" -> new String[]{".........","...####..","..#####..",".######..","########.","..#####..","...#.#...","..##.##..","........."};
            case "militia" -> new String[]{".#..#..#.",".#..#..#.",".##.#.##.","..#####..","....#....","....#....","....#....","....#....","....#...."};
            case "elite" -> new String[]{"....#....","....#....","...###...","#########",".#######.","..#####..","..#####..",".##...##.","........."};
            default -> new String[]{"#........","##.......","#######..","########.","#######..","##.......","#........","#........","#........"};
        };
        for(int row=0;row<pixels.length;row++)for(int col=0;col<pixels[row].length();col++)
            if(pixels[row].charAt(col)=='#')g.fill(cx-4+col,cy-4+row,cx-3+col,cy-3+row,color);
    }
    private static final OverlayContext CONTEXT = new OverlayContext();
    private static final OverlayProvider PROVIDER = new OverlayProvider();
    private static final OverlayReader READER = new OverlayReader();
    private static final OverlayRenderer RENDERER = new OverlayRenderer();

    private ClaimXaeroOverlay() { }

    public static void tickRegister() {
        if (!registered && WorldMap.loaded && WorldMap.mapElementRenderHandler != null) {
            WorldMap.mapElementRenderHandler.add(RENDERER);
            registered = true;
            BannerClaim.LOGGER.info("Registered Realmforge overlay with Xaero World Map");
        }
    }

    // siegeState: 0=normal, 1=currently being captured (red), 2=already breached during an ongoing siege (orange).
    private record OverlayElement(double x, double z, String label, String claimName, boolean chunkTile, boolean adminPoi, int siegeState, String ownerName, String liegeName, boolean vassalized, String outputs, long balance, String storedOutputs, String dimension, int coreX, int coreY, int coreZ, boolean viewerVassal, String holdingInfo) { }
    private static final class OverlayContext { Iterator<OverlayElement> iterator = List.<OverlayElement>of().iterator(); }

    private static final class OverlayProvider extends ElementRenderProvider<OverlayElement, OverlayContext> {
        @Override public void begin(ElementRenderLocation location, OverlayContext context) {
            List<OverlayElement> elements = new ArrayList<>();
            Minecraft mc = Minecraft.getInstance();
            if (location == ElementRenderLocation.WORLD_MAP && mc.level != null) {
                String dimension = mc.level.dimension().location().toString();
                for(PatrolSnapshot.Marker marker:patrolMarkers) if(marker.dimension().equals(dimension)) {
                    boolean battleMarker=marker.name().startsWith("BATTLE:")||((marker.name().startsWith("BATTLE GROUP ")||marker.name().startsWith("SIEGE CLUSTER "))||marker.name().startsWith("BATTLEFIELD:"));
                    boolean constructionMarker=marker.name().startsWith("CONSTRUCTION: ");
                    if(constructionMarker?!showHolds:(battleMarker?!showBattles:!showCompanies))continue;
                    // Display authoritative server positions without client prediction.
                    elements.add(new OverlayElement(marker.x(),marker.z(),marker.name(),"",false,false,0,"","",false,"",0,"",dimension,marker.x(),0,marker.z(),false,""));
                }
                // Only world-map geometry: destination crosses are NOT Xaero
                // minimap waypoints and never appear in-world.
                for(PatrolMapClick.Destination target:PatrolMapClick.worldMapDestinations(dimension))
                    elements.add(new OverlayElement(target.x(),target.z(),
                        "@DESTINATION:"+target.name(),"",false,false,0,"","",false,
                        "",0,"",dimension,target.x(),0,target.z(),false,""));
                for (ClaimMapSyncPayload.MapClaim claim : ClaimMapClientData.getClaims()) {
                    if (!claim.dimension().equals(dimension)) continue;
                    if(!showClaims&&!showHolds)continue;
                    int minChunkX = claim.minChunkX(), maxChunkX = claim.maxChunkX();
                    int minChunkZ = claim.minChunkZ(), maxChunkZ = claim.maxChunkZ();
                    // A renderable element in every claimed chunk lets the map show the full
                    // territory, rather than only tiny points on its perimeter.
                    for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                        for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                            boolean center = cx == (minChunkX + maxChunkX) / 2
                                    && cz == (minChunkZ + maxChunkZ) / 2;
                            int siegeState = ClaimMapClientData.isSiegeChunk(dimension, cx, cz) ? 1
                                    : (ClaimMapClientData.isSecuredSiegeChunk(dimension, cx, cz) ? 2 : 0);
                            if(!showClaims&&!(showHolds&&center))continue;
                            if(!showHolds&&center&&!showClaims)continue;
                            elements.add(new OverlayElement(cx * 16.0 + 8.0, cz * 16.0 + 8.0,
                                    center ? claim.name() : "", claim.name(), true, claim.adminPoi(), siegeState,
                                    claim.ownerName(), claim.liegeName(), claim.vassalized(), claim.outputs(),
                                    claim.balance(), claim.storedOutputs(), claim.dimension(),
                                    claim.coreX(), claim.coreY(), claim.coreZ(), claim.viewerVassal(), claim.holdingInfo()));
                        }
                    }
                }

            }
            context.iterator = elements.iterator();
        }
        @Override public boolean hasNext(ElementRenderLocation location, OverlayContext context) { return context.iterator.hasNext(); }
        @Override public OverlayElement getNext(ElementRenderLocation location, OverlayContext context) { return context.iterator.next(); }
        @Override public void end(ElementRenderLocation location, OverlayContext context) { }
    }

    private static final class OverlayReader extends ElementReader<OverlayElement, OverlayContext, OverlayRenderer> {
        @Override public boolean isHidden(OverlayElement e, OverlayContext c) { return false; }
        // Make every claimed chunk interactive so the map's native context menu can inspect
        // ordinary player claims as well as admin resource POIs.
        @Override public boolean isInteractable(ElementRenderLocation location, OverlayElement e) {
            return location == ElementRenderLocation.WORLD_MAP
                && !e.label().startsWith("@DESTINATION:")
                && (e.chunkTile() || !e.label().isBlank());
        }
        @Override public double getRenderX(OverlayElement e, OverlayContext c, float partialTicks) { return e.x(); }
        @Override public double getRenderZ(OverlayElement e, OverlayContext c, float partialTicks) { return e.z(); }
        // Match the full 16x16-block chunk footprint; Xaero scales these bounds with map zoom.
        @Override public int getInteractionBoxLeft(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? -16 : -64; }
        @Override public int getInteractionBoxRight(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? 16 : 64; }
        @Override public int getInteractionBoxTop(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? -16 : -24; }
        @Override public int getInteractionBoxBottom(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? 16 : 24; }
        @Override public int getRenderBoxLeft(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? -12 : -128; }
        @Override public int getRenderBoxRight(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? 12 : 128; }
        @Override public int getRenderBoxTop(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? -12 : -32; }
        @Override public int getRenderBoxBottom(OverlayElement e, OverlayContext c, float p) { return e.chunkTile() ? 12 : 32; }
        @Override public int getLeftSideLength(OverlayElement e, Minecraft mc) { return 0; }
        @Override public String getMenuName(OverlayElement e) { return e.label().isBlank() ? e.claimName() : e.label(); }
        @Override public String getFilterName(OverlayElement e) { return "Realmforge"; }
        // Xaero's element API exposes custom actions through its native right-click menu.
        // Every claimed chunk gets the action, not just admin POIs or the center chunk.
        @Override public boolean isRightClickValid(OverlayElement e) { return e.chunkTile() || !e.label().isBlank(); }
        @Override public java.util.ArrayList<RightClickOption> getRightClickOptions(OverlayElement e, IRightClickableElement target) {
            java.util.ArrayList<RightClickOption> options = new java.util.ArrayList<>();
            if (!e.chunkTile()) {
                if((e.label().startsWith("BATTLE:") || ((e.label().startsWith("BATTLE GROUP ")||e.label().startsWith("SIEGE CLUSTER "))||e.label().startsWith("BATTLEFIELD:")))) {
                    options.add(new RightClickOption("Battle Report",0,target){
                        @Override public void onAction(Screen screen){
                            Minecraft.getInstance().setScreen(new BattleReportScreen(screen,e.label()));
                            PacketDistributor.sendToServer(new PatrolPacket("battle_report",e.label(),e.dimension(),(int)e.x(),0,(int)e.z()));
                        }
                    });
                    return options;
                }
                PatrolSnapshot.Marker selected=marker(e);
                if(selected!=null && !selected.details().isBlank()) options.add(new RightClickOption("Info",0,target){
                    @Override public void onAction(Screen screen){Minecraft.getInstance().setScreen(new CompanyInfoScreen(screen,selected));}
                });
                if (isConstructionMarker(e))return options; // Information only; no regiment move orders.
                if (patrolMarkerColors.getOrDefault(markerKey(e.dimension(),(int)e.x(),(int)e.z(),e.label()), 0xFFE95B5B) != 0xFF36D65A) return options;
                for (String[] mode : new String[][] { {"Move", "waypoint"}, {"Force March", "force_march"}, {"Recon", "recon"} }) {
                    options.add(new RightClickOption(mode[0], 0, target) {
                        @Override public void onAction(Screen screen) {
                            PatrolMapClick.begin(e.label(),e.dimension(),mode[1]);
                            Minecraft mc=Minecraft.getInstance();
                            if(mc.player!=null) mc.player.displayClientMessage(Component.literal("Click a destination for " + mode[0] + ". Right-click to cancel."),true);
                        }
                    });
                }
                options.add(new RightClickOption("Encamp",0,target) {
                    @Override public void onAction(Screen screen) {
                        PatrolMapClick.begin(e.label(),e.dimension(),"encamp");
                        Minecraft mc=Minecraft.getInstance();
                        if(mc.player!=null) mc.player.displayClientMessage(Component.literal("Click a destination to move and encamp. Right-click to cancel."),true);
                    }
                });
                return options;
            }
            options.add(new RightClickOption("Inspect Claim", 0, target) {
                @Override public void onAction(Screen screen) {
                    Minecraft.getInstance().setScreen(new ClaimInfoScreen(e));
                }
            });
            return options;
        }
        @Override public int getMenuTextFillLeftPadding(OverlayElement e) { return 0; }
        @Override public int getRightClickTitleBackgroundColor(OverlayElement e) { return 0xCC202020; }
        @Override public boolean shouldScaleBoxWithOptionalScale() { return true; }
    }

    private static boolean isNpcKingdom(OverlayElement e) {
        return e.chunkTile() && e.ownerName().startsWith("NPC Kingdom: ");
    }
    private static int npcColor(OverlayElement e, int alpha) {
        return NpcKingdomColors.withAlpha(NpcKingdomColors.color(
            e.ownerName().substring("NPC Kingdom: ".length())),alpha);
    }

    // Stable, deterministic visual offsets for companies sharing an exact map coordinate.
    // No patrol coordinates, orders, or combat positions are modified.
    private static int companyStackIndex(OverlayElement element) {
        if (element.chunkTile() || isConstructionMarker(element) || element.label().startsWith("BATTLE:") ||
                ((element.label().startsWith("BATTLE GROUP ")||element.label().startsWith("SIEGE CLUSTER "))||element.label().startsWith("BATTLEFIELD:"))) return 0;
        java.util.List<String> names = new java.util.ArrayList<>();
        for (PatrolSnapshot.Marker marker : patrolMarkers) {
            if (marker.dimension().equals(element.dimension())
                    && marker.x() == (int)element.x() && marker.z() == (int)element.z()
                    && !marker.name().startsWith("BATTLE:")
                    && !((marker.name().startsWith("BATTLE GROUP ")||marker.name().startsWith("SIEGE CLUSTER "))||marker.name().startsWith("BATTLEFIELD:"))) names.add(marker.name());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        int index = names.indexOf(element.label());
        return Math.max(0,index);
    }

    private static final class OverlayRenderer extends ElementRenderer<OverlayElement, OverlayContext, OverlayRenderer> {
        OverlayRenderer() { super(CONTEXT, PROVIDER, READER); }
        @Override public void preRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider renderers, boolean hovered) { }
        @Override public void postRender(ElementRenderInfo info, MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider renderers, boolean hovered) { }
        @Override public void renderElementShadow(OverlayElement e, boolean hovered, float opacity, double scale, double x, ElementRenderInfo info, GuiGraphics graphics, MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider renderers) { }
        @Override public boolean renderElement(OverlayElement e, boolean hovered, double scale, float opacity, double x, double y, ElementRenderInfo info, GuiGraphics graphics, MultiBufferSource.BufferSource buffers, MultiTextureRenderTypeRendererProvider renderers) {
            int sx = (int) Math.round(x), sy = (int) Math.round(y);
            if(e.label().startsWith("@DESTINATION:")){
                // Small, world-map-only destination diamond with a bright center.
                graphics.fill(sx-1,sy-8,sx+2,sy+9,0xCC152C28);
                graphics.fill(sx-8,sy-1,sx+9,sy+2,0xCC152C28);
                for(int d=-5;d<=5;d++){
                    int span=5-Math.abs(d);
                    graphics.fill(sx-span,sy+d,sx+span+1,sy+d+1,0xFFE9CA83);
                }
                graphics.fill(sx-1,sy-1,sx+2,sy+2,0xFF26362E);
                return true;
            }
            if (e.chunkTile()) {
                // info.scale converts the 16-block chunk width into map pixels. Keep a
                // visible minimum when zoomed far out, and cap the size to avoid huge tiles.
                int tileSize = (int) Math.round(16.0 * info.scale);
                tileSize = Math.max(2, Math.min(48, tileSize));
                int half = Math.max(1, tileSize / 2);
                int fill = e.siegeState() == 1 ? 0x70E52222
                        : (e.siegeState() == 2 ? 0x80F29A38 : (e.adminPoi() ? 0x50FFFFFF : (e.viewerVassal() ? 0x5036B85A : (isNpcKingdom(e) ? npcColor(e,0x50) : 0x5036B85A))));
                int edge = e.siegeState() == 1 ? 0xEFFF3030
                        : (e.siegeState() == 2 ? 0xFFFFB347 : (e.adminPoi() ? 0xDFFFFFFF : (e.viewerVassal() ? 0xC036B85A : (isNpcKingdom(e) ? npcColor(e,0xEF) : 0xC036B85A))));
                graphics.fill(sx - half, sy - half, sx + half, sy + half, fill);
                // A bright edge makes neighboring chunk tiles read as one territory.
                graphics.fill(sx - half, sy - half, sx + half, sy - half + 1, edge);
                graphics.fill(sx - half, sy + half - 1, sx + half, sy + half, edge);
                graphics.fill(sx - half, sy - half, sx - half + 1, sy + half, edge);
                graphics.fill(sx + half - 1, sy - half, sx + half, sy + half, edge);
            }

            if (e.label().startsWith("BATTLEFIELD:"))
                renderBattlefieldBoundary(graphics,sx,sy,info.scale);
            if (!e.label().isEmpty()) {
                boolean battle = (e.label().startsWith("BATTLE:") || ((e.label().startsWith("BATTLE GROUP ")||e.label().startsWith("SIEGE CLUSTER "))||e.label().startsWith("BATTLEFIELD:")));
                boolean patrol = !e.chunkTile() && !battle;
                boolean construction = patrol && isConstructionMarker(e);
                float textScale = patrol && !construction ? 1.0f : 1.25f;
                String displayLabel = battle ? (expandedLabels ? battleNames(e.label()) : "") :
                    (construction ? compactLabel(e)+(expandedLabels?"  "+e.label().substring("CONSTRUCTION: ".length()):""):
                        (patrol ? compactLabel(e) + (expandedLabels ? "  " + cleanCompanyName(e.label()) : "") : e.label()));
                if(e.chunkTile()&&expandedLabels&&!e.holdingInfo().isBlank())
                    displayLabel+="  "+e.holdingInfo();
                if(patrol&&!construction&&expandedLabels){
                    PatrolSnapshot.Marker rankMarker=marker(e);
                    if(rankMarker!=null){String rank=RegimentVeterancy.rankFromInfo(rankMarker.details());
                        if(!rank.equals("Recruit"))displayLabel+="  Rank "+rank;}
                }
                int textWidth = Minecraft.getInstance().font.width(displayLabel);
                int textHeight = Minecraft.getInstance().font.lineHeight;
                int titleColor = battle ? 0xFFFFBB33 : patrolMarkerColors.getOrDefault(
                    markerKey(e.dimension(), (int)e.x(), (int)e.z(), e.label()),
                    patrol ? 0xFFE95B5B : (e.adminPoi() ? 0xFFFFFFFF : (e.viewerVassal() ? 0xFF36D65A : (isNpcKingdom(e) ? npcColor(e,0xFF) : 0xFF36D65A))));
                if ((patrol && !construction) || battle) {
                    if (battle) renderEngagement(graphics, e, sx, sy, info.scale);
                    // Battles show crossed swords ONLY. Companies show icon + troop count.
                    String troopType=patrol&&!construction?companyType(e):"mixed";
                    boolean artilleryBadge=patrol&&!construction&&hasCrewedArtillery(e)&&!troopType.equals("artillery");
                    int badgeWidth = battle ? 24 : (artilleryBadge?27:18);
                    int panelHeight = battle ? 25 : 19;
                    int textPixels = (int)Math.ceil(textWidth * textScale);
                    int totalWidth = battle ? 25 + (expandedLabels ? textPixels + 10 : 0) : badgeWidth + textPixels + 11;
                    int left = sx - totalWidth / 2;
                    int top = sy - panelHeight / 2;
                    if (patrol) {
                        // One full label height per company; keep original map coordinates.
                        int stack = companyStackIndex(e);
                        top -= stack * (panelHeight + 3);
                        if (stack > 0) {
                            int anchorY = sy - panelHeight / 2;
                            graphics.fill(sx, top + panelHeight, sx + 1, anchorY + panelHeight / 2, titleColor);
                        }
                    }
                    int right = left + totalWidth;
                    int bottom = top + panelHeight;
                    PatrolSnapshot.Marker heroMarker=patrol?marker(e):null;
                    if(heroMarker!=null&&!construction)
                        MapRegimentCommands.rendered(heroMarker,left,top,right,bottom);
                    boolean hasHero=heroMarker!=null&&heroMarker.details().contains("Hero: ")
                        &&!heroMarker.details().contains("Hero: None")
                        &&!heroMarker.details().contains("(fallen)");
                    int edge = hasHero?0xFFFFD35A:titleColor;
                    int bg = battle ? 0xEB302717 : 0xEB202020;
                    graphics.fill(left, top, right, bottom, bg);
                    graphics.fill(left, top, right, top + 1, edge);
                    graphics.fill(left, bottom - 1, right, bottom, edge);
                    graphics.fill(left, top, left + 1, bottom, edge);
                    graphics.fill(right - 1, top, right, bottom, edge);
                    int cx = left + badgeWidth / 2;
                    int cy = top + panelHeight / 2;
                    if (battle) {
                        for (int i = -6; i <= 6; i++) {
                            graphics.fill(cx + i, cy + i - 1, cx + i + 2, cy + i + 1, edge);
                            graphics.fill(cx + i, cy - i - 1, cx + i + 2, cy - i + 1, edge);
                        }
                        graphics.fill(cx - 8, cy + 5, cx - 3, cy + 8, edge);
                        graphics.fill(cx + 4, cy + 5, cx + 9, cy + 8, edge);
                        if (expandedLabels) graphics.drawString(Minecraft.getInstance().font, displayLabel, left + badgeWidth + 2, top + 8, titleColor, false);
                    } else {
                        drawCompanyIcon(graphics,artilleryBadge?left+9:cx,cy,edge,troopType);
                        if(artilleryBadge){
                            graphics.fill(left+17,top+3,left+18,bottom-3,0xFF675540);
                            drawCompanyIcon(graphics,left+22,cy,0xFFFFCC77,"artillery");
                        }
                        graphics.pose().pushPose();
                        graphics.pose().translate(left + badgeWidth + 2, top + 5, 0);
                        graphics.drawString(Minecraft.getInstance().font, displayLabel, 0, 0, titleColor, false);
                        graphics.pose().popPose();
                    }
                } else {
                    // Completed holdings and construction sites share the same
                    // 25x27 holding badge and placement. Only their center glyph
                    // differs: a fort tower for established claims, a hammer for
                    // an unclaimed construction site.
                    float holdingScale = 1.15f;
                    int badgeWidth = 25;
                    int textPixels = (int)Math.ceil(textWidth * holdingScale);
                    int panelHeight = 27;
                    int totalWidth = expandedLabels ? badgeWidth + textPixels + 19 : badgeWidth;
                    int left = sx - totalWidth / 2;
                    int top = sy - panelHeight / 2;
                    int right = left + totalWidth;
                    int bottom = top + panelHeight;
                    int towerColor = titleColor;
                    graphics.fill(left, top, right, bottom, 0xE0202020);
                    graphics.fill(left, top, right, top + 1, towerColor);
                    graphics.fill(left, bottom - 1, right, bottom, towerColor);
                    graphics.fill(left, top, left + 1, bottom, towerColor);
                    graphics.fill(right - 1, top, right, bottom, towerColor);
                    if (expandedLabels) graphics.fill(left + badgeWidth, top + 1, left + badgeWidth + 1, bottom - 1, 0x90777777);
                    int cx = left + 12;
                    int cy = top + 13;
                    if(construction) {
                        drawConstructionIcon(graphics,cx,cy,towerColor,constructionProgress(e));
                    } else {
                        // Existing completed-holding fort tower, unchanged.
                        graphics.fill(cx - 8, cy - 9, cx - 4, cy - 4, towerColor);
                        graphics.fill(cx - 2, cy - 9, cx + 2, cy - 4, towerColor);
                        graphics.fill(cx + 4, cy - 9, cx + 8, cy - 4, towerColor);
                        graphics.fill(cx - 8, cy - 5, cx + 8, cy + 9, towerColor);
                        graphics.fill(cx - 3, cy + 2, cx + 3, cy + 9, 0xE0202020);
                    }
                    if (expandedLabels) {
                        graphics.pose().pushPose();
                        graphics.pose().translate(left + badgeWidth + 9, top + 7, 0);
                        graphics.pose().scale(holdingScale, holdingScale, 1.0f);
                        graphics.drawString(Minecraft.getInstance().font, displayLabel, 0, 0, titleColor, false);
                        graphics.pose().popPose();
                    }
                }
            }
            return true;
        }
        @Override public boolean shouldRender(ElementRenderLocation location, boolean cave) { return location == ElementRenderLocation.WORLD_MAP; }
    }

    /** Lightweight company inspector; data arrives in the existing patrol snapshot. */
    static void showCompanyInfo(Screen previous,PatrolSnapshot.Marker company){
        Minecraft.getInstance().setScreen(new CompanyInfoScreen(previous,company));
    }
    private static final class CompanyInfoScreen extends Screen {
        @Override public boolean isPauseScreen() { return false; }
        private final Screen previous;
        private final PatrolSnapshot.Marker company;
        private int scroll;
        CompanyInfoScreen(Screen previous, PatrolSnapshot.Marker company) {
            super(Component.literal(company.name().startsWith("CONSTRUCTION: ")?"Construction Site":"Regiment Information"));
            this.previous=previous;this.company=company;
        }
        @Override protected void init(){
            if(((company.name().startsWith("BATTLE GROUP ")||company.name().startsWith("SIEGE CLUSTER "))||company.name().startsWith("BATTLEFIELD:")) || company.name().startsWith("BATTLE:")) {
                addRenderableWidget(Button.builder(Component.literal("Battle Report"),b->{
                    Minecraft.getInstance().setScreen(new BattleReportScreen(this,company.name()));
                    PacketDistributor.sendToServer(new PatrolPacket("battle_report",company.name(),company.dimension(),company.x(),0,company.z()));
                }).bounds(width/2-105,height-65,210,20).build());
            }
            addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(width/2-50,height-38,100,20).build());
        }
        @Override public void onClose(){Minecraft.getInstance().setScreen(previous);}
        @Override public boolean mouseScrolled(double mouseX,double mouseY,double horizontal,double vertical){
            scroll=Math.max(0,scroll-(int)Math.signum(vertical));return true;
        }
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){
            renderBackground(g,mouseX,mouseY,partialTick);
            int panelWidth=Math.min(690,width-24),left=(width-panelWidth)/2,top=24,bottom=height-78;
            g.fill(left,top,left+panelWidth,bottom,0xFF33271D);
            g.fill(left+5,top+5,left+panelWidth-5,bottom-5,0xFFE8D9BA);
            g.drawString(font,company.name().startsWith("CONSTRUCTION: ")?
                "HOLD CONSTRUCTION":"REGIMENT INFORMATION",left+16,top+14,0xFF49321C,false);
            g.drawString(font,font.plainSubstrByWidth(company.name(),panelWidth-32),left+16,top+30,0xFF49321C,false);
            g.fill(left+16,top+44,left+panelWidth-16,top+45,0xFF9D845D);
            java.util.List<net.minecraft.util.FormattedCharSequence> lines=new java.util.ArrayList<>();
            for(String line:company.details().split("\n"))lines.addAll(font.split(Component.literal(line),panelWidth-40));
            lines.addAll(font.split(Component.literal("Location: "+company.x()+", "+company.z()+" | "+DimensionNames.display(company.dimension())),panelWidth-40));
            int visible=Math.max(0,(bottom-top-60)/14);
            scroll=Math.min(scroll,Math.max(0,lines.size()-visible));
            for(int i=scroll;i<Math.min(lines.size(),scroll+visible);i++)
                g.drawString(font,lines.get(i),left+20,top+54+(i-scroll)*14,0xFF49321C,false);
            super.render(g,mouseX,mouseY,partialTick);
        }
    }

    /** Claim inspector opened from Xaero's native right-click menu. */
    private static final class ClaimInfoScreen extends Screen {
        @Override public boolean isPauseScreen() { return false; }
        private final List<String> lines = new ArrayList<>();
        private int scrollOffset;
        private int visibleLines;

        ClaimInfoScreen(OverlayElement element) {
            super(Component.literal(element.claimName().isBlank() ? "Claim Details" : element.claimName()));
            lines.add("Type: " + (element.adminPoi() ? "Crown Holding" : (isNpcKingdom(element) ? "Kingdom Claim" : "Player Claim")));
            lines.add("Owner: " + (element.adminPoi() ? "The Crown" : (element.ownerName().isBlank() ? "Unclaimed" : element.ownerName().replace("NPC Kingdom: ", ""))));
            lines.add(element.adminPoi()
                    ? (element.vassalized() ? "Status: Estate - income goes to liege" : "Status: Crown Estate - unclaimed")
                    : (element.vassalized() ? "Status: Vassalized — income goes to liege" : "Status: Independent"));
            if (element.vassalized() && !element.liegeName().isBlank()) lines.add("Liege: " + element.liegeName());
            lines.add("Dimension: " + DimensionNames.display(element.dimension()));
            lines.add("Core: X " + element.coreX() + ", Y " + element.coreY() + ", Z " + element.coreZ());
            lines.add("");
            if (element.adminPoi()) {
                lines.add("Configured output per 6-hour cycle:");
                if (element.outputs().isBlank()) {
                    lines.add("No resources configured");
                } else {
                    for (String entry : element.outputs().split(";")) {
                        String[] parts = entry.split("=", 2);
                        if (parts.length != 2) continue;
                        String itemId = parts[0];
                        String itemName = itemDisplayName(itemId);
                        String stored = storedAmount(element.storedOutputs(), itemId);
                        lines.add("• " + itemName + " × " + parts[1] + " per cycle (stored " + stored + ")");
                    }
                }
            } else {
                lines.add("Emerald income: 1 emerald per claimed chunk per 6-hour cycle");
                lines.add("Stored emeralds: " + element.balance());
            }
        }

        private static String itemDisplayName(String itemId) {
            try {
                net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.parse(itemId);
                net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
                if (item != net.minecraft.world.item.Items.AIR) return Component.translatable(item.getDescriptionId()).getString();
            } catch (Exception ignored) { }
            return itemId;
        }

        private static String storedAmount(String storedOutputs, String itemId) {
            if (storedOutputs != null && !storedOutputs.isBlank()) {
                for (String entry : storedOutputs.split(";")) {
                    String[] parts = entry.split("=", 2);
                    if (parts.length == 2 && parts[0].equals(itemId)) return parts[1];
                }
            }
            return "0";
        }

        @Override protected void init() {
            addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                    .bounds(this.width / 2 - 50, this.height - 38, 100, 20).build());
            visibleLines = Math.max(1, (this.height - 125) / 14);
            scrollOffset = Math.min(scrollOffset, Math.max(0, lines.size() - visibleLines));
        }

        @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            renderBackground(graphics, mouseX, mouseY, partialTick);
            int panelWidth = Math.min(430, this.width - 32);
            int panelLeft = (this.width - panelWidth) / 2;
            int panelTop = 36;
            int panelBottom = this.height - 48;
            graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelBottom, 0xF0181B20);
            graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font, "Claim information from the selected map region", this.width / 2, 25, 0xFFB8C0CA);
            int y = panelTop + 14;
            int end = Math.min(lines.size(), scrollOffset + visibleLines);
            for (int i = scrollOffset; i < end; i++) {
                String line = lines.get(i);
                int color = line.startsWith("Status: Neutral") ? 0xFFFFD56A
                        : (line.startsWith("Configured output") ? 0xFF8DE1A1 : 0xFFE5E8EC);
                graphics.drawString(this.font, line, panelLeft + 14, y, color, false);
                y += 14;
            }
            if (lines.size() > visibleLines) {
                graphics.drawCenteredString(this.font, "Mouse wheel to scroll", this.width / 2, panelBottom - 16, 0xFFB8C0CA);
            }
            super.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            int max = Math.max(0, lines.size() - visibleLines);
            scrollOffset = Math.max(0, Math.min(max, scrollOffset - (int)Math.signum(scrollY) * 3));
            return true;
        }

        @Override public void onClose() { Minecraft.getInstance().setScreen(null); }
    }

}
