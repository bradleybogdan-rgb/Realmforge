package com.bannerclaim;

import com.google.gson.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Data-only, pre-spawn faction customization. Independent of Armed Mobs Warfare.
 * Deliberately limited to real HYW recruitment items and available vanilla equipment.
 * Numerical changes apply only to spawned entities, NOT simulated 1d20 battles.
 */
final class FactionBlueprints {
    private FactionBlueprints() {}
    static final Gson GSON = new Gson();
    static final int MAX_COMPANIES=32;
    static final String[] COMPOSITIONS={"MILITIA","INFANTRY","ARCHERS","CAVALRY","HEAVY","ARTILLERY","MIXED","ELITE"};
    static final String[] BUFFS={"NONE","REGENERATION_I","RESISTANCE_I","SPEED_I","STRENGTH_I"};
    // An explicit, predictable loadout list instead of arbitrary items and unsupported guns.
    private static final String[] MAIN_HAND={"", "minecraft:wooden_sword","minecraft:stone_sword","minecraft:iron_sword",
        "minecraft:golden_sword","minecraft:diamond_sword","minecraft:netherite_sword",
        "minecraft:wooden_axe","minecraft:stone_axe","minecraft:iron_axe","minecraft:diamond_axe",
        "minecraft:netherite_axe","minecraft:bow","minecraft:crossbow","minecraft:trident"};
    private static final String[] OFF_HAND={"","minecraft:shield","minecraft:bow","minecraft:crossbow"};
    private static final String[] ARMOR_HEAD={"","minecraft:leather_helmet","minecraft:chainmail_helmet","minecraft:iron_helmet","minecraft:golden_helmet","minecraft:diamond_helmet","minecraft:netherite_helmet"};
    private static final String[] ARMOR_CHEST={"","minecraft:leather_chestplate","minecraft:chainmail_chestplate","minecraft:iron_chestplate","minecraft:golden_chestplate","minecraft:diamond_chestplate","minecraft:netherite_chestplate"};
    private static final String[] ARMOR_LEGS={"","minecraft:leather_leggings","minecraft:chainmail_leggings","minecraft:iron_leggings","minecraft:golden_leggings","minecraft:diamond_leggings","minecraft:netherite_leggings"};
    private static final String[] ARMOR_FEET={"","minecraft:leather_boots","minecraft:chainmail_boots","minecraft:iron_boots","minecraft:golden_boots","minecraft:diamond_boots","minecraft:netherite_boots"};

    static final class UnitSpec {
        String item="", mainHand="",offHand="",head="",chest="",legs="",feet="",buff="NONE";
        int health=0,damage=0,armor=0,speed=0;
        UnitSpec(){}
        UnitSpec(String item){this.item=item;}
        UnitSpec copy(){return GSON.fromJson(GSON.toJson(this),UnitSpec.class);}
    }
    static final class CompanySpec {
        String name="",composition="INFANTRY";
        List<UnitSpec> units=new ArrayList<>();
        CompanySpec(){}
        CompanySpec(String name,String composition,List<UnitSpec> units){this.name=name;this.composition=composition;this.units=units;}
        CompanySpec copy(){return GSON.fromJson(GSON.toJson(this),CompanySpec.class);}
    }
    static final class Draft {
        String name="",culture="",primaryType="",secondaryType="",personality="";
        List<CompanySpec> companies=new ArrayList<>();
    }
    static JsonObject equipmentChoices(){
        JsonObject json=new JsonObject();
        json.add("mainHand",GSON.toJsonTree(MAIN_HAND));json.add("offHand",GSON.toJsonTree(OFF_HAND));
        json.add("head",GSON.toJsonTree(ARMOR_HEAD));json.add("chest",GSON.toJsonTree(ARMOR_CHEST));
        json.add("legs",GSON.toJsonTree(ARMOR_LEGS));json.add("feet",GSON.toJsonTree(ARMOR_FEET));
        json.add("buffs",GSON.toJsonTree(BUFFS));return json;
    }
    private static boolean in(String value,String[] options){return Arrays.asList(options).contains(value);}
    static boolean isComposition(String s){return in(s,COMPOSITIONS);}
    private static String str(JsonObject o,String key,int limit){
        if(!o.has(key)||!o.get(key).isJsonPrimitive())throw new IllegalArgumentException("Missing "+key);
        String s=o.get(key).getAsString().trim();
        if(s.length()>limit)throw new IllegalArgumentException(key+" exceeds "+limit+" characters");
        return s;
    }
    private static int num(JsonObject o,String key,int max){
        if(!o.has(key)||!o.get(key).isJsonPrimitive())throw new IllegalArgumentException("Missing "+key);
        int v;
        try{v=o.get(key).getAsInt();}catch(Exception e){throw new IllegalArgumentException("Invalid "+key);}
        if(v<0||v>max)throw new IllegalArgumentException(key+" must be 0.."+max);
        return v;
    }
    private static String equipment(JsonObject o,String name,String[] permitted){
        String id=str(o,name,80);
        if(!in(id,permitted))throw new IllegalArgumentException(name+" must use a supported vanilla item");
        if(!id.isEmpty()&&!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)))
            throw new IllegalArgumentException("Unknown item "+id);
        return id;
    }
    static UnitSpec validateUnit(JsonObject o){
        UnitSpec u=new UnitSpec();
        u.item=str(o,"item",110);
        ResourceLocation id=ResourceLocation.tryParse(u.item);
        if(id==null||!("minecraft".equals(id.getNamespace()) && BuiltInRegistries.ENTITY_TYPE.containsKey(id)
            || "hundred_years_war".equals(id.getNamespace()) && BuiltInRegistries.ITEM.containsKey(id)
                && HywTroopItems.isUnit(new ItemStack(BuiltInRegistries.ITEM.get(id)))))
            throw new IllegalArgumentException("Unsupported HYW recruitment item: "+u.item);
        u.mainHand=equipment(o,"mainHand",MAIN_HAND);u.offHand=equipment(o,"offHand",OFF_HAND);
        u.head=equipment(o,"head",ARMOR_HEAD);u.chest=equipment(o,"chest",ARMOR_CHEST);
        u.legs=equipment(o,"legs",ARMOR_LEGS);u.feet=equipment(o,"feet",ARMOR_FEET);
        u.buff=str(o,"buff",30);
        if(!in(u.buff,BUFFS))throw new IllegalArgumentException("Unknown supported buff");
        u.health=num(o,"health",10);u.damage=num(o,"damage",3);
        u.armor=num(o,"armor",4);u.speed=num(o,"speed",20);
        if(NpcStrategicMath.siegeWeapon(u.item)&&(!u.mainHand.isEmpty()||!u.offHand.isEmpty()||
            !u.head.isEmpty()||!u.chest.isEmpty()||!u.legs.isEmpty()||!u.feet.isEmpty()||
            u.health!=0||u.damage!=0||u.armor!=0||u.speed!=0||!u.buff.equals("NONE")))
            throw new IllegalArgumentException("Siege engine slots cannot receive living-unit equipment or bonuses");
        return u;
    }
    static CompanySpec validateCompany(JsonObject o){
        String name=str(o,"name",50),composition=str(o,"composition",20);
        if(name.isEmpty()||!name.matches("[A-Za-z0-9][A-Za-z0-9 _'\\-]{0,49}"))
            throw new IllegalArgumentException("Regiment design needs a valid name");
        if(!isComposition(composition))throw new IllegalArgumentException("Unknown regiment composition");
        if(!o.has("units")||!o.get("units").isJsonArray()||(o.getAsJsonArray("units").size()!=10&&o.getAsJsonArray("units").size()!=50))
            throw new IllegalArgumentException("A regiment design requires 50 unit slots (or 10 for an old design)");
        List<UnitSpec> units=new ArrayList<>(), result=units;
        for(JsonElement e:o.getAsJsonArray("units")){
            if(!e.isJsonObject())throw new IllegalArgumentException("Invalid unit slot");
            result.add(validateUnit(e.getAsJsonObject()));
        }
        List<String> names=units.stream().map(u->u.item).toList();
        if(names.stream().filter(NpcStrategicMath::siegeWeapon).count()>names.stream().filter(NpcStrategicMath::siegeEngineer).count())
            throw new IllegalArgumentException("Every siege engine must have an engineer");
        return new CompanySpec(name,composition,units);
    }
    static List<CompanySpec> validateCompanies(JsonArray values){
        if(values.size()>MAX_COMPANIES)throw new IllegalArgumentException("Maximum "+MAX_COMPANIES+" regiment designs");
        List<CompanySpec> out=new ArrayList<>();Set<String> names=new HashSet<>();
        for(JsonElement e:values){
            if(!e.isJsonObject())throw new IllegalArgumentException("Invalid regiment");
            CompanySpec company=validateCompany(e.getAsJsonObject());
            if(!names.add(company.name.toLowerCase(Locale.ROOT)))throw new IllegalArgumentException("Duplicate regiment name");
            out.add(company);
        }
        return out;
    }
    /** NBT reads are defensive; a corrupt editor payload never corrupts regular kingdom state. */
    static List<CompanySpec> readCompanies(String json){
        try{
            if(json==null||json.isBlank())return new ArrayList<>();
            CompanySpec[] data=GSON.fromJson(json,CompanySpec[].class);
            if(data==null||data.length>MAX_COMPANIES)return new ArrayList<>();
            List<CompanySpec> out=new ArrayList<>();
            for(CompanySpec c:data){
                if(c!=null&&isComposition(c.composition)&&c.units!=null&&(c.units.size()==10||c.units.size()==50)
                   &&c.units.stream().allMatch(u->u!=null&&u.item!=null&&!u.item.isBlank()))out.add(c);
            }
            return out;
        }catch(RuntimeException e){return new ArrayList<>();}
    }
    static List<UnitSpec> readUnits(String json){
        try{
            if(json==null||json.isBlank())return new ArrayList<>();
            UnitSpec[] data=GSON.fromJson(json,UnitSpec[].class);
            return data==null||data.length>50?new ArrayList<>():new ArrayList<>(Arrays.asList(data));
        }catch(RuntimeException e){return new ArrayList<>();}
    }
    /** Equip and apply mild bonuses to physical HYW NPCs on spawn only. */
    static void apply(Entity entity,UnitSpec u){
        if(!(entity instanceof LivingEntity living)||u==null)return;
        set(living,EquipmentSlot.MAINHAND,u.mainHand);set(living,EquipmentSlot.OFFHAND,u.offHand);
        set(living,EquipmentSlot.HEAD,u.head);set(living,EquipmentSlot.CHEST,u.chest);
        set(living,EquipmentSlot.LEGS,u.legs);set(living,EquipmentSlot.FEET,u.feet);
        var hp=living.getAttribute(Attributes.MAX_HEALTH);
        if(hp!=null&&u.health>0){hp.setBaseValue(hp.getBaseValue()+u.health);living.setHealth(living.getMaxHealth());}
        var attack=living.getAttribute(Attributes.ATTACK_DAMAGE);
        if(attack!=null&&u.damage>0)attack.setBaseValue(attack.getBaseValue()+u.damage);
        var armor=living.getAttribute(Attributes.ARMOR);
        if(armor!=null&&u.armor>0)armor.setBaseValue(armor.getBaseValue()+u.armor);
        var speed=living.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null&&u.speed>0)speed.setBaseValue(speed.getBaseValue()*(1+u.speed/100.0));
        // One effect per custom unit, active while its physical entity exists.
        switch(u.buff){
            case "REGENERATION_I"->living.addEffect(new MobEffectInstance(MobEffects.REGENERATION,Integer.MAX_VALUE,0));
            case "RESISTANCE_I"->living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,Integer.MAX_VALUE,0));
            case "SPEED_I"->living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,Integer.MAX_VALUE,0));
            case "STRENGTH_I"->living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,Integer.MAX_VALUE,0));
            default -> {}
        }
    }
    /** Every unit customizer choice also applies to real vanilla mobs; their species,
     * vanilla AI goals, attack animations and special abilities remain unchanged. */
    static void applyMob(Entity entity,UnitSpec u){
        apply(entity,u);
        // Some passive species have no vanilla ATTACK_DAMAGE attribute. Preserve
        // their native attribute set, but honor the customizer's damage bonus
        // when a player explicitly commands that creature to fight.
        if(entity instanceof LivingEntity living && u!=null
                && living.getAttribute(Attributes.ATTACK_DAMAGE)==null && u.damage>0)
            entity.getPersistentData().putInt("BannerClaimMobMeleeBonus",u.damage);
    }
    private static void set(LivingEntity living,EquipmentSlot slot,String id){
        if(id==null||id.isEmpty())return;
        ResourceLocation key=ResourceLocation.tryParse(id);
        if(key!=null&&BuiltInRegistries.ITEM.containsKey(key))living.setItemSlot(slot,new ItemStack(BuiltInRegistries.ITEM.get(key)));
    }
}
