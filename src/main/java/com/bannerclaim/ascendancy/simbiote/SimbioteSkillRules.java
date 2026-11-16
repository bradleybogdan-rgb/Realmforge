package com.bannerclaim.ascendancy.simbiote;

import com.bannerclaim.ascendancy.progression.Progress;
import java.util.*;

/**
 * Simbiote milestones II–VI: five implemented skills in each exclusive path,
 * each with three mutually exclusive and mechanically different behavioral modes.
 * All 25 signature skills and 75 behavior modes are now authored; tertiary upgrades remain locked until implemented.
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
    /** Second authored skill per Ascendancy. Each mode changes real server-side behaviour. */
    public static final List<Skill> SECOND_SKILLS=List.of(
        new Skill("bonecraft","Bonecraft","chimera",
            "Extrude skeletal tissue as a weapon, defensive brace, or climbing apparatus.",
            List.of(
                mode("spine_fan","Spine Fan","Unfurl a short-range radial spray of physical spines that repels hostile attackers."),
                mode("marrow_guard","Marrow Guard","Thicken an internal skeletal cage that absorbs incoming impact for a short time."),
                mode("wall_claws","Wall Claws","Grow articulated bone hooks and spring vertically from a nearby solid surface."))),
        new Skill("scentcraft","Scentcraft","skinthief",
            "Manipulate trace signals to track, distract and evade creature perception.",
            List.of(
                mode("trail_read","Trail Reader","Read an active nearby predator trail and briefly reveal its bearer."),
                mode("false_trail","False Trail","Deposit a temporary scent decoy that misdirects hostile pursuers that lose sight of you."),
                mode("odorveil","Odorveil","Suppress your biological trail while crouching to confuse sightless pursuit."))),
        new Skill("parasitic_seed","Parasitic Seed","virophage",
            "Attach a bounded parasite to one visible hostile host and observe its physiological response.",
            List.of(
                mode("nerve_seed","Nerve Seed","Pulse into a hostile target's movement nerves to interfere with locomotion."),
                mode("leech_seed","Leech Seed","Draw a small amount of vitality from a tethered hostile target back into the host."),
                mode("lantern_seed","Lantern Seed","Reveal the infected creature through living bioluminescence."))),
        new Skill("sinew_harpoon","Sinew Harpoon","the_extruded",
            "Anchor living fiber to surfaces and unattended objects, changing real momentum.",
            List.of(
                mode("pendulum","Pendulum","Maintain an elastic line to swing around a solid environmental anchor."),
                mode("retrieval","Retrieval Tendon","Pull a dropped item through visible air toward your body; ordinary pickup rules still apply."),
                mode("winch","Muscular Winch","Reel your body directly toward a visible surface without teleporting."))),
        new Skill("split_self","Split Self","the_unbound",
            "Shed a temporary sensory organ; full independent body control remains a later progression goal.",
            List.of(
                mode("eyelet","Eyelet","Leave an exposed sensory fragment that reports hostile movement from its temporary position."),
                mode("trip_flesh","Trip Flesh","Leave a single-use living trip snare that retracts after touching a hostile."),
                mode("recoil_thread","Recoil Thread","Leave an elastic anchor that can pull the body back across clear space.")))
    );
    /** Third, deliberately distinct physical specialization per evolutionary path. */
    public static final List<Skill> THIRD_SKILLS=List.of(
        new Skill("tendon_engine","Tendon Engine","chimera",
            "Treat elastic musculature as a mechanical engine to transform impact and terrain contact into motion.",
            List.of(
                mode("ceiling_winch","Ceiling Winch","Latch to a reachable overhead surface and launch upward with controlled sinew tension."),
                mode("impact_brace","Impact Brace","Grow compressible skeletal struts to absorb the next hard landing or collision."),
                mode("recoil_stride","Recoil Stride","Convert forward locomotion into a short muscular burst with follow-through."))),
        new Skill("mimic_anatomy","Mimic Anatomy","skinthief",
            "Express studied physiological traits through living appendages rather than a purely visual disguise.",
            List.of(
                mode("arachnid_grip","Arachnid Grip","Cling and propel yourself along a nearby wall using temporary hooked joints."),
                mode("gill_weave","Gill Weave","Grow an underwater respiratory and propulsion organ while submerged."),
                mode("predator_gait","Predator Gait","Redistribute muscle and joints for brief sustained pursuit over rough terrain."))),
        new Skill("cellular_rewriting","Cellular Rewriting","virophage",
            "Rewire a susceptible hostile creature's active motor functions through a temporary invasive filament.",
            List.of(
                mode("motor_seizure","Motor Seizure","Pulse a visible hostile creature's legs to interrupt consecutive movements."),
                mode("counterreflex","Counterreflex","Invert the creature's active lunge with a sudden nerve-driven knockback."),
                mode("neural_beacon","Neural Beacon","Make a susceptible creature's nervous system visible and leave a brief tracking signal."))),
        new Skill("bone_bloom","Bone Bloom","the_extruded",
            "Extrude rapid skeletal architecture outside the body as a weapon or momentary physical brace.",
            List.of(
                mode("rib_cage","Rib Cage","Unfurl a temporary defensive bone fan that intercepts an incoming attack."),
                mode("spine_cone","Spine Cone","Launch a directional cone of short-range bone spears into visible hostiles."),
                mode("thorn_ring","Thorn Ring","Push away nearby hostile attackers with a radial burst of hard tissue."))),
        new Skill("empty_husk","Empty Husk","the_unbound",
            "Separate transient surface tissue without leaving the vulnerable original body behind.",
            List.of(
                mode("husk_shell","Husk Shell","Fold the host into a stationary biological shell that resists one incoming impact."),
                mode("shed_decoy","Shed Decoy","Abandon a transient false silhouette that distracts hostiles after line of sight breaks."),
                mode("umbilical_anchor","Umbilical Anchor","Plant a temporary tendon anchor and later pull back toward it through ordinary physics.")))
    );
    /** Fourth biological skill: in-world systems, no imitation of future ultimate abilities. */
    public static final List<Skill> FOURTH_SKILLS=List.of(
        new Skill("adaptive_organs","Adaptive Organs","chimera",
            "Grow specialized organs responding to immediate environmental and physiological demands.",
            List.of(
                mode("echo_lung","Echo Lung","Release a pulse of tissue vibration to locate nearby living threats, including obscured movement."),
                mode("thermal_mantle","Thermal Mantle","Grow insulating tissue that protects the body from heat and gives temporary breathing resilience."),
                mode("emergency_molt","Emergency Molt","Trade food and biomass for a vulnerable stationary regeneration sequence."))),
        new Skill("false_flesh","False Flesh","skinthief",
            "Shed a short-lived imitation of yourself that exploits hostile creatures' tracking instincts.",
            List.of(
                mode("lure_husk","Lure Husk","Create a temporary biological silhouette that draws hostile pursuers after they lose sight of you."),
                mode("false_footfalls","False Footfalls","Plant misleading footstep sensations that send nearby searching hostiles down a false route."),
                mode("scent_masque","Scent Masque","Mask your immediate presence by confusing pursuing hostile creatures' scent detection."))),
        new Skill("contagion","Contagion","virophage",
            "Briefly distribute fictional parasitic signals between nearby susceptible hostile creatures.",
            List.of(
                mode("relay_strain","Relay Strain","Transfer a motor-inhibiting infection from one marked hostile to two visible nearby hostiles."),
                mode("spore_burst","Spore Burst","Trigger a localized weakening cloud around an infected hostile, affecting enemies only."),
                mode("antibody_harvest","Antibody Harvest","Withdraw an existing living infection to reclaim a small amount of biomass and heal tissue."))),
        new Skill("creepweave","Creepweave","the_extruded",
            "Lay a temporary sensory membrane across immediately surrounding solid terrain.",
            List.of(
                mode("nerve_mat","Nerve Mat","Read footsteps through a small creep membrane and notify the host of nearby hostile movement."),
                mode("trip_tissue","Trip Tissue","Tighten the membrane to slow hostile creatures crossing its immediate surface."),
                mode("rooted_guard","Rooted Guard","Brace your body against damage while standing on connected living tissue."))),
        new Skill("inhabit","Inhabit","the_unbound",
            "Establish a short-range neural link to a compatible hostile biological host; full remote body control is not yet available.",
            List.of(
                mode("sensory_link","Sensory Link","Read the linked creature's position and biological state without relocating the player's viewpoint."),
                mode("motor_suggestion","Motor Suggestion","Temporarily steer a susceptible hostile creature toward a visible nearby point using its normal pathfinding."),
                mode("rejection_reflex","Rejection Reflex","Force the linked hostile away as the parasite recoils toward its original host.")))
    );
    /** Fifth/ultimate anatomical skill per Ascendancy; active modes never grant remote invulnerability. */
    public static final List<Skill> ULTIMATE_SKILLS=List.of(
        new Skill("apex_mutation","Apex Mutation","chimera",
            "Unfurl an apex organism whose specialized structural organs alter physical combat and mobility.",
            List.of(
                mode("juggernaut","Juggernaut Morph","Grow a heavy braced carapace that absorbs impacts and sends enemies back on contact."),
                mode("hunter","Hunter Morph","Reorganize skeletal leverage for powerful lunges and relentless target pursuit."),
                mode("aerial","Aerial Morph","Grow a large gliding membrane that converts falls into controlled horizontal travel."))),
        new Skill("perfect_impostor","Perfect Impostor","skinthief",
            "Synchronize texture, scent and movement to confuse the biological recognition of hostile creatures.",
            List.of(
                mode("facsimile","Living Facsimile","Mimic a studied creature's presence while keeping the original player's vulnerable body."),
                mode("mirrored_prey","Mirrored Prey","Leave a sequence of living afterimages to interrupt hostile pursuit."),
                mode("stolen_instinct","Stolen Instinct","Anticipate a pursuing predator and counter its next physical lunge."))),
        new Skill("host_assimilation","Host Assimilation","virophage",
            "Temporarily digest an eligible infected enemy's unique physiology to aid the original host.",
            List.of(
                mode("devour","Voracious Devour","Drain a bounded amount of health from an infected hostile to regenerate the host."),
                mode("nerve_crown","Nerve Crown","Interrupt the infected hostile and briefly stun a small group of eligible nearby enemies."),
                mode("adapted_immunity","Adapted Immunity","Convert the infected host's tissue into short-lived healing and resistance."))),
        new Skill("monstrous_emergence","Monstrous Emergence","the_extruded",
            "Unfurl an enormous temporary mantle of externalized limbs centered on the original player.",
            List.of(
                mode("colossus","Colossus Limbs","Wield a short-lived set of heavy extruded forelimbs that repel close-range hostiles."),
                mode("living_aegis","Living Aegis","Grow a mobile defensive canopy that intercepts the next several direct blows."),
                mode("rootspine","Rootspine Emergence","Anchor a short-lived spine network to the ground that restrains approaching hostiles."))),
        new Skill("reconstitution","Reconstitution","the_unbound",
            "Reform the original biological vessel from retained tissue, without duplicating the player's identity.",
            List.of(
                mode("cocoon","Rebirth Cocoon","Grow an anchored temporary organ that can interrupt one otherwise fatal impact."),
                mode("scatter","Scatter and Return","Disperse surface tissue into a short evasive state and reassemble without bypassing blocks."),
                mode("recall","Somatic Recall","Store the last safe host position and pull toward it through ordinary momentum.")))
    );
    public static final List<Skill> IMPLEMENTED_SKILLS;
    static {
        List<Skill> all=new ArrayList<>(FIRST_SKILLS);
        all.addAll(SECOND_SKILLS);
        all.addAll(THIRD_SKILLS);
        all.addAll(FOURTH_SKILLS);
        all.addAll(ULTIMATE_SKILLS);
        IMPLEMENTED_SKILLS=List.copyOf(all);
        if(IMPLEMENTED_SKILLS.size()!=25||IMPLEMENTED_SKILLS.stream().flatMap(skill->skill.modes().stream()).count()!=75)
            throw new IllegalStateException("Simbiote needs 25 implemented skills with 75 authored modes");
    }
    public static final String SKILL_PREFIX="sim_skill_";
    public static final String MODE_PREFIX="sim_mode_";
    public static Skill skill(String id){
        return IMPLEMENTED_SKILLS.stream().filter(s->s.id().equals(id)).findFirst().orElse(null);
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
            if(SECOND_SKILLS.contains(skill)){
                Skill foundation=FIRST_SKILLS.stream().filter(first->first.path().equals(skill.path())).findFirst().orElse(null);
                if(!owns(p,foundation))return "Integrate your first evolutionary skill before growing this organ";
                if(p.achievements.stream().noneMatch(flag->flag.startsWith("sim_morph_")))
                    return "Stabilize one Morphogenesis body plan in the Living Laboratory first";
            }
            if(THIRD_SKILLS.contains(skill)){
                Skill prerequisite=SECOND_SKILLS.stream().filter(second->second.path().equals(skill.path())).findFirst().orElse(null);
                if(!owns(p,prerequisite))return "Integrate your second biological skill before developing this organ";
                if(p.achievements.stream().filter(flag->flag.startsWith("sim_morph_")).count()<2)
                    return "Stabilize two distinct Morphogenesis body plans to develop this organ";
            }
            if(FOURTH_SKILLS.contains(skill)){
                Skill prerequisite=THIRD_SKILLS.stream().filter(third->third.path().equals(skill.path())).findFirst().orElse(null);
                if(!owns(p,prerequisite))return "Integrate your third biological skill before developing this organ";
                if(p.achievements.stream().filter(flag->flag.startsWith("sim_morph_")).count()<3)
                    return "Stabilize three distinct Morphogenesis body plans before growing this organ";
                if(p.achievements.stream().noneMatch(flag->flag.startsWith("sim_stability_")))
                    return "Complete one three-phase Mutation Stabilization stress test before developing this organ";
            }
            if(ULTIMATE_SKILLS.contains(skill)){
                Skill prerequisite=FOURTH_SKILLS.stream()
                    .filter(fourth->fourth.path().equals(skill.path())).findFirst().orElse(null);
                if(!owns(p,prerequisite))return "Integrate your fourth biological skill before attempting this apex mutation";
                if(p.achievements.stream().filter(flag->flag.startsWith("sim_morph_")).count()<4)
                    return "Archive four different Morphogenesis body plans before unlocking this apex organ";
                if(p.achievements.stream().filter(flag->flag.startsWith("sim_stability_")).count()<2)
                    return "Survive two different Mutation Stabilization challenges before this final evolution";
                // Each ultimate specializes in the kind of biological mastery
                // that defines its path; no generic fake skill node is awarded.
                if("skinthief".equals(skill.path()) &&
                    p.achievements.stream().noneMatch(flag->flag.startsWith("sim_mimic_")))
                    return "Calibrate one real creature movement sequence before Perfect Impostor";
                if("virophage".equals(skill.path()) &&
                    p.achievements.stream().noneMatch(flag->flag.startsWith("sim_invasion_")))
                    return "Complete one Parasitic Invasion culture before Host Assimilation";
                if("the_unbound".equals(skill.path()) &&
                    p.achievements.stream().noneMatch(flag->flag.startsWith("sim_recon_")))
                    return "Reconstruct your original host once before Reconstitution";
            }
            if(p.points<1)return "Requires one Ascendancy skill point";
            return "";
        }
        for(Skill s:IMPLEMENTED_SKILLS)for(Mode m:s.modes()){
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
        for(Skill skill:IMPLEMENTED_SKILLS){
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
