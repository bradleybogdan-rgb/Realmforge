package com.bannerclaim.ascendancy.progression;

import java.util.*;

/** Server-side rulebook for Bloodweb v2. Layout is client-side; legal builds never are.
 * Core: five branches with exactly three alternatives each; ONE skill/branch.
 * Every selected skill: ONE of three mechanical modifiers and TWO of six four-rank
 * individual stat dials. The same grammar applies to the three abilities in
 * the player's single Ascendancy (all three paths can be developed).
 */
public final class VampireGraph {
    public enum Kind { ABILITY, PASSIVE, MODIFIER, TERTIARY, KEYSTONE, ASCENDANCY }
    public record Node(String id, String title, String discipline, Kind kind, int cost,
                       List<String> anyParent, List<String> allParents, List<String> excludes,
                       String archetype, String effect) {}
    private static final Map<String,Node> NODES=new LinkedHashMap<>();
    private static void add(Node node){
        if(NODES.putIfAbsent(node.id(),node)!=null)throw new IllegalStateException("Duplicate Vampire node: "+node.id());
    }
    static {
        for(var skill:VampireWebDesign.SKILLS){
            List<String> rivalSkills=skill.archetype().isBlank()?VampireWebDesign.SKILLS.stream()
                .filter(s->s.archetype().isBlank() && s.branch().equals(skill.branch())&&!s.id().equals(skill.id()))
                .map(VampireWebDesign.Skill::id).toList():List.of();
            add(new Node(skill.id(),skill.title(),skill.branch(),skill.archetype().isBlank()?Kind.ABILITY:Kind.ASCENDANCY,
                skill.archetype().isBlank()?1:3,List.of(),List.of(),rivalSkills,skill.archetype(),skill.effect()));
            for(var modifier:skill.modifiers()){
                List<String> rivalMods=skill.modifiers().stream().filter(m->!m.id().equals(modifier.id()))
                        .map(VampireWebDesign.Modifier::id).toList();
                add(new Node(modifier.id(),modifier.title(),skill.branch(),Kind.MODIFIER,1,List.of(),
                        List.of(skill.id()),rivalMods,skill.archetype(),modifier.effect()));
            }
            for(var family:skill.tertiaries())for(int rank=1;rank<=4;rank++){
                String id=VampireAugments.id(skill.id(),family.id(),rank);
                String prev=rank==1?skill.id():VampireAugments.id(skill.id(),family.id(),rank-1);
                add(new Node(id,family.title()+" "+rank+"/4",skill.branch(),Kind.TERTIARY,1,
                        List.of(),List.of(prev),List.of(),skill.archetype(),
                        skill.title()+" · "+family.title()+" "+rank+"/4: "+family.effect()+
                        ". Only two of this skill's six tertiary diamonds can be chosen; each reaches rank four."));
            }
        }
        validate();
    }
    public static Collection<Node> nodes(){return Collections.unmodifiableCollection(NODES.values());}
    public static Node get(String id){return NODES.get(id);}
    /** Dynamic tooltip/title for the six Bat Arts tertiary diamonds. These
     * are not additional skills: all ranks retain their original purchase IDs.
     */
    public static String displayTitle(Node node,Set<String> owned) {
        VampireAugments.Key key=VampireAugments.parse(node.id());
        if(key==null||!"bat_form".equals(key.owner()))return node.title();
        var shown=VampireBatArtUpgrades.display(VampireBatArtUpgrades.selected(owned),key.family());
        return shown.title()+" "+key.tier()+"/4";
    }
    public static String displayEffect(Node node,Set<String> owned) {
        VampireAugments.Key key=VampireAugments.parse(node.id());
        if(key==null||!"bat_form".equals(key.owner()))return node.effect();
        var shown=VampireBatArtUpgrades.display(VampireBatArtUpgrades.selected(owned),key.family());
        return "Bat Arts · "+shown.title()+" "+key.tier()+"/4: "+shown.effect()
                +" Only two tertiary families may be trained to rank four.";
    }
    public static long sharedPowerCount(Set<String> owned){
        return VampireWebDesign.SKILLS.stream().filter(s->s.archetype().isBlank()&&owned.contains(s.id())).count();
    }
    public static int selectedFamilies(Set<String> owned,String skill){
        var spec=VampireWebDesign.skill(skill);if(spec==null)return 0;
        int count=0;
        for(var family:spec.tertiaries())if(VampireAugments.level(owned,skill,family.id())>0)count++;
        return count;
    }
    public static String check(Progress p,String id){
        Node n=NODES.get(id);
        if(n==null)return "Unknown Vampire node";
        if(!"vampire".equals(p.primary))return "Requires Vampire primary class";
        if(p.unlocked.contains(id))return "Already unlocked";
        if(p.points<n.cost())return "Insufficient points (need "+n.cost()+")";
        if(!n.archetype().isBlank()&&!n.archetype().equals(p.archetype))return "Requires Ascendancy: "+n.archetype().replace('_',' ');
        for(String blocked:n.excludes())if(p.unlocked.contains(blocked))return n.kind()==Kind.MODIFIER?
                "Only one behavioral modifier may be chosen for this skill":
                "Choose only one skill in this branch";
        for(String prerequisite:n.allParents())if(!p.unlocked.contains(prerequisite))return "Requires "+prerequisite;
        if(!n.anyParent().isEmpty()&&n.anyParent().stream().noneMatch(p.unlocked::contains))
            return "Requires one of "+String.join(", ",n.anyParent());
        var key=VampireAugments.parse(id);
        if(key!=null && key.tier()==1){
            var spec=VampireWebDesign.skill(key.owner());
            if(spec!=null && spec.modifiers().stream().noneMatch(m->p.unlocked.contains(m.id())))
                return "Choose one behavioral modifier before tuning this skill";
            if(selectedFamilies(p.unlocked,key.owner())>=2)
                return "This skill already has two tertiary families; other diamonds are sealed";
        }
        return "";
    }
    public static void validate(){
        if(VampireWebDesign.SKILLS.size()!=30)throw new IllegalStateException("Expected 30 authored skills");
        if(VampireWebDesign.SKILLS.stream().filter(s->s.archetype().isBlank()).count()!=15)
            throw new IllegalStateException("Expected 15 shared skills");
        for(String branch:List.of("predation","domination","bloodcraft","monstrosity","shadow"))
            if(VampireWebDesign.SKILLS.stream().filter(s->s.archetype().isBlank()&&s.branch().equals(branch)).count()!=3)
                throw new IllegalStateException("Branch must have three skills: "+branch);
        for(String asc:List.of("nightstalker","blood_sovereign","dreadlord","crimson_alchemist","sanguine_oracle"))
            if(VampireWebDesign.SKILLS.stream().filter(s->s.archetype().equals(asc)).count()!=3)
                throw new IllegalStateException("Ascendancy needs three skill paths: "+asc);
        if(NODES.size()!=30+90+30*6*4)throw new IllegalStateException("Expected exactly 840 purchasable nodes, not "+NODES.size());
        for(Node n:NODES.values()){
            if(n.cost()<1)throw new IllegalStateException("Non-positive cost: "+n.id());
            for(String id:n.anyParent())require(id,n.id());
            for(String id:n.allParents())require(id,n.id());
            for(String id:n.excludes())require(id,n.id());
        }
    }
    private static void require(String id,String from){
        if(!NODES.containsKey(id)||id.equals(from))throw new IllegalStateException("Invalid reference "+from+" -> "+id);
    }
    private VampireGraph() {}
}
