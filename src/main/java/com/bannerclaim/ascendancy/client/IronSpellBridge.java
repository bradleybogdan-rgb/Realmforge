package com.bannerclaim.ascendancy.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

/** Optional Iron's Spells 3.16.x adapter. No hard linkage: Ascendancy still loads without Iron's. */
public final class IronSpellBridge {
    private IronSpellBridge() {}
    public record KnownSpell(String id, String label, ResourceLocation icon, int index) {}
    private static boolean present() { return ModList.get()!=null && ModList.get().isLoaded("irons_spellbooks"); }
    public static boolean installed() { return present(); }
    private static Object manager() throws ReflectiveOperationException {
        return Class.forName("io.redspace.ironsspellbooks.player.ClientMagicData")
                .getMethod("getSpellSelectionManager").invoke(null);
    }
    public static List<KnownSpell> spells() {
        if (!present()) return List.of();
        try {
            Object manager=manager();
            List<?> options=(List<?>)manager.getClass().getMethod("getAllSpells").invoke(manager);
            Map<String,KnownSpell> result=new LinkedHashMap<>();
            for(Object option: options) {
                Field sd=option.getClass().getField("spellData");
                Object data=sd.get(option);
                boolean locked=(boolean)data.getClass().getMethod("isLocked").invoke(data);
                if(locked) continue;
                Object spell=data.getClass().getMethod("getSpell").invoke(data);
                String id=(String)spell.getClass().getMethod("getSpellId").invoke(spell);
                if(id==null || id.isBlank()) continue;
                Component label=(Component)data.getClass().getMethod("getDisplayName").invoke(data);
                ResourceLocation icon=(ResourceLocation)spell.getClass().getMethod("getSpellIconResource").invoke(spell);
                int index=option.getClass().getField("globalIndex").getInt(option);
                result.putIfAbsent(id,new KnownSpell(id,label.getString(),icon,index));
            }
            return List.copyOf(result.values());
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) { return List.of(); }
    }
    /** Uses Iron's native selection so it sends SelectSpellPacket and honors equipment. */
    public static boolean select(String id) {
        for(KnownSpell option:spells()) if(option.id().equals(id)) {
            try { Object mgr=manager(); mgr.getClass().getMethod("makeSelection",int.class).invoke(mgr,option.index());return true; }
            catch(ReflectiveOperationException | LinkageError | RuntimeException ex) {return false;}
        }
        return false;
    }
    private static KeyMapping mapping(String name) {
        if(!present()) return null;
        try {
            return (KeyMapping)Class.forName("io.redspace.ironsspellbooks.player.KeyMappings").getField(name).get(null);
        } catch(ReflectiveOperationException | LinkageError | RuntimeException ex) {return null;}
    }
    public static KeyMapping wheelMapping() { return mapping("SPELL_WHEEL_KEYMAP"); }
    public static KeyMapping castMapping() { return mapping("SPELLBOOK_CAST_ACTIVE_KEYMAP"); }
    public static String castKeyName() { KeyMapping k=castMapping();return k==null?"R":k.getTranslatedKeyMessage().getString(); }
    public static String wheelKeyName() { KeyMapping k=wheelMapping();return k==null?"V":k.getTranslatedKeyMessage().getString(); }
    /** Consume one original Iron cast press before its own tick handler can send CastPacket. */
    public static boolean consumeCastPress() {
        KeyMapping key=castMapping();
        if(key==null) return false;
        try {
            Method consume=key.getClass().getMethod("consume");
            return Boolean.TRUE.equals(consume.invoke(key));
        } catch(ReflectiveOperationException | LinkageError | RuntimeException ex) {return false;}
    }
    public static boolean isWheelHeld() { KeyMapping wheel=wheelMapping();return wheel!=null&&wheel.isDown(); }
    private static List<?> quickMappings() {
        if(!present())return List.of();
        try {return (List<?>)Class.forName("io.redspace.ironsspellbooks.player.KeyMappings")
                .getField("QUICK_CAST_MAPPINGS").get(null);}
        catch(ReflectiveOperationException | LinkageError | RuntimeException ex){return List.of();}
    }
    public static int quickSlotCount() {return quickMappings().size();}
    public static boolean consumeQuickPress(int index) {
        var list=quickMappings();
        if(index<0 || index>=list.size())return false;
        try {return Boolean.TRUE.equals(list.get(index).getClass().getMethod("consume").invoke(list.get(index)));}
        catch(ReflectiveOperationException | LinkageError | RuntimeException ex){return false;}
    }
    /** Cast exactly the equipped spell using Iron's native quick-cast packet and server validation. */
    public static boolean quickCast(String spellId) {
        for(KnownSpell spell:spells())if(spell.id().equals(spellId)) {
            try {
                Object packet=Class.forName("io.redspace.ironsspellbooks.network.casting.QuickCastPacket")
                        .getConstructor(int.class).newInstance(spell.index());
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        (net.minecraft.network.protocol.common.custom.CustomPacketPayload)packet);
                return true;
            }catch(ReflectiveOperationException | LinkageError | RuntimeException ex){return false;}
        }
        return false;
    }
    public static boolean releaseMatches(int code) {
        KeyMapping wheel=wheelMapping();
        return wheel!=null && wheel.getKey().getType()==InputConstants.Type.KEYSYM && wheel.getKey().getValue()==code;
    }
}
