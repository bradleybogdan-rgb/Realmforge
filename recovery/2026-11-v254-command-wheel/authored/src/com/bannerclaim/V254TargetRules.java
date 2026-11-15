package com.bannerclaim;

import com.bannerclaim.ascendancy.dragonborn.DragonCompanion;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Player-owned target rules, stored in persistent regiment data or an owned entity's NBT.
 *  This is a permission-checked extension of the existing regiment packet path.
 */
public final class V254TargetRules {
  private V254TargetRules() {}
  private static final String MODE="rf_v254_targets", RULES="rf_v254_target_rules";
  public static final Set<String> NEUTRAL = Set.of(
     "minecraft:bee","minecraft:wolf","minecraft:polar_bear","minecraft:goat",
     "minecraft:llama","minecraft:trader_llama","minecraft:panda","minecraft:dolphin",
     "minecraft:enderman","minecraft:piglin","minecraft:zombified_piglin","minecraft:iron_golem",
     "minecraft:spider","minecraft:cave_spider","minecraft:fox");

  public static String classify(String id, MobCategory category) {
    if(NEUTRAL.contains(id)) return "neutral";
    if(category==MobCategory.MONSTER) return "hostile";
    return "peaceful";
  }
  public static String classify(Entity entity){
    ResourceLocation key=BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
    return classify(key.toString(),entity.getType().getCategory());
  }
  public static String defaultRule(String category){
    return switch(category){case "hostile"->"offensive";case "neutral"->"defensive";default->"ignore";};
  }
  private static PatrolManager.Patrol find(ServerPlayer player, UUID id) {
    PatrolManager.State state=PatrolManager.state(player.serverLevel().getServer());
    for(PatrolManager.Patrol p:state.patrols) if(id.equals(p.id)&&player.getUUID().equals(p.owner))return p;
    return null;
  }
  public static boolean handle(ServerPlayer player,RegimentCommandPayload packet) {
    String act=packet.action();
    if(!act.startsWith("tg:")) return false;
    if(act.length()>180)return true;
    UUID id=packet.company();
    PatrolManager.Patrol regiment=find(player,id);
    Entity entity=player.serverLevel().getEntity(id);
    boolean own=regiment!=null;
    if(!own && entity instanceof DragonCompanion d) own=d.belongsTo(player.getUUID());
    else if(!own && entity instanceof OwnableEntity t) own=player.getUUID().equals(t.getOwnerUUID());
    if(!own)return true;
    CompoundTag rules;
    String mode="";
    if(act.startsWith("tg:set:")) {
      mode=act.substring(7);
      if(!Set.of("hostile","neutral","mixed","custom").contains(mode))return true;
      if(regiment!=null){regiment.v254TargetMode=mode;regiment.v254TargetRules=new CompoundTag();}
      else if(entity!=null){entity.getPersistentData().putString(MODE,mode);entity.getPersistentData().put(RULES,new CompoundTag());}
      if(entity instanceof DragonCompanion d){
        entity.getPersistentData().putBoolean("rf_wheel_target_override",true);
        entity.getPersistentData().putBoolean("rf_wheel_neutral",!mode.equals("hostile"));
      }
    } else if(act.startsWith("tg:rule|")) {
      String[] p=act.split("\\|",3);
      if(p.length!=3)return true;
      String resource=p[1], role=p[2];
      ResourceLocation key=ResourceLocation.tryParse(resource);
      if(key==null || !BuiltInRegistries.ENTITY_TYPE.containsKey(key) || !Set.of("o","d","i").contains(role))return true;
      if(regiment!=null){
        if(!"custom".equals(regiment.v254TargetMode))return true;
        if(regiment.v254TargetRules==null)regiment.v254TargetRules=new CompoundTag();
        rules=regiment.v254TargetRules;
      } else {
        if(entity==null||!"custom".equals(entity.getPersistentData().getString(MODE)))return true;
        rules=entity.getPersistentData().getCompound(RULES);
      }
      if(rules.getAllKeys().size()<2048 || rules.contains(resource))rules.putString(resource,role);
      if(regiment==null && entity!=null)entity.getPersistentData().put(RULES,rules);
    } else return true;
    if(regiment!=null)PatrolManager.state(player.serverLevel().getServer()).setDirty();
    return true;
  }
  public static void save(PatrolManager.Patrol patrol,CompoundTag tag){
    if(patrol.v254TargetMode!=null && !patrol.v254TargetMode.isBlank())tag.putString("rfTargetMode",patrol.v254TargetMode);
    if(patrol.v254TargetRules!=null)tag.put("rfTargetRules",patrol.v254TargetRules.copy());
  }
  public static void load(PatrolManager.Patrol patrol,CompoundTag tag){
    patrol.v254TargetMode=tag.getString("rfTargetMode");
    patrol.v254TargetRules=tag.contains("rfTargetRules")?tag.getCompound("rfTargetRules").copy():new CompoundTag();
  }
  private static String mode(Entity actor){
    if(actor.getPersistentData().hasUUID("BannerClaimPatrolId") && actor.level() instanceof ServerLevel level){
      UUID patrol=actor.getPersistentData().getUUID("BannerClaimPatrolId");
      for(PatrolManager.Patrol p:PatrolManager.state(level.getServer()).patrols)
        if(patrol.equals(p.id))return p.v254TargetMode==null?"":p.v254TargetMode;
    }
    return actor.getPersistentData().getString(MODE);
  }
  private static CompoundTag rules(Entity actor){
    if(actor.getPersistentData().hasUUID("BannerClaimPatrolId") && actor.level() instanceof ServerLevel level){
      UUID patrol=actor.getPersistentData().getUUID("BannerClaimPatrolId");
      for(PatrolManager.Patrol p:PatrolManager.state(level.getServer()).patrols)
        if(patrol.equals(p.id))return p.v254TargetRules==null?new CompoundTag():p.v254TargetRules;
    }
    return actor.getPersistentData().getCompound(RULES);
  }
  private static boolean defense(Entity actor,LivingEntity target){
    if(!(actor instanceof LivingEntity self))return false;
    return target==self.getLastHurtByMob() || target==self.getLastHurtMob();
  }
  public static boolean permits(Entity actor,LivingEntity target){
    if(target==null)return false;
    String mode=mode(actor);
    if(mode.isEmpty())return true; // Preserve legacy AI until player picks a policy.
    if(target instanceof Player)return false;
    if(target instanceof OwnableEntity t && t.getOwnerUUID()!=null)return false;
    String category=classify(target);
    if(mode.equals("hostile"))return category.equals("hostile") || defense(actor,target);
    if(mode.equals("neutral"))return category.equals("neutral") || defense(actor,target);
    if(mode.equals("mixed"))return !category.equals("peaceful") || defense(actor,target);
    if(!mode.equals("custom"))return true;
    ResourceLocation key=BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
    String raw=rules(actor).getString(key.toString());
    String type=raw.isEmpty()?defaultRule(category):switch(raw){case "o"->"offensive";case "d"->"defensive";default->"ignore";};
    return type.equals("offensive") || type.equals("defensive")&&defense(actor,target);
  }
  private static int tickCounter;
  /** Enforce player-chosen rules on compatible tames without replacing their native navigation AI. */
  public static void tick(ServerTickEvent.Post event){
    if(++tickCounter%10!=0)return;
    for(ServerPlayer owner:event.getServer().getPlayerList().getPlayers()){
      List<Mob> nearby=owner.serverLevel().getEntitiesOfClass(Mob.class,owner.getBoundingBox().inflate(48));
      int checked=0;
      for(Mob mob:nearby){
        if(++checked>256)break;
        if(!(mob instanceof OwnableEntity own) || !owner.getUUID().equals(own.getOwnerUUID()))continue;
        LivingEntity enemy=mob.getTarget();
        if(enemy!=null&&!permits(mob,enemy))mob.setTarget(null);
      }
    }
  }
  /** Retain diplomacy/ally checks from upstream callers, but apply the user's restrictions. */
  public static boolean dragonGate(boolean legacy, DragonCompanion dragon,LivingEntity target){
    return legacy && permits(dragon,target);
  }
  /** Called after MobUnitBridge's ally protection; custom policies may choose neutral mobs. */
  public static boolean regimentGate(boolean legacy,Mob actor,LivingEntity target){
    if(mode(actor).isEmpty())return legacy;
    return permits(actor,target);
  }
}
