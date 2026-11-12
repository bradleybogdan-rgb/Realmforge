import java.util.List;
import java.util.Set;
import com.bannerclaim.ascendancy.progression.VampireBatArtUpgrades;

/** Pure JDK tests: shown upgrade names are selected by the purchased art. */
public final class VampireBatArtUpgradeTest {
    private static int checks;
    private static void ok(boolean valid,String message) {
        checks++;
        if(!valid)throw new AssertionError(message);
    }
    public static void main(String[] args) {
        String slam=VampireBatArtUpgrades.SLAM,swarm=VampireBatArtUpgrades.SWARM,
                veil=VampireBatArtUpgrades.VEIL;
        ok(slam.equals(VampireBatArtUpgrades.selected(Set.of(slam))),"Slam legacy ID resolves");
        ok(swarm.equals(VampireBatArtUpgrades.selected(Set.of(swarm))),"Swarm legacy ID resolves");
        ok(veil.equals(VampireBatArtUpgrades.selected(Set.of(veil))),"Veil legacy ID resolves");
        ok(VampireBatArtUpgrades.selected(Set.of()).isEmpty(),"unselected tree remains neutral");
        var families=List.of("tempo","economy","reach","duration","force","control");
        for(String family:families) {
            var a=VampireBatArtUpgrades.display(slam,family);
            var s=VampireBatArtUpgrades.display(swarm,family);
            var v=VampireBatArtUpgrades.display(veil,family);
            ok(!a.title().isBlank()&&!s.title().isBlank()&&!v.title().isBlank(),
                    family+": titles present");
            ok(!a.effect().isBlank()&&!s.effect().isBlank()&&!v.effect().isBlank(),
                    family+": effects present");
            ok(!a.title().equals(s.title())&&!a.title().equals(v.title())
                    &&!s.title().equals(v.title()),
                    family+": all three arts have distinct upgrade names");
            for(var view:List.of(a,s,v)) {
                ok(!view.title().toLowerCase().contains("echo locat")
                        &&!view.effect().toLowerCase().contains("decoy flock")
                        &&!view.effect().toLowerCase().contains("night dive"),
                        family+": no retired skill terminology");
            }
        }
        ok(VampireBatArtUpgrades.display(slam,"reach").effect().contains("grab radius"),
                "Slam Reach improves actual pickup range");
        ok(VampireBatArtUpgrades.display(slam,"control").effect().contains("turning"),
                "Slam Control improves actual inertia steering");
        ok(VampireBatArtUpgrades.display(swarm,"duration").effect().contains("12 to 8"),
                "Swarm Duration improves actual bite interval");
        ok(VampireBatArtUpgrades.display(swarm,"force").effect().contains("damage"),
                "Swarm Force improves bite damage");
        ok(VampireBatArtUpgrades.display(veil,"reach").effect().contains("32×32"),
                "Veil Reach retains fixed area footprint");
        ok(VampireBatArtUpgrades.display(veil,"control").effect().contains("linger"),
                "Veil Control extends status linger");
        ok(!VampireBatArtUpgrades.display("", "reach").effect().isBlank(),
                "pre-selection tier has clear explanation");
        ok(VampireBatArtUpgrades.display(veil,"unknown").title().equals("Unknown Augment"),
                "unknown families cannot imply a valid purchase");
        System.out.println("Bat Arts branch-aware tertiary names: "+checks+" assertions passed");
    }
}
