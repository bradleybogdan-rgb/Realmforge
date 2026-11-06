package com.bannerclaim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Deed-qualified titles; names alone never grant renown points. */
final class DeedTitles {
    record Progress(int count,String subject) {}
    record Title(String criterion,String name,int rank,int weight,boolean criminal) {}
    private static final String[] CREATURES={"zombie","husk","drowned","zombie_villager","skeleton","stray","bogged","wither_skeleton",
        "creeper","spider","cave_spider","witch","pillager","vindicator","evoker","ravager","vex","phantom","enderman","endermite",
        "silverfish","slime","magma_cube","blaze","ghast","piglin","piglin_brute","zombified_piglin","hoglin","zoglin","guardian","elder_guardian"};
    private static final Map<String,String[]> CIVIC=Map.of(
        "theft",new String[]{"Lightfingered","Pickpocket","Thief","Robber","Plunderer","Master Thief"},
        "vandalism",new String[]{"Troublemaker","Vandal","Defacer","Wrecker","Despoiler","Ruinbringer"},
        "encroachment",new String[]{"Unwelcome Builder","Encroacher","Trespassing Builder","Landgrabber","Usurper","Border Scourge"},
        "trespass",new String[]{"Intruder","Unwelcome Guest","Trespasser","Prowler","Housebreaker","Unwanted Shadow"},
        "civilian",new String[]{"Bloodstained","Manslayer","Murderer","Butcher","Scourge of Innocents","Terror of Villages"},
        "pet",new String[]{"Cruel Hand","Pet Killer","Heartless","Companion Slayer","Breaker of Bonds","Terror of Companions"},
        "golem",new String[]{"Golem Breaker","Ironbreaker","Guardian Killer","Iron Bane","Guardian Scourge","Breaker of Sentinels"},
        "livestock",new String[]{"Herd Harrier","Herd Killer","Livestock Butcher","Herd Despoiler","Scourge of Herds","Bane of Pastures"},
        "assault",new String[]{"Bully","Thug","Assailant","Brute","Violent Menace","Terror of the Streets"},
        "defense",new String[]{"Watchful Traveller","Village Helper","Village Defender","Protector","Guardian of the People","Shield of the Villages"});
    static int catalogueSize(){return CREATURES.length*6+CIVIC.size()*6+12;}
    static boolean criminalCriterion(String key){return CIVIC.containsKey(key)&&!key.equals("defense");}
    private static long[] thresholds(String criterion){return criterion.startsWith("boss:")?new long[]{1,2,3,5,10,25}:java.util.Set.of("civilian","pet","golem","livestock").contains(criterion)?new long[]{1,2,5,10,25,100}
        :criterion.equals("theft")?new long[]{1,16,64,256,1024,4096}:new long[]{5,25,100,250,1000,5000};}
    static Progress progressAtRank(String criterion,String subject,int rank){return new Progress(rank<=0?0:(int)thresholds(criterion)[Math.min(6,rank)-1],subject);}
    static String reason(String key,String subject){return switch(key){
        case "theft" -> "Items taken from settlement storage";
        case "civilian" -> "Villagers killed";
        case "pet" -> "Other people's pets killed";
        case "golem" -> "Settlement iron golems killed";
        case "livestock" -> "Settlement livestock killed";
        case "assault" -> "Assaults on settlement residents";
        case "trespass" -> "Trespassing penalties after the warning period";
        case "vandalism" -> "Unauthorized blocks broken";
        case "encroachment" -> "Unauthorized blocks placed";
        case "defense" -> "Qualifying village-defense kills";
        default -> "Qualifying "+subject+" victories";
    };}
    static String description(Title title,Progress progress){
        return title.name()+" (rank "+title.rank()+"/6)\nEarned for: "+reason(title.criterion(),progress.subject())+": "+progress.count()+".\n"+
            "Goodwill gains: "+(title.criminal()?"-":"+")+(title.rank()*10)+"% where recognized. Fractions are saved; stacked criminal penalties can stop gains at -100%. No combat bonus.\n"+
            (title.criminal()?"Reputation: repeated crimes earn slow, daily-capped notoriety. Title severity never expands its local reach."
                :"Reputation: renown comes from publicized feats, not the title rank. Known titles change villagers' dialogue.");
    }
    static String comment(Title title,long seed){
        String detail=switch(title.criterion()){
            case "legend:infamy" -> "Families speak your name in fear. We have heard what you do to people.";
            case "legend:hybrid" -> "The stories speak of courage and cruelty in the same breath.";
            case "legend:hero" -> "The stories of your deeds have brought people hope.";
            case "theft" -> "Keep your hands out of our stores.";
            case "trespass" -> "A closed door should be enough of a hint.";
            case "vandalism" -> "These walls took our neighbours years to build.";
            case "encroachment" -> "Ask before building on somebody else's land.";
            case "civilian" -> "Our people are not targets for your blade.";
            case "pet" -> "Those animals were somebody's companions.";
            case "golem" -> "Who will stand guard after the iron protectors fall?";
            case "livestock" -> "Those herds are how families make it through winter.";
            case "assault" -> "People should feel safe on their own streets.";
            case "defense" -> "People sleep easier when someone stands against the monsters.";
            default -> "Your victories have given the travellers plenty of stories to tell.";
        };
        return (Math.floorMod(seed,2)==0?"So you're ":"People call you ")+title.name()+". "+detail;
    }
    /** Independent from heroic renown. Only crimes known by the observer contribute. */
    static int notoriety(Map<String,Progress> progress){
        return (int)Math.min(100,notorietyUnits(progress));
    }
    static long notorietyUnits(Map<String,Progress> progress){
        long total=0;
        for(var e:progress.entrySet()){
            long count=Math.max(0,e.getValue().count());
            total+=switch(e.getKey()){
                case "civilian" -> count*20;
                case "pet" -> count*8;
                case "golem" -> count*12;
                case "livestock" -> count*2;
                case "theft" -> (count+7)/8;
                case "vandalism","encroachment" -> count/10;
                case "trespass" -> count/5;
                case "assault" -> count/5;
                default -> 0;
            };
        }
        return total;
    }
    static Title earned(String criterion,Progress progress){
        boolean boss=criterion.startsWith("boss:");
        long[] thresholds=thresholds(criterion);
        int rank=-1;for(int i=0;i<thresholds.length;i++)if(progress.count>=thresholds[i])rank=i;
        if(rank<0)return null;
        String name;boolean criminal=CIVIC.containsKey(criterion)&&!criterion.equals("defense");
        if(CIVIC.containsKey(criterion))name=CIVIC.get(criterion)[rank];
        else if(criterion.equals("boss:minecraft:ender_dragon"))name=new String[]{"Dragon Slayer","Dragon Bane","Endbreaker","Dragon Vanquisher","Scourge of Dragons","Legend of the End"}[rank];
        else if(criterion.equals("boss:minecraft:wither"))name=new String[]{"Wither Slayer","Wither Bane","Witherbreaker","Wither Vanquisher","Scourge of Withers","Conqueror of Decay"}[rank];
        else if(boss||criterion.startsWith("hunt:")){
            String subject=progress.subject==null||progress.subject.isBlank()?"Creature":progress.subject;
            subject=SpyRules.limited(subject,24);
            name=subject+" "+(boss?new String[]{"Slayer","Bane","Vanquisher","Conqueror","Scourge","Nemesis"}
                :new String[]{"Hunter","Stalker","Slayer","Bane","Scourge","Vanquisher"})[rank];
        }else return null;
        int weight=(criterion.equals("civilian")?200:boss?140:criminal?55:criterion.equals("defense")?80:30)+rank*12;
        return new Title(criterion,SpyRules.limited(name,40),rank+1,weight,criminal);
    }
    static List<Title> prominent(Map<String,Progress> progress){
        List<Title> titles=new ArrayList<>();progress.forEach((key,p)->{Title t=earned(key,p);if(t!=null)titles.add(t);});
        return select(titles);
    }
    static List<Title> select(List<Title> candidates){
        List<Title> titles=new ArrayList<>(candidates);
        titles.sort(Comparator.comparingInt(Title::weight).reversed().thenComparing(Title::criterion));
        List<Title> selected=new ArrayList<>(titles.subList(0,Math.min(3,titles.size())));
        if(selected.stream().noneMatch(Title::criminal))titles.stream().filter(Title::criminal).findFirst().ifPresent(crime->{
            if(selected.size()==3)selected.set(2,crime);else selected.add(crime);
        });
        return List.copyOf(selected);
    }
    private DeedTitles() {}
}
