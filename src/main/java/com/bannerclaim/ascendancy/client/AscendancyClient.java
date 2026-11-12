package com.bannerclaim.ascendancy.client;

import com.bannerclaim.ascendancy.ClassCatalog;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;
import java.util.*;

/** Art-directed custom canvas, not an inventory/menu widget layout.
 *  Concept graph nodes are explicitly PREVIEW ONLY until server skills exist.
 */
public final class AscendancyClient {
    private static final KeyMapping OPEN = new KeyMapping("key.ascendancy.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.ascendancy");
    // Kept unbound when Iron's is present: its existing wheel/cast mappings are reused.
    private static final boolean IRON_INSTALLED = net.neoforged.fml.ModList.get().isLoaded("irons_spellbooks");
    public static final KeyMapping WHEEL = new KeyMapping("key.ascendancy.wheel", InputConstants.Type.KEYSYM,
            IRON_INSTALLED ? GLFW.GLFW_KEY_UNKNOWN : GLFW.GLFW_KEY_V, "key.categories.ascendancy");
    // Independent of Iron's wheel integration; a dragon needs a remappable breath input.
    private static final KeyMapping DRAGON_BREATH = new KeyMapping(
        "key.ascendancy.dragon_breath", InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_B, "key.categories.ascendancy");
    public static final KeyMapping CAST = new KeyMapping("key.ascendancy.cast", InputConstants.Type.KEYSYM,
            IRON_INSTALLED ? GLFW.GLFW_KEY_UNKNOWN : GLFW.GLFW_KEY_R, "key.categories.ascendancy");
    @EventBusSubscriber(modid="bannerclaim", bus=EventBusSubscriber.Bus.MOD, value=Dist.CLIENT)
    public static final class ModEvents {
        @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) { e.register(OPEN); e.register(WHEEL); e.register(CAST); e.register(DRAGON_BREATH); }
    }
    @EventBusSubscriber(modid="bannerclaim", value=Dist.CLIENT)
    public static final class GameEvents {
        private static boolean breathHeld;
        private static int breathChargeTicks;
        @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) { ClientProgress.clear(); return; }
            WallLatchClient.tick(mc);
            PossessionInputClient.tick(mc);
            DragonGlideClient.tick(mc);
            if (OPEN.consumeClick() && mc.screen == null) {
                var snapshot = ClientProgress.snapshot();
                mc.setScreen(snapshot != null && "dragonborn".equals(snapshot.primary())
                    ? new DragonCodexScreen() : new VampireGraphScreen());
            }
            // Hold B to inhale, release to exhale. Only state transitions
            // create network commands; charge feedback is local and lightweight.
            var snapshot=ClientProgress.snapshot();
            boolean dragonborn=snapshot!=null && "dragonborn".equals(snapshot.primary());
            boolean down=dragonborn && mc.screen==null && mc.player.isAlive()
                && DRAGON_BREATH.isDown();
            if (down && !breathHeld) {
                mc.player.connection.sendCommand("ascendancy dragon breath");
                breathChargeTicks=0;
            } else if (!down && breathHeld && dragonborn) {
                mc.player.connection.sendCommand("ascendancy dragon breath");
            }
            breathHeld=down;
            if (down && ++breathChargeTicks%5==0) {
                int segments=Math.min(10,Math.max(0,breathChargeTicks)/6);
                String meter="BREATHCRAFT  ["+"|".repeat(segments)+".".repeat(10-segments)+"]";
                mc.player.displayClientMessage(Component.literal(meter),true);
            }
            if (mc.screen == null && !IRON_INSTALLED) {
                if (WHEEL.consumeClick()) UnifiedWheelClient.fallbackOpenPressed();
                if (CAST.consumeClick()) UnifiedWheelClient.fallbackCastPressed();
            }
        }
    }
    public static final class TreeScreen extends Screen {
        private static final ResourceLocation BACKDROP = ResourceLocation.fromNamespaceAndPath("ascendancy", "textures/gui/gothic_atmosphere.png");
        private static final int TEXT=0xFFEBD9D3, MUTED=0xFFB69BA1, GOLD=0xFFE7B98C, RED=0xFFFF8295;
        private static final String[] SECTORS={"PREDATION","DOMINATION","BLOODCRAFT","SURVIVAL","MONSTROSITY","SHADOW"};
        private static final int[] COLORS={0xFFE96A81,0xFFE2B476,0xFF71C5A4,0xFFC6B4C5,0xFF7EAEEB,0xFFBD82E8};
        private static final String[][] POWERS={
            {"Predator's Leap","Sanguine Senses","Hunter's Mark","Feral Shape"},
            {"Mesmerize","Borrowed Face","Body Possession","Blood Oath"},
            {"Blood Drain","Crimson Threads","Blood Sigil","Heart Rupture"},
            {"Night's Respite","Unnatural Regeneration","Coagulation","Undying Will"},
            {"Monstrous Strength","Bloodrush","Living Shield","Siege Breaker"},
            {"Shadow Cloak","Bat Form","Mist Form","Shadow Passage"}
        };
        private static final String[] ASC={"Nightstalker","Blood Sovereign","Dreadlord","Crimson Alchemist","Sanguine Oracle"};
        private static final String[] DESC={"Master of pursuit and the unseen strike","Ruler of living blood networks","Sovereign of enthralled servants","Architect of mutable flesh","Interpreter of blood and fate"};
        private final List<ClassCatalog.ClassDef> classes = new ArrayList<>(ClassCatalog.classes().values());
        private int classIndex=0, ascendancy=0, selectedSector=0, selectedRing=0, selectedStep=0;
        private boolean dragging=false, ascView=false, searching=false, showHelp=false;
        private String searchQuery="";
        private int hoveredSector=-1, hoveredRing=-1, hoveredStep=-1;
        private int hoveredX, hoveredY;
        private String statusMessage="Concept preview: nodes are not yet server-authoritative.";
        private double panX=0,panY=0,zoom=1, targetZoom=1, targetPanX=0,targetPanY=0;
        private long started=System.currentTimeMillis();
        private final Map<String, double[]> savedCameras = new HashMap<>();
        private int l,t,r,b,cx,cy;
        private record Point(double x,double y) {}
        public TreeScreen(){super(Component.literal("Ascendancy"));}
        private void command(String s){if(minecraft!=null&&minecraft.player!=null)minecraft.player.connection.sendCommand("ascendancy "+s);}
        private void bounds(){l=Math.max(160,(int)(width*.205));r=Math.min(width-175,(int)(width*.765));t=48;b=height-38;cx=(l+r)/2;cy=(t+b)/2;}
        private void panel(GuiGraphics g,int x,int y,int w,int h){
            g.fill(x,y,x+w,y+h,0xD9100C19);g.renderOutline(x,y,w,h,0xFF704251);
            g.fill(x+3,y+3,x+w-3,y+4,0x996E344B);g.fill(x+3,y+h-4,x+w-3,y+h-3,0x996E344B);
            for(int xx:new int[]{x+6,x+w-7})for(int yy:new int[]{y+6,y+h-7})g.fill(xx-2,yy-2,xx+2,yy+2,0xFFB07A80);
        }
        private void title(GuiGraphics g,String s,int x,int y,int color){g.drawCenteredString(font,s,x,y,color);}
        private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,x,y,color,false);}
        private static int alpha(int color,int a){return (Math.max(0,Math.min(255,a))<<24)|(color&0xFFFFFF);}
        private static void line(GuiGraphics g,int x1,int y1,int x2,int y2,int color){
            int steps=Math.max(1,Math.max(Math.abs(x2-x1),Math.abs(y2-y1))/3);
            for(int i=0;i<=steps;i++){int x=x1+(x2-x1)*i/steps,y=y1+(y2-y1)*i/steps;g.fill(x,y,x+2,y+2,color);}
        }
        private Point world(int sector,int ring,int step){
            double angle= -Math.PI/2+sector*Math.PI/3+(step-5)*.071+(ring%2)*.019;
            double rad=52+ring*43+step%2*3;
            return new Point(Math.cos(angle)*rad,Math.sin(angle)*rad);
        }
        private Point ascWorld(int sector,int ring,int step){
            double angle=-Math.PI/2+(sector-2)*.51+(step-4)*.065;
            double rad=48+ring*47;
            return new Point(Math.cos(angle)*rad,Math.sin(angle)*rad);
        }
        private int x(Point p){return (int)Math.round(cx+panX+p.x()*zoom);}
        private int y(Point p){return (int)Math.round(cy+panY+p.y()*zoom);}
        private void node(GuiGraphics g,int x,int y,int radius,int color,boolean major,boolean selected,long now){
            int rad=Math.max(3,radius);int pulse=(int)(16+12*Math.sin(now*.003+x*.03+y*.02));
            if(major||selected){g.fill(x-rad-5,y-rad-5,x+rad+5,y+rad+5,alpha(color,20+pulse));}
            g.fill(x-rad,y-rad,x+rad+1,y+rad+1,0xFF261925);
            g.renderOutline(x-rad,y-rad,rad*2+1,rad*2+1,selected?0xFFFFE5C4:color);
            if(major){g.fill(x-2,y-2,x+3,y+3,color);}
        }
        private void tree(GuiGraphics g,int mx,int my,long now){
            hoveredSector=-1;hoveredRing=-1;hoveredStep=-1;
            double nearest=Double.MAX_VALUE;
            int sectorCount=ascView?5:6,steps=ascView?9:11;
            if(mx>l+6&&mx<r-6&&my>t+6&&my<b-6){
                for(int s=0;s<sectorCount;s++)for(int ring=0;ring<4;ring++)for(int st=0;st<steps;st++){
                    Point p=ascView?ascWorld(s,ring,st):world(s,ring,st);
                    int xx=x(p), yy=y(p);
                    double d=Math.hypot(mx-xx,my-yy);
                    if(d<nearest){nearest=d;hoveredSector=s;hoveredRing=ring;hoveredStep=st;hoveredX=xx;hoveredY=yy;}
                }
                if(nearest>Math.max(9,11*zoom)){hoveredSector=-1;}
            }
            g.enableScissor(l+6,t+6,r-6,b-6);
            if(ascView){
                for(int s=0;s<5;s++)for(int ring=0;ring<4;ring++)for(int st=0;st<9;st++){
                    Point p=ascWorld(s,ring,st);int xx=x(p),yy=y(p);
                    if(ring>0){Point parent=ascWorld(s,ring-1,st);line(g,xx,yy,x(parent),y(parent),alpha(0xFFD16D88,100));}
                    if(st>0){Point prev=ascWorld(s,ring,st-1);line(g,xx,yy,x(prev),y(prev),alpha(0xFFD16D88,75));}
                    node(g,xx,yy,(int)Math.max(3,zoom*((st==4)?8:3)),0xFFD67D99,st==4,(selectedSector==s&&selectedRing==ring&&selectedStep==st)||(hoveredSector==s&&hoveredRing==ring&&hoveredStep==st),now);
                }
            }else{
                for(int s=0;s<6;s++)for(int ring=0;ring<4;ring++)for(int st=0;st<11;st++){
                    Point p=world(s,ring,st);int xx=x(p),yy=y(p);
                    if(ring>0){Point prev=world(s,ring-1,st);line(g,xx,yy,x(prev),y(prev),alpha(COLORS[s],100));}
                    if(st>0){Point prev=world(s,ring,st-1);line(g,xx,yy,x(prev),y(prev),alpha(COLORS[s],90));}
                    if(st==0&&ring==2){Point prev=world((s+5)%6,ring,10);line(g,xx,yy,x(prev),y(prev),alpha(COLORS[s],85));}
                    boolean major=st==5&&ring>=1;
                    node(g,xx,yy,(int)Math.max(3,zoom*(major?9:ring==3&&st%4==0?6:3)),COLORS[s],major,(selectedSector==s&&selectedRing==ring&&selectedStep==st)||(hoveredSector==s&&hoveredRing==ring&&hoveredStep==st),now);
                }
            }
            node(g,x(new Point(0,0)),y(new Point(0,0)),(int)(22*zoom),0xFFE897A6,true,false,now);
            g.disableScissor();
        }
        private void tooltip(GuiGraphics g,int mx,int my){
            if(hoveredSector<0||searching)return;
            String name=nodeName(hoveredSector,hoveredRing,hoveredStep);
            int w=Math.max(146,Math.min(236,name.length()*7+24));
            int xx=Math.min(r-w-8,Math.max(l+8,mx+14));
            int yy=Math.min(b-65,Math.max(t+10,my+12));
            g.fill(xx,yy,xx+w,yy+60,0xF31A101C);
            g.renderOutline(xx,yy,w,60,0xFFB4778A);
            label(g,name,xx+8,yy+7,0xFFFFDFD4);
            label(g,nodeType(hoveredRing,hoveredStep),xx+8,yy+22,0xFFE0A7BA);
            label(g,"Preview only - no points spent",xx+8,yy+40,MUTED);
        }
        private String nodeType(int ring,int step){
            if(step==5&&ring>0)return "Major ability";
            if(ring==3&&step%4==0)return "Keystone / notable";
            if(ring==0)return "Foundational trait";
            return ring==3?"Tertiary trait":"Secondary modifier";
        }
        private String nodeName(int sector,int ring,int step){
            if(ascView)return ASC[ascendancy]+" - "+nodeType(ring,step)+" "+(sector+1)+"."+(step+1);
            if(step==5&&ring>0)return POWERS[sector][Math.min(3,ring)];
            return SECTORS[sector]+" - "+nodeType(ring,step)+" "+(ring+1)+"."+(step+1);
        }
        private void centerOn(int sector,int ring,int step){
            Point p=ascView?ascWorld(sector,ring,step):world(sector,ring,step);
            targetPanX=-p.x()*targetZoom;targetPanY=-p.y()*targetZoom;
            selectedSector=sector;selectedRing=ring;selectedStep=step;
        }
        private boolean findNext(){
            if(searchQuery.isBlank())return false;
            String q=searchQuery.toLowerCase(Locale.ROOT);
            int sectors=ascView?5:6, steps=ascView?9:11;
            int total=sectors*4*steps;
            int current=(selectedSector*4+selectedRing)*steps+selectedStep;
            for(int offset=1;offset<=total;offset++){
                int index=(current+offset)%total;
                int sec=index/(4*steps),ring=index/steps%4,st=index%steps;
                if(nodeName(sec,ring,st).toLowerCase(Locale.ROOT).contains(q)){
                    centerOn(sec,ring,st);statusMessage="Found: "+nodeName(sec,ring,st);return true;
                }
            }
            statusMessage="No matching skill: "+searchQuery;return false;
        }
        private void setView(boolean next){
            savedCameras.put(ascView?"asc:"+ascendancy:"general:"+classIndex,new double[]{targetPanX,targetPanY,targetZoom});
            ascView=next;
            double[] cam=savedCameras.get(ascView?"asc:"+ascendancy:"general:"+classIndex);
            targetPanX=cam==null?0:cam[0];targetPanY=cam==null?0:cam[1];targetZoom=cam==null?1:cam[2];
            selectedSector=0;selectedRing=0;selectedStep=0;
        }
        private void classChange(int n){
            savedCameras.put(ascView?"asc:"+ascendancy:"general:"+classIndex,new double[]{targetPanX,targetPanY,targetZoom});
            classIndex=Math.floorMod(classIndex+n,classes.size());ascView=false;
            double[] cam=savedCameras.get("general:"+classIndex);
            targetPanX=cam==null?0:cam[0];targetPanY=cam==null?0:cam[1];targetZoom=cam==null?1:cam[2];
        }
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            bounds();long now=System.currentTimeMillis();
            panX+=(targetPanX-panX)*.22;panY+=(targetPanY-panY)*.22;zoom+=(targetZoom-zoom)*.22;
            g.blit(BACKDROP,0,0,0,0,width,height,1920,1080);
            g.fill(0,0,width,height,0x4D080710);
            panel(g,8,43,l-17,height-88);panel(g,r+8,43,width-r-16,height-88);
            panel(g,l+2,43,r-l-4,height-86);
            g.fill(l+5,t+5,r-5,b-5,0x5D100B18);
            tree(g,mx,my,now);
            tooltip(g,mx,my);
            title(g,"ASCENDANCY",width/2,9,0xFFFFD5D0);
            title(g,ascView?"THE "+ASC[ascendancy].toUpperCase(Locale.ROOT)+" ASCENDANCY":"GENERAL "+classes.get(classIndex).name().toUpperCase(Locale.ROOT)+" TREE",cx,29,GOLD);
            title(g,"VAMPIRE ORIGIN",l/2,60,RED);
            label(g,"CLASS",21,87,GOLD);
            label(g,"<  "+classes.get(classIndex).name()+"  >",21,103,TEXT);
            label(g,"Blood / Predation / Dominion",21,132,MUTED);
            label(g,"PROGRESSION",21,165,GOLD);
            label(g,"General Tree",21,185,TEXT);
            label(g,"Ascendancy: "+(ascView?ASC[ascendancy]:"Not chosen"),21,203,MUTED);
            label(g,"CORE SYSTEMS",21,239,GOLD);
            label(g,"Blood Saturation",21,260,TEXT);
            label(g,"Blood Reserve",21,283,TEXT);
            label(g,"Sunlight Exposure",21,306,TEXT);
            for(int i=0;i<3;i++){
                int y=270+i*23;int start=21,end=Math.max(90,l-26);
                g.fill(start,y,end,y+4,0xFF332332);
                g.fill(start,y,start+(int)((end-start)*(i==0?.68:i==1?.41:.12)),y+4,i==2?0xFFCC9A56:0xFFD76283);
            }
            label(g,"NODE LEGEND",21,348,GOLD);
            String[] legend={"Large node : new ability","Diamond : modifier","Small node : tertiary trait","Links : synergies","Cross-links : alternate routes"};
            for(int i=0;i<legend.length;i++)label(g,legend[i],21,369+i*19,MUTED);
            label(g,"VISUAL PROTOTYPE",21,height-109,RED);
            label(g,"Concept nodes are not",21,height-93,MUTED);
            label(g,"purchasable yet.",21,height-80,MUTED);
            int right=r+19;
            label(g,"ASCENDANCY",right,61,GOLD);
            for(int i=0;i<5;i++){
                int yy=84+i*28;g.fill(right-3,yy-4,width-23,yy+19,i==ascendancy?0xA15A253B:0x4B2B202A);
                if(i==ascendancy)g.renderOutline(right-3,yy-4,width-right-20,23,RED);
                label(g,(i==ascendancy?"> ":"  ")+ASC[i],right,yy,TEXT);
            }
            label(g,"SPECIALIZATION",right,248,GOLD);
            label(g,ASC[ascendancy],right,268,RED);
            label(g,"Exclusive archetype tree",right,289,MUTED);
            label(g,"Preview: "+(ascView?"OPEN":"CLOSED"),right,309,MUTED);
            label(g,"SELECTED NODE",right,349,GOLD);
            String skill=selectedName();
            label(g,skill.length()>23?skill.substring(0,22)+"...":skill,right,371,TEXT);
            label(g,"Discipline: "+(ascView?ASC[ascendancy]:SECTORS[selectedSector]),right,392,MUTED);
            label(g,"Ring "+(selectedRing+1)+" / Trait "+(selectedStep+1),right,412,MUTED);
            label(g,nodeType(selectedRing,selectedStep),right,430,GOLD);
            label(g,"DESIGN PREVIEW",right,455,RED);
            label(g,"Not yet server-backed",right,473,MUTED);
            label(g,"[A] Toggle tree",right,height-110,GOLD);
            label(g,"[R] Recenter",right,height-90,MUTED);
            label(g,"[F] Search   [H] Help",right,height-70,MUTED);
            if(searching){
                int bx=l+20,by=height-80;
                panel(g,bx,by,Math.min(330,r-l-40),52);
                label(g,"SEARCH SKILLS",bx+12,by+8,GOLD);
                label(g,searchQuery+((now/450)%2==0?"_":""),bx+12,by+27,TEXT);
            }
            if(showHelp){
                int bx=l+24,by=t+20;
                panel(g,bx,by,Math.min(390,r-l-48),114);
                String[] hints={"Drag: pan    Wheel: cursor zoom","F: search    Enter: next match","Double-click: center node    R: recenter","A: switch trees    H: hide help","Concept nodes cannot be purchased yet"};
                for(int i=0;i<hints.length;i++)label(g,hints[i],bx+12,by+12+i*19,i==4?RED:TEXT);
            }
            g.fill(l+3,height-33,r-3,height-10,0xF019101E);
            title(g,"DRAG PAN   |   WHEEL ZOOM   |   F SEARCH   |   A ASCENDANCY   |   R RECENTER   |   H HELP",cx,height-26,MUTED);
            super.render(g,mx,my,partial);
        }
        private String selectedName(){
            if(ascView)return selectedStep==4?"Ascendant Keystone":selectedRing==3?"Ascendant Trait":"Ascendant Power";
            if(selectedStep==5&&selectedRing>=1)return POWERS[selectedSector][Math.min(3,selectedRing)];
            return selectedRing==0?"Foundational Trait":selectedRing==3?"Tertiary Refinement":"Vampiric Modifier";
        }
        @Override public boolean mouseClicked(double mx,double my,int button){
            bounds();if(button!=0)return super.mouseClicked(mx,my,button);
            if(my>=80&&my<228&&mx>r+12){int a=(int)((my-80)/28);if(a>=0&&a<5){if(ascView)setView(false);ascendancy=a;if(ascView)setView(true);return true;}}
            if(my>=98&&my<=123&&mx<l-10){classChange(mx<l/2?-1:1);return true;}
            if(mx>l&&mx<r&&my>t&&my<b){
                double best=Double.MAX_VALUE;int bs=0,br=0,bt=0;
                for(int s=0;s<(ascView?5:6);s++)for(int ring=0;ring<4;ring++)for(int st=0;st<(ascView?9:11);st++){
                    Point p=ascView?ascWorld(s,ring,st):world(s,ring,st);
                    double d=Math.hypot(mx-x(p),my-y(p));if(d<best){best=d;bs=s;br=ring;bt=st;}
                }
                if(best<Math.max(9,11*zoom)){
                    long now=System.currentTimeMillis();
                    if(bs==lastClickSector&&br==lastClickRing&&bt==lastClickStep&&now-lastClickMs<340){centerOn(bs,br,bt);}
                    else {selectedSector=bs;selectedRing=br;selectedStep=bt;}
                    lastClickMs=now;lastClickSector=bs;lastClickRing=br;lastClickStep=bt;
                    return true;
                }
                dragging=true;return true;
            }
            return super.mouseClicked(mx,my,button);
        }
        @Override public boolean mouseDragged(double mx,double my,int button,double dx,double dy){
            if(dragging&&button==0){targetPanX+=dx;targetPanY+=dy;panX+=dx;panY+=dy;return true;}
            return super.mouseDragged(mx,my,button,dx,dy);
        }
        @Override public boolean mouseReleased(double mx,double my,int button){dragging=false;return super.mouseReleased(mx,my,button);}
        @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
            bounds();if(mx<l||mx>r||my<t||my>b)return super.mouseScrolled(mx,my,sx,sy);
            double old=targetZoom;targetZoom=Math.max(.38,Math.min(2.65,targetZoom*Math.pow(1.14,sy)));
            targetPanX=(mx-cx)-(mx-cx-targetPanX)*targetZoom/old;
            targetPanY=(my-cy)-(my-cy-targetPanY)*targetZoom/old;
            return true;
        }
        @Override public boolean charTyped(char codePoint,int modifiers){
            if(searching&&codePoint>=32&&codePoint!=127&&searchQuery.length()<55){searchQuery+=codePoint;return true;}
            return super.charTyped(codePoint,modifiers);
        }
        @Override public boolean keyPressed(int key,int scan,int mods){
            if(searching){
                if(key==GLFW.GLFW_KEY_ESCAPE){searching=false;return true;}
                if(key==GLFW.GLFW_KEY_BACKSPACE){if(!searchQuery.isEmpty())searchQuery=searchQuery.substring(0,searchQuery.length()-1);return true;}
                if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){findNext();return true;}
                return true;
            }
            if(key==GLFW.GLFW_KEY_F){searching=true;searchQuery="";return true;}
            if(key==GLFW.GLFW_KEY_H){showHelp=!showHelp;return true;}
            if(key==GLFW.GLFW_KEY_R){targetPanX=targetPanY=0;targetZoom=1;return true;}
            if(key==GLFW.GLFW_KEY_A){setView(!ascView);return true;}
            if(key==GLFW.GLFW_KEY_LEFT_BRACKET){classChange(-1);return true;}
            if(key==GLFW.GLFW_KEY_RIGHT_BRACKET){classChange(1);return true;}
            return super.keyPressed(key,scan,mods);
        }
        private long lastClickMs=0;
        private int lastClickSector=-1,lastClickRing=-1,lastClickStep=-1;
        @Override public boolean isPauseScreen(){return false;}
    }
}
