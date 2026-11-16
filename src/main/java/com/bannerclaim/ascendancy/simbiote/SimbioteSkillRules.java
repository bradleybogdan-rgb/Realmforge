package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import java.util.*;

/**
 * Simbiote milestone II: five fully addressed first skills (one per exclusive path),
 * each with three mutually exclusive behavioral modes.
 * The other twenty skills and all tertiary upgrades are NOT purchasable until implemented.
 */
public final class SimbioteSkillRules {
    public record Mode(String id, String title, String effect) {}
    public record Skill(String id, String title, String path, String effect, List<Mode> modes) {}
    private static Mode mode(String id,String name,String effect){return new Mode(id,name,effect);}
    public static final List<Skill> FIRST_SKILLS=List.of(
        new Skill("fleshshift","Fleshshift","chimera",
            "Redirect skeletal tension into a physical change of movement.",
            List.of(
                mode("springcoil","Springcoil","Compress a tendon spring and launch upward from the ground."),
                mode("skimmer","Skimmer","Extrude aquatic fins to surge through water."),
                mode("fracture_step","Fracture Step","Release stored tension as a low, directional sprint launch."))),
        new Skill("borrowed_skin","Borrowed Skin","skinthief",
            "Lay a shifting outer membrane over your visible form to disrupt creature perception.",
            List.of(
                mode("stillwater","Stillwater","Become visually indistinct while remaining motionless."),
                mode("mothveil","Mothveil","Briefly blur your appearance as you retreat."),
                mode("ghost_scent","Ghost Scent","Mask your scent and motion while crouching."))),
        new Skill("infectious_touch","Infectious Touch","virophage",
            "Prime your forearm with a short-lived biological infection for the next melee contact.",
            List.of(
                mode("nerve_lock","Nerve Lock","Disrupt a hostile creature's movement nerves."),
                mode("atrophy","Atrophy","Weaken a hostile creature's musculature."),
                mode("fever","Fever","Overwhelm susceptible hostile biology with a brief toxin."))),
        new Skill("lurking_limb","Lurking Limb","the_extruded",
            "Project a short-range limb onto an eligible hostile creature.",
            List.of(
                mode("snare","Snare","Pull the target toward your body."),
                mode("repulse","Repulse","Throw the target backward from your body."),
                mode("vault","Vault","Use the connected limb to propel yourself toward the target."))),
        new Skill("slipform","Slipform","the_unbound",
            "Liquefy the outer body for a fast evasive burst through ordinary collision physics.",
            List.of(
                mode("forward","Forward Slip","Flow directly ahead across clear ground."),
                mode("backwash","Backwash","Flow backwards while facing your threat."),
                mode("lateral","Lateral Slip","Flow to the side without rotating your gaze.")))
    );
    public static final String SKILL_PREFIX="sim_skill_";
    public static final String MODE_PREFIX="sim_mode_";
    public static Skill skill(String id){
        return FIRST_SKILLS.stream().filter(s->s.id().equals(id)).findFirst().orElse(null);
    }
    public static String key(Skill skill){return SKILL_PREFIX+skill.id();}
    public static String modeKey(Skill skill,Mode mode){return MODE_PREFIX+skill.id()+"_"+mode.id();}
    public static boolean owns(Progress p,Skill skill){return skill!=null&&p.unlocked.contains(key(skill));}
    public static Mode selected(Progress p,Skill skill){
        if(skill==null)return null;
        for(Mode mode:skill.modes())if(p.unlocked.contains(modeKey(skill,mode)))return mode;
        return null;
    }
    public static String check(Progress p,String id) {
        if(!"simbiote".equals(p.primary))return "Requires Simbiote Calling";
        if(id==null||id.length()>80)return "Unknown biological node";
        Skill skill=skill(id.startsWith(SKILL_PREFIX)?id.substring(SKILL_PREFIX.length()):"");
        if(skill!=null){
            if(!skill.path().equals(p.archetype))return "Choose the "+skill.path()+" evolution";
            if(owns(p,skill))return "Already integrated";
            if(p.points<1)return "Requires one Ascendancy skill point";
            return "";
        }
        for(Skill s:FIRST_SKILLS)for(Mode m:s.modes()){
            if(!modeKey(s,m).equals(id))continue;
            if(!s.path().equals(p.archetype))return "Wrong evolutionary path";
            if(!owns(p,s))return "Integrate "+s.title()+" first";
            if(selected(p,s)!=null)return "Only one behavioral mode may be integrated";
            if(p.points<1)return "Requires one Ascendancy skill point";
            return "";
        }
        return "Node unavailable until its unique mechanics are implemented";
    }
    public static String unlock(Progress p,String id){
        String reason=check(p,id);
        if(!reason.isEmpty())throw new IllegalArgumentException(reason);
        p.points--;
        p.unlocked.add(id);
        return "Integrated "+id.replace('_',' ')+". Remaining skill points: "+p.points+".";
    }
    public record Node(String id,String title,String path,String kind,String description,
                       String reason,boolean owned,boolean implemented) {}
    public static List<Node> view(Progress p){
        List<Node> out=new ArrayList<>();
        for(Skill skill:FIRST_SKILLS){
            String id=key(skill);
            out.add(new Node(id,skill.title(),skill.path(),"skill",skill.effect(),check(p,id),p.unlocked.contains(id),true));
            for(Mode mode:skill.modes()){
                id=modeKey(skill,mode);
                out.add(new Node(id,mode.title(),skill.path(),"mode",mode.effect(),check(p,id),p.unlocked.contains(id),true));
            }
        }
        return List.copyOf(out);
    }
    private SimbioteSkillRules(){}
}
