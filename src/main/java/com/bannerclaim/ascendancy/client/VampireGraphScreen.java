package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.progression.VampireGraph;
import com.bannerclaim.ascendancy.progression.VampireWebDesign;
import com.bannerclaim.ascendancy.progression.VampireAugments;
import com.bannerclaim.ascendancy.progression.VampireGraph.Node;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** v0.10: real authored node graph; the server alone authorizes purchases.
 * Client never guesses ownership or point balance. Server feedback is delivered in chat.
 */
public final class VampireGraphScreen extends Screen {
    private static final ResourceLocation BACKDROP = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/gothic_atmosphere.png");
    private static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/ornate_frame.png");
    private static final ResourceLocation HEADER = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/header_ornament.png");
    private static final ResourceLocation[] CRESTS = new ResourceLocation[]{ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_predation.png"),ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_domination.png"),ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_bloodcraft.png"),ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_survival.png"),ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_monstrosity.png"),ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/crest_shadow.png")};
    private static final ResourceLocation WHEEL_ART = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/wheel_filagree.png");
    private static final ResourceLocation[] NODE_ART = new ResourceLocation[]{
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/node_ability.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/node_passive.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/node_tertiary.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/node_keystone.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/node_ascendancy.png")};
    private static int artIndex(VampireGraph.Kind kind){
        return switch(kind){case ABILITY -> 0;case TERTIARY -> 2;case KEYSTONE -> 3;case ASCENDANCY -> 4;default -> 1;};
    }
    private void nodeArt(GuiGraphics g,Node n,int x,int y,int diameter){
        int size=Math.max(12,diameter);
        g.blit(NODE_ART[artIndex(n.kind())],x-size/2,y-size/2,0,0,size,size,size,size);
    }
    private static final Map<String,ResourceLocation> ABILITY_ICONS = new HashMap<>();
    static {
        ABILITY_ICONS.put("predators_leap", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/predators_leap.png"));
        ABILITY_ICONS.put("mesmerize", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/mesmerize.png"));
        ABILITY_ICONS.put("blood_drain", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/blood_drain.png"));
        ABILITY_ICONS.put("monstrous_strength", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/monstrous_strength.png"));
        ABILITY_ICONS.put("bloodrush", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/bloodrush.png"));
        ABILITY_ICONS.put("night_senses", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/night_senses.png"));
        ABILITY_ICONS.put("wall_cling", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/wall_cling.png"));
        ABILITY_ICONS.put("soft_landing", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/soft_landing.png"));
        ABILITY_ICONS.put("target_pounce", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/target_pounce.png"));
        ABILITY_ICONS.put("bat_form", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/bat_form.png"));
        ABILITY_ICONS.put("heartbeat_tracking", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/heartbeat_tracking.png"));
        ABILITY_ICONS.put("patient_hunter", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/patient_hunter.png"));
        ABILITY_ICONS.put("command_thrall", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/command_thrall.png"));
        ABILITY_ICONS.put("borrowed_face", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/borrowed_face.png"));
        ABILITY_ICONS.put("shared_senses", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/shared_senses.png"));
        ABILITY_ICONS.put("body_possession", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/body_possession.png"));
        ABILITY_ICONS.put("lingering_command", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/lingering_command.png"));
        ABILITY_ICONS.put("blood_sigils", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/blood_sigils.png"));
        ABILITY_ICONS.put("elastic_vein", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/elastic_vein.png"));
        ABILITY_ICONS.put("crimson_threads", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/crimson_threads.png"));
        ABILITY_ICONS.put("heart_rupture", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/heart_rupture.png"));
        ABILITY_ICONS.put("sanguine_puppet", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/sanguine_puppet.png"));
        ABILITY_ICONS.put("measured_grip", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/measured_grip.png"));
        ABILITY_ICONS.put("impact_mastery", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/impact_mastery.png"));
        ABILITY_ICONS.put("corner_runner", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/corner_runner.png"));
        ABILITY_ICONS.put("controlled_hunger", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/controlled_hunger.png"));
        ABILITY_ICONS.put("gentle_hand", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/gentle_hand.png"));
        ABILITY_ICONS.put("living_shield", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/living_shield.png"));
        ABILITY_ICONS.put("kinetic_pounce", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/kinetic_pounce.png"));
        ABILITY_ICONS.put("rending_throw", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/rending_throw.png"));
        ABILITY_ICONS.put("mist_form", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/mist_form.png"));
        ABILITY_ICONS.put("shadow_anchor", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/shadow_anchor.png"));
        ABILITY_ICONS.put("uninvited", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/uninvited.png"));
        ABILITY_ICONS.put("silent_predator", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/silent_predator.png"));
        ABILITY_ICONS.put("apex_predator", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/apex_predator.png"));
        ABILITY_ICONS.put("sovereign_circulation", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/sovereign_circulation.png"));
        ABILITY_ICONS.put("apex_pursuit", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/apex_pursuit.png"));
        ABILITY_ICONS.put("between_heartbeats", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/between_heartbeats.png"));
        ABILITY_ICONS.put("crimson_dominion", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/crimson_dominion.png"));
        ABILITY_ICONS.put("royal_tribute", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/royal_tribute.png"));
        ABILITY_ICONS.put("dominion_of_will", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/dominion_of_will.png"));
        ABILITY_ICONS.put("empty_throne", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/empty_throne.png"));
        ABILITY_ICONS.put("living_crucible", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/living_crucible.png"));
        ABILITY_ICONS.put("hemal_construct", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/hemal_construct.png"));
        ABILITY_ICONS.put("echoes_of_tomorrow", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/echoes_of_tomorrow.png"));
        ABILITY_ICONS.put("fatebound", ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/abilities/fatebound.png"));
    }
    private static final ResourceLocation VAMPIRE_PORTRAIT = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/vampire_portrait.png");
    private void skillIcon(GuiGraphics g,Node n,int x,int y,int diameter) {
        ResourceLocation icon=ABILITY_ICONS.get(n.id());
        if(icon==null){nodeArt(g,n,x,y,diameter);return;}
        int size=Math.max(12,diameter);
        g.blit(icon,x-size/2,y-size/2,0,0,size,size,size,size);
    }
    private static final ResourceLocation HD_BACKDROP=ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/hd_backdrop_2560.png");
    private static final ResourceLocation HD_PANEL=ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/hd_panel_1024.png");
    private static final ResourceLocation HD_WHEEL=ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/hd_wheel_2048.png");
    private static final ResourceLocation[] HD_ASC = new ResourceLocation[]{
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/hd_asc_nightstalker.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/hd_asc_blood_sovereign.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/hd_asc_dreadlord.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/hd_asc_crimson_alchemist.png"),
        ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/hd_asc_sanguine_oracle.png")
    };
    // Approved HD art batch 01. These are actual transparent PNG assets shipped with the mod.
    private static final ResourceLocation ART_PANEL = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/panel_vampire_512x768.png");
    private static final ResourceLocation ART_ACTIVE = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/node_active_256.png");
    private static final ResourceLocation ART_PASSIVE = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/node_passive_256.png");
    private static final ResourceLocation ART_KEYSTONE = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/node_keystone_512.png");
    private static final ResourceLocation ART_DIVIDER = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/divider_512x128.png");
    private static final ResourceLocation ART_BUTTON = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/button_normal_512x128.png");
    private static final ResourceLocation ART_BUTTON_HOVER = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/button_hover_512x128.png");
    private static final ResourceLocation ART_BUTTON_PRESSED = ResourceLocation.fromNamespaceAndPath("ascendancy","textures/gui/button_pressed_512x128.png");

    private static ResourceLocation frameFor(Node n) {
        return switch (n.kind()) {
            case KEYSTONE, ASCENDANCY -> ART_KEYSTONE;
            case ABILITY -> ART_ACTIVE;
            default -> ART_PASSIVE;
        };
    }
    private void illustratedNode(GuiGraphics g, Node n, int x, int y, int diameter) {
        // The ENTIRE four-rank tertiary family is one large diamond, never four tiny nodes.
        if(n.kind()==VampireGraph.Kind.TERTIARY){nodeArt(g,n,x,y,Math.max(26,diameter));return;}
        int frameSize = Math.max(20, (int)(diameter * (n.kind() == VampireGraph.Kind.KEYSTONE ? 1.58 : 1.38)));
        ResourceLocation frame = frameFor(n);
        int textureSize = n.kind() == VampireGraph.Kind.KEYSTONE || n.kind() == VampireGraph.Kind.ASCENDANCY ? 512 : 256;
        g.blit(frame, x-frameSize/2, y-frameSize/2, 0, 0, frameSize, frameSize, textureSize, textureSize);
        // Keep the actual ability icon readable within the open center of the ornamental frame.
        int iconSize = Math.max(9, (int)(diameter * .59));
        skillIcon(g,n,x,y,iconSize);
    }
    private void artDivider(GuiGraphics g, int x, int y, int w) {
        if(w>18) g.blit(ART_DIVIDER,x,y,0,0,w,Math.min(19,Math.max(9,w/14)),512,128);
    }
    private void artButton(GuiGraphics g, int x, int y, int w, int h, boolean hover, boolean pressed, String title) {
        ResourceLocation tex=pressed?ART_BUTTON_PRESSED:(hover?ART_BUTTON_HOVER:ART_BUTTON);
        g.blit(tex,x,y,0,0,w,h,512,128);
        g.drawCenteredString(font,title,x+w/2,y+h/2-4,0xFFFFE5D3);
    }
    private static final String[] DISC={"predation","domination","bloodcraft","monstrosity","shadow"};
    private static final int[] PALETTE={0xFFED758B,0xFFE9BB7B,0xFF7ECBA7,0xFF86B7F4,0xFFC18BE9};
    private static final String[] ASC={"nightstalker","blood_sovereign","dreadlord","crimson_alchemist","sanguine_oracle"};
    private static final String[] NAMES={"Nightstalker","Blood Sovereign","Dreadlord","Crimson Alchemist","Sanguine Oracle"};
    private record Pos(double x,double y){}
    private final Map<String,Pos> positions=new LinkedHashMap<>();
    private final List<Node> general=new ArrayList<>(),ascNodes=new ArrayList<>();
    private Node selected,hovered;
    private int archetype=0;
    private boolean ascendancy=false,drag=false,search=false,help=false,confirm=false;
    private String query="",notice="Select a node to inspect. Purchases are validated by the server.";
    private double panX=0,panY=0,zoom=1,aimX=0,aimY=0,aimZoom=1;
    private int left,right,top,bottom,centerX,centerY;
    private final Map<String,double[]> cameras=new HashMap<>();
    public VampireGraphScreen(){
        super(Component.literal("Realmforge • Vampire Bloodweb II"));
        // Lay out each complete skill family on its own arterial direction.
        // Only rank-one tertiary IDs are drawn, with ranks 2-4 represented ON that diamond.
        for(Node n:VampireGraph.nodes()){
            if(!n.archetype().isEmpty())ascNodes.add(n);
            else general.add(n);
        }
        for(String discipline:DISC){
            List<VampireWebDesign.Skill> skills=VampireWebDesign.SKILLS.stream()
                    .filter(sk->sk.archetype().isBlank()&&discipline.equals(sk.branch())).toList();
            double base=-Math.PI/2+sector(discipline)*Math.PI*2/5;
            for(int i=0;i<skills.size();i++)placeSkill(skills.get(i),base+(i-1)*.40, false);
        }
        for(int group=0;group<ASC.length;group++){
            String slug=ASC[group];
            List<VampireWebDesign.Skill> skills=VampireWebDesign.SKILLS.stream()
                    .filter(sk->slug.equals(sk.archetype())).toList();
            for(int i=0;i<skills.size();i++)placeSkill(skills.get(i),-Math.PI/2+i*Math.PI*2/3,true);
        }
    }
    private void polar(String id,double degrees,double radius){
        positions.put(id,new Pos(Math.cos(degrees)*radius,Math.sin(degrees)*radius));
    }
    private void placeSkill(VampireWebDesign.Skill skill,double angle,boolean asc){
        polar(skill.id(),angle,asc?165:220);
        for(int k=0;k<skill.modifiers().size();k++)
            polar(skill.modifiers().get(k).id(),angle+(k-1)*.10,asc?305:360);
        for(int k=0;k<skill.tertiaries().size();k++)
            polar(VampireAugments.id(skill.id(),skill.tertiaries().get(k).id(),1),
                    angle+(k-2.5)*.060,asc?460:505);
    }
    private int sector(String s){for(int i=0;i<DISC.length;i++)if(DISC[i].equals(s))return i;return 0;}
    private void cmd(String value){if(minecraft!=null&&minecraft.player!=null)minecraft.player.connection.sendCommand("ascendancy "+value);}
    private double worldScale(){return Math.max(.30,Math.min((right-left-52)/1000.0,(bottom-top-52)/1000.0));}
    private void bounds(){
        int margin=Math.max(8,width/180);
        int lwidth=Math.max(150,(int)(width*.225));
        int rwidth=Math.max(180,(int)(width*.255));
        if(lwidth+rwidth>width*.64){lwidth=(int)(width*.27);rwidth=(int)(width*.31);}
        left=lwidth+margin;
        right=width-rwidth-margin;
        top=54;bottom=height-42;
        centerX=(left+right)/2;centerY=(top+bottom)/2;
    }
    private int sx(Pos p){return (int)Math.round(centerX+panX+p.x()*zoom*worldScale());}
    private int sy(Pos p){return (int)Math.round(centerY+panY+p.y()*zoom*worldScale());}
    private void fittedText(GuiGraphics g,String value,int x,int y,int maxWidth,int color){
        if(maxWidth<12)return;
        g.drawString(font,font.plainSubstrByWidth(value,maxWidth),x,y,color,false);
    }
    private void framedLabel(GuiGraphics g,String title,int x,int y,int w){
        g.fill(x,y,x+w,y+17,0xCC421B2D);
        g.fill(x,y+16,x+w,y+17,0xFFB57B62);
        g.drawCenteredString(font,title,x+w/2,y+4,0xFFFFD9B3);
    }
    private void text(GuiGraphics g,String value,int x,int y,int color){g.drawString(font,value,x,y,color,false);}
    private void panel(GuiGraphics g,int x,int y,int w,int h){
        if(w<46||h<46)return;
        g.fill(x+7,y+7,x+w-7,y+h-7,0xF1131019);
        // Nine-slice: preserve original high-resolution corner detail at any panel size.
        int c=Math.min(34,Math.min(w,h)/4);
        int srcX=88,srcY=104,texW=512,texH=768;
        g.blit(ART_PANEL,x,y,0,0,c,c,texW,texH);
        g.blit(ART_PANEL,x+w-c,y,texW-srcX,0,c,c,texW,texH);
        g.blit(ART_PANEL,x,y+h-c,0,texH-srcY,c,c,texW,texH);
        g.blit(ART_PANEL,x+w-c,y+h-c,texW-srcX,texH-srcY,c,c,texW,texH);
        g.blit(ART_PANEL,x+c,y,w-2*c,c,srcX,0,texW-2*srcX,srcY,texW,texH);
        g.blit(ART_PANEL,x+c,y+h-c,w-2*c,c,srcX,texH-srcY,texW-2*srcX,srcY,texW,texH);
        g.blit(ART_PANEL,x,y+c,c,h-2*c,0,srcY,srcX,texH-2*srcY,texW,texH);
        g.blit(ART_PANEL,x+w-c,y+c,c,h-2*c,texW-srcX,srcY,srcX,texH-2*srcY,texW,texH);
    }
    private void crest(GuiGraphics g,int discipline,int x,int y,int size){
        g.blit(CRESTS[discipline>=3?discipline+1:discipline],x-size/2,y-size/2,0,0,size,size,size,size);
    }
    private void link(GuiGraphics g,int x1,int y1,int x2,int y2,int color){
        int count=Math.max(1,(int)Math.hypot(x2-x1,y2-y1)/3);
        boolean illuminated=color==0xFFFFA7C2;
        double phase=(System.currentTimeMillis()%2200L)/2200.0;
        for(int i=0;i<=count;i++){
            double t=i/(double)count;
            int x=(int)Math.round(x1+(x2-x1)*t),y=(int)Math.round(y1+(y2-y1)*t);
            g.fill(x,y,x+2,y+2,color);
            if(illuminated){
                double distance=Math.abs(t-phase);
                distance=Math.min(distance,1.0-distance);
                if(distance<.085)g.fill(x-2,y-2,x+4,y+4,distance<.03?0xFFFFF0D5:0xAFFF9FB9);
            }
        }
    }
    private boolean visible(Node n){
        VampireAugments.Key key=VampireAugments.parse(n.id());
        if(key!=null&&key.tier()!=1)return false; // rank upgrade never introduces a tiny diamond
        return ascendancy?n.archetype().equals(ASC[archetype]):n.archetype().isEmpty();
    }
    private List<Node> shown(){return ascendancy?ascNodes:general;}
    private void changeView(boolean next){confirm=false;cameras.put(ascendancy?"asc:"+archetype:"general",new double[]{aimX,aimY,aimZoom});ascendancy=next;double[] c=cameras.get(ascendancy?"asc:"+archetype:"general");aimX=c==null?0:c[0];aimY=c==null?0:c[1];aimZoom=c==null?1:c[2];selected=null;}
    private void center(Node n){Pos p=positions.get(n.id());if(p!=null){aimX=-p.x()*aimZoom*worldScale();aimY=-p.y()*aimZoom*worldScale();selected=n;}}
    public void onProgressUpdated(){
        if (selected != null && ClientProgress.owns(selected.id())) confirm=false;
    }
    private String nextPurchaseId(Node n){
        VampireAugments.Key key=VampireAugments.parse(n.id());
        if(key==null)return n.id();
        var snap=ClientProgress.snapshot();
        int current=snap==null?0:VampireAugments.level(ClientProgress.unlockedSet(),key.owner(),key.family());
        return VampireAugments.id(key.owner(),key.family(),Math.min(4,current+1));
    }
    private String purchaseReason(Node shown){
        var snap=ClientProgress.snapshot();
        if(snap==null)return "Waiting for server progression...";
        VampireAugments.Key key=VampireAugments.parse(shown.id());
        if(key!=null){
            int owned=VampireAugments.level(ClientProgress.unlockedSet(),key.owner(),key.family());
            if(owned>=4)return "MAXIMUM RANK 4/4";
            if(owned==0){
                var design=VampireWebDesign.skill(key.owner());
                if(design!=null&&design.modifiers().stream().noneMatch(m->ClientProgress.owns(m.id())))
                    return "Choose the skill's behavioral modifier first";
                if(design!=null){
                    int distinct=0;
                    for(var f:design.tertiaries())if(VampireAugments.level(ClientProgress.unlockedSet(),key.owner(),f.id())>0)distinct++;
                    if(distinct>=2)return "Only two tertiary diamonds per skill";
                }
            }
        }
        Node n=VampireGraph.get(nextPurchaseId(shown));
        if(n==null)return "Skill no longer exists on the server";
        if(!"vampire".equals(snap.primary()))return "Choose Vampire before investing";
        if(snap.unlocked().contains(n.id()))return "Already unlocked";
        if(!n.archetype().isEmpty() && !n.archetype().equals(snap.archetype()))return "Requires exclusive " + n.archetype() + " Ascendancy";
        if(snap.points()<n.cost())return "Not enough skill points";
        for(String id:n.allParents())if(!snap.unlocked().contains(id))return "Requires " + id;
        if(!n.anyParent().isEmpty() && n.anyParent().stream().noneMatch(snap.unlocked()::contains))return "Requires one linked prerequisite";
        for(String id:n.excludes())if(snap.unlocked().contains(id))return "Excluded by " + id;
        return "AVAILABLE";
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        bounds();panX+=(aimX-panX)*.24;panY+=(aimY-panY)*.24;zoom+=(aimZoom-zoom)*.24;
        g.blit(HD_BACKDROP,0,0,0,0,width,height,2560,1440);
        g.fill(0,0,width,height,0x6609060D);
        int lx=9,lw=left-17, rx=right+8,rw=width-rx-9;
        panel(g,lx,44,lw,height-90);
        panel(g,left+2,44,right-left-4,height-90);
        panel(g,rx,44,rw,height-90);
        g.blit(HEADER,Math.max(0,width/2-420),0,0,0,Math.min(840,width),48,1024,110);
        g.drawCenteredString(font,"A S C E N D A N C Y",width/2,12,0xFFFFD3B3);
        g.drawCenteredString(font,ascendancy?"ASCENDANCY • "+NAMES[archetype].toUpperCase(Locale.ROOT)+" • THREE PATHS":"BLOODWEB II • FIVE BRANCHES • THREE SKILLS EACH",centerX,31,0xFFF0C399);
        var snap=ClientProgress.snapshot();
        // Tree panel: all world-space content clipped inside dedicated viewport.
        hovered=null;double best=Double.MAX_VALUE;
        if(mx>left&&mx<right&&my>top&&my<bottom)for(Node n:shown())if(visible(n)){
            Pos p=positions.get(n.id());double dist=Math.hypot(mx-sx(p),my-sy(p));
            if(dist<best){best=dist;hovered=n;}
        }
        if(best>Math.max(11,20*zoom))hovered=null;
        g.enableScissor(left+6,top+8,right-6,bottom-4);
        int wheelSize=(int)(Math.min(right-left,bottom-top)*.94*zoom);
        if(wheelSize>40)g.blit(HD_WHEEL,centerX+(int)panX-wheelSize/2,centerY+(int)panY-wheelSize/2,0,0,wheelSize,wheelSize,2048,2048);
        for(Node n:shown())if(visible(n)){
            Pos p=positions.get(n.id());
            List<String> parents=new ArrayList<>(n.anyParent());parents.addAll(n.allParents());
            for(String id:parents){Node parent=VampireGraph.get(id);if(parent==null||!visible(parent))continue;
                Pos q=positions.get(id);if(q!=null)link(g,sx(p),sy(p),sx(q),sy(q),ClientProgress.owns(n.id())&&ClientProgress.owns(id)?0xFFFFA7C2:0x886A4558);
            }
        }
        for(Node n:shown())if(visible(n)){
            Pos p=positions.get(n.id());int x=sx(p),y=sy(p);
            if(x<left-50||x>right+50||y<top-50||y>bottom+50)continue;
            boolean major=n.kind()==VampireGraph.Kind.ABILITY||n.kind()==VampireGraph.Kind.ASCENDANCY||n.kind()==VampireGraph.Kind.KEYSTONE;
            VampireAugments.Key ter=VampireAugments.parse(n.id());
            int rank=ter==null?0:VampireAugments.level(ClientProgress.unlockedSet(),ter.owner(),ter.family());
            boolean owned=ter==null?ClientProgress.owns(n.id()):rank>0;
            boolean available="AVAILABLE".equals(purchaseReason(n));
            int diameter=Math.max(16,Math.min(70,(int)((major?44:n.kind()==VampireGraph.Kind.TERTIARY?42:32)*zoom)));
            int rad=diameter/2;
            if(owned){double pulse=.5+.5*Math.sin(System.currentTimeMillis()/500.0+(x+y)*.013);
                int alpha=(int)(48+40*pulse);
                g.fill(x-rad-5,y-rad-5,x+rad+6,y+rad+6,(alpha<<24)|0x00D96685);
            }
            illustratedNode(g,n,x,y,diameter);
            if(ter!=null)g.drawCenteredString(font,rank+"/4",x,y-4,rank>0?0xFFFFE7B8:0xFFE0CFDC);
            if(n==selected||n==hovered)g.renderOutline(x-rad-3,y-rad-3,diameter+6,diameter+6,0xFFFFD69B);
            if(!owned&&!available)g.fill(x-rad,y-rad,x+rad,y+rad,0x99220D1C);
            if(owned)g.fill(x-3,y+rad-4,x+4,y+rad+2,0xFFFFDBA6);
        }
        g.disableScissor();
        fittedText(g,snap==null?"CONNECTING...":"POINTS "+snap.points()+"     OWNED "+snap.unlocked().size(),left+18,61,right-left-35,0xFFFFD9B3);
        // Character left panel, proportional composition. No elements painted over the portrait.
        int ix=lx+19,iw=lw-38;
        framedLabel(g,"VAMPIRE",ix,61,iw);
        artDivider(g,ix,80,iw);
        int portraitTop=88;
        int portraitHeight=Math.max(70,Math.min((int)((height-145)*.39),255));
        g.enableScissor(ix,portraitTop,ix+iw,portraitTop+portraitHeight);
        g.blit(VAMPIRE_PORTRAIT,ix,portraitTop,0,0,iw,portraitHeight,480,640);
        g.disableScissor();
        g.renderOutline(ix,portraitTop,iw,portraitHeight,0xFFB87966);
        int y=portraitTop+portraitHeight+12;
        fittedText(g,snap==null?"BLOOD  -- / 100":"BLOOD  "+snap.blood()+" / 100",ix,y,iw,0xFFFFB8BA);
        int blood=(snap==null?0:Math.max(0,Math.min(100,snap.blood())));
        g.fill(ix,y+15,ix+iw,y+23,0xFF361C2E);
        g.fill(ix+2,y+17,ix+2+(iw-4)*blood/100,y+21,0xFFE24F76);
        y+=37;
        if(snap!=null)fittedText(g,"SKILL POINTS   "+snap.points(),ix,y,iw,0xFFFFD6A3);
        y+=23;
        framedLabel(g,"DISCIPLINES",ix,y,iw);
        artDivider(g,ix,y+17,iw);
        y+=23;
        int gap=Math.max(17,Math.min(26,(height-y-74)/5));
        for(int i=0;i<DISC.length&&y+gap<height-55;i++){
            crest(g,i,ix+11,y+9,Math.min(20,gap));
            fittedText(g,DISC[i].toUpperCase(Locale.ROOT),ix+27,y+5,iw-29,PALETTE[i]);
            y+=gap;
        }
        // Inspector panel: Ascendancy cards and selected skill occupy separate vertical areas.
        int sx=rx+16,sw=rw-32;
        framedLabel(g,"ASCENDANCY PATHS",sx,61,sw);
        artDivider(g,sx,79,sw);
        int cardHeight=Math.max(21,Math.min(42,(height-450)/5));
        int cardTop=85;
        for(int i=0;i<ASC.length;i++){
            int yy=cardTop+i*(cardHeight+4);
            if(yy+cardHeight>=height-235)break;
            g.blit(HD_ASC[i],sx,yy,0,0,sw,cardHeight,512,256);
            if(i==archetype)g.renderOutline(sx,yy,sw,cardHeight,0xFFFFC48E);
            fittedText(g,(i==archetype?"> ":"")+NAMES[i],sx+Math.min(48,sw/3),yy+Math.max(5,cardHeight/2-5),sw-Math.min(53,sw/3),0xFFFFE2CF);
        }
        int detailTop=Math.max(cardTop+5*(cardHeight+4)+12,(int)(height*.51));
        detailTop=Math.min(detailTop,height-152);
        framedLabel(g,"SELECTED SKILL",sx,detailTop,sw);
        artDivider(g,sx,detailTop+17,sw);
        int tx=detailTop+24;
        if(selected==null){fittedText(g,"Select a node to see details",sx,tx,sw,0xFFCCAABB);}
        else {
            int iconSize=Math.max(32,Math.min(82,sw/3));
            illustratedNode(g,selected,sx+iconSize/2,tx+iconSize/2,iconSize);
            fittedText(g,VampireGraph.displayTitle(selected,ClientProgress.unlockedSet()),sx+iconSize+6,tx+4,sw-iconSize-6,0xFFFFDEBB);
            VampireAugments.Key inspect=VampireAugments.parse(selected.id());
            int inspectRank=inspect==null||snap==null?0:VampireAugments.level(ClientProgress.unlockedSet(),inspect.owner(),inspect.family());
            fittedText(g,selected.kind().name()+(inspect==null?"":"   LEVEL "+inspectRank+"/4")+"   "+selected.cost()+" POINTS",sx+iconSize+6,tx+19,sw-iconSize-6,0xFFCEA8B1);
            tx+=iconSize+12;
            String desc=VampireGraph.displayEffect(selected,ClientProgress.unlockedSet());
            int at=0, maxChars=Math.max(13,(sw-6)/6);
            for(int i=0;i<4&&at<desc.length();i++){
                int end=Math.min(desc.length(),at+maxChars);
                if(end<desc.length()){int space=desc.lastIndexOf(' ',end);if(space>at)end=space;}
                fittedText(g,desc.substring(at,end).trim(),sx,tx+i*14,sw,0xFFE3CCD0);
                at=end;while(at<desc.length()&&desc.charAt(at)==' ')at++;
            }
            tx+=64;
            fittedText(g,purchaseReason(selected),sx,tx,sw,0xFFFF9EAD);
            tx+=23;
            if(tx+21<height-55){
                artButton(g,sx,tx,sw,26,mx>=sx&&mx<sx+sw&&my>=tx&&my<tx+26,confirm,confirm?"ENTER TO CONFIRM":"ENTER TO PURCHASE");
            }
        }
        if(hovered!=null){int xx=Math.max(left+12,Math.min(right-175,mx+14)),yy=Math.max(top+12,Math.min(bottom-40,my+14));panel(g,xx,yy,166,34);text(g,trim(VampireGraph.displayTitle(hovered,ClientProgress.unlockedSet()),23),xx+7,yy+6,0xFFFFD9D4);text(g,hovered.kind().name(),xx+7,yy+20,0xFFDBA4B3);}
        if(search){panel(g,left+20,bottom-70,Math.min(360,right-left-40),55);text(g,"SEARCH REAL SKILL NAMES",left+31,bottom-60,0xFFF0C399);text(g,query+"_",left+31,bottom-38,0xFFFFE0D8);}
        if(help){panel(g,left+22,top+20,Math.min(385,right-left-44),105);String[] h={"Drag to pan | Mouse wheel to zoom","Click skill | Enter to request purchase","I inspect | P server status | F search","A tree switch | R recenter | H help","G Feed | V Drain | B Rupture | J Leap | X Rush | C Grab"};for(int i=0;i<h.length;i++)text(g,h[i],left+33,top+32+i*17,0xFFFFD7D0);}
        g.fill(left+3,height-35,right-3,height-11,0xEF1A101D);
        g.drawCenteredString(font,"DRAG PAN   |   SCROLL ZOOM   |   ENTER PURCHASE   |   F SEARCH   |   A ASCENDANCY",centerX,height-28,0xFFE0B7B7);
        super.render(g,mx,my,partial);
    }
    private static boolean playable(String id) {
        return "blood_drain".equals(id) || "heart_rupture".equals(id) || "predators_leap".equals(id)
                || "bloodrush".equals(id) || "monstrous_strength".equals(id);
    }
    private static String trim(String s,int max){return s.length()>max?s.substring(0,max-3)+"...":s;}
    @Override public boolean mouseClicked(double mx,double my,int button){bounds();if(button!=0)return super.mouseClicked(mx,my,button);
        if(mx>right+12&&my>=85&&my<Math.min(height-235,85+5*(Math.max(21,Math.min(42,(height-450)/5))+4))){int i=(int)((my-85)/(Math.max(21,Math.min(42,(height-450)/5))+4));if(i>=0&&i<5){if(ascendancy)changeView(false);archetype=i;changeView(true);return true;}}
        if(mx>left&&mx<right&&my>top&&my<bottom){Node nearest=null;double dmin=Double.MAX_VALUE;for(Node n:shown())if(visible(n)){Pos p=positions.get(n.id());if(p==null)continue;double d=Math.hypot(mx-sx(p),my-sy(p));if(d<dmin){nearest=n;dmin=d;}}if(dmin<Math.max(12,22*zoom)){selected=nearest;confirm=false;return true;}drag=true;return true;}
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(drag&&button==0){aimX+=dx;aimY+=dy;panX+=dx;panY+=dy;return true;}return super.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean mouseReleased(double x,double y,int button){drag=false;return super.mouseReleased(x,y,button);}
    @Override public boolean mouseScrolled(double x,double y,double sx,double sy){bounds();if(x<left||x>right||y<top||y>bottom)return super.mouseScrolled(x,y,sx,sy);double old=aimZoom;aimZoom=Math.max(.4,Math.min(3,aimZoom*Math.pow(1.14,sy)));aimX=(x-centerX)-(x-centerX-aimX)*aimZoom/old;aimY=(y-centerY)-(y-centerY-aimY)*aimZoom/old;return true;}
    @Override public boolean charTyped(char cp,int modifiers){if(search&&cp>=32&&cp!=127&&query.length()<60){query+=cp;return true;}return super.charTyped(cp,modifiers);}
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(search){if(key==GLFW.GLFW_KEY_ESCAPE){search=false;return true;}if(key==GLFW.GLFW_KEY_BACKSPACE){if(!query.isEmpty())query=query.substring(0,query.length()-1);return true;}if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){for(Node n:VampireGraph.nodes())if(visible(n)&&(VampireGraph.displayTitle(n,ClientProgress.unlockedSet()).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))||n.id().contains(query.toLowerCase(Locale.ROOT)))){if(!n.archetype().isEmpty()){archetype=Arrays.asList(ASC).indexOf(n.archetype());if(!ascendancy)changeView(true);}else if(ascendancy)changeView(false);center(n);break;}search=false;return true;}return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE && confirm){confirm=false;return true;}
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){
            if(selected!=null && "AVAILABLE".equals(purchaseReason(selected))){
                if(confirm){cmd("unlock "+nextPurchaseId(selected));confirm=false;notice="Purchase requested; awaiting server confirmation.";}
                else confirm=true;
            }
            return true;
        }
        if(key==GLFW.GLFW_KEY_I){if(selected!=null)cmd("inspect "+selected.id());return true;}
        if(key==GLFW.GLFW_KEY_P){cmd("status");return true;}
        if(key==GLFW.GLFW_KEY_A){confirm=false;changeView(!ascendancy);return true;}
        if(key==GLFW.GLFW_KEY_R){aimX=aimY=0;aimZoom=1;return true;}
        if(key==GLFW.GLFW_KEY_H){help=!help;return true;}
        if(key==GLFW.GLFW_KEY_F){search=true;query="";return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean isPauseScreen(){return false;}
}
