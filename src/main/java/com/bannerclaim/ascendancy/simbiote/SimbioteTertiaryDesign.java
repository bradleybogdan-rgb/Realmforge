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
    );
    static {
        Set<String> ids=new HashSet<>();
        for(Family f:FAMILIES){
            if(f.tertiaries().size()!=6)throw new IllegalStateException("Six unique tertiaries required: "+f.skill()+"/"+f.mode());
            for(Tertiary t:f.tertiaries())if(!ids.add(f.skill()+":"+f.mode()+":"+t.id()))
                throw new IllegalStateException("Duplicate genomic design: "+f.skill()+":"+f.mode()+":"+t.id());
        }
        if(FAMILIES.size()!=45||ids.size()!=270)throw new IllegalStateException("Expected exactly 45 tertiary families / 270 unique designs");
        for(SimbioteSkillRules.Skill skill:java.util.stream.Stream.concat(
                java.util.stream.Stream.concat(SimbioteSkillRules.FIRST_SKILLS.stream(),
                    SimbioteSkillRules.THIRD_SKILLS.stream()),SimbioteSkillRules.FOURTH_SKILLS.stream()).toList())
            for(SimbioteSkillRules.Mode mode:skill.modes())
                if(FAMILIES.stream().filter(f->f.skill().equals(skill.id())&&f.mode().equals(mode.id())).count()!=1)
                    throw new IllegalStateException("Unmapped first-skill modifier: "+skill.id()+"/"+mode.id());
    }
    private SimbioteTertiaryDesign(){}
}
