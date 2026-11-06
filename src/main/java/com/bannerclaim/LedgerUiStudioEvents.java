package com.bannerclaim;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** One input/render bridge for all Realmforge Ledger pages and submenus. */
// Retired: native Ledger/Menu API studio is no longer registered as a UI event handler.
public final class LedgerUiStudioEvents {
    private static final LedgerUiLiveEditor STUDIO=LedgerUiLiveEditor.shared();
    private LedgerUiStudioEvents(){}

    @SubscribeEvent public static void before(ScreenEvent.Render.Pre event){
        if(!LedgerUiLiveEditor.supports(event.getScreen()))return;
        STUDIO.attach(event.getScreen());
        // Scale the entire screen, including parchment, text, images and widgets.
        LedgerUiStudioWindow.push(event.getGuiGraphics(),event.getScreen());
    }
    @SubscribeEvent public static void after(ScreenEvent.Render.Post event){
        if(!LedgerUiLiveEditor.supports(event.getScreen()))return;
        STUDIO.drawOverlay(event.getGuiGraphics(),
            (int)LedgerUiStudioWindow.logicalX(event.getScreen(),event.getMouseX()),
            (int)LedgerUiStudioWindow.logicalY(event.getScreen(),event.getMouseY()));
        LedgerUiStudioWindow.pop(event.getGuiGraphics(),event.getScreen());
        // Unlike the menu, the resize grab handle stays a constant mouse-friendly size.
        LedgerUiStudioWindow.paint(event.getGuiGraphics(),event.getScreen(),event.getMouseX(),event.getMouseY());
        LedgerUiVisualQA.afterRender(event.getScreen());
    }
    @SubscribeEvent public static void pressed(ScreenEvent.MouseButtonPressed.Pre event){
        var screen=event.getScreen();
        if(!LedgerUiLiveEditor.supports(screen))return;
        double mx=event.getMouseX(),my=event.getMouseY();int button=event.getButton();
        if(button==0&&LedgerUiStudioWindow.studioButton(screen,mx,my)){
            if(STUDIO.editing())STUDIO.editing(false);
            else net.minecraft.client.Minecraft.getInstance().setScreen(
                new LedgerUiSettingsScreen(screen,()->STUDIO.editing(true)));
            event.setCanceled(true);return;
        }
        if(LedgerUiStudioWindow.begin(screen,mx,my,button)){
            event.setCanceled(true);return;
        }
        double logicalX=LedgerUiStudioWindow.logicalX(screen,mx);
        double logicalY=LedgerUiStudioWindow.logicalY(screen,my);
        // The studio entry renders inside the scaled canvas; hit-test in canvas coordinates.
        if(!STUDIO.editing()&&button==0&&logicalX>=screen.width-72
                &&logicalX<screen.width-7&&logicalY>=5&&logicalY<24){
            net.minecraft.client.Minecraft.getInstance().setScreen(new LedgerUiSettingsScreen(screen,()->STUDIO.editing(true)));
            event.setCanceled(true);return;
        }
        if(STUDIO.editing()&&STUDIO.onClick(screen,logicalX,logicalY,button)){
            event.setCanceled(true);return;
        }
        if(LedgerUiStudioWindow.supports(screen)&&LedgerUiStudioWindow.percent(screen)!=100){
            screen.mouseClicked(logicalX,logicalY,button);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void dragged(ScreenEvent.MouseDragged.Pre event){
        var screen=event.getScreen();
        if(!LedgerUiLiveEditor.supports(screen))return;
        if(LedgerUiStudioWindow.drag(screen,event.getMouseX(),event.getMouseY(),event.getMouseButton())){
            event.setCanceled(true);return;
        }
        double mx=LedgerUiStudioWindow.logicalX(screen,event.getMouseX());
        double my=LedgerUiStudioWindow.logicalY(screen,event.getMouseY());
        if(STUDIO.editing()&&STUDIO.onDrag(mx,my,event.getMouseButton())){
            event.setCanceled(true);return;
        }
        if(LedgerUiStudioWindow.supports(screen)&&LedgerUiStudioWindow.percent(screen)!=100){
            double scale=LedgerUiStudioWindow.scale(screen);
            screen.mouseDragged(mx,my,event.getMouseButton(),event.getDragX()/scale,event.getDragY()/scale);
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void released(ScreenEvent.MouseButtonReleased.Pre event){
        var screen=event.getScreen();
        if(!LedgerUiLiveEditor.supports(screen))return;
        if(LedgerUiStudioWindow.release(screen,event.getButton())){
            event.setCanceled(true);return;
        }
        if(STUDIO.editing()&&STUDIO.onRelease(event.getButton())){
            event.setCanceled(true);return;
        }
        if(LedgerUiStudioWindow.supports(screen)&&LedgerUiStudioWindow.percent(screen)!=100){
            screen.mouseReleased(LedgerUiStudioWindow.logicalX(screen,event.getMouseX()),
                LedgerUiStudioWindow.logicalY(screen,event.getMouseY()),event.getButton());
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void wheel(ScreenEvent.MouseScrolled.Pre event){
        var screen=event.getScreen();
        if(LedgerUiStudioWindow.supports(screen)&&LedgerUiStudioWindow.percent(screen)!=100){
            screen.mouseScrolled(LedgerUiStudioWindow.logicalX(screen,event.getMouseX()),
                LedgerUiStudioWindow.logicalY(screen,event.getMouseY()),
                event.getScrollDeltaX(),event.getScrollDeltaY());
            event.setCanceled(true);
        }
    }
    @SubscribeEvent public static void key(ScreenEvent.KeyPressed.Pre event){
        if(LedgerUiLiveEditor.supports(event.getScreen())
                &&event.getKeyCode()==org.lwjgl.glfw.GLFW.GLFW_KEY_F8
                &&(event.getModifiers()&org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL)!=0){
            LedgerUiVisualQA.request(event.getScreen());
            event.setCanceled(true);return;
        }
        if(LedgerUiLiveEditor.supports(event.getScreen())&&STUDIO.editing()
                &&STUDIO.onKey(event.getKeyCode(),event.getModifiers()))event.setCanceled(true);
    }
}
