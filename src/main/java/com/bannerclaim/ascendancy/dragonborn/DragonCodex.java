package com.bannerclaim.ascendancy.dragonborn;

import java.util.List;

/** The plates are shared by the server's research rules and the Ledger. */
public final class DragonCodex {
    public record Fragment(String name, String clue) {}
    public record Modulation(String name, String description, String trial) {}
    public record Chapter(String id, String title, String gift, String story, List<String> surveys,
                          List<Fragment> fragments, List<Modulation> modulations, List<String> refinements) {
        public String key() { return "dragon_" + id; }
    }
    public record Form(String id, String name, String domain, String power, String description) {
        public String key() { return "dragon_" + id; }
    }

    public static final List<Chapter> CHAPTERS = List.of(
            new Chapter("nests", "The Empty Nest", "Dragonkeeping",
                    "The last keeper left instructions beside an empty cradle. Three impressions survive.",
                    List.of("Survey a bone block below Y 40.", "Survey a decorated pot at least 24 blocks from your desk.", "Survey a warm campfire beneath open sky."),
                    List.of(new Fragment("Shell", "Second, over the bed."), new Fragment("Ember", "Last, when the shell is set."), new Fragment("Bed", "First, beneath everything.")),
                    List.of(new Modulation("Wayfarer Harness", "Your dragon carries you through long ground journeys. Sprint to pick up speed.", "Ride the adult for 12 seconds."),
                            new Modulation("Recall Whistle", "Whistle to bring your nearby dragon out of its stay and back to your side.", "Call your dragon while it is at least 5 blocks away."),
                            new Modulation("Shelter Bond", "Ask your resting dragon to settle. Stay near it to recover after a fight.", "Rest within 5 blocks of the adult for 12 seconds.")),
                    List.of("Keeper’s Call", "Hearth Ring", "Long Rest", "Quick Signal", "Packed Rations", "Sure Saddle")),
            new Chapter("breath", "The Furnace Throat", "Furnace Breath",
                    "A furnace is only as useful as its valves. Read the soot and watch where the ancient pressure had room to go.",
                    List.of("Survey exposed lava.", "Survey a lit blast furnace.", "Survey a natural magma block in the Nether."),
                    List.of(new Fragment("Valve", "Between the intake and the mouth."), new Fragment("Mouth", "Last. Aim the discharge away from the chest."), new Fragment("Intake", "First. Give the chamber air.")),
                    List.of(new Modulation("Bellows", "Charge a narrow pressure jet. Wait a beat before casting again for full force.", "Vent fully charged pressure into a hostile creature."),
                            new Modulation("Quench", "Exhale a wide burst of steam that briefly blinds and slows hostile creatures.", "Cast the breath beside water."),
                            new Modulation("Backdraft", "Pull loose items and hostile creatures toward the mouth of the cone.", "Hit two creatures with a single breath.")),
                    List.of("Deep Lung", "Flared Nozzle", "Heat Sink", "Fast Valve", "Resonant Cavity", "Even Pressure")),
            new Chapter("wings", "The Loaded Spar", "Wingbeat",
                    "A wing starts as a scaffold. Build the joint before putting weight on the air.",
                    List.of("Survey a sky-exposed block at Y 125 or higher.", "Survey a block from within 5 blocks of falling water.", "Survey a sky-exposed block above a drop of at least 12 blocks."),
                    List.of(new Fragment("Membrane", "Last. Stretch it across the struts."), new Fragment("Spar", "Second. Extend it from the shoulder."), new Fragment("Shoulder", "First. Set the hinge in the body.")),
                    List.of(new Modulation("Mantle", "Arrest a fall and steer down through a controlled glide.", "Open the wings while falling."),
                            new Modulation("Vault", "Kick off solid ground for a short upward burst over an obstacle.", "Open the wings while standing on high ground."),
                            new Modulation("Crosswind", "Dash sideways while airborne. Look left or right before casting to choose your line.", "Open the wings in the air without falling fast.")),
                    List.of("Hollow Bone", "Long Spar", "Second Feather", "Loose Joint", "Slip Angle", "Tuck")),
            new Chapter("scales", "The Living Plate", "Scalebrace",
                    "The fossil’s plates overlap like roof tiles. The motion underneath tells you where the blow went.",
                    List.of("Survey deepslate below Y 0.", "Survey pointed dripstone.", "Survey obsidian while within 5 blocks of water."),
                    List.of(new Fragment("Hinge", "First. Fix it into the hide."), new Fragment("Lip", "Last. Overlap the next plate."), new Fragment("Plate", "Second. Let it ride on the hinge.")),
                    List.of(new Modulation("Buttress", "Hold a frontal guard. Absorb more force when facing the attacker.", "Take a hit with Scalebrace active."),
                            new Modulation("Laminate", "Store part of a blocked hit. Cast again to turn that force into a close stagger.", "Absorb a hit and release the stored impact."),
                            new Modulation("Shedskin", "Shed an outer layer to clear fire and soften the next impact.", "Brace while burning.")),
                    List.of("Raised Ridge", "Overlap", "Flexible Seam", "Fast Regrowth", "Recoil Pad", "Inner Lining")),
            new Chapter("claws", "The Curved Talon", "Clawgrip",
                    "The old sketch records what the claw held. A curve made for hanging cannot be read like a blade.",
                    List.of("Survey a log under a living canopy.", "Survey a block beside a vertical face of three solid blocks.", "Survey exposed ancient debris in the Nether."),
                    List.of(new Fragment("Hook", "Last. Curve the point toward the hold."), new Fragment("Tendon", "First. Pull from the forearm."), new Fragment("Knuckle", "Second. Give the tendon a pivot.")),
                    List.of(new Modulation("Pitons", "Catch a wall and climb in short, deliberate bursts.", "Catch a vertical face with Clawgrip."),
                            new Modulation("Lockjaw", "Latch a nearby hostile creature and haul it toward you.", "Tag a creature while it is moving."),
                            new Modulation("Rake", "Cut across the ground with a short rush that punishes enemies along your path.", "Tag two creatures during one rush.")),
                    List.of("Hook Depth", "Tendon Reach", "Long Hold", "Quick Release", "Hard Edge", "Grip Recovery"))
    );
    public static final List<Form> FORMS = List.of(
            new Form("strata", "Strata Wyrm", "Deepslate", "Seismic sounding", "Strike solid ground to sound nearby cavities and stagger enemies through the floor."),
            new Form("aerie", "Aerie Wyrm", "High air", "Pressure dive", "Convert downward speed into an impact. Use Wingbeat to gain a little height first."),
            new Form("brood", "Brood Wyrm", "Living canopy", "Root shelter", "Root yourself among living plants and nurse the health of nearby allies and tamed creatures."),
            new Form("crucible", "Crucible Wyrm", "Nether forge", "Furnace belly", "Use raw iron, copper, or gold in your main hand to smelt one piece inside your own body."),
            new Form("parallax", "Parallax Wyrm", "The End", "Fold point", "Place a spatial anchor at your feet. Cast again to return if the anchor is nearby and safe."));
    public static final List<List<List<String>>> REFINEMENT_NAMES = List.of(
            List.of(
                    List.of("Travel Call", "Trail Rest", "Spare Feed", "Saddle Signal", "Packed Rations", "Sure Saddle"),
                    List.of("Distant Whistle", "Reunion", "Sweet Feed", "Double Note", "Returning Rations", "Follow Through"),
                    List.of("Camp Call", "Hearth Ring", "Long Rest", "Quiet Signal", "Shared Meal", "Sure Footing")),
            List.of(
                    List.of("Deep Lung", "Flared Nozzle", "Lasting Cinder", "Fast Valve", "Resonant Cavity", "Even Pressure"),
                    List.of("Steam Column", "Diffuser", "Condensation", "Quick Boil", "Cold Shock", "Condensing Valve"),
                    List.of("Reverse Lung", "Wide Intake", "Rising Draft", "Fast Inlet", "Strong Draw", "Open Intake")),
            List.of(
                    List.of("Hollow Bone", "Long Spar", "Second Feather", "Loose Joint", "Slip Angle", "Tuck"),
                    List.of("Counterweight", "Forward Throw", "Deep Hinge", "Spring Return", "Launch Angle", "Fold In"),
                    List.of("Wind Pocket", "Wide Shoulder", "Lift Rib", "Fast Pivot", "Shear Angle", "Air Brake")),
            List.of(
                    List.of("Raised Ridge", "Overlap", "Flexible Seam", "Fast Regrowth", "Recoil Pad", "Inner Lining"),
                    List.of("Impact Lip", "Double Layer", "Damping Seam", "Soft Reset", "Wide Release", "Force Pocket"),
                    List.of("Outer Shell", "Hidden Plate", "Loose Seam", "New Skin", "Abrasive Rim", "Heat Lining")),
            List.of(
                    List.of("Hook Depth", "Forearm Reach", "Long Hold", "Quick Release", "Hard Edge", "Grip Recovery"),
                    List.of("Split Hook", "Tendon Reach", "Catch and Hold", "Quick Uncurl", "Tooth Edge", "Tendon Recovery"),
                    List.of("Long Stride", "Far Rake", "Extended Rush", "Swift Release", "Honed Talons", "Reset Stance")));

    // Each row maps positions in an engraved plate to its three physical fragments.
    public static final List<List<String>> FIELD_NOTES = List.of(
            List.of("The bed was cut from old bone to keep the stone from leaching its warmth.",
                    "A keeper closed the shell around the cradle before kindling the fire.",
                    "The ember went on last. A cradle could stay warm even when the wind turned."),
            List.of("The throat drew air before it drew heat.",
                    "A second valve kept the fire from folding back into the chest.",
                    "Soot follows the mouth of the discharge. The bone around it stays clean."),
            List.of("The shoulder hinges forward before the wing can bear weight.",
                    "The spar flexes under a current. A rigid bone would have snapped.",
                    "The membrane only takes the load when the spar is open."),
            List.of("The hinge sinks into living tissue. The stone only kept its impression.",
                    "A plate tips back when struck. The next plate holds it from underneath.",
                    "Heat sealed the exposed lip. The overlap left the joint free."),
            List.of("The tendon reaches back into the arm. This claw was made to hold.",
                    "The knuckle pivot let the tendon keep pulling after the tip caught.",
                    "The hooked point curled inward when it took weight."));

    static final List<String> SOLUTIONS = List.of("201", "201", "210", "021", "120");

    public static int chapter(String id) {
        for (int i = 0; i < CHAPTERS.size(); i++) if (CHAPTERS.get(i).id().equals(id)) return i;
        throw new IllegalArgumentException("Choose nests, breath, wings, scales, or claws.");
    }

    public static int form(String id) {
        for (int i = 0; i < FORMS.size(); i++) if (FORMS.get(i).id().equals(id)) return i;
        throw new IllegalArgumentException("Choose a bloodline from the Codex.");
    }

    private DragonCodex() {}
}
