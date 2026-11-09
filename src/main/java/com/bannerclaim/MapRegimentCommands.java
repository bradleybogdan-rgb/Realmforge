package com.bannerclaim;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import xaero.map.gui.GuiMap;

/**
 * RTS selection and commands layered directly over Xaero World Map.
 * Selection is hit-tested against the exact rendered regiment LABEL, not
 * its geographic anchor. Right-click ground moves; double right-click attacks.
 * Right-click an actual regiment label to edit all currently selected units.
 */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class MapRegimentCommands {
    private MapRegimentCommands(){}
    private record Icon(PatrolSnapshot.Marker marker,int left,int top,int right,int bottom){
        double centerX(){return (left+right)*.5;}
        double centerY(){return (top+bottom)*.5;}
        boolean hit(double x,double y){
            return RegimentMapSelectionMath.labelHit(x,y,left,top,right,bottom,3);
        }
        boolean overlaps(double a,double b,double c,double d){
            return RegimentMapSelectionMath.labelOverlaps(a,b,c,d,left,top,right,bottom);
        }
    }
    private record PendingMove(int x,int y,int z,double px,double py,long at,
                               List<PatrolSnapshot.Marker> group){}
    private static final Map<String,Icon> visible=new LinkedHashMap<>();
    private static final Map<String,PatrolSnapshot.Marker> selection=new LinkedHashMap<>();
    private static boolean commandMode=true,dragging;
    private static double pressX,pressY,mouseX,mouseY;
    private static Screen lastMap;
    private static PendingMove pending;
    private static MapRegimentOrdersScreen menu;
    private static final long DOUBLE_CLICK_MS=285L;

    private static String key(PatrolSnapshot.Marker marker){
        return marker.dimension()+"|"+PatrolMapClick.stripPatrolLabel(marker.name());
    }
    static boolean commandMode(){return commandMode;}
    static void toggleMode(){
        commandMode=!commandMode;dragging=false;visible.clear();pending=null;menu=null;
    }
    static void clearSession(){
        selection.clear();visible.clear();dragging=false;lastMap=null;commandMode=true;
        pending=null;menu=null;
    }
    static void closeMenu(){menu=null;}
    /** Refresh the active inline Xaero menu after a battalion snapshot arrives. */
    static void refreshBattalionLabels(){
        if(menu!=null)menu.refreshBattalionLabels();
    }
    static void clearSelection(){
        selection.clear();dragging=false;pending=null;menu=null;
    }
    static List<PatrolSnapshot.Marker> selectedMarkers(){return List.copyOf(selection.values());}
    static int selectedCount(){return selection.size();}
    static boolean selected(PatrolSnapshot.Marker marker){
        return commandable(marker)&&selection.containsKey(key(marker));
    }
    static boolean commandable(PatrolSnapshot.Marker marker){
        return marker!=null && marker.color()==0xFF36D65A
            && marker.name().contains(" [") && marker.name().lastIndexOf(" (")>0
            && !marker.name().startsWith("BATTLEFIELD:")
            && !marker.name().startsWith("CONSTRUCTION:");
    }
    static void refreshMarkers(List<PatrolSnapshot.Marker> markers){
        Map<String,PatrolSnapshot.Marker> current=new LinkedHashMap<>();
        for(var m:markers)if(commandable(m))current.put(key(m),m);
        selection.keySet().retainAll(current.keySet());
        selection.replaceAll((name,old)->current.get(name));
        if(menu!=null)menu.refreshBattalionLabels();
    }
    /** Called after Xaero positions and sizes each regiment's visible label. */
    static void rendered(PatrolSnapshot.Marker marker,int left,int top,int right,int bottom){
        if(commandMode && Minecraft.getInstance().screen instanceof GuiMap && commandable(marker))
            visible.put(key(marker),new Icon(marker,left,top,right,bottom));
    }
    private static boolean modifier(int left,int right){
        Minecraft mc=Minecraft.getInstance();
        if(mc.getWindow()==null)return false;
        long window=mc.getWindow().getWindow();
        return GLFW.glfwGetKey(window,left)==GLFW.GLFW_PRESS
            ||GLFW.glfwGetKey(window,right)==GLFW.GLFW_PRESS;
    }
    private static boolean ctrl(){
        return modifier(GLFW.GLFW_KEY_LEFT_CONTROL,GLFW.GLFW_KEY_RIGHT_CONTROL);
    }
    private static boolean shift(){
        return modifier(GLFW.GLFW_KEY_LEFT_SHIFT,GLFW.GLFW_KEY_RIGHT_SHIFT);
    }
    private static boolean overWidget(Screen screen,double x,double y){
        for(var child:screen.children())
            if(child instanceof AbstractWidget widget && widget.visible
                && widget.isMouseOver(x,y))return true;
        return false;
    }
    private static Icon at(double x,double y){
        Icon nearest=null;double best=Double.MAX_VALUE;
        for(Icon icon:visible.values())if(icon.hit(x,y)){
            double dx=icon.centerX()-x,dy=icon.centerY()-y,d=dx*dx+dy*dy;
            if(d<best){best=d;nearest=icon;}
        }
        return nearest;
    }
    private static void flushPending(){
        if(pending==null)return;
        PendingMove move=pending;pending=null;
        PatrolMapClick.issueGroupAt(move.group(),"waypoint",move.x(),move.y(),move.z());
    }
    @SubscribeEvent public static void beforeRender(ScreenEvent.Render.Pre e){
        if(e.getScreen() instanceof GuiMap){
            if(lastMap!=e.getScreen()){
                lastMap=e.getScreen();dragging=false;pending=null;menu=null;
            }
            visible.clear();
        }
    }
    @SubscribeEvent public static void press(ScreenEvent.MouseButtonPressed.Pre e){
        Screen screen=e.getScreen();
        if(!(screen instanceof GuiMap map)||!commandMode
            ||PatrolMapClick.destinationPending()||shift())return;
        double x=e.getMouseX(),y=e.getMouseY();
        if(menu!=null){
            menu.click(x,y,e.getButton());
            e.setCanceled(true);
            return;
        }
        if(overWidget(screen,x,y))return;
        if(e.getButton()==GLFW.GLFW_MOUSE_BUTTON_LEFT){
            flushPending();dragging=true;pressX=mouseX=x;pressY=mouseY=y;
            e.setCanceled(true);
        }else if(e.getButton()==GLFW.GLFW_MOUSE_BUTTON_RIGHT && !selection.isEmpty()){
            e.setCanceled(true);
            Icon icon=at(x,y);
            if(icon!=null){
                flushPending();
                if(!selected(icon.marker())){
                    selection.clear();selection.put(key(icon.marker()),icon.marker());
                }
                menu=new MapRegimentOrdersScreen(screen,selectedMarkers(),(int)x,(int)y);
                return;
            }
            int[] pos=PatrolMapClick.mapCoordinates(map);
            if(pos==null)return;
            long now=System.currentTimeMillis();
            if(pending!=null && now-pending.at()<=DOUBLE_CLICK_MS
                && Math.hypot(x-pending.px(),y-pending.py())<=16.0
                && pending.group().stream().map(MapRegimentCommands::key).toList()
                    .equals(selectedMarkers().stream().map(MapRegimentCommands::key).toList())){
                pending=null;
                PatrolMapClick.issueGroupAt(selectedMarkers(),"attack_move",pos[0],pos[1],pos[2]);
            }else{
                flushPending();
                pending=new PendingMove(pos[0],pos[1],pos[2],x,y,now,selectedMarkers());
            }
        }
    }
    @SubscribeEvent public static void drag(ScreenEvent.MouseDragged.Pre e){
        if(!(e.getScreen() instanceof GuiMap)||!dragging
            ||e.getMouseButton()!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return;
        mouseX=e.getMouseX();mouseY=e.getMouseY();
        e.setCanceled(true);
    }
    @SubscribeEvent public static void release(ScreenEvent.MouseButtonReleased.Pre e){
        if(!(e.getScreen() instanceof GuiMap)||!commandMode
            ||PatrolMapClick.destinationPending()||shift())return;
        if(e.getButton()==GLFW.GLFW_MOUSE_BUTTON_RIGHT&&!selection.isEmpty()){
            e.setCanceled(true);return;
        }
        if(!dragging||e.getButton()!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return;
        dragging=false;mouseX=e.getMouseX();mouseY=e.getMouseY();
        boolean additive=ctrl();
        if(!additive)selection.clear();
        double minX=Math.min(pressX,mouseX),maxX=Math.max(pressX,mouseX);
        double minY=Math.min(pressY,mouseY),maxY=Math.max(pressY,mouseY);
        boolean box=(maxX-minX)>=8||(maxY-minY)>=8;
        if(box){
            for(Icon icon:visible.values())
                if(icon.overlaps(minX,minY,maxX,maxY))
                    selection.put(key(icon.marker()),icon.marker());
        }else{
            Icon icon=at(mouseX,mouseY);
            if(icon!=null){
                String name=key(icon.marker());
                if(additive&&selection.containsKey(name))selection.remove(name);
                else selection.put(name,icon.marker());
            }
        }
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null && !selection.isEmpty())
            mc.player.displayClientMessage(Component.literal(
                selection.size()+" regiment(s) selected"),true);
        e.setCanceled(true);
    }
    @SubscribeEvent public static void afterRender(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof GuiMap)||!commandMode)return;
        if(pending!=null && System.currentTimeMillis()-pending.at()>DOUBLE_CLICK_MS)
            flushPending();
        var g=e.getGuiGraphics();
        for(Icon icon:visible.values())if(selected(icon.marker()))
            g.renderOutline(icon.left()-2,icon.top()-2,
                icon.right()-icon.left()+4,icon.bottom()-icon.top()+4,0xFFFFFFFF);
        if(dragging){
            int x=(int)Math.floor(Math.min(pressX,mouseX)),
                y=(int)Math.floor(Math.min(pressY,mouseY));
            int w=Math.max(1,(int)Math.ceil(Math.abs(pressX-mouseX))),
                h=Math.max(1,(int)Math.ceil(Math.abs(pressY-mouseY)));
            g.fill(x,y,x+w,y+h,0x2860B9F4);
            g.renderOutline(x,y,w,h,0xFF9FD6FF);
        }
        if(!selection.isEmpty())
            g.drawString(Minecraft.getInstance().font,
                selection.size()+" REGIMENT(S) | RMB MOVE | RMB x2 ATTACK | RMB ON LABEL: ORDERS",
                12,e.getScreen().height-17,0xFFFFDEA3,true);
        if(menu!=null)menu.render(g,e.getMouseX(),e.getMouseY());
    }
}
