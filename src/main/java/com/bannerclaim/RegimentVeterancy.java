package com.bannerclaim;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;

/** Saved company experience. One victory is 100 points, divided among its winners. */
final class RegimentVeterancy {
    static final int POINTS_PER_LEVEL=10000;
    int level=0,experience=0,heroSlot=-1,heroGrowth=0;
    double experienceRemainder;
    String heroName="",heroTrait="";
    long pursuitUntil;
    String encounter="";
    String fallenItem="";
    CompoundTag fallenStack=new CompoundTag();
    boolean openingUsed,lastStandUsed,counterUsed,rallyUsed,guardianUsed;
    boolean has(String trait){return heroAlive()&&heroTrait.equals(trait);}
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
    double movement(long now){return (has("Cavalier")?1.2:1)*(has("Pursuer")&&now<pursuitUntil?1.5:1);}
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
            +"\nRank: "+rank(level)+"\nVeteran roll bonus: +"+level+"\nSoldier bonuses: +"+(level*2)+" health, +"+level+" damage"
            +(heroName.isBlank()?"\nHero: None":"\nHero: "+heroName+(heroAlive()?"":" (fallen)")+"\nTrait: "+heroTrait+"\nAbility: "+traitDescription());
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
    void lostSlot(int slot,boolean compact){
        if(heroSlot==slot)heroSlot=-1;
        else if(compact&&heroSlot>slot)heroSlot--;
    }
    void apply(net.minecraft.world.entity.Entity entity,int slot){
        if(!(entity instanceof net.minecraft.world.entity.LivingEntity living))return;
        boolean hero=heroAlive()&&slot==heroSlot;
        double multiplier=hero?Math.scalb(1.0,heroGrowth):1.0;
        var health=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        var damage=living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        var tag=entity.getPersistentData();
        if(health!=null){
            if(!tag.contains("BannerClaimBaseHealth"))tag.putDouble("BannerClaimBaseHealth",health.getBaseValue());
            float oldMax=living.getMaxHealth(),oldHealth=living.getHealth();
            health.setBaseValue((tag.getDouble("BannerClaimBaseHealth")+2*level)*multiplier);
            living.setHealth(Math.min(living.getMaxHealth(),oldHealth+Math.max(0,living.getMaxHealth()-oldMax)));
        }
        if(damage!=null){
            if(!tag.contains("BannerClaimBaseDamage"))tag.putDouble("BannerClaimBaseDamage",damage.getBaseValue());
            String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
            damage.setBaseValue((tag.getDouble("BannerClaimBaseDamage")+level)*multiplier);
        }
        String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath();
        tag.putBoolean("BannerClaimSharpshooter",has("Sharpshooter")&&(type.contains("archer")||type.contains("crossbow")));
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
        if(level>=10||points<=0||!Double.isFinite(points))return false;
        double exact=points*(has("Veteran Drillmaster")?1.2:1)+experienceRemainder;
        int whole=(int)Math.floor(exact+1e-9);experienceRemainder=Math.max(0,exact-whole);
        experience+=whole;boolean emerged=false;
        while(level<10&&experience>=POINTS_PER_LEVEL){
            experience-=POINTS_PER_LEVEL;level++;
            if(!heroName.isBlank())heroGrowth++;
            else if(slot>=0&&random.nextInt(100)==0){
                heroSlot=slot;heroName=HeroNames.generate(kingdomType,random);
                do{heroTrait=TRAITS[random.nextInt(TRAITS.length)];}while(kingdomType.equals("player")&&heroTrait.equals("Quartermaster"));
                emerged=true;
            }
        }
        if(level==10)experience=0;
        return emerged;
    }
    static final String[] TRAITS={"First Blood","Last Stand","Duelist","Flanker",
        "Bulwark","Countercharger","Sharpshooter","Cavalier","Pathfinder","Siegebreaker",
        "Rallying Standard","Field Surgeon","Quartermaster","Veteran Drillmaster","Pursuer","Guardian"};
}
