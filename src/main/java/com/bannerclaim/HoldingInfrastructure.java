package com.bannerclaim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Phase 16.4: shared, deterministic hold-development rules. No Minecraft runtime,
 * loaded chunks or entity registry is needed. All player and NPC adapters use
 * these identical costs, branches, slot limits and quantitative effects.
 * Effects are *not* activated merely by being displayed: callers apply them in
 * the relevant game systems. Unknown/retired branches are ignored on load.
 */
public final class HoldingInfrastructure {
    private HoldingInfrastructure() {}

    public static final int BASE_INFLUENCE_RADIUS=128;

    public static int influenceRadius(Site site){
        return BASE_INFLUENCE_RADIUS+site.effect("influenceRadius");
    }

    public static int maxFootprint(Site site){return HoldingFootprintPolicy.maxForFort(site.level(Category.FORT));}

    /** Administration reflects real constructed buildings rather than surveyed land. */
    public static int developmentPoints(Site site){return site.buildings().stream().mapToInt(Building::tier).sum();}

    /** Test a circular jurisdiction against a block rectangle without walking its chunks. */
    public static boolean intersectsInfluence(int x,int z,int radius,int minX,int maxX,int minZ,int maxZ){
        long dx=Math.max(0L,Math.max((long)minX-x,(long)x-maxX));
        long dz=Math.max(0L,Math.max((long)minZ-z,(long)z-maxZ));
        return dx<=radius&&dz<=radius&&dx*dx+dz*dz<=(long)radius*radius;
    }

    public enum Category {
        FARMS("Agriculture", "Farms", new String[]{"granaries", "exports", "tenants"},
            new String[]{"Granaries", "Export Estates", "Tenant Farms"}),
        MARKET("Commerce", "Market", new String[]{"exchange", "bazaar", "caravanserai"},
            new String[]{"Merchant Exchange", "Municipal Bazaar", "Caravanserai"}),
        WORKSHOP("Industry", "Workshop", new String[]{"armories", "guilds", "foundry"},
            new String[]{"Armories", "Artisan Guilds", "Siege Foundry"}),
        BARRACKS("Military", "Barracks", new String[]{"muster", "quarters", "academy"},
            new String[]{"Muster Grounds", "Garrison Quarters", "Officer Academy"}),
        FORT("Fortifications", "Defensive Works", new String[]{"citadel", "outworks", "stores"},
            new String[]{"Citadel Works", "Border Outworks", "Siege Stores"}),
        ADMIN("Administration", "Administrative Offices", new String[]{"chancery", "treasury", "civic"},
            new String[]{"Royal Chancery", "Treasury Offices", "Civic Administration"}),
        INTELLIGENCE("Intelligence", "Intelligence Office", new String[]{"spies", "counter", "informants"},
            new String[]{"Spy Network", "Counterintelligence Office", "Informant Network"}),
        ROADS("Transportation", "Road Network", new String[]{"merchant", "military", "frontier"},
            new String[]{"Merchant Roads", "Military Roads", "Frontier Roads"});
        public final String label,base;
        public final String[] branchIds, branchNames;
        Category(String label,String base,String[] ids,String[] names){
            this.label=label;this.base=base;branchIds=ids;branchNames=names;
        }
        public String nameFor(String branch,int tier){
            if(tier<2)return base;
            for(int i=0;i<branchIds.length;i++)if(branchIds[i].equals(branch))return branchNames[i]+(tier==3?" III":" II");
            return base;
        }
        public boolean accepts(String branch){
            for(String id:branchIds)if(id.equals(branch))return true;
            return false;
        }
    }

    /** Only saved category + charter + tier. No unbounded freeform identifiers. */
    public record Building(Category category,int tier,String charter) {
        public Building{
            if(category==null||tier<1||tier>3)throw new IllegalArgumentException("Invalid infrastructure");
            charter=charter==null?"":charter.toLowerCase(Locale.ROOT);
            if(tier==1)charter="";
            else if(!category.accepts(charter))throw new IllegalArgumentException("Unknown development charter");
        }
        public String title(){return category.nameFor(charter,tier);}
        public int slots(){return 1+(tier>=2 && category==Category.FARMS && charter.equals("granaries")?1:0)
            +(tier>=3 && category==Category.FORT && charter.equals("citadel")?1:0);}
    }

    public static final class Site {
        private final EnumMap<Category,Building> buildings=new EnumMap<>(Category.class);
        public Building get(Category category){return buildings.get(category);}
        public List<Building> buildings(){return List.copyOf(buildings.values());}
        public int slotsUsed(){int n=0;for(Building b:buildings.values())n+=b.slots();return n;}
        public int slotsAvailable(int sizeChunks){return 3;}
        public int remainingSlots(int sizeChunks){return Math.max(0,slotsAvailable(sizeChunks)-slotsUsed());}
        public boolean has(Category category,int minTier){Building b=get(category);return b!=null&&b.tier>=minTier;}
        public int level(Category category){Building b=get(category);return b==null?0:b.tier;}
        public String charter(Category category){Building b=get(category);return b==null?"":b.charter;}
        public boolean contains(String type){return parse(type)!=null&&get(parse(type))!=null;}
        public void restore(Category category,int tier,String charter){
            if(buildings.size()>=Category.values().length)return;
            buildings.put(category,new Building(category,tier,charter));
        }
        public void clear(){buildings.clear();}
        public void demolition(Category kind){buildings.remove(kind);}
        public int maintenance(){int n=0;for(Building b:buildings.values())n+=HoldingInfrastructure.maintenance(b);return n;}
        public int effect(String key){int sum=0;for(Building b:buildings.values())sum+=HoldingInfrastructure.effect(b,key);return sum;}
        public String summary(){
            List<String> names=new ArrayList<>();
            for(Building b:buildings.values())names.add(b.title());
            return String.join(", ",names);
        }
        public String serialize(){
            List<String> entries=new ArrayList<>();
            for(Building b:buildings.values())entries.add(b.category.name()+":"+b.tier+":"+b.charter);
            return String.join(";",entries);
        }
        public void deserialize(String saved,int size){
            buildings.clear();if(saved==null||saved.length()>1024)return;
            for(String s:saved.split(";")){
                String[] parts=s.split(":",-1);if(parts.length!=3)continue;
                try{
                    Category category=Category.valueOf(parts[0]);
                    Building b=new Building(category,Integer.parseInt(parts[1]),parts[2]);
                    // Preserve existing investments when a legacy holding exceeds the new limit.
                    buildings.putIfAbsent(category,b);
                }catch(IllegalArgumentException ignored){}
            }
        }
        public String rejection(int size,Category kind,String action,String branch){
            Building old=buildings.get(kind);
            if("demolish".equals(action)){
                if(old==null)return "No infrastructure to demolish";
                if(kind==Category.FORT&&size>HoldingFootprintPolicy.BASE)
                    return "Defensive Works support the current protected footprint";
                return "";
            }
            if("build".equals(action)){
                if(old!=null)return "Only one "+kind.label+" building is permitted at each hold";
                return slotsUsed()+1>slotsAvailable(size)?"Not enough infrastructure slots":"";
            }
            if(old==null)return "Build "+kind.base+" first";
            if("specialize".equals(action)){
                if(old.tier!=1)return "Charter already selected; demolish and rebuild to change it";
                if(!kind.accepts(branch))return "Unknown charter";
                Building next=new Building(kind,2,branch);
                return slotsUsed()-old.slots()+next.slots()>slotsAvailable(size)?"Charter requires more infrastructure slots":"";
            }
            if("upgrade".equals(action)){
                if(old.tier!=2)return "Only a chartered Level II building can advance to III";
                Building next=new Building(kind,3,old.charter);
                return slotsUsed()-old.slots()+next.slots()>slotsAvailable(size)?"Improvement requires more infrastructure slots":"";
            }
            return "Unknown infrastructure action";
        }
        public Price price(Category kind,String action){
            return new Price(switch(action){case "build"->200;case "specialize"->680;case "upgrade"->1850;default->0;},
                switch(action){case "build"->5;case "specialize"->12;case "upgrade"->28;default->0;});
        }
        public void apply(int size,Category kind,String action,String branch){
            String failure=rejection(size,kind,action,branch);
            if(!failure.isEmpty())throw new IllegalArgumentException(failure);
            Building old=buildings.get(kind);
            switch(action){
                case "build" -> buildings.put(kind,new Building(kind,1,""));
                case "specialize" -> buildings.put(kind,new Building(kind,2,branch));
                case "upgrade" -> buildings.put(kind,new Building(kind,3,old.charter));
                case "demolish" -> buildings.remove(kind);
                default -> throw new IllegalArgumentException("Unknown action");
            }
        }
    }
    public record Price(int emeralds,int growth){}
    public static Category parse(String id){
        try{return Category.valueOf(id.trim().toUpperCase(Locale.ROOT));}catch(Exception ex){return null;}
    }
    public static int maintenance(Building b){return switch(b.tier){case 1->4;case 2->17;default->47;};}

    /** Effective, cumulative, additive bonuses; rates are integer percentages,
     * growth is thousandths of one growth point per economic cycle. Tier III
     * doubles only charter benefits, not the basic building's contribution. */
    public static int effect(Building b,String key){
        int base=switch(b.category){
            case FARMS -> choose(key,"income",10,"growthMilli",750);
            case MARKET -> choose(key,"income",10,"tradePercent",3);
            case WORKSHOP -> choose(key,"recruitDiscount",3,"artilleryDiscount",2);
            case BARRACKS -> choose(key,"deployment",1,"garrisonCapacity",0);
            case FORT -> choose(key,"fortification",1,"garrisonCapacity",0);
            case ADMIN -> choose(key,"adminPercent",5,"influenceRadius",128);
            case INTELLIGENCE -> choose(key,"spyDiscount",5,"sabotageResist",0);
            case ROADS -> choose(key,"tradePercent",3,"movementPercent",3);
        };
        if(b.tier<2)return base;
        int branch=switch(b.category){
            case FARMS -> switch(b.charter){
                case "granaries" -> choose(key,"growthMilli",2600);
                case "exports" -> choose(key,"tradePercent",17,"growthMilli",-400);
                case "tenants" -> choose(key,"income",24);
                default -> 0;
            };
            case MARKET -> switch(b.charter){
                case "exchange" -> choose(key,"tradePercent",18);
                case "bazaar" -> choose(key,"income",26);
                case "caravanserai" -> choose(key,"sabotageResist",30,"income",10);
                default -> 0;
            };
            case WORKSHOP -> switch(b.charter){
                case "armories" -> choose(key,"recruitDiscount",15);
                case "guilds" -> choose(key,"income",25);
                case "foundry" -> choose(key,"artilleryDiscount",28);
                default -> 0;
            };
            case BARRACKS -> switch(b.charter){
                case "muster" -> choose(key,"deployment",2,"recruitDiscount",6);
                case "quarters" -> choose(key,"garrisonCapacity",10,"garrisonUpkeepDiscount",15);
                case "academy" -> choose(key,"heroExperience",35,"income",0);
                default -> 0;
            };
            case FORT -> switch(b.charter){
                case "citadel" -> choose(key,"fortification",3);
                case "outworks" -> choose(key,"defenseRadius",192,"fortification",1);
                case "stores" -> choose(key,"fortification",2,"garrisonUpkeepDiscount",10);
                default -> 0;
            };
            case ADMIN -> switch(b.charter){
                case "chancery" -> choose(key,"adminPercent",18);
                case "treasury" -> choose(key,"income",27);
                case "civic" -> choose(key,"growthMilli",1800,"influenceRadius",256);
                default -> 0;
            };
            case INTELLIGENCE -> switch(b.charter){
                case "spies" -> choose(key,"spyDiscount",18);
                case "counter" -> choose(key,"sabotageResist",35);
                case "informants" -> choose(key,"defenseRadius",256,"spyDiscount",5);
                default -> 0;
            };
            case ROADS -> switch(b.charter){
                case "merchant" -> choose(key,"tradePercent",16);
                case "military" -> choose(key,"movementPercent",15);
                case "frontier" -> choose(key,"defenseRadius",192,"movementPercent",8);
                default -> 0;
            };
        };
        return base+branch*(b.tier==3?2:1);
    }
    private static int choose(String actual,String k1,int v1){return actual.equals(k1)?v1:0;}
    private static int choose(String actual,String k1,int v1,String k2,int v2){
        return actual.equals(k1)?v1:actual.equals(k2)?v2:0;
    }


    public static final String[] EFFECT_KEYS={"income","growthMilli","tradePercent","sabotageResist",
        "recruitDiscount","artilleryDiscount","deployment","garrisonCapacity",
        "garrisonUpkeepDiscount","heroExperience","fortification","defenseRadius","adminPercent",
        "spyDiscount","movementPercent","influenceRadius"};
    public static Map<String,Integer> effects(Building b){
        Map<String,Integer> out=new LinkedHashMap<>();
        for(String key:EFFECT_KEYS){int amount=effect(b,key);if(amount!=0)out.put(key,amount);}
        return out;
    }
    /** The Ledger reads authoritative descriptions and EXACT numeric values
     * from this catalogue; no second set of JS balance constants exists. */
    public static List<Map<String,Object>> catalog(){
        List<Map<String,Object>> results=new ArrayList<>();
        Site temporary=new Site();
        for(Category category:Category.values()){
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("id",category.name());row.put("label",category.label);row.put("base",category.base);
            row.put("baseEffects",effects(new Building(category,1,"")));
            row.put("baseCost",temporary.price(category,"build"));
            row.put("maintenance",new int[]{4,17,47});
            List<Map<String,Object>> branches=new ArrayList<>();
            for(int i=0;i<category.branchIds.length;i++){
                String branch=category.branchIds[i];
                Map<String,Object> tier=new LinkedHashMap<>();
                tier.put("id",branch);tier.put("label",category.branchNames[i]);
                Building second=new Building(category,2,branch),third=new Building(category,3,branch);
                tier.put("slotsII",second.slots());tier.put("slotsIII",third.slots());
                tier.put("effectsII",effects(second));tier.put("effectsIII",effects(third));
                tier.put("costII",temporary.price(category,"specialize"));
                tier.put("costIII",temporary.price(category,"upgrade"));
                branches.add(tier);
            }
            row.put("branches",branches);results.add(row);
        }
        return results;
    }

    /** Shared Great Work attrition curve; virtual and player simulation must
     * agree on the same exposure thresholds with no random free casualties. */
    public static int miasmaCasualties(int exposedCycles){
        return exposedCycles<2?0:exposedCycles<4?1:2;
    }
    public static int discounted(int cost,int percent){return Math.max(1,(int)Math.ceil(cost*(100-Math.min(70,Math.max(0,percent)))/100.0));}
    public static int administration(int original,int percent){return Math.max(0,original*(100-Math.min(65,Math.max(0,percent)))/100);}
}
