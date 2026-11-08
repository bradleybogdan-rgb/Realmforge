package com.bannerclaim;

import java.util.ArrayList;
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
 * RTS-style regiment selection on Xaero World Map. Uses marker screen
 * coordinates from the actual Xaero renderer, not guessed map projections.
 *
 * In command mode: left click selects, left drag selects a rectangle, Ctrl
 * adds to selection, right click opens orders. Hold Shift to use Xaero's native
 * map controls, including panning and right-click claim inspection.
 */
@EventBusSubscriber(modid=BannerClaim.MODID,value=Dist.CLIENT)
public final class MapRegimentCommands {
    private MapRegimentCommands(){}
    private record Icon(PatrolSnapshot.Marker marker,double x,double y){}
    private static final Map<String,Icon> visible=new LinkedHashMap<>();
    private static final Map<String,PatrolSnapshot.Marker> selection=new LinkedHashMap<>();
    private static boolean commandMode=true,dragging;
    private static double pressX,pressY,mouseX,mouseY;
    private static Screen lastMap;

    private static String key(PatrolSnapshot.Marker marker){
        return marker.dimension()+"|"+PatrolMapClick.stripPatrolLabel(marker.name());
    }
    static boolean commandMode(){return commandMode;}
    static void toggleMode(){
        commandMode=!commandMode;dragging=false;visible.clear();
    }
    static void clearSession(){
        selection.clear();visible.clear();dragging=false;lastMap=null;commandMode=true;
    }
    static void clearSelection(){selection.clear();dragging=false;}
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
    }
    /** Called by Xaero overlay when the icon is actually drawn. */
    static void rendered(PatrolSnapshot.Marker marker,double x,double y){
        if(commandMode && Minecraft.getInstance().screen instanceof GuiMap && commandable(marker))
            visible.put(key(marker),new Icon(marker,x,y));
    }
    private static boolean modifier(int keyLeft,int keyRight){
        Minecraft mc=Minecraft.getInstance();
        if(mc.getWindow()==null)return false;
        long w=mc.getWindow().getWindow();
        return GLFW.glfwGetKey(w,keyLeft)==GLFW.GLFW_PRESS
            ||GLFW.glfwGetKey(w,keyRight)==GLFW.GLFW_PRESS;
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
        Icon nearest=null;
        double best=13*13;
        for(Icon icon:visible.values()){
            if(!RegimentMapSelectionMath.iconHit(x,y,icon.x(),icon.y(),13))continue;
            double dx=icon.x()-x,dy=icon.y()-y,d=dx*dx+dy*dy;
            if(d<=best){best=d;nearest=icon;}
        }
        return nearest;
    }
    @SubscribeEvent public static void beforeRender(ScreenEvent.Render.Pre e){
        if(e.getScreen() instanceof GuiMap){
            if(lastMap!=e.getScreen()){lastMap=e.getScreen();dragging=false;}
            visible.clear();
        }
    }
    @SubscribeEvent public static void press(ScreenEvent.MouseButtonPressed.Pre e){
        Screen screen=e.getScreen();
        if(!(screen instanceof GuiMap)||!commandMode
            ||PatrolMapClick.destinationPending()||shift())return;
        double x=e.getMouseX(),y=e.getMouseY();
        if(overWidget(screen,x,y))return;
        if(e.getButton()==GLFW.GLFW_MOUSE_BUTTON_LEFT){
            dragging=true;pressX=mouseX=x;pressY=mouseY=y;
            e.setCanceled(true);
        }else if(e.getButton()==GLFW.GLFW_MOUSE_BUTTON_RIGHT
                 && !selection.isEmpty()){
            // Right-clicking an actual claim/battle marker remains available via
            // Shift+right-click, or by toggling regiment command mode off.
            e.setCanceled(true);
            Minecraft.getInstance().setScreen(new MapRegimentOrdersScreen(screen,selectedMarkers()));
        }
    }
    @SubscribeEvent public static void drag(ScreenEvent.MouseDragged.Pre e){
        if(!(e.getScreen() instanceof GuiMap)||!dragging
            ||e.getMouseButton()!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return;
        mouseX=e.getMouseX();mouseY=e.getMouseY();
        e.setCanceled(true);
    }
    @SubscribeEvent public static void release(ScreenEvent.MouseButtonReleased.Pre e){
        if(!(e.getScreen() instanceof GuiMap)||!dragging
            ||e.getButton()!=GLFW.GLFW_MOUSE_BUTTON_LEFT)return;
        dragging=false;mouseX=e.getMouseX();mouseY=e.getMouseY();
        boolean additive=ctrl();
        if(!additive)selection.clear();
        double minX=Math.min(pressX,mouseX),maxX=Math.max(pressX,mouseX);
        double minY=Math.min(pressY,mouseY),maxY=Math.max(pressY,mouseY);
        boolean box=(maxX-minX)>=8||(maxY-minY)>=8;
        if(box){
            for(Icon icon:visible.values())
                if(RegimentMapSelectionMath.insideBox(pressX,pressY,
                    mouseX,mouseY,icon.x(),icon.y()))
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
                selection.size()+" regiment(s) selected — right-click for orders"),true);
        e.setCanceled(true);
    }
    @SubscribeEvent public static void afterRender(ScreenEvent.Render.Post e){
        if(!(e.getScreen() instanceof GuiMap)||!commandMode)return;
        var g=e.getGuiGraphics();
        for(Icon icon:visible.values())if(selected(icon.marker())){
            int x=(int)Math.round(icon.x()),y=(int)Math.round(icon.y());
            g.renderOutline(x-13,y-13,26,26,0xFFE8C178);
        }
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
                selection.size()+" REGIMENT(S) SELECTED | RIGHT-CLICK ORDERS | SHIFT: MAP",
                12,e.getScreen().height-17,0xFFFFDEA3,true);
    }
}
