package com.bannerclaim.ascendancy.simbiote;

import java.util.List;

/** Authored design identity, not a list of purchasable or implemented skills.
 * Unimplemented Ascendancy powers deliberately remain locked until they have mechanics and audits. */
public final class SimbioteDesign {
    public record Skill(String id, String title, String concept) {}
    public record Path(String id, String name, String identity, String description, List<Skill> skills) {}
    private static Skill skill(String id, String title, String concept) { return new Skill(id,title,concept); }
    public static final List<Path> PATHS=List.of(
        new Path("chimera","Chimera","Anatomical Evolution","Remodel the host with new limbs, organs, bones and extraordinary locomotion.",List.of(
            skill("fleshshift","Fleshshift","Reconfigure individual appendages during action"),
            skill("bonecraft","Bonecraft","Construct reactive skeletal structures"),
            skill("tendon_engine","Tendon Engine","Turn elastic tissue into movement"),
            skill("adaptive_organs","Adaptive Organs","Integrate situational organs and senses"),
            skill("apex_mutation","Apex Mutation","Assume a complete apex morphology"))),
        new Path("skinthief","Skinthief","Mimicry and Infiltration","Reproduce appearances, instincts and biological signals of studied life.",List.of(
            skill("borrowed_skin","Borrowed Skin","Adopt a studied outward appearance"),
            skill("scentcraft","Scentcraft","Manipulate biological recognition trails"),
            skill("mimic_anatomy","Mimic Anatomy","Imitate a creature's physical function"),
            skill("false_flesh","False Flesh","Grow decoys and misleading tissue"),
            skill("perfect_impostor","Perfect Impostor","Unify movement, scent and appearance"))),
        new Path("virophage","Virophage","Parasitism and Infection","Infect compatible creatures and alter their biological behavior.",List.of(
            skill("infectious_touch","Infectious Touch","Deliver a limited biological inoculation"),
            skill("parasitic_seed","Parasitic Seed","Plant a temporary internal organism"),
            skill("cellular_rewriting","Cellular Rewriting","Interfere with compatible physiology"),
            skill("contagion","Contagion","Transfer infection between eligible targets"),
            skill("host_assimilation","Host Assimilation","Exploit compatible host anatomy"))),
        new Path("the_extruded","The Extruded","Externalized Anatomy","Extend real appendages beyond the host into the immediate environment.",List.of(
            skill("lurking_limb","Lurking Limb","Project controlled external limbs"),
            skill("sinew_harpoon","Sinew Harpoon","Anchor and traverse with living tendons"),
            skill("bone_bloom","Bone Bloom","Extrude defensive and offensive structures"),
            skill("creepweave","Creepweave","Extend short-lived tissue across nearby surfaces"),
            skill("monstrous_emergence","Monstrous Emergence","Unfurl full external morphology"))),
        new Path("the_unbound","The Unbound","Separation and Reconstitution","Allow the organism to move beyond its original humanlike vessel.",List.of(
            skill("slipform","Slipform","Compress into narrow living shapes"),
            skill("split_self","Split Self","Detach a viable portion of the organism"),
            skill("empty_husk","Empty Husk","Protect and maintain a vulnerable host body"),
            skill("inhabit","Inhabit","Temporarily inhabit eligible biological vessels"),
            skill("reconstitution","Reconstitution","Reform the body after separation")))
    );
    private SimbioteDesign() {}
}
