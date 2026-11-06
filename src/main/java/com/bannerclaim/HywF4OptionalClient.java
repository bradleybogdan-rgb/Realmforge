package com.bannerclaim;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;

/** Optional, reflection-only HYW F4 UI bridge. Never loads HYW in vanilla setups. */
public final class HywF4OptionalClient {
    private static final String HOTKEYS="ydmsama.hundred_years_war.client.freecam.config.keys.HotKeyManager";
    private static final String SELECTION="ydmsama.hundred_years_war.client.freecam.selection.SelectionHandler";
    private static final String FREECAM="ydmsama.hundred_years_war.client.freecam.Freecam";
    private HywF4OptionalClient() {}
    private static Object call(String className,String name,Object instance,Class<?>[] signature,Object... args){
        try {
            Class<?> type=Class.forName(className,false,HywF4OptionalClient.class.getClassLoader());
            Method method=type.getMethod(name,signature);
            return method.invoke(Modifier.isStatic(method.getModifiers())?null:instance,args);
        } catch (ReflectiveOperationException | LinkageError ignored) {return null;}
    }
    private static boolean truth(Object value){return Boolean.TRUE.equals(value);}
    public static boolean enabled(){return truth(call(FREECAM,"isEnabled",null,new Class<?>[0]));}
    public static boolean buildMode(){return truth(call(HOTKEYS,"isBuildModeEnabled",null,new Class<?>[0]));}
    public static boolean soldiersSelected(){
        Object handler=call(SELECTION,"getInstance",null,new Class<?>[0]);
        Object selection=handler==null?null:call(SELECTION,"getSelectedEntities",handler,new Class<?>[0]);
        return selection instanceof java.util.Collection<?> items && !items.isEmpty();
    }
    public static KeyMapping binding(String getter){
        Object value=call(HOTKEYS,getter,null,new Class<?>[0]);
        return value instanceof KeyMapping key?key:null;
    }
    public static boolean matches(String getter,InputConstants.Key pressed){
        KeyMapping key=binding(getter);
        return key!=null && key.getKey().equals(pressed);
    }
    public static void active(String command){call(HOTKEYS,"setCurrentActive",null,new Class<?>[]{String.class},command);}
    public static boolean queue(){return truth(call(HOTKEYS,"getQueueMode",null,new Class<?>[0]));}
}
