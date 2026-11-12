package com.bannerclaim.ascendancy.progression;

import java.util.*;

/** Authored by tools_bloodweb_design.py; schema 2, exact 15/45/90 core and 15/45/90 Ascendancy families. */
public final class VampireWebDesign {
  public record Modifier(String id,String title,String effect) {}
  public record Tertiary(String id,String title,String effect,int increment) {}
  public record Skill(String id,String title,String branch,String archetype,String effect,List<Modifier> modifiers,List<Tertiary> tertiaries) {}
  public static final List<Skill> SKILLS=List.of(
    new Skill("predators_leap","Predator's Leap","predation","","Launch along your gaze. Sprint into the leap to carry more momentum. Crouch while descending to trade landing radius for a harder impact. Wall Latch, Target Pounce, and Rebound still depend on physical contact.",List.of(
      new Modifier("mod_predators_leap__wall_latch","Wall Latch","Hold Sneak against a wall to cling indefinitely. Wait out Predator's Leap's cooldown and cast again from the wall; releasing Sneak does not grant a free jump."),
      new Modifier("mod_predators_leap__target_pounce","Target Pounce","Physically strike a hostile during Predator's Leap to pin it in place for one second. Control tertiary ranks extend the hold; this does not home toward targets."),
      new Modifier("mod_predators_leap__ricochet","Rebound Predator","An airborne leap hit instantly resets Predator's Leap cooldown, letting you cast again immediately at the normal blood cost; no automatic bounce.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Blood Economy","Leap blood cost −1 / rank",1),
      new Tertiary("reach","Launch Distance","Leap impulse +8% / rank",8),
      new Tertiary("duration","Engagement Window","Time to make an airborne or landing impact +10% / rank",10),
      new Tertiary("force","Impact Power","Landing shock damage +5% / rank",5),
      new Tertiary("control","Pounce Pin","Target Pounce pin duration +10% / rank",10))),
    new Skill("hunt_mark","Hunter’s Brand","predation","","Brand one visible quarry. Circle behind it and land a close strike to harvest blood and disrupt it. Packbreaker keeps the brand briefly after the flank so a kill can scatter the pack.",List.of(
      new Modifier("mod_hunt_mark__packbreaker","Packbreaker","Killing branded prey unsettles other nearby hostiles, momentarily breaking their attack targets."),
      new Modifier("mod_hunt_mark__bloodtrail","Blood Trail","Branded prey leaves a visible trail of glowing blood motes as it flees around corners."),
      new Modifier("mod_hunt_mark__ambush","Ambush Seal","Striking branded prey from behind briefly blinds it and consumes the mark.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Brand blood cost −1 / rank",1),
      new Tertiary("reach","Hunting Range","Marking range +8% / rank",8),
      new Tertiary("duration","Quarry Memory","Brand persistence +10% / rank",10),
      new Tertiary("force","Finisher Weight","Marked finisher damage +5% / rank",5),
      new Tertiary("control","Pack Disarray","Disorient duration +10% / rank",10))),
    new Skill("blood_scent","Blood Scent","predation","","Send a widening scent wave from the casting spot. Wounded hostiles light up as the wave reaches them, even behind cover. Follow the marks to plan an approach.",List.of(
      new Modifier("mod_blood_scent__blindspot","Blindspot","Revealed prey looking away from you loses its target and becomes briefly vulnerable to approach."),
      new Modifier("mod_blood_scent__pulse_chain","Scent Relay","A pulse caught on a badly wounded enemy ripples outward to reveal a second cluster."),
      new Modifier("mod_blood_scent__warning","Predator’s Warning","Enemy attackers illuminated by the pulse stumble when they begin pursuing you.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Scent blood cost −1 / rank",1),
      new Tertiary("reach","Scent Horizon","Pulse radius +8% / rank",8),
      new Tertiary("duration","Trail Memory","Prey reveal +10% / rank",10),
      new Tertiary("force","Blood Sensitivity","Detect prey at five more percentage points of health per rank",5),
      new Tertiary("control","Pursuit Break","Prey stays revealed longer and warning stumbles last longer",10))),
    new Skill("mesmerize","Mesmerize","domination","","Keep your gaze on a hostile until the lock ring closes. Aim at nearby ground and recast to give a movement order. A hit or a broken gaze weakens the hold.",List.of(
      new Modifier("mod_mesmerize__false_order","False Order","Mesmerized targets turn on the closest other hostile instead of pursuing you."),
      new Modifier("mod_mesmerize__hush","Silence the Cry","The victim cannot immediately pursue, and nearby hostiles lose its position as an attack cue."),
      new Modifier("mod_mesmerize__compel","Compelled Retreat","Force the target to stumble backward along its own approach path.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Mesmeric Gaze","Gaze range +8% / rank",8),
      new Tertiary("duration","Entrancement","Mesmerize duration +10% / rank",10),
      new Tertiary("force","Mental Pressure","Additional immobilization while your gaze is locked",5),
      new Tertiary("control","Reorientation","Wider gaze tolerance while building the lock",10))),
    new Skill("borrowed_face","Borrowed Face","domination","","Move quietly among hostiles. Crouching hides your outline and suppresses distant recognition. Enemies at arm's reach can see through it, and sprinting, striking, or taking a hit breaks the disguise.",List.of(
      new Modifier("mod_borrowed_face__false_scent","False Scent","One nearby enemy is drawn toward another hostile while your glamour is active."),
      new Modifier("mod_borrowed_face__feigned_death","Feigned Death","The first time your disguise is broken, nearby pursuers briefly forget whom they were chasing."),
      new Modifier("mod_borrowed_face__silent_entry","Silent Entry","The glamour begins by severing nearby line-of-sight pursuits rather than only hiding your model.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Glamour blood cost −1 / rank",1),
      new Tertiary("reach","Glamour Field","Memory veil radius +8% / rank",8),
      new Tertiary("duration","Mask Lifetime","Glamour duration +10% / rank",10),
      new Tertiary("force","Glamour Shock","Glamour break shock +5% / rank",5),
      new Tertiary("control","Disbelief","Target-forget window +10% / rank",10))),
    new Skill("body_possession","Body Possession","domination","","Look through a hostile body and steer it with movement keys. Aim and press Attack to strike from the puppet. Your own body stays exposed, and a hit, distance, or a recast breaks control.",List.of(
      new Modifier("mod_body_possession__sabotage","Saboteur","Your chosen puppet attacks a nearby hostile instead of simply abandoning its former target."),
      new Modifier("mod_body_possession__withdraw","Withdraw the Mind","Release possession to shove away enemy creatures crowded around your real body."),
      new Modifier("mod_body_possession__scout","Eyes Beyond Flesh","While possessed, mark enemy targets around the puppet for your allies to see.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Possession blood cost −1 / rank",1),
      new Tertiary("reach","Mind Leash","Possession leash +8% / rank",8),
      new Tertiary("duration","Spirit Grip","Possession duration +10% / rank",10),
      new Tertiary("force","Backlash Pulse","Release shock +5% / rank",5),
      new Tertiary("control","Dominion Clarity","Puppet command reaction +10% / rank",10))),
    new Skill("blood_drain","Blood Drain","bloodcraft","","Hold line of sight to drink through a live tether. Crouch with solid footing to pull distant prey instead of feeding. Recast to rupture an intact line for a small heal.",List.of(
      new Modifier("mod_blood_drain__sanguine_puppet","Sanguine Puppet","Every blood pulse interrupts the bound enemy’s aggression and leaves it weakened."),
      new Modifier("mod_blood_drain__hemal_bait","Hemal Bait","A draining victim draws other hostiles toward its location instead of yours."),
      new Modifier("mod_blood_drain__chain_tether","Vein Cascade","Successful drain pulses briefly mark another nearby hostile for the next tether.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Tether startup blood −1 / rank",1),
      new Tertiary("reach","Elastic Vein","Tether leash +8% / rank",8),
      new Tertiary("duration","Blood Bond","Bond life +10% / rank",10),
      new Tertiary("force","Hemal Pressure","Pulse damage +5% / rank",5),
      new Tertiary("control","Tether Grace","Bond out-of-range grace +10% / rank",10))),
    new Skill("blood_sigils","Blood Sigils","bloodcraft","","Link your casting spot to a marked enemy. Hostiles that cross the visible line are snared. Recast while the line is clear to pull creatures on it toward the anchor.",List.of(
      new Modifier("mod_blood_sigils__crimson_threads","Crimson Threads","A creature that crosses the wire sprouts a visible branch and is outlined."),
      new Modifier("mod_blood_sigils__tripwire","Crimson Tripwire","Thicken the physical tripline so more passing enemies catch it."),
      new Modifier("mod_blood_sigils__blood_prison","Blood Prison","The marked creature is slowed when it moves toward the casting anchor.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Sigil blood cost −1 / rank",1),
      new Tertiary("reach","Ink Projection","Glyph cast distance +8% / rank",8),
      new Tertiary("duration","Lingering Script","Sigil duration +10% / rank",10),
      new Tertiary("force","Tension","Stronger pull when the line snaps",5),
      new Tertiary("control","Binding Runes","Wider tripline and longer snare",10))),
    new Skill("heart_rupture","Heart Rupture","bloodcraft","","Hold a marked heart in your gaze. Recast on the bright heartbeat to rupture it at full pressure. Taking a hit breaks the hold, and mistiming the release leaves a recovery opening.",List.of(
      new Modifier("mod_heart_rupture__arterial_echo","Arterial Echo","The explosion sends a delayed second tremor at the target’s last position."),
      new Modifier("mod_heart_rupture__scarlet_field","Scarlet Field","A ruptured target leaves a blood pool that slows approaching hostiles."),
      new Modifier("mod_heart_rupture__siphon_rescue","Siphon Rescue","Rupture restores a little health to a nearby injured allied Vampire instead of the caster.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Rupture blood cost −1 / rank",1),
      new Tertiary("reach","Artery Reach","Rupture targeting +8% / rank",8),
      new Tertiary("duration","Pressure Hold","Longer time before the mark expires",10),
      new Tertiary("force","Heartbreaker","A harder rupture at the same pressure",5),
      new Tertiary("control","Beat Window","Two extra ticks of clean release timing per rank",10))),
    new Skill("monstrous_strength","Monstrous Strength","monstrosity","","Lift a creature, build throwing force by holding it, then aim and recast. The throw inherits your momentum. Heavy creatures slow you and fly shorter distances, and actual impacts decide damage.",List.of(
      new Modifier("mod_monstrous_strength__rending_throw","Rending Throw","Thrown hostiles disturb surrounding enemies and stagger them at the landing site."),
      new Modifier("mod_monstrous_strength__living_shield","Living Shield","Carrying a hostile redirects the first incoming attack into the captive before it is dropped."),
      new Modifier("mod_monstrous_strength__gentle_hand","Gentle Hand","Release a held creature without injuring it, creating a tactical reposition rather than a projectile.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Grab blood cost −1 / rank",1),
      new Tertiary("reach","Giant’s Grip","Pickup distance +8% / rank",8),
      new Tertiary("duration","Measured Hold","Safe hold time +10% / rank",10),
      new Tertiary("force","Catapult Strength","Throw impulse +5% / rank",5),
      new Tertiary("control","Collision Control","Release stagger +10% / rank",10))),
    new Skill("bloodrush","Bloodrush","monstrosity","","Steer a sustained run with your gaze. Crouch on the ground to drift and store momentum through a turn, then stand to accelerate out of it. Recast to coast. A wall stops the run.",List.of(
      new Modifier("mod_bloodrush__corner_runner","Corner Runner","A tight turn at a wall bends the charge rather than stopping it."),
      new Modifier("mod_bloodrush__kinetic_pounce","Kinetic Pounce","A timed jump during Bloodrush launches into a longer, airborne clearing move."),
      new Modifier("mod_bloodrush__ram","Crimson Ram","A direct collision with a hostile ends the rush and knocks that target out of formation.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Thrift of Motion","Rush blood drain −1 per upkeep window / rank",1),
      new Tertiary("reach","Steering Radius","Rush steering +8% / rank",8),
      new Tertiary("duration","Momentum Reserve","Rush time +10% / rank",10),
      new Tertiary("force","Collision Mass","Ram force +5% / rank",5),
      new Tertiary("control","Turning Grip","Turning tolerance +10% / rank",10))),
    new Skill("graveguard","Graveguard","monstrosity","","Face the threat and hold your footing to absorb a frontal hit. Recast to release the stored impact in your facing direction. Enemies can flank you or force you off your spot.",List.of(
      new Modifier("mod_graveguard__countercharge","Countercharge","A creature striking your braced stance is forcibly pushed away and momentarily outlined."),
      new Modifier("mod_graveguard__blood_bastion","Blood Bastion","A nearby allied Vampire shares the brace’s first protective pulse at your blood cost."),
      new Modifier("mod_graveguard__groundbreaker","Groundbreaker","Ending a successful brace releases a short knockback wave against close hostiles.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Brace blood cost −1 / rank",1),
      new Tertiary("reach","Bastion Size","Guard radius +8% / rank",8),
      new Tertiary("duration","Guard Window","Brace window +10% / rank",10),
      new Tertiary("force","Retaliation","Counterpush +5% / rank",5),
      new Tertiary("control","Recoil Control","Recoil slow +10% / rank",10))),
    new Skill("bat_form","Bat Arts","shadow","",
      "Three exclusive bat arts: Slam transforms you into a fast kinetic flock, Swarm summons loyal bat groups, and Veil conjures a 32-block storm that transforms you into bats. During Veil you may switch between human and bat form freely while inside its area, without blood or cooldown cost.",List.of(
      new Modifier("mod_bat_form__night_dive","Slam",
          "Become bats and hold Sneak to accelerate with heavy steering inertia and longer speed trails. Fly through small hostiles to grab them (severely reducing flight speed), then strike a wall, ground, or large entity to scatter them with immense knockback. Boost lasts 3 seconds +1 second per Storm Longevity rank."),
      new Modifier("mod_bat_form__echo_locator","Swarm",
          "Summon 1–5 loyal bat flocks instead of transforming. Flocks follow, envelop hostile targets, heal you through small bites, and carry enemies upward and away. Hold Sneak to arrange them in a wall two blocks ahead; Flock Multitude increases their numbers."),
      new Modifier("mod_bat_form__decoy_flock","Veil",
          "Conjure a 32×32-block bat vortex for 30 seconds +10 seconds per Storm Longevity rank. You become a flying bat swarm while inside the area, can recast free to become human, and recast free again to become bats. Leaving the storm automatically returns you to human form without ending Veil. Enemies suffer Blindness, Slowness II, and strong gusts every 5 ticks.")),List.of(
      new Tertiary("tempo","Bat Art Recovery","Initial Bat Arts cooldown −5% / rank; switching forms inside Veil is always free",5),
      new Tertiary("economy","Blood Offering","Initial Bat Arts blood cost −1 / rank; Veil transformation toggles cost no blood",1),
      new Tertiary("reach","Flock Multitude","Swarm summons +1 loyal bat flock / rank, from 1 to 5",1),
      new Tertiary("duration","Storm Longevity","Slam speed boost +1 second / rank; Veil persists +10 seconds / rank; basic bat flight lifetime +10% / rank",10),
      new Tertiary("force","Slam Cataclysm","Slam's velocity-based collision shockwave increases by 5% / rank",5),
      new Tertiary("control","Swarm Uplift","Swarm knockback and enemy lifting +10% / rank",10))),
    new Skill("mist_form","Mist Form","shadow","","Flow along your gaze in a drifting vapor form. Crouch to brake and disperse incoming damage. Solid obstacles interrupt the flow. Recast to reform before attacking or casting.",List.of(
      new Modifier("mod_mist_form__gloom_ambush","Gloom Ambush","The nearest pursuer loses sight of you as you enter the mist and is marked for retaliation."),
      new Modifier("mod_mist_form__haunting_wake","Haunting Wake","Mist leaves a short-lived trail that slows enemies crossing it."),
      new Modifier("mod_mist_form__shrouded_extraction","Shrouded Extraction","The nearest eligible allied creature is covered by the retreat, breaking its pursuer’s attention.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Mist blood cost −1 / rank",1),
      new Tertiary("reach","Mist Wake","Wake reach +8% / rank",8),
      new Tertiary("duration","Shroud Lifetime","Mist duration +10% / rank",10),
      new Tertiary("force","Dissolution Shock","Exit disorientation +5% / rank",5),
      new Tertiary("control","Silent Exit","Pursuit suppression +10% / rank",10))),
    new Skill("shadow_anchor","Shadow Anchor","shadow","","Bind a safe spot. Crouch to trace the route back. Recast along a clear line, or crouch and recast to fold around an obstruction for four extra blood. The destination must be safe and loaded.",List.of(
      new Modifier("mod_shadow_anchor__uninvited","Uninvited","Returning to your anchor slows the enemies you leave behind."),
      new Modifier("mod_shadow_anchor__echo_guard","Echo Guard","On return, a brief protective mist surrounds the anchor to disrupt close pursuers."),
      new Modifier("mod_shadow_anchor__misdirection","Misdirection","Before returning, nearest hostile pursuers chase your old position instead of the anchor.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Anchor blood cost −1 / rank",1),
      new Tertiary("reach","Anchor Span","Return distance +8% / rank",8),
      new Tertiary("duration","Mark Persistence","Anchor lifetime +10% / rank",10),
      new Tertiary("force","Shadow Recoil","Return blast force +5% / rank",5),
      new Tertiary("control","Escape Confusion","Departure slow +10% / rank",10))),
    new Skill("apex_pursuit","Apex Pursuit","ambush","nightstalker","Mark a quarry and launch along your own aim. Lead the target and physically intercept it at speed. Obstacles and dodges can make you miss, leaving you open as you recover.",List.of(
      new Modifier("mod_apex_pursuit__isolation","Isolation Protocol","An isolated victim is briefly blinded on a successful lunge."),
      new Modifier("mod_apex_pursuit__marked_return","Marked Return","Your last pursued victim becomes a glowing trail marker for a second approach."),
      new Modifier("mod_apex_pursuit__knife_in_dark","Knife in the Dark","Launching from behind the target immediately interrupts its attack.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("ns_evasion_2","Shadow Double","evasion","nightstalker","Leave a false presence where you cast. Break away to draw pursuing mobs back to it, or crouch and recast nearby to trade places with your double.",List.of(
      new Modifier("mod_ns_evasion_2__false_exits","False Exits","Pursuers scatter in opposing directions instead of merely forgetting your position."),
      new Modifier("mod_ns_evasion_2__vengeful_echo","Vengeful Echo","Enemies that rush the decoy recoil from its fading shadow."),
      new Modifier("mod_ns_evasion_2__silent_switch","Silent Switch","A successful escape prepares your next Predator’s Leap to conceal your landing.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("ns_no_witnesses","No Witnesses","execution","nightstalker","Spend Focus to begin stalking one isolated, wounded enemy. Slip behind it and close in while crouching to finish the strike. The attack fails if you lose the angle, the opening expires, or witnesses approach.",List.of(
      new Modifier("mod_ns_no_witnesses__clean_cut","Clean Cut","Finishing an isolated enemy briefly hides you from its reinforcements."),
      new Modifier("mod_ns_no_witnesses__last_breath","Last Breath","Nearby hostile witnesses hesitate when your finisher succeeds."),
      new Modifier("mod_ns_no_witnesses__blood_oath","Hunter’s Oath","A failed execute marks the surviving prey as dangerous and exposes your position.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("crimson_dominion","Crimson Dominion","court","blood_sovereign","Plant a court on solid ground and stay nearby. Stand to draw intruders inward or crouch to bar the outer edge. Terrain blocks its influence.",List.of(
      new Modifier("mod_crimson_dominion__edict","Royal Edict","With your gate barred, newly caught hostiles drop their target lock on you."),
      new Modifier("mod_crimson_dominion__tribute_mark","Tribute Mark","Newly caught enemies are outlined as drain targets."),
      new Modifier("mod_crimson_dominion__court_of_silence","Court of Silence","The first enemy crossing the court’s edge is briefly blinded.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Court Pressure","Stronger pull or repulsion at the boundary",5),
      new Tertiary("control","Grasp","Hostiles stay slowed longer inside the court",10))),
    new Skill("bs_covenant_2","Blood Covenant","covenant","blood_sovereign","Face a willing, crouching allied Vampire to bind a visible blood tether. Stay in reach to sustain it and crouch to cover their exposed position. Recast to end the covenant and its upkeep.",List.of(
      new Modifier("mod_bs_covenant_2__shelter","Vassal’s Shelter","The bonded ally receives a small protective ward when a hostile approaches."),
      new Modifier("mod_bs_covenant_2__shared_mark","Shared Prey","An enemy approaching either ally is visibly marked for both of you."),
      new Modifier("mod_bs_covenant_2__rally_call","Rally Call","When the covenant is formed, nearby hostile mobs are forced away from the bound ally.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("bs_throne_of_veins","Throne of Veins","throne","blood_sovereign","Plant a throne and position your covenant ally across an approach. The clear line between ally and throne repels enemies who cross it. Distance, walls, and blood upkeep limit the barrier.",List.of(
      new Modifier("mod_bs_throne_of_veins__red_audience","Red Audience","Hostiles entering the throne area lose target locks one at a time."),
      new Modifier("mod_bs_throne_of_veins__royal_bulwark","Royal Bulwark","Enemies pressing your consenting ally are thrown outward by the court."),
      new Modifier("mod_bs_throne_of_veins__debt_collector","Debt Collector","A creature marked by the throne leaves a slowing blood stain when it dies.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Barrier Width","Enemies crossing farther from the tether are repelled",10))),
    new Skill("dl_siege_2","Crimson Cataclysm","siege","dreadlord","Plant your feet and spend Resolve to send a fault down your facing line. It drives hostiles back as it travels and stops at solid terrain.",List.of(
      new Modifier("mod_dl_siege_2__breach","Breach Hammer","The shock is more disruptive to enemies directly in front of you than those behind."),
      new Modifier("mod_dl_siege_2__falling_wall","Falling Wall","Broaden the travelling fault to catch enemies farther from its center."),
      new Modifier("mod_dl_siege_2__iron_banner","Iron Banner","Allied kingdom troops behind you are briefly protected while the wave travels out.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("dominion_of_will","Dominion of Will","terror","dreadlord","Sweep your gaze across a hostile front to drive enemies along their retreat paths. Only enemies caught inside the visible cone yield.",List.of(
      new Modifier("mod_dominion_of_will__broken_morale","Broken Morale","Already wounded enemies flee instead of merely being slowed."),
      new Modifier("mod_dominion_of_will__fear_chain","Fear Chain","One panicked victim spreads the loss of aggression to another nearby hostile."),
      new Modifier("mod_dominion_of_will__dread_anchor","Dread Anchor","Enemies that close on your stationary position are knocked backward.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("dl_black_coronation","Black Coronation","bulwark","dreadlord","Claim your footing, then absorb hostile impacts to charge the siege stance. Aim and recast to return that force in a cone. Leaving your footing ends the stance.",List.of(
      new Modifier("mod_dl_black_coronation__iron_throne","Iron Throne","Pressing enemies are slammed backward while you remain grounded."),
      new Modifier("mod_dl_black_coronation__tolling_bell","Tolling Bell","Nearby hostile creatures periodically hesitate before advancing into your stance."),
      new Modifier("mod_dl_black_coronation__last_bastion","Last Bastion","At low blood, the throne shrinks into a defensive ring instead of chasing enemies.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("ca_mutation_2","Sanguine Blades","mutation","crimson_alchemist","Cut different hostiles to seed the blades. Aim and recast to rake the space in front of you. More seeds widen the number of enemies caught, and releasing raises Instability.",List.of(
      new Modifier("mod_ca_mutation_2__serrated","Serrated Growth","The first altered strike applies a wasting wound that encourages target switching."),
      new Modifier("mod_ca_mutation_2__volatile_edge","Volatile Edge","Alternating between two different hostiles spreads a destabilizing blood mark."),
      new Modifier("mod_ca_mutation_2__adaptive_spine","Adaptive Spine","A missed attack vents a puff of blood that slows pursuers at Instability cost.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Rake Reach","The released rake catches hostiles farther ahead",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Rake Force","A harder hit from each released blade",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("hemal_construct","Hemal Construct","construct","crimson_alchemist","Raise a stationary effigy to hold a route. Lure enemies into its reach and recast from nearby to collapse it into a shockwave. More enemies caught add Instability.",List.of(
      new Modifier("mod_hemal_construct__sentry","Sanguine Sentry","A hostile crossing the ward’s perimeter is briefly outlined and slowed."),
      new Modifier("mod_hemal_construct__feeding_altar","Feeding Altar","A marked enemy hit near the ward deposits a little blood into its creator."),
      new Modifier("mod_hemal_construct__unstable_core","Unstable Core","When the ward expires it repels nearby hostile mobs, adding Instability.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("ca_perfect_aberration","Perfect Aberration","aberration","crimson_alchemist","Build mutation pressure by striking distinct hostiles. Recast to shed it in a burst sized to your pressure. Exhaustion follows the shed, even if you release early.",List.of(
      new Modifier("mod_ca_perfect_aberration__spore_storm","Spore Storm","The transformation pushes a ring of enemies away at activation."),
      new Modifier("mod_ca_perfect_aberration__predatory_limb","Predatory Limb","The first creature struck by the mutant is snared for a short opening."),
      new Modifier("mod_ca_perfect_aberration__volatile_shed","Volatile Shed","When the mutation expires, its shell disorients enemies behind the retreat.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("echoes_of_tomorrow","Echoes of Tomorrow","omens","sanguine_oracle","Read a hostile approach. When the projected path lights up, step sideways across it and recast to unravel the forecast. An unused forecast raises Fate Debt.",List.of(
      new Modifier("mod_echoes_of_tomorrow__false_future","False Future","Nearby attackers lose their target as the forecast shows a phantom path."),
      new Modifier("mod_echoes_of_tomorrow__omen_bell","Omen Bell","Enemies aiming at you become outlined before their attack."),
      new Modifier("mod_echoes_of_tomorrow__fate_lure","Fate Lure","One hostile is pulled off an ally and toward your predicted position.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("so_threads_2","Red Thread","threads","sanguine_oracle","Name a hostile, move off your casting spot, then face it and crouch as its blow lands. A successful read reduces Fate Debt. A bad read adds debt.",List.of(
      new Modifier("mod_so_threads_2__silk_trap","Silk Trap","A foretold aggressor becomes briefly slowed after it attacks."),
      new Modifier("mod_so_threads_2__turning_point","Turning Point","A correct prediction forces another nearby hostile to abandon its target."),
      new Modifier("mod_so_threads_2__thread_the_needle","Thread the Needle","A correct prediction briefly outlines the attacker’s weakest flank.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10))),
    new Skill("so_unwritten_hour","Unwritten Hour","reversal","sanguine_oracle","Record your position, health, and momentum. Recast within range to restore a bounded part of what you lost and carry some of your old velocity back. A longer rewind incurs more Fate Debt.",List.of(
      new Modifier("mod_so_unwritten_hour__afterimage","Afterimage","On returning, hostiles remain fixated briefly on the departure position."),
      new Modifier("mod_so_unwritten_hour__borrowed_seconds","Borrowed Seconds","The return slows creatures pursuing your original future location."),
      new Modifier("mod_so_unwritten_hour__unmaking","Unmaking","A foretold hostile near the snapshot is staggered when the hour rewinds.")),List.of(
      new Tertiary("tempo","Recovery","Cooldown −5% / rank",5),
      new Tertiary("economy","Efficiency","Blood cost −1 / rank",1),
      new Tertiary("reach","Reach","Reach +8% / rank",8),
      new Tertiary("duration","Duration","Duration +10% / rank",10),
      new Tertiary("force","Potency","Effect force +5% / rank",5),
      new Tertiary("control","Control","Control window +10% / rank",10)))
  );
  public static final Map<String,Skill> BY_ID;
  public static final Map<String,String> MOD_OWNER;
  static {
    Map<String,Skill> skills=new LinkedHashMap<>();Map<String,String> modOwners=new HashMap<>();
    for(Skill s:SKILLS){
      if(skills.putIfAbsent(s.id(),s)!=null)throw new IllegalStateException("Duplicate skill: "+s.id());
      if(s.modifiers().size()!=3||s.tertiaries().size()!=6)throw new IllegalStateException("Incomplete skill: "+s.id());
      for(Modifier m:s.modifiers())if(modOwners.putIfAbsent(m.id(),s.id())!=null)throw new IllegalStateException("Duplicate modifier: "+m.id());
    }
    BY_ID=Collections.unmodifiableMap(skills);MOD_OWNER=Collections.unmodifiableMap(modOwners);
  }
  public static Skill skill(String id){return BY_ID.get(id);}
  public static String modifierOwner(String id){return MOD_OWNER.get(id);}
  public static boolean isSkill(String id){return BY_ID.containsKey(id);}
  private VampireWebDesign(){}
}
