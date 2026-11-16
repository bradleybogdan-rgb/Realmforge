package com.bannerclaim.ascendancy.simbiote;

import java.util.*;

/** Specific, individually authored proposed tertiaries for milestone-II first skills.
 * Not purchasable or active until unique server-side mechanics and audits exist.
 * Never confuse a proposed genomic design with a registered runtime ability. */
public final class SimbioteTertiaryDesign {
    public record Tertiary(String id,String title,String effect) {}
    public record Family(String skill,String mode,List<Tertiary> tertiaries) {}
    private static Tertiary t(String id,String title,String effect){return new Tertiary(id,title,effect);}
    public static final List<Family> FAMILIES=List.of(
        new Family("fleshshift","springcoil",List.of(
            t("wall_rebound","Wall Rebound","Convert the spring's first wall contact into a second directional leap."),
            t("ceiling_kick","Ceiling Kick","Press into overhead stone, then redirect the stored force sideways."),
            t("impact_corkscrew","Impact Corkscrew","Turn a descending spring leap into a twisting area stagger."),
            t("spring_catch","Spring Catch","Grow a tendon catch beneath a falling ally to soften a permitted landing."),
            t("cradle_fall","Cradle Fall","Extrude a temporary membrane that converts a failed leap into a controllable descent."),
            t("stagger_vault","Stagger Vault","Use the instant an enemy recoils to spring across its exposed side.")
        )),
        new Family("fleshshift","skimmer",List.of(
            t("wake_needle","Wake Needle","Slip into the narrow wake behind an aquatic creature to reduce drag."),
            t("gill_siphon","Gill Siphon","Grow external gills that draw breath from flowing water without surfacing."),
            t("jet_fins","Jet Fins","Pump muscular fins in successive bursts around underwater obstacles."),
            t("cavitation_shield","Cavitation Shield","Shape a bubble layer that softens one underwater collision."),
            t("reed_stillness","Reed Stillness","Fold the fins around a submerged body to remain almost motionless without sinking."),
            t("breach_launch","Breach Launch","Convert underwater momentum into an arcing leap above the surface.")
        )),
        new Family("fleshshift","fracture_step",List.of(
            t("hurdle_break","Hurdle Break","Automatically lift a low limb over small obstacles during a charge."),
            t("lunging_talon","Lunging Talon","Follow a completed step with an angled, extended claw strike."),
            t("tandem_recoil","Tandem Recoil","Chain a backward recoil into one forward counter-launch."),
            t("footing_memory","Footing Memory","Brace against the last contacted surface when landing on loose terrain."),
            t("blind_turn","Blind Turn","Use a planted tail to change direction sharply during a low dash."),
            t("panic_shedding","Panic Shedding","Shed an outer tissue layer to escape a slowing biological grapple.")
        )),
        new Family("borrowed_skin","stillwater",List.of(
            t("texture_memory","Texture Memory","Recall a studied stone or bark surface as a stationary skin pattern."),
            t("breath_hold","Breath Hold","Suppress visible respiratory movement while concealing yourself."),
            t("surface_peel","Surface Peel","Leave a fragile surface imprint when withdrawing from concealment."),
            t("static_snare","Static Snare","Project a thin sensory thread that reveals a creature approaching the hiding place."),
            t("concealed_pulse","Concealed Pulse","Read one nearby footstep vibration without moving the host."),
            t("living_bark","Living Bark","Harden the stationary mimic membrane against a glancing blow.")
        )),
        new Family("borrowed_skin","mothveil",List.of(
            t("flicker_trail","Flicker Trail","Shed successive translucent outlines along the direction of retreat."),
            t("split_silhouette","Split Silhouette","Divide the visual afterimage into two briefly divergent false motions."),
            t("silence_shift","Silence Shift","Compress the first landing after a retreat to suppress a footstep cue."),
            t("corner_fold","Corner Fold","Flex the membrane around a corner while keeping normal world collision."),
            t("blindside_flash","Blindside Flash","Scatter reflective scales when a hostile creature suddenly closes in."),
            t("moth_drift","Moth Drift","Unfurl a thin membrane that slows descent during the last moment of evasion.")
        )),
        new Family("borrowed_skin","ghost_scent",List.of(
            t("scent_anchor","Scent Anchor","Leave a trace at a chosen location to confuse a creature following your previous route."),
            t("odor_mask","Odor Mask","Temporarily blend your scent with an observed passive creature species."),
            t("predator_reading","Predator Reading","Sense when a nearby hunter is tracking your scent instead of sight."),
            t("safe_crossing","Safe Crossing","Reduce the trail left on a deliberate crouched crossing."),
            t("trail_swap","Trail Swap","Deposit a false trail along a short alternate route."),
            t("scent_bloom","Scent Bloom","Release a concentrated odor cloud that interrupts tracking at close range.")
        )),
        new Family("infectious_touch","nerve_lock",List.of(
            t("joint_stutter","Joint Stutter","Disrupt the next pivot of a susceptible hostile limb."),
            t("reflex_delay","Reflex Delay","Briefly delay the creature's next reactive turn after contact."),
            t("balance_theft","Balance Theft","Exploit a successful nerve lock to trip a charging target."),
            t("claw_slip","Claw Slip","Cause a caught hostile limb to release its grip on a tether."),
            t("motor_rebound","Motor Rebound","Convert the target's attempted lunge into a short stumble."),
            t("somatic_echo","Somatic Echo","Read the infected creature's muscular movement through a temporary sensory trace.")
        )),
        new Family("infectious_touch","atrophy",List.of(
            t("grip_failure","Grip Failure","Weaken an attacking limb immediately after a successful contact."),
            t("deep_fatigue","Deep Fatigue","Make repeated sprinting movements strain susceptible hostile muscles."),
            t("aching_tendon","Aching Tendon","Expose a short opening when a weakened creature attempts to leap."),
            t("tissue_tether","Tissue Tether","Form a brief connective thread that tracks the weakened target."),
            t("kinetic_absorption","Kinetic Absorption","Harvest a fraction of physical strain from a successful hostile knockback."),
            t("weakness_relay","Weakness Relay","Pass a mild atrophy response to a second nearby susceptible enemy.")
        )),
        new Family("infectious_touch","fever",List.of(
            t("heat_read","Heat Read","Expose a warmer sensory outline around the infected creature."),
            t("catalytic_pulse","Catalytic Pulse","Release an extra fever response when the target enters water."),
            t("metabolic_drag","Metabolic Drag","Disrupt rapid movement by redirecting the target's stored metabolic energy."),
            t("sterile_turn","Sterile Turn","Retract the infection harmlessly if the target becomes protected or non-hostile."),
            t("fever_cloud","Fever Cloud","Expel a tiny fading burst of spores when the infected target falls."),
            t("toxic_memory","Toxic Memory","Record the defeated susceptible species' reaction in the genetic archive.")
        )),
        new Family("lurking_limb","snare",List.of(
            t("twin_hook","Twin Hook","Grow a second hooked thread for a simultaneous two-point snare."),
            t("wall_pin","Wall Pin","Anchor the captured line to nearby solid terrain for a brief stagger."),
            t("counterpull","Counterpull","Tighten the limb as the target attempts to retreat."),
            t("ground_stitch","Ground Stitch","Thread a tendon briefly through adjacent ground to obstruct movement."),
            t("capture_arc","Capture Arc","Redirect the snagged target along an arc rather than straight toward the host."),
            t("tether_parry","Tether Parry","Intercept a visible incoming blow with a taut hooked limb.")
        )),
        new Family("lurking_limb","repulse",List.of(
            t("radial_spines","Radial Spines","Unfold defensive spurs around the repulsion point."),
            t("pillar_brace","Pillar Brace","Anchor another limb into ground so the repulsion doesn't push the host backward."),
            t("air_burst","Air Burst","Turn a successful launch into a narrow upward displacement."),
            t("rebound_guard","Rebound Guard","Catch a rebounding hostile body before it returns to melee range."),
            t("ring_ripple","Ring Ripple","Spread a short visual shockwave to reveal the repulse boundary."),
            t("momentum_siphon","Momentum Siphon","Store part of a charging target's motion for the next organic pull.")
        )),
        new Family("lurking_limb","vault",List.of(
            t("swing_through","Swing Through","Preserve lateral momentum when the living limb passes its anchor."),
            t("counterweight","Counterweight","Grow a weighted extension to alter a vault trajectory midair."),
            t("hook_to_wall","Hook to Wall","Redirect a vault from a hostile target to visible nearby stone."),
            t("air_brake","Air Brake","Open a membrane to slow the final approach and avoid overshooting."),
            t("sling_release","Sling Release","Release the tendon at peak tension for a controlled leap."),
            t("rescue_spool","Rescue Spool","Use a consenting ally as a temporary assist point rather than an involuntary target.")
        )),
        new Family("slipform","forward",List.of(
            t("bone_slip","Bone Slip","Temporarily compress peripheral bone to skim beneath a low obstacle where collision allows."),
            t("low_profile","Low Profile","Drop the body's silhouette during a forward dodge."),
            t("skimming_edge","Skimming Edge","Trace a solid wall and continue sliding along its surface instead of stopping."),
            t("seam_sense","Seam Sense","Feel narrow traversable gaps in nearby terrain before committing to a dash."),
            t("landing_curl","Landing Curl","Roll into a protective tissue knot on completion of a forward burst."),
            t("fluid_wake","Fluid Wake","Leave a short-lived film that reveals a pursuer crossing your route.")
        )),
        new Family("slipform","backwash",List.of(
            t("backward_eyes","Backward Eyes","Grow rear sensory pits that identify an obstacle behind the retreat."),
            t("return_snap","Return Snap","Store a retreat's elastic force for a counter-step."),
            t("rear_spines","Rear Spines","Unfurl a protective spine fan toward a pursuer during withdrawal."),
            t("break_grapple","Break Grapple","Liquefy a grabbed appendage to escape an eligible biological hold."),
            t("reverse_landing","Reverse Landing","Plant a stabilizing tail when retreating onto uneven terrain."),
            t("threat_mark","Threat Mark","Remember the direction of the attack that forced the retreat.")
        )),
        new Family("slipform","lateral",List.of(
            t("opposite_limb","Opposite Limb","Brace the offside forearm to sharpen a sideways dodge."),
            t("feint_drift","Feint Drift","Leave a brief misleading silhouette at the starting position."),
            t("twin_slit","Twin Slit","Perform a narrow second side movement when the first avoids an attack."),
            t("cross_step","Cross-Step","Pivot into a diagonal angle after a successful lateral slip."),
            t("slide_guard","Slide Guard","Form a flexible shield on the exposed side of a dodge."),
            t("angular_escape","Angular Escape","Steer a side slip along a curved open corridor without passing through blocks.")
        ))
    );
    static {
        Set<String> ids=new HashSet<>();
        for(Family f:FAMILIES){
            if(f.tertiaries().size()!=6)throw new IllegalStateException("Six unique tertiaries required: "+f.skill()+"/"+f.mode());
            for(Tertiary t:f.tertiaries())if(!ids.add(f.skill()+":"+f.mode()+":"+t.id()))
                throw new IllegalStateException("Duplicate genomic design: "+f.skill()+":"+f.mode()+":"+t.id());
        }
        if(FAMILIES.size()!=15||ids.size()!=90)throw new IllegalStateException("Expected exactly 15 tertiary families / 90 unique designs");
        for(SimbioteSkillRules.Skill skill:SimbioteSkillRules.FIRST_SKILLS)
            for(SimbioteSkillRules.Mode mode:skill.modes())
                if(FAMILIES.stream().filter(f->f.skill().equals(skill.id())&&f.mode().equals(mode.id())).count()!=1)
                    throw new IllegalStateException("Unmapped first-skill modifier: "+skill.id()+"/"+mode.id());
    }
    private SimbioteTertiaryDesign(){}
}
