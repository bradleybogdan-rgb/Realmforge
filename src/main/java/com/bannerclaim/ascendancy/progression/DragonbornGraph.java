package com.bannerclaim.ascendancy.progression;
import java.util.*;
/** Authoritative Dragonborn foundation. Real dragon forms stay sealed until their trials are built. */
public final class DragonbornGraph {
    public record Node(String id,String name,String chapter,String description,String parent,String clue,int cost){}
    public record Bloodline(String id,String name,String role,String origin){}
    private static final Map<String,Node> NODES=new LinkedHashMap<>();
    private static final List<Bloodline> BLOODLINES=List.of(
        new Bloodline("strata_wyrm","Strata Wyrm","Burrowing and geologic sensing","Overworld / Deep Earth"),
        new Bloodline("aerie_wyrm","Aerie Wyrm","Momentum and aerial hunting","Overworld / High Skies"),
        new Bloodline("brood_wyrm","Brood Wyrm","Living ecosystems and adaptation","Overworld / Wilds"),
        new Bloodline("crucible_wyrm","Crucible Wyrm","Internal forging and refinement","Nether"),
        new Bloodline("parallax_wyrm","Parallax Wyrm","Spatial navigation and anchors","The End"));
    static {
        add("db_wyrmheart","Wyrmheart","AWAKENING","Your sleeping dragon heart awakens.","","",1);
        add("db_sight","Depthsight","BODY","Crouch to see through natural darkness.","db_wyrmheart","deep_echo",1);
        add("db_talons","Stonegrip","BODY","Grip vertical stone while crouching to arrest a fall.","db_wyrmheart","high_roost",1);
        add("db_scales","Scale Mantle","BODY","Growing scales provide a persistent layer of protection.","db_wyrmheart","survived_blow",1);
        add("db_breathcraft","First Exhalation","BREATH","Inhale, build pressure and release a directed cone of dragonfire.","db_wyrmheart","ember_witness",1);
        add("db_wings","Wing Membranes","WINGS","Hold crouch while airborne to unfurl your wings and slow your descent.","db_wyrmheart","high_roost",1);
        add("db_glide","Instinctive Glide","WINGS","With wings deployed, steer by looking: dives build speed, and pulling up spends momentum for lift.","db_wings","freefall",1);
        validate();
    }
    private static void add(String id,String name,String chapter,String description,String parent,String clue,int cost){
        if(NODES.putIfAbsent(id,new Node(id,name,chapter,description,parent,clue,cost))!=null)throw new IllegalStateException("Duplicate "+id);
    }
    public static Collection<Node> nodes(){return Collections.unmodifiableCollection(NODES.values());}
    public static Node get(String id){return NODES.get(id);}
    public static List<Bloodline> bloodlines(){return BLOODLINES;}
    public static boolean knownDiscovery(String key){return key!=null&&!key.isBlank()&&NODES.values().stream().anyMatch(n->key.equals(n.clue()));}
    public static String check(String primary,Set<String>unlocked,Set<String>discovered,int points,String id){
        Node n=get(id);
        if(n==null)return "Unknown Dragonborn node";
        if(!"dragonborn".equals(primary))return "Requires Dragonborn";
        if(unlocked.contains(id))return "Already awakened";
        if(points<n.cost())return "Not enough mastery points";
        if(!n.parent().isBlank()&&!unlocked.contains(n.parent()))return "Requires "+get(n.parent()).name();
        if(!n.clue().isBlank()&&!discovered.contains(n.clue()))return "Codex clue not found: "+n.clue().replace('_',' ');
        return "";
    }
    public static void validate(){
        if(BLOODLINES.size()!=5||new HashSet<>(BLOODLINES.stream().map(Bloodline::id).toList()).size()!=5)throw new IllegalStateException("Expected five bloodlines");
        for(Node n:NODES.values()){
            if(n.cost()<1||n.description().isBlank())throw new IllegalStateException("Incomplete "+n.id());
            Set<String>seen=new HashSet<>();Node at=n;
            while(!at.parent().isBlank()){
                if(!seen.add(at.id()))throw new IllegalStateException("Cycle "+n.id());
                at=NODES.get(at.parent());
                if(at==null)throw new IllegalStateException("Missing prerequisite "+n.id());
            }
        }
    }
    private DragonbornGraph(){}
}
