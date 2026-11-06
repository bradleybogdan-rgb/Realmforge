package com.bannerclaim;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Saved company experience. One victory is 100 points, divided among its winners. */
final class RegimentVeterancy {
    static final int POINTS_PER_LEVEL=10000;
    int level=0,experience=0,heroSlot=-1,heroGrowth=0;
    double experienceRemainder;
    String heroName="",heroTrait="";
    // Save-compatible 1.6 hero identity and injury history. A recovered hero
    // is never converted into a free replacement for an ordinary soldier.
    UUID heroId=UUID.randomUUID();
    int heroDefeats,heroHealthAdvances,heroDamageAdvances,heroLevel=1;
    double heroExperience;
    boolean rebuilding;
    final List<String> heroSkills=new ArrayList<>(),injuries=new ArrayList<>();
    long pursuitUntil;
    String encounter="";
    String fallenItem="";
    CompoundTag fallenStack=new CompoundTag();
    boolean openingUsed,lastStandUsed,counterUsed,rallyUsed,guardianUsed;
    boolean has(String trait){return heroAlive()&&(heroTrait.equals(trait)||heroSkills.contains(trait));}
    void encounter(String key){
        if(!encounter.equals(key)){encounter=key;openingUsed=false;lastStandUsed=false;counterUsed=false;rallyUsed=false;guardianUsed=false;fallenItem="";fallenStack=new CompoundTag();}
    }
    int rollBonus(String key,int enemies,int allies,boolean defendingHold){
        encounter(key);int result=0;
        if(has("First Blood")&&!openingUsed)result+=2;
        openingUsed=true;
        if(has("Duelist")&&enemies==1)result+=2;
        if(has("Flanker")&&allies>=3)result+=2;
        if(has("Bulwark")&&defendingHold)result+=2;
        return result;
    }
    /** Intercept exactly the first virtual casualty while a living Guardian
     * leads this regiment. Last Stand independently protects the final soldier. */
    boolean preventVirtualCasualty(String key,int remaining){
        encounter(key);
        if(remaining<=0)return false;
        if(has("Guardian")&&!guardianUsed){guardianUsed=true;return true;}
        if(has("Last Stand")&&remaining==1&&!lastStandUsed){lastStandUsed=true;return true;}
        return false;
    }
    int counterLoss(String key){encounter(key);if(has("Countercharger")&&!counterUsed){counterUsed=true;return 1;}return 0;}
    int rally(String key){encounter(key);if(has("Rallying Standard")&&!rallyUsed){rallyUsed=true;return 2;}return 0;}
    double movement(long now){return (has("Cavalier")?1.2:1)
        *(has("Pursuer")&&now<pursuitUntil?1.5:1)
        *(heroAlive()&&injuries.contains("Crippled leg")?.8:1);}
    String traitDescription(){return switch(heroTrait){
        case "First Blood"->"+2 on the first combat roll of an engagement";
        case "Last Stand"->"Once per engagement, survives a fatal virtual loss with one soldier";
        case "Duelist"->"+2 when facing only one nearby enemy regiment";
        case "Flanker"->"+2 when at least three friendly regiments engage the same enemy";
        case "Bulwark"->"+2 while defending a friendly holding";
        case "Countercharger"->"First successful defensive virtual roll inflicts one extra casualty";
        case "Sharpshooter"->"Physical archers and crossbowmen gain +2 attack damage";
        case "Cavalier"->"Regiment map movement and physical cavalry movement are 20% faster";
        case "Pathfinder"->"Regiment detection range +25%; harder to spot";
        case "Siegebreaker"->"Crewed artillery supplies two extra siege suppression points";
        case "Rallying Standard"->"One friendly regiment receives +2 on its next virtual roll per engagement";
        case "Field Surgeon"->"After victory, recovers one recorded fallen regular soldier";
        case "Quartermaster"->"Reduces the NPC regiment's military upkeep contribution by 20%";
        case "Veteran Drillmaster"->"Regiment earns 20% more victory experience";
        case "Pursuer"->"Regiment map movement is 50% faster for five minutes after victory";
        case "Guardian"->"All regiment soldiers gain +2 armor while the hero lives; first virtual casualty prevented per engagement";
        default->"";
    };}
    String details(){
        return "Level: "+level+" / 10\nExperience: "+String.format(java.util.Locale.ROOT,"%.2f",experience/100.0)+" / 100"
            +"\nRank: "+rank(level)+"\nVeteran roll bonus: +"+commandLevel()+"\nSoldier bonuses: +"+(level*2)+" health, +"+level+" damage"
            +(heroName.isBlank()?"\nHero: None":"\nHero: "+heroName+(heroAlive()?"":" (fallen)")
                +"\nHero Level: "+heroLevel+" / 10; defeats: "+heroDefeats
                +"\nTrait: "+heroTrait+"\nAbility: "+traitDescription()
                +(heroSkills.isEmpty()?"":"\nAdditional skills: "+String.join(", ",heroSkills))
                +(injuries.isEmpty()?"":"\nInjuries: "+String.join(", ",injuries))
                +(rebuilding?"\nRecovering command":""));
    }
    static String rank(int level){
        if(level<=0)return "Recruit";
        String[] numerals={"","I","II","III","IV","V","VI","VII","VIII","IX","X"};
        return numerals[Math.min(10,level)];
    }
    static String rankFromInfo(String text){
        for(String line:text.split("[\\n|]"))if(line.startsWith("Rank: "))return line.substring(6);
        return "Recruit";
    }
    boolean heroAlive(){return heroSlot>=0&&!heroName.isBlank();}
    int commandLevel(){return Math.max(level,heroAlive()?heroLevel:0);}
    RegimentVeterancy takeHero(int returnSlot){
        RegimentVeterancy detached=load(save());
        detached.heroSlot=returnSlot;
        heroSlot=-1;heroName="";heroTrait="";heroGrowth=0;heroDefeats=0;
        heroSkills.clear();injuries.clear();heroHealthAdvances=0;
        heroDamageAdvances=0;heroLevel=1;heroExperience=0;rebuilding=false;
        heroId=UUID.randomUUID();
        return detached;
    }
    void receiveHero(RegimentVeterancy recovered,int slot){
        if(recovered==null||!recovered.heroAlive()||heroAlive())return;
        heroId=recovered.heroId;heroSlot=slot;
        heroName=recovered.heroName;heroTrait=recovered.heroTrait;
        heroGrowth=recovered.heroGrowth;heroDefeats=recovered.heroDefeats;
        heroHealthAdvances=recovered.heroHealthAdvances;
        heroDamageAdvances=recovered.heroDamageAdvances;
        heroLevel=recovered.heroLevel;heroExperience=recovered.heroExperience;
        heroSkills.clear();heroSkills.addAll(recovered.heroSkills);
        injuries.clear();injuries.addAll(recovered.injuries);
        rebuilding=recovered.rebuilding;
    }
    void lostSlot(int slot,boolean compact){
        if(heroSlot==slot)heroSlot=-1;
        else if(compact&&heroSlot>slot)heroSlot--;
    }
    void apply(net.minecraft.world.entity.Entity entity,int slot){
        if(!(entity instanceof net.minecraft.world.entity.LivingEntity living))return;
        boolean hero=heroAlive()&&slot==heroSlot;
        // The 1.6 lineage replaced exponential 2^level hero health/damage
        // with separate, capped hero progression. This prevents one veteran
        // from becoming exponentially stronger after a handful of victories.
        double healthMultiplier=hero?1.0+Math.min(10,heroHealthAdvances)*.10:1.0;
        double damageMultiplier=hero?1.0+Math.min(10,heroDamageAdvances)*.10:1.0;
        var health=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        var damage=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        var tag=entity.getPersistentData();
        if(health!=null){
            if(!tag.contains("BannerClaimBaseHealth"))tag.putDouble("BannerClaimBaseHealth",health.getBaseValue());
            float oldMax=living.getMaxHealth(),oldHealth=living.getHealth();
            health.setBaseValue((tag.getDouble("BannerClaimBaseHealth")+2*(hero?heroLevel:level))*healthMultiplier);
            living.setHealth(Math.min(living.getMaxHealth(),oldHealth+Math.max(0,living.getMaxHealth()-oldMax)));
        }
        if(damage!=null){
            if(!tag.contains("BannerClaimBaseDamage"))tag.putDouble("BannerClaimBaseDamage",damage.getBaseValue());
            String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
            damage.setBaseValue(Math.max(0,(tag.getDouble("BannerClaimBaseDamage")+(hero?heroLevel:level))
                *damageMultiplier-(hero&&injuries.contains("Damaged arm")?2:0)));
        }
        String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        tag.putBoolean("BannerClaimSharpshooter",has("Sharpshooter")
            &&!injuries.contains("Lost eye")&&(type.contains("archer")||type.contains("crossbow")));
        tag.putBoolean("BannerClaimSiegebreaker",has("Siegebreaker"));
        var speed=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if(speed!=null){
            if(!tag.contains("BannerClaimBaseSpeed"))tag.putDouble("BannerClaimBaseSpeed",speed.getBaseValue());
            speed.setBaseValue(tag.getDouble("BannerClaimBaseSpeed")*(has("Cavalier")&&(type.contains("cavalry")||type.contains("mounted")||type.contains("knight"))?1.2:1));
        }
        var armor=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if(armor!=null){
            if(!tag.contains("BannerClaimBaseArmor"))tag.putDouble("BannerClaimBaseArmor",armor.getBaseValue());
            armor.setBaseValue(tag.getDouble("BannerClaimBaseArmor")+(has("Guardian")?2:0));
        }
        if(hero){entity.setCustomName(net.minecraft.network.chat.Component.literal(heroName));entity.setCustomNameVisible(true);}
    }

    CompoundTag save(){
        CompoundTag tag=new CompoundTag();
        tag.putInt("level",level);tag.putInt("experience",experience);
        tag.putDouble("experienceRemainder",experienceRemainder);
        tag.putInt("heroSlot",heroSlot);tag.putInt("heroGrowth",heroGrowth);
        tag.putString("heroName",heroName);tag.putString("heroTrait",heroTrait);
        tag.putUUID("heroId",heroId);
        tag.putInt("heroDefeats",heroDefeats);tag.putInt("heroHealthAdvances",heroHealthAdvances);
        tag.putInt("heroDamageAdvances",heroDamageAdvances);tag.putInt("heroLevel",heroLevel);
        tag.putDouble("heroExperience",heroExperience);tag.putBoolean("rebuilding",rebuilding);
        net.minecraft.nbt.ListTag skills=new net.minecraft.nbt.ListTag();
        for(String value:heroSkills)skills.add(net.minecraft.nbt.StringTag.valueOf(value));
        tag.put("heroSkills",skills);
        net.minecraft.nbt.ListTag wounds=new net.minecraft.nbt.ListTag();
        for(String value:injuries)wounds.add(net.minecraft.nbt.StringTag.valueOf(value));
        tag.put("injuries",wounds);
        tag.putLong("pursuitUntil",pursuitUntil);tag.putString("encounter",encounter);
        tag.putBoolean("openingUsed",openingUsed);tag.putBoolean("lastStandUsed",lastStandUsed);
        tag.putBoolean("counterUsed",counterUsed);tag.putBoolean("rallyUsed",rallyUsed);tag.putBoolean("guardianUsed",guardianUsed);
        tag.putString("fallenItem",fallenItem);tag.put("fallenStack",fallenStack);
        return tag;
    }
    static RegimentVeterancy load(CompoundTag tag){
        RegimentVeterancy result=new RegimentVeterancy();
        result.level=Math.clamp(tag.getInt("level"),0,10);
        result.experience=Math.clamp(tag.getInt("experience"),0,POINTS_PER_LEVEL-1);
        result.experienceRemainder=Double.isFinite(tag.getDouble("experienceRemainder"))?Math.clamp(tag.getDouble("experienceRemainder"),0,1):0;
        result.heroSlot=tag.contains("heroSlot")?Math.clamp(tag.getInt("heroSlot"),-1,9):-1;
        result.heroGrowth=Math.clamp(tag.getInt("heroGrowth"),0,10);
        result.heroName=tag.getString("heroName");result.heroTrait=tag.getString("heroTrait");
        if(tag.hasUUID("heroId"))result.heroId=tag.getUUID("heroId");
        result.heroDefeats=Math.clamp(tag.getInt("heroDefeats"),0,1000);
        result.heroHealthAdvances=Math.max(0,tag.getInt("heroHealthAdvances"));
        result.heroDamageAdvances=Math.max(0,tag.getInt("heroDamageAdvances"));
        result.heroLevel=tag.contains("heroLevel")?Math.clamp(tag.getInt("heroLevel"),1,10):1;
        result.heroExperience=Double.isFinite(tag.getDouble("heroExperience"))
            ?Math.clamp(tag.getDouble("heroExperience"),0,POINTS_PER_LEVEL-1):0;
        result.rebuilding=tag.getBoolean("rebuilding");
        for(net.minecraft.nbt.Tag item:tag.getList("heroSkills",net.minecraft.nbt.Tag.TAG_STRING))
            if(result.heroSkills.size()<32)result.heroSkills.add(item.getAsString());
        for(net.minecraft.nbt.Tag item:tag.getList("injuries",net.minecraft.nbt.Tag.TAG_STRING))
            if(result.injuries.size()<16)result.injuries.add(item.getAsString());
        HeroNames.remember(result.heroName);
        result.pursuitUntil=tag.getLong("pursuitUntil");result.encounter=tag.getString("encounter");
        result.openingUsed=tag.getBoolean("openingUsed");result.lastStandUsed=tag.getBoolean("lastStandUsed");
        result.counterUsed=tag.getBoolean("counterUsed");result.rallyUsed=tag.getBoolean("rallyUsed");result.guardianUsed=tag.getBoolean("guardianUsed");
        result.fallenItem=tag.getString("fallenItem");result.fallenStack=tag.getCompound("fallenStack");
        return result;
    }
    /** Award hundredths of a point so fractional shares survive saving and reload. */
    boolean award(int points,RandomSource random,int slot,String kingdomType){
        return awardExact(points,random,slot,kingdomType);
    }
    boolean awardShared(int points,int participants,RandomSource random,int slot,String kingdomType){
        if(participants<=0)return false;
        return awardExact(points/(double)participants,random,slot,kingdomType);
    }
    private boolean awardExact(double points,RandomSource random,int slot,String kingdomType){
        if(points<=0||!Double.isFinite(points))return false;
        double experienceEarned=points*(has("Veteran Drillmaster")?1.2:1);
        if(heroAlive()&&heroLevel<10){
            heroExperience+=experienceEarned;
            while(heroLevel<10&&heroExperience>=POINTS_PER_LEVEL){
                heroExperience-=POINTS_PER_LEVEL;heroLevel++;
                advanceHero(random,kingdomType);
            }
            if(heroLevel>=10)heroExperience=0;
        }
        if(level>=10)return false;
        double exact=experienceEarned+experienceRemainder;
        int whole=(int)Math.floor(exact+1e-9);experienceRemainder=Math.max(0,exact-whole);
        experience+=whole;boolean emerged=false;
        while(level<10&&experience>=POINTS_PER_LEVEL){
            experience-=POINTS_PER_LEVEL;level++;
            if(heroName.isBlank()&&slot>=0&&random.nextInt(100)==0){
                heroSlot=slot;heroId=UUID.randomUUID();heroLevel=1;heroExperience=0;
                heroName=HeroNames.generate(kingdomType,random);
                do{heroTrait=TRAITS[random.nextInt(TRAITS.length)];}while(kingdomType.equals("player")&&heroTrait.equals("Quartermaster"));
                emerged=true;
            }
        }
        if(level==10)experience=0;
        return emerged;
    }
    /** Hero progression is bounded independently of company veterancy. */
    private void advanceHero(RandomSource random,String kingdomType){
        heroGrowth++;
        int kind=random.nextInt(3);
        if(kind==0&&heroSkills.size()<2){
            java.util.List<String> available=new ArrayList<>();
            for(String trait:TRAITS)if(!trait.equals(heroTrait)&&!heroSkills.contains(trait)
                &&!("player".equals(kingdomType)&&"Quartermaster".equals(trait)))
                available.add(trait);
            if(!available.isEmpty())heroSkills.add(available.get(random.nextInt(available.size())));
        }else if(kind==2)heroDamageAdvances=Math.min(10,heroDamageAdvances+1);
        else heroHealthAdvances=Math.min(10,heroHealthAdvances+1);
    }
    static final String[] TRAITS={"First Blood","Last Stand","Duelist","Flanker",
        "Bulwark","Countercharger","Sharpshooter","Cavalier","Pathfinder","Siegebreaker",
        "Rallying Standard","Field Surgeon","Quartermaster","Veteran Drillmaster","Pursuer","Guardian"};
}
