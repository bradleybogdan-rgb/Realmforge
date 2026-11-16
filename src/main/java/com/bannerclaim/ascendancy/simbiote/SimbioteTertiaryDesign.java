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
,
        new Family("tendon_engine","ceiling_winch",List.of(
            t("double_hem","Double Hem","Extrude a second tendon to stabilize a ceiling pull against lateral momentum."),
            t("corkscrew_lift","Corkscrew Lift","Spiral around a ceiling anchor without releasing the original tendon."),
            t("stone_brace","Stone Brace","Grow a temporary elbow strut that protects against an overhead collision."),
            t("inverse_pendulum","Inverse Pendulum","Reverse the direction of a taut overhead tether at its highest arc."),
            t("roof_transition","Roof Transition","Transfer the tether between adjoining overhead faces during a climb."),
            t("burden_catch","Burden Catch","Catch a consenting falling ally with a load-bearing tendon before releasing them safely.")
        )),
        new Family("tendon_engine","impact_brace",List.of(
            t("ground_plates","Ground Plates","Spread the incoming impact across temporary foot and knee carapace."),
            t("stored_collision","Stored Collision","Convert a portion of absorbed kinetic energy into a subsequent jump."),
            t("rib_suspension","Rib Suspension","Suspend vulnerable organs on flexible internal supports during a fall."),
            t("crush_folding","Crush Folding","Collapse a sacrificial bone lattice instead of the host's body."),
            t("shared_brace","Shared Brace","Extend a controlled shock-absorbing limb beneath a cooperating ally."),
            t("angled_landing","Angled Landing","Turn a vertical impact into a rolling escape along clear ground.")
        )),
        new Family("tendon_engine","recoil_stride",List.of(
            t("corner_toe","Corner Toe","Hook a planted foot to carve a sharper turn during a dash."),
            t("heel_spring","Heel Spring","Chain a short upward hop out of a completed grounded stride."),
            t("landing_store","Landing Store","Reserve the force of the stride's final footfall for another maneuver."),
            t("tendon_fins","Tendon Fins","Expose stabilizing tissue when a stride crosses shallow water."),
            t("low_traction","Low Traction","Grip slippery terrain with a temporary adhesive sole."),
            t("backpedal_engine","Backpedal Engine","Invert a prepared stride into a short backward retreat.")
        )),
        new Family("mimic_anatomy","arachnid_grip",List.of(
            t("side_swap","Side Swap","Move from one wall face to a perpendicular wall without releasing all hooks."),
            t("ceiling_adhesion","Ceiling Adhesion","Transfer weight briefly to an overhead surface with paired claws."),
            t("vibration_knot","Vibration Knot","Feel movement through a surface you're currently clinging to."),
            t("eight_point_brace","Eight-Point Brace","Extend stabilizing microhooks to remain attached while turning."),
            t("drop_silk","Drop Silk","Cast a short fiber line to control descent from a wall."),
            t("corner_reach","Corner Reach","Probe ahead for the next safe gripping face without clipping through blocks.")
        )),
        new Family("mimic_anatomy","gill_weave",List.of(
            t("pressure_valve","Pressure Valve","Balance breathing membranes against changing underwater depth."),
            t("fin_tail","Fin Tail","Grow a tail fin that converts a kick into a burst of water movement."),
            t("bubble_sense","Bubble Sense","Read nearby water currents to reveal a concealed passage."),
            t("sediment_vision","Sediment Vision","Adapt the eyes to maintain vision in turbulent or murky water."),
            t("buoyancy_bladders","Buoyancy Bladders","Adjust internal gas sacs to hover at a chosen submerged depth."),
            t("shore_molt","Shore Molt","Retract the gills without losing momentum when leaving the water.")
        )),
        new Family("mimic_anatomy","predator_gait",List.of(
            t("quiet_heel","Quiet Heel","Land on flexible pads that suppress the first footfall of a pursuit."),
            t("tendon_bound","Tendon Bound","Spring over a small obstruction without interrupting a run."),
            t("prey_tracking","Prey Tracking","Follow a nearby creature's recent movement using learned gait cues."),
            t("lateral_pivot","Lateral Pivot","Turn sharply toward a moving target without losing full momentum."),
            t("spring_limb","Spring Limb","Extend one leg to catch a ledge during a leap."),
            t("stalk_pause","Stalk Pause","Freeze in a low silhouette and resume pursuit from stored muscle tension.")
        )),
        new Family("cellular_rewriting","motor_seizure",List.of(
            t("joint_delay","Joint Delay","Interrupt a susceptible hostile creature's next leg plant after infection."),
            t("stagger_cycle","Stagger Cycle","Pulse a motor filament in timed intervals rather than continuously."),
            t("limb_focus","Limb Focus","Target one limb for a short asymmetric stumble instead of full slowdown."),
            t("counterpulse","Counterpulse","Release a reversed impulse when the target tries to accelerate."),
            t("nerve_echo","Nerve Echo","Sense the infected target's change of direction through the filament."),
            t("measured_release","Measured Release","End the seizure early to preserve biomass for another adaptation.")
        )),
        new Family("cellular_rewriting","counterreflex",List.of(
            t("misstep","Misstep","Redirect a lunging hostile creature across its own planted foot."),
            t("recoil_fan","Recoil Fan","Use a nerve impulse to spread the target's limbs and interrupt its swing."),
            t("inverse_grip","Inverse Grip","Reverse a biological grabbing motion into a momentary release."),
            t("body_turn","Body Turn","Twist the target sideways rather than pushing it straight backward."),
            t("kinetic_tap","Kinetic Tap","Sense and amplify only the force already committed by the target."),
            t("soft_dismount","Soft Dismount","Reduce the force of an involuntary fall on an infected non-boss host.")
        )),
        new Family("cellular_rewriting","neural_beacon",List.of(
            t("synapse_trace","Synapse Trace","Keep a short fading silhouette visible after direct sight is lost."),
            t("motion_fingerprint","Motion Fingerprint","Record the target's movement pattern as a searchable sensory cue."),
            t("signal_relay","Signal Relay","Pass the beacon's last sighting to a nearby connected sensory growth."),
            t("pulse_range","Pulse Range","Display a directional pulse that strengthens as the host draws near."),
            t("decoy_signal","Decoy Signal","Displace a fragment of the beacon to confuse a pursuing hostile observer."),
            t("sever_connection","Sever Connection","Retract the beacon and recover a small portion of unused neural tissue.")
        )),
        new Family("bone_bloom","rib_cage",List.of(
            t("hinged_shields","Hinged Shields","Rotate external ribs toward the angle of an approaching blow."),
            t("second_lattice","Second Lattice","Keep a small secondary plate folded beneath the first guard."),
            t("projectile_bristle","Projectile Bristle","Grow a sparse bristle layer that alters an incoming projectile's path."),
            t("defensive_molt","Defensive Molt","Shed the protective rib fan outward after it absorbs an impact."),
            t("shoulder_interpose","Shoulder Interpose","Extend an articulated rib to protect a nearby consenting ally."),
            t("return_to_bone","Return to Bone","Retract intact shield tissue and recover some biomass when the guard expires.")
        )),
        new Family("bone_bloom","spine_cone",List.of(
            t("curved_spears","Curved Spears","Shape spine tips to follow a narrow arc around close obstacles."),
            t("selective_bloom","Selective Bloom","Orient bone spears away from friendly creatures and toward visible hostiles."),
            t("hook_tip","Hook Tip","Leave a brief grappling edge on one struck enemy for a follow-up pull."),
            t("split_shards","Split Shards","Break a large spine into smaller fragments after direct contact."),
            t("airborne_bloom","Airborne Bloom","Fan the spear cone downward during a jump without teleporting."),
            t("rooted_reload","Rooted Reload","Anchor a skeletal limb to a nearby surface during the next regrowth cycle.")
        )),
        new Family("bone_bloom","thorn_ring",List.of(
            t("ground_pins","Ground Pins","Insert temporary thorn tips into local ground before the shock ring expands."),
            t("charge_break","Charge Break","Release thorn tissue in response to a hostile body entering contact range."),
            t("inward_spiral","Inward Spiral","Reverse a ring pulse into a brief capture arc instead of pure knockback."),
            t("ring_followthrough","Ring Followthrough","Drive the expelled enemies outward with a second weaker radial wave."),
            t("momentum_recovery","Momentum Recovery","Store a small amount of the intercepted charge in elastic tissue."),
            t("safe_expulsion","Safe Expulsion","Withdraw thorns before they contact a cooperating ally crossing the ring.")
        )),
        new Family("empty_husk","husk_shell",List.of(
            t("folded_breath","Folded Breath","Slow the host's respiratory rhythm while the protective shell remains closed."),
            t("thin_window","Thin Window","Open a single sensory slit without moving the stationary husk."),
            t("sacrificial_plate","Sacrificial Plate","Shed one broken shell layer instead of interrupting the whole defense."),
            t("rapid_unfold","Rapid Unfold","Use the release of the husk to spring from a vulnerable stationary posture."),
            t("buried_profile","Buried Profile","Flatten the stationary shell against an eligible ground surface without phasing."),
            t("husk_echo","Husk Echo","Leave an inert shell impression briefly after standing up.")
        )),
        new Family("empty_husk","shed_decoy",List.of(
            t("motion_afterimage","Motion Afterimage","Make the abandoned tissue preserve the last visible movement direction."),
            t("scent_imprint","Scent Imprint","Attach a copied scent trace that attracts eligible tracking predators."),
            t("delayed_collapse","Delayed Collapse","Wait for a nearby hostile creature before the shed tissue retracts."),
            t("false_footsteps","False Footsteps","Make the decoy produce a short pattern of misleading surface vibrations."),
            t("hollow_visage","Hollow Visage","Form a brief humanlike silhouette from discarded outer membrane."),
            t("evacuation_molt","Evacuation Molt","Drop the decoy as part of an evasive backward launch.")
        )),
        new Family("empty_husk","umbilical_anchor",List.of(
            t("second_knot","Second Knot","Place a second short-lived anchor and choose which living line to contract."),
            t("tension_gauge","Tension Gauge","Sense the strain in a tether as obstacles obstruct the direct route."),
            t("falling_spool","Falling Spool","Allow an anchored filament to arrest a permitted falling body."),
            t("angled_reel","Angled Reel","Swing in an arc around the root rather than directly toward it."),
            t("elastic_detach","Elastic Detach","Release a stored tether impulse as a small directional hop."),
            t("seam_breadcrumb","Seam Breadcrumb","Leave a visible trail back toward the original anchor before the line expires.")
        ))
,
        new Family("adaptive_organs","echo_lung",List.of(
            t("stone_resonance","Stone Resonance","Transmit a low-frequency sensory pulse through nearby solid stone."),
            t("motion_map","Motion Map","Build a fading directional map from multiple hostile footsteps."),
            t("breath_held","Breath Held","Detect a nearby creature whose movement abruptly stops."),
            t("hollow_ear","Hollow Ear","Hear air vibrations from an adjacent open cavern without revealing blocks."),
            t("echo_return","Echo Return","Reflect a second pulse after the first detects a moving hostile."),
            t("reflex_ringing","Reflex Ringing","Convert an approaching enemy's vibration into a brief defensive warning.")
        )),
        new Family("adaptive_organs","thermal_mantle",List.of(
            t("ember_flakes","Ember Flakes","Shed heat-resistant tissue that breaks apart during exposure to fire."),
            t("water_valve","Water Valve","Exchange membrane function immediately when the host enters water."),
            t("heat_vent","Heat Vent","Open a temporary exhaust organ after crossing a source of extreme heat."),
            t("insulated_grip","Insulated Grip","Maintain controlled tendon tension while grasping a hot surface."),
            t("thermal_echo","Thermal Echo","Read the direction of a nearby heat source through a new organ."),
            t("molt_cooling","Molt Cooling","Lower bodily strain by retracting the mantle after leaving a hazardous area.")
        )),
        new Family("adaptive_organs","emergency_molt",List.of(
            t("rib_cocoon","Rib Cocoon","Fold a skeletal brace over the crouching host during tissue repair."),
            t("growth_rhythm","Growth Rhythm","Synchronize organ regrowth with a timed pulse rather than continuous healing."),
            t("suture_tendrils","Suture Tendrils","Draw detached tissue back toward the original wound as the cocoon closes."),
            t("vulnerable_signal","Vulnerable Signal","Sense the approach of hostiles while the body remains immobilized."),
            t("breakout","Breakout","Discharge stored tissue to spring free from a threatened cocoon."),
            t("scar_memory","Scar Memory","Store the last repaired injury as a future anatomical adaptation clue.")
        )),
        new Family("false_flesh","lure_husk",List.of(
            t("last_pose","Last Pose","Preserve the player's final posture in an abandoned biological outline."),
            t("broken_stride","Broken Stride","Have the husk mimic a failing step to attract eligible hunters."),
            t("scent_bait","Scent Bait","Add a fading trace that nearby tracking hostiles can investigate."),
            t("blind_corner","Blind Corner","Release the false body on the far side of a normal world corner."),
            t("sacrificial_shed","Sacrificial Shed","Collapse a decoy when a hostile creature attempts to strike it."),
            t("soft_retreat","Soft Retreat","Quiet the real body's first footstep after shedding a husk.")
        )),
        new Family("false_flesh","false_footfalls",List.of(
            t("crossing_echo","Crossing Echo","Create a false rhythm that leads across a visible side passage."),
            t("second_route","Second Route","Split an investigated footprint trail into two plausible directions."),
            t("staggered_steps","Staggered Steps","Delay a sequence of decoy footsteps until a predator approaches."),
            t("false_jump","False Jump","Mimic the impact vibration of a creature landing nearby."),
            t("wall_tapping","Wall Tapping","Carry false footfall vibrations across adjacent stone rather than loose air."),
            t("quiet_return","Quiet Return","Silence the host's own movement while the fake trail draws attention.")
        )),
        new Family("false_flesh","scent_masque",List.of(
            t("raincoat_skin","Raincoat Skin","Grow an outer layer that sheds accumulated biological scent."),
            t("borrowed_odor","Borrowed Odor","Match the trace of a previously studied passive species."),
            t("reverse_plume","Reverse Plume","Leave a decaying scent cloud behind the crouching host."),
            t("temperature_mask","Temperature Mask","Balance outward skin temperature with a nearby natural surface."),
            t("scent_break","Scent Break","Cut a tracked odor line when passing behind solid cover."),
            t("late_detection","Late Detection","Warn the player when a nearby eligible hunter resumes tracking.")
        )),
        new Family("contagion","relay_strain",List.of(
            t("handshake_spore","Handshake Spore","Transfer a fictional neural signal when two hostile bodies collide."),
            t("staggered_bloom","Staggered Bloom","Delay the second infection pulse until the next creature begins to move."),
            t("weak_vector","Weak Vector","Select a susceptible nearby hostile with an already impaired motor system."),
            t("relay_anchor","Relay Anchor","Keep a transient link to the original host while the signal spreads."),
            t("resistance_feedback","Resistance Feedback","Sense when a creature rejects a transferred biological pattern."),
            t("strain_reclaim","Strain Reclaim","Retract unspent parasitic fibers after a transfer path fails.")
        )),
        new Family("contagion","spore_burst",List.of(
            t("conical_release","Conical Release","Express a spore cloud as a focused directional spray rather than a sphere."),
            t("falling_plume","Falling Plume","Carry the transient infection downward during a hostile creature's fall."),
            t("airway_closure","Airway Closure","Close the parasite after a target becomes ineligible or protected."),
            t("sickening_echo","Sickening Echo","Produce a short secondary pulse when affected hostiles cluster."),
            t("thermal_trigger","Thermal Trigger","React to a carrier's abrupt exposure to strong environmental heat."),
            t("spent_husk","Spent Husk","Make the final spore burst leave a rapidly dissolving visual afterimage.")
        )),
        new Family("contagion","antibody_harvest",List.of(
            t("deep_extract","Deep Extract","Recover tissue from a live parasite before it finishes consuming its host."),
            t("early_purge","Early Purge","Withdraw an infection to avoid wasting an incompatible biological signal."),
            t("healing_loop","Healing Loop","Convert the recovered living filament into slow wound closure."),
            t("immune_archive","Immune Archive","Record a successfully resisted infection as a research observation."),
            t("double_suture","Double Suture","Recover two connected filaments using one controlled retraction."),
            t("extraction_dash","Extraction Dash","Use recoil from a retreating infection to move away from its host.")
        )),
        new Family("creepweave","nerve_mat",List.of(
            t("footstep_pattern","Footstep Pattern","Separate repeated footfall vibrations from environmental noise."),
            t("living_compass","Living Compass","Show the direction, not just the number, of local hostile footsteps."),
            t("edge_awareness","Edge Awareness","Sense which side of the tissue an approaching enemy crossed."),
            t("quiet_root","Quiet Root","Reduce the sensory mat's visual intensity when the player is hiding."),
            t("signal_decay","Signal Decay","Keep a fading memory of the last creature to leave the membrane."),
            t("thread_recall","Thread Recall","Retract the mat into the player's feet when leaving its range.")
        )),
        new Family("creepweave","trip_tissue",List.of(
            t("knee_snare","Knee Snare","Apply a short elastic snare around a susceptible hostile's leg."),
            t("single_trigger","Single Trigger","Focus all tissue tension into one powerful first-contact trap."),
            t("crossing_web","Crossing Web","Extend thin tendons between two adjacent permitted ground surfaces."),
            t("safe_path","Safe Path","Leave a narrow path clear for cooperating creatures crossing the patch."),
            t("rebound_fiber","Rebound Fiber","Use the target's forward motion to recoil the snare into a second position."),
            t("decay_bloom","Decay Bloom","Release a brief sensory signal as the final trap strand decomposes.")
        )),
        new Family("creepweave","rooted_guard",List.of(
            t("heel_anchor","Heel Anchor","Grow short rootlike supports around the player's planted heels."),
            t("grounded_shield","Grounded Shield","Deflect part of a nearby blow through a temporary ground-linked rib."),
            t("brace_direction","Brace Direction","Move the body's defensive structure toward the strongest detected footstep."),
            t("root_release","Root Release","Break the stabilizing tendons into a short escape leap."),
            t("impact_exchange","Impact Exchange","Transfer a small portion of incoming force into the surrounding membrane."),
            t("vibration_counter","Vibration Counter","Warn of a charging hostile before the rooted guard receives contact.")
        )),
        new Family("inhabit","sensory_link",List.of(
            t("foreign_vision","Foreign Vision","Reconstruct a coarse sensory impression from the linked creature's gaze, without camera transfer."),
            t("heartbeat_count","Heartbeat Count","Perceive the linked host's vitality through its biological rhythms."),
            t("danger_reflex","Danger Reflex","Warn the original body when the linked hostile begins to attack."),
            t("trace_bond","Trace Bond","Retain a short fading directional signal after the remote neural link ends."),
            t("pulse_translation","Pulse Translation","Interpret simple locomotion changes through the infected motor network."),
            t("neural_release","Neural Release","Retract a sensory filament without triggering the linked host's alarm.")
        )),
        new Family("inhabit","motor_suggestion",List.of(
            t("walking_hint","Walking Hint","Suggest a short navigable movement instead of a long route."),
            t("turn_reflex","Turn Reflex","Bias a susceptible creature's next turn toward a chosen direction."),
            t("hesitant_step","Hesitant Step","Interrupt the linked host's motion before giving another route cue."),
            t("obstacle_memory","Obstacle Memory","Stop issuing a cue when a pathfinder reports repeated obstruction."),
            t("cover_relay","Cover Relay","Direct the host toward a nearby visible piece of ordinary cover."),
            t("gentle_sever","Gentle Sever","End motor influence immediately when the host becomes protected or ineligible.")
        )),
        new Family("inhabit","rejection_reflex",List.of(
            t("backward_spasm","Backward Spasm","Reverse a hostile's lunging limb and drive its body away."),
            t("neural_snap","Neural Snap","Retract a short parasitic filament in a single sudden movement."),
            t("radial_recoil","Radial Recoil","Use expelled bioenergy to push the original body a short distance backward."),
            t("stumble_signal","Stumble Signal","Cause a brief balance interruption after a successful expulsion."),
            t("angle_reject","Angle Reject","Redirect the recoil away from an environmental obstacle."),
            t("survivor_sense","Survivor Sense","Keep a momentary awareness of the rejected host's direction.")
        ))
,
        new Family("bonecraft","spine_fan",List.of(
            t("quill_hinge","Quill Hinge","Pivot living spines toward the most exposed flank during a close attack."),
            t("dispersal_crown","Dispersal Crown","Break the original spine spread into staggered defensive bursts."),
            t("bone_barrage","Bone Barrage","Release a second short barrage after a successful first-contact knockback."),
            t("hollow_spurs","Hollow Spurs","Hollow outward spines to carry a faint sensory pulse on contact."),
            t("interlocking_barbs","Interlocking Barbs","Entangle an eligible attacking limb with two crossing spurs before retracting."),
            t("recycling_marrow","Recycling Marrow","Reabsorb any undamaged spines that miss their original target.")
        )),
        new Family("bonecraft","marrow_guard",List.of(
            t("sternum_latch","Sternum Latch","Close additional ribs over the heart when a blow arrives from the front."),
            t("kinetic_sleeve","Kinetic Sleeve","Distribute an incoming impact across a flexible outer skeleton."),
            t("bone_pocket","Bone Pocket","Store a small defensive strut for one later incoming projectile."),
            t("sacrifice_lattice","Sacrifice Lattice","Collapse expendable skeletal bracing instead of spending healthy body tissue."),
            t("rebound_vertebrae","Rebound Vertebrae","Release accumulated compression as a grounded backward leap."),
            t("hardened_repair","Hardened Repair","Regrow cracked support ribs after the guard absorbs its first direct blow.")
        )),
        new Family("bonecraft","wall_claws",List.of(
            t("four_point_contact","Four-Point Contact","Maintain four simultaneous claw anchors on an irregular vertical surface."),
            t("stone_toe","Stone Toe","Grow rigid toe hooks to preserve footing when a hand briefly detaches."),
            t("corner_transition","Corner Transition","Swing around an exposed wall corner while remaining attached to solid faces."),
            t("upward_sling","Upward Sling","Release claw tension into a steep but collision-safe vertical launch."),
            t("claw_feedback","Claw Feedback","Sense an unstable surface before committing the host's full weight."),
            t("bone_retract","Bone Retract","Retract the final support claws without taking a needless fall.")
        )),
        new Family("scentcraft","trail_read",List.of(
            t("warm_print","Warm Print","Separate recently disturbed scent traces from older environmental odors."),
            t("crosswind_read","Crosswind Read","Follow a curved air current toward a moving hostile trail."),
            t("broken_trail","Broken Trail","Preserve the last known direction when a tracked target enters water."),
            t("invisible_odor","Invisible Odor","Identify an unseen hostile by its lingering biological signature."),
            t("hunt_pause","Hunt Pause","Detect when a previously moving hostile abruptly stops."),
            t("trail_archive","Trail Archive","Record a creature's distinctive travel pattern for later biological study.")
        )),
        new Family("scentcraft","false_trail",List.of(
            t("branching_odor","Branching Odor","Fork a false route into two short misleading scent branches."),
            t("reversal_track","Reversal Track","Lead pursuers back across the direction the host first arrived from."),
            t("spent_skin","Spent Skin","Leave a small shed membrane to anchor a false scent."),
            t("resting_print","Resting Print","Imitate a stationary creature briefly resting at the end of the decoy."),
            t("delayed_trail","Delayed Trail","Wait to release the strongest odor until a hunter approaches the false route."),
            t("trail_collapse","Trail Collapse","Retract the decoy instantly when the actual host is sighted.")
        )),
        new Family("scentcraft","odorveil",List.of(
            t("damp_membrane","Damp Membrane","Trap volatile scent under a layer of moist biological skin."),
            t("cold_breath","Cold Breath","Suppress hot breath signatures while the player crouches."),
            t("predator_blend","Predator Blend","Blend into the scent profile of a studied nearby hostile species."),
            t("quiet_joint","Quiet Joint","Cushion a single crouched footstep through articulated skin."),
            t("cover_shedding","Cover Shedding","Discard a faint scent trace when crossing behind solid cover."),
            t("warning_taste","Warning Taste","Sense the return of a hostile scent-tracker before being rediscovered.")
        )),
        new Family("parasitic_seed","nerve_seed",List.of(
            t("motor_nest","Motor Nest","Nest the seed around a susceptible creature's motion nerve cluster."),
            t("reaction_stagger","Reaction Stagger","Delay the seed's pulse until the host begins a rapid lunge."),
            t("peripheral_link","Peripheral Link","Extend a sensory filament to identify the infected host's direction."),
            t("spent_synapse","Spent Synapse","Convert a broken seed connection into a final brief slowdown."),
            t("pulse_limit","Pulse Limit","Throttle invasive activity to prevent wasting tissue on a resistant target."),
            t("suture_release","Suture Release","Retract the neural filament harmlessly when its carrier ceases being eligible.")
        )),
        new Family("parasitic_seed","leech_seed",List.of(
            t("micro_siphon","Micro Siphon","Draw multiple smaller vitality pulses instead of a single large extraction."),
            t("heartline_tether","Heartline Tether","Follow the infected target's visible movement through a living vascular line."),
            t("timed_feeding","Timed Feeding","Harvest only while the target remains within unobstructed tether range."),
            t("wound_seal","Wound Seal","Redirect the final absorbed energy to repair a small host wound."),
            t("inverse_flow","Inverse Flow","Reverse nutrient flow to release a parasite without harming the carrier."),
            t("bloodless_purge","Bloodless Purge","Abort a siphon against an incompatible or protected creature before extracting energy.")
        )),
        new Family("parasitic_seed","lantern_seed",List.of(
            t("vein_lantern","Vein Lantern","Light the carrier's peripheral nerves as a temporary moving silhouette."),
            t("pulsed_glow","Pulsed Glow","Make the emitted light heartbeat in sync with creature movement."),
            t("line_of_sight_echo","Line-of-Sight Echo","Maintain a fading last-seen direction after a marked creature disappears behind terrain."),
            t("transparent_marker","Transparent Marker","Expose a small outline without illuminating unrelated surrounding creatures."),
            t("beacon_split","Beacon Split","Send one brief directional signal to connected local sensory creep."),
            t("dark_retraction","Dark Retraction","Remove the carrier's light immediately when the parasite is withdrawn.")
        )),
        new Family("sinew_harpoon","pendulum",List.of(
            t("arc_memory","Arc Memory","Remember the last safe swing arc around a solid anchor."),
            t("elastic_hinge","Elastic Hinge","Adjust the living tether's elasticity while changing travel direction."),
            t("air_brake_sac","Air Brake Sac","Inflate a braking membrane before a pendulum swing reaches a wall."),
            t("double_tension","Double Tension","Grow a second stabilizing filament during a long swing."),
            t("release_spool","Release Spool","Store a small amount of tension for the moment of detachment."),
            t("landing_thread","Landing Thread","Extend a soft thread to the ground just before a descending swing finishes.")
        )),
        new Family("sinew_harpoon","retrieval",List.of(
            t("loose_grip","Loose Grip","Adapt a gripping tip to retrieve fragile dropped objects gently."),
            t("clear_path","Clear Path","Probe a line of sight before committing the retrieval fiber to an item."),
            t("quick_return","Quick Return","Wind the line faster when the item is about to despawn."),
            t("cargo_sling","Cargo Sling","Shift the item's path around a nearby unobstructed corner."),
            t("item_brace","Item Brace","Grow a soft catching organ at the end of the retrieval arc."),
            t("spool_recovery","Spool Recovery","Reabsorb the retrieval filament after the item enters normal pickup range.")
        )),
        new Family("sinew_harpoon","winch",List.of(
            t("anchor_knot","Anchor Knot","Tie a sturdier tendon knot around the selected solid surface."),
            t("steady_pull","Steady Pull","Convert a sudden winch launch into smoother controlled acceleration."),
            t("ledge_catch","Ledge Catch","Curl a claw over a ledge as the body nears the tether endpoint."),
            t("side_pull","Side Pull","Use a stabilizing limb to shift a winch trajectory laterally."),
            t("hard_stop","Hard Stop","Retract tension if a solid wall blocks the predicted arrival."),
            t("fall_guard","Fall Guard","Keep an emergency filament connected briefly after a failed winch.")
        )),
        new Family("split_self","eyelet",List.of(
            t("foveal_eye","Foveal Eye","Grow a focused sensory pit for movement farther beyond the original body."),
            t("wide_pupil","Wide Pupil","Expand the eyelet's peripheral awareness without moving the host."),
            t("blind_signal","Blind Signal","Send a faint pulse when a hostile enters the eyelet's blind side."),
            t("wall_eye","Wall Eye","Orient a temporary sensor toward a nearby solid surface."),
            t("eyelet_molt","Eyelet Molt","Detach and discard the organ when its visibility becomes compromised."),
            t("return_imprint","Return Imprint","Store the last sensed direction before the eyelet retracts.")
        )),
        new Family("split_self","trip_flesh",List.of(
            t("adhesive_thread","Adhesive Thread","Anchor the trip membrane to two adjacent solid ground faces."),
            t("leg_wrap","Leg Wrap","Bind a hostile's first moving foot for a single short stumble."),
            t("silent_trigger","Silent Trigger","Suppress visible tissue movement until the snare activates."),
            t("recoil_trap","Recoil Trap","Convert the snare's sudden tension into a slight backward shove."),
            t("friend_gap","Friend Gap","Retract the exposed strand before a friendly creature crosses it."),
            t("spent_sensor","Spent Sensor","Send one final location signal when the trap dissolves.")
        )),
        new Family("split_self","recoil_thread",List.of(
            t("tether_remember","Tether Remember","Retain the last placed anchor's direction in living neural tissue."),
            t("reverse_spool","Reverse Spool","Change a return pull into a short controlled backward motion."),
            t("swing_radius","Swing Radius","Extend the thread's lateral flexibility without phasing through blocks."),
            t("ground_bite","Ground Bite","Secure the line to a more stable solid footing during a recoil."),
            t("tissue_bumper","Tissue Bumper","Expand a small pad to soften the final return toward an anchor."),
            t("spare_filament","Spare Filament","Preserve a reserve strand if the first return fiber snaps.")
        ))
,
        new Family("apex_mutation","juggernaut",List.of(
            t("shoulder_plow","Shoulder Plow","Brace an enormous shoulder plate to push a charging hostile sideways."),
            t("seismic_footfall","Seismic Footfall","Send a bounded ground vibration on each planted heavy step."),
            t("reactive_ribs","Reactive Ribs","Rearrange the outer rib cage toward the next incoming direct strike."),
            t("iron_marrows","Iron Marrows","Pack extra dense support tissue into the organism's load-bearing limbs."),
            t("warrior_molt","Warrior Molt","Shed a broken section of carapace to open a temporary escape route."),
            t("impact_harvest","Impact Harvest","Recycle compression from a blocked blow into a small counter-pulse.")
        )),
        new Family("apex_mutation","hunter",List.of(
            t("bounding_thigh","Bounding Thigh","Grow additional tendon loops to launch a second grounded pursuit step."),
            t("predator_lock","Predator Lock","Maintain a short sensory tether to a hostile recently struck in melee."),
            t("flank_shift","Flank Shift","Shift weight to a secondary limb to turn around a guarded enemy."),
            t("claw_overreach","Claw Overreach","Extend a high claw arc while preserving normal hit validation."),
            t("falling_pounce","Falling Pounce","Convert momentum from an airborne leap into a short melee stagger."),
            t("rebound_stalker","Rebound Stalker","Use a successful knockback to redirect the next movement burst.")
        )),
        new Family("apex_mutation","aerial",List.of(
            t("rib_wings","Rib Wings","Unfold articulated bony spars to stabilize the gliding membrane."),
            t("stalled_descent","Stalled Descent","Brake a dive with a sudden billow of air-filled tissue."),
            t("wing_turn","Wing Turn","Shift asymmetric membrane tension into a sharper sideways turn."),
            t("air_sense","Air Sense","Feel wind displacement against an extended sensory wing."),
            t("soft_brace","Soft Brace","Expand a shock-absorbing cocoon before a steep landing."),
            t("swoop_release","Swoop Release","Fold the flight membrane to convert a controlled glide into a short swoop.")
        )),
        new Family("perfect_impostor","facsimile",List.of(
            t("surface_fidelity","Surface Fidelity","Study local block textures and adjust the outer membrane to match roughness."),
            t("borrowed_stride","Borrowed Stride","Reproduce a studied creature's walking rhythm while keeping player physics."),
            t("scent_parity","Scent Parity","Suppress host scent and express a previously archived passive biological signature."),
            t("false_heat","False Heat","Redirect warm bodily circulation beneath a cooler external tissue layer."),
            t("breath_imitator","Breath Imitator","Alter visible chest movement to resemble a studied species."),
            t("veil_shatter","Veil Shatter","Release the disguise as a brief distracting skin burst when threatened.")
        )),
        new Family("perfect_impostor","mirrored_prey",List.of(
            t("parallel_molt","Parallel Molt","Peel away two translucent silhouettes that diverge down separate open paths."),
            t("vanishing_tracks","Vanishing Tracks","Retract the body's real footfall trace while afterimages continue forward."),
            t("misdirection_turn","Misdirection Turn","Send a decoy around a nearby corner without moving through walls."),
            t("sacrificial_echo","Sacrificial Echo","Collapse a false shape when a hostile strikes its last visible position."),
            t("layered_retreat","Layered Retreat","Leave a sequence of progressively fainter membrane impressions."),
            t("witness_break","Witness Break","Interrupt the false shapes when the pursuing hostile regains direct sight.")
        )),
        new Family("perfect_impostor","stolen_instinct",List.of(
            t("lunge_read","Lunge Read","Sense a nearby predator's stance before its next direct attack."),
            t("anticipatory_sheath","Anticipatory Sheath","Grow a targeted forearm guard toward the detected strike."),
            t("counter_coil","Counter Coil","Charge a tendon spring while evading the first hostile lunge."),
            t("reflex_archive","Reflex Archive","Record the avoided creature's movement for a future mimicry puzzle."),
            t("premonition_pulse","Premonition Pulse","Send a short vibration through the host when a hunter locks onto it."),
            t("escape_angle","Escape Angle","Shift a counter-impulse sideways toward nearby unobstructed ground.")
        )),
        new Family("host_assimilation","devour",List.of(
            t("slow_drain","Slow Drain","Extract tissue through several gentle pulses while a visible tether remains intact."),
            t("vascular_graft","Vascular Graft","Route absorbed energy into the host's damaged blood vessels."),
            t("target_rejection","Target Rejection","Abort assimilation before harming a newly protected or incompatible target."),
            t("trophic_reserve","Trophic Reserve","Store a fraction of consumed matter as a short-lived digestive reserve."),
            t("siphon_anchor","Siphon Anchor","Grow a stabilizing tendon to keep the channel tied to the original host."),
            t("last_reabsorption","Last Reabsorption","Withdraw the final parasite filament as an eligible carrier collapses.")
        )),
        new Family("host_assimilation","nerve_crown",List.of(
            t("linked_synapses","Linked Synapses","Distribute the inhibitory pulse across two nearby eligible enemy nervous systems."),
            t("crown_reversal","Crown Reversal","Reverse the motor signal to interrupt an enemy's sudden forward lunge."),
            t("spinal_veil","Spinal Veil","Conceal the incoming pulse until a hostile begins moving."),
            t("contagion_guard","Contagion Guard","Prevent a neural crown from transferring to allies or ineligible creatures."),
            t("central_dissonance","Central Dissonance","Focus the central host into a stronger but narrower motor interruption."),
            t("spent_crown","Spent Crown","Collapse temporary nerve filaments once the last affected creature recovers.")
        )),
        new Family("host_assimilation","adapted_immunity",List.of(
            t("adaptive_antibodies","Adaptive Antibodies","Convert an observed hostile tissue response into temporary metabolic resistance."),
            t("regrowth_pulse","Regrowth Pulse","Spend stored assimilated nutrients on the next natural healing interval."),
            t("immune_buffer","Immune Buffer","Grow a sacrificial biological film that absorbs the next hazardous contact."),
            t("toxin_sorting","Toxin Sorting","Use a temporary filtration organ to distinguish harmful from useful host compounds."),
            t("living_vaccine","Living Vaccine","Memorize a previous fictional infection response for research rather than spreading it."),
            t("safe_metabolize","Safe Metabolize","Retract unstable graft tissue before prolonged biological strain rises.")
        )),
        new Family("monstrous_emergence","colossus",List.of(
            t("three_limbed","Three Limbed","Grow a third supporting limb to counterbalance an enormous striking arm."),
            t("earthward_hook","Earthward Hook","Pin the outer limb to a nearby solid surface during a heavy swing."),
            t("overhand_sweep","Overhand Sweep","Redirect the colossal arm into a controlled overhead strike."),
            t("recoil_pillar","Recoil Pillar","Transform a missed sweep into a briefly braced defensive stance."),
            t("arm_retraction","Arm Retraction","Compress the extended limb to pass through narrow normal collision spaces."),
            t("tendon_sound","Tendon Resonance","Read the changing tension of the enormous limb before a second strike.")
        )),
        new Family("monstrous_emergence","living_aegis",List.of(
            t("shield_rosette","Shield Rosette","Arrange segmented bones in a rotating protective canopy around the host."),
            t("kinetic_ribs","Kinetic Ribs","Flex two external ribs together to intercept a direct blow."),
            t("side_interpose","Side Interpose","Move a living shield limb toward the unprotected side of the body."),
            t("spent_plate","Spent Plate","Discard a shattered carapace segment after one successful interception."),
            t("protective_umbrella","Protective Umbrella","Raise the external limbs into a canopy while the host looks upward."),
            t("reflex_retract","Reflex Retract","Withdraw the guard when it would obstruct the player's intended escape.")
        )),
        new Family("monstrous_emergence","rootspine",List.of(
            t("vibrating_roots","Vibrating Roots","Read hostile footsteps through the thin ground-linked spine network."),
            t("skeletal_knot","Skeletal Knot","Concentrate multiple spines at a single exposed breach point."),
            t("trip_radius","Trip Radius","Tighten a short ring of living fibers beneath an approaching hostile foot."),
            t("root_tension","Root Tension","Brace the host against recoil while standing near the original anchor."),
            t("corona_decay","Corona Decay","Retract the outermost tissue before the rootspine membrane fully expires."),
            t("safe_clearing","Safe Clearing","Leave a clear path for cooperating creatures crossing the transient growth.")
        )),
        new Family("reconstitution","cocoon",List.of(
            t("second_heartbeat","Second Heartbeat","Maintain an emergency rhythmic pulse as the protective cocoon closes."),
            t("vertebral_stitch","Vertebral Stitch","Join two broken skeletal supports before the host stands again."),
            t("membrane_first","Membrane First","Grow a protective outer film before restoring delicate internal tissue."),
            t("shelter_sense","Shelter Sense","Detect a closing hostile while the vulnerable cocoon remains planted."),
            t("clean_split","Clean Split","Break out of a completed cocoon without leaving a persistent body duplicate."),
            t("regrowth_memory","Regrowth Memory","Record the repaired injury as an anatomical clue for further research.")
        )),
        new Family("reconstitution","scatter",List.of(
            t("liquid_joint","Liquid Joint","Temporarily relax rigid joints to slide through ordinary traversable openings."),
            t("scent_shedding","Scent Shedding","Leave a faint false odor at the start of a rapid dispersal."),
            t("surface_reach","Surface Reach","Extend an outer membrane toward a nearby visible solid anchor."),
            t("quick_reform","Quick Reform","Reassemble scattered external tissue after a sudden landing."),
            t("impact_scatter","Impact Scatter","Use a glancing strike to disperse one surface tissue layer."),
            t("body_memory","Body Memory","Preserve the player's original physical outline while regenerating the scattered tissue.")
        )),
        new Family("reconstitution","recall",List.of(
            t("umbilical_memory","Umbilical Memory","Memorize the direction to the original safe grounding point."),
            t("elastic_return","Elastic Return","Regulate contraction speed for a softer return along the living line."),
            t("anchor_sense","Anchor Sense","Warn when the temporary umbilical anchor becomes unreachable."),
            t("spooled_landing","Spooled Landing","Grow a small landing pad near the end of a return pull."),
            t("return_arc","Return Arc","Redirect a straight recoil into a safer arc around unobstructed terrain."),
            t("tether_decay","Tether Decay","Retract the entire umbilical line after its one permitted recall.")
        ))
    );
    static {
        Set<String> ids=new HashSet<>();
        for(Family f:FAMILIES){
            if(f.tertiaries().size()!=6)throw new IllegalStateException("Six unique tertiaries required: "+f.skill()+"/"+f.mode());
            for(Tertiary t:f.tertiaries())if(!ids.add(f.skill()+":"+f.mode()+":"+t.id()))
                throw new IllegalStateException("Duplicate genomic design: "+f.skill()+":"+f.mode()+":"+t.id());
        }
        if(FAMILIES.size()!=75||ids.size()!=450)throw new IllegalStateException("Expected exactly 75 tertiary families / 450 unique designs");
        for(SimbioteSkillRules.Skill skill:SimbioteSkillRules.IMPLEMENTED_SKILLS)
            for(SimbioteSkillRules.Mode mode:skill.modes())
                if(FAMILIES.stream().filter(f->f.skill().equals(skill.id())&&f.mode().equals(mode.id())).count()!=1)
                    throw new IllegalStateException("Unmapped first-skill modifier: "+skill.id()+"/"+mode.id());
    }
    private SimbioteTertiaryDesign(){}
}
