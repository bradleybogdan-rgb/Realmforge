package com.bannerclaim;

import com.bannerclaim.ascendancy.planeswalker.AlignmentPuzzle;
import com.bannerclaim.ascendancy.planeswalker.PlanarResources;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog.Node;

import java.io.StringReader;
import java.util.Random;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class PlaneswalkerFoundationAudit {
    public static void main(String[] args) {
        Map<String, Node> nodes = PlaneswalkerCatalog.bundled().nodes();
        var depths = nodes.keySet().stream().map(id -> id.chars().filter(c -> c == '/').count())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        require(depths.equals(Map.of(1L, 5L, 2L, 25L, 3L, 75L, 4L, 450L)), "Wrong catalog counts: " + depths);
        require(nodes.get("planeswalker/farstrider/rift_step/needlepoint/glass_eye").cost() == 1, "Rift Step data drifted");
        for (Node node : nodes.values()) {
            require(node.parent().equals("planeswalker") || nodes.containsKey(node.parent()), "Missing parent " + node.id());
        }
        try {
            PlaneswalkerCatalog.parse(new StringReader("""
                    {"design_version":"1.0","registry_namespace":"bannerclaim","ascension_id":"planeswalker","ascendancies":[]}
                    """));
            throw new AssertionError("Accepted an incomplete catalog");
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage().contains("5 ascendancies"), "Wrong catalog diagnostic");
        }

        require(new PlanarResources(-12, -30, -1).equals(new PlanarResources(0, 0, 0)), "Invalid values persisted");
        require(!new PlanarResources(11, 0, 0).canCast(100), "Unaffordable cast accepted");
        var step = new PlanarResources(42, 20, 0).spendStep(100);
        require(step.equals(new PlanarResources(30, 28, 0)), "Wrong charge or instability after a cast");
        require(step.band() == PlanarResources.Band.RESONANCE, "Wrong band");
        require(step.recover(true).equals(new PlanarResources(32, 27, 0)), "Rest recovery changed");
        require(step.recover(false).equals(new PlanarResources(32, 28, 0)), "Moving recovery changed instability");
        var rupture = new PlanarResources(100, 92, 0).spendStep(100);
        require(rupture.equals(new PlanarResources(88, 55, 300)), "Wrong rupture reset or lock");
        require(!rupture.canCast(299) && rupture.canCast(300), "Rupture lock boundary changed");

        var random = new Random(42);
        for (int trial = 0; trial < 128; trial++) {
            var chart = AlignmentPuzzle.start(random);
            require(!chart.aligned() && chart.revision() == 0, "A new chart is already solved");
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                require(chart.shift(1, x, z).shift(2, 0, 0).aligned() == (x == 0 && z == 0),
                        "Cairn could be registered from the wrong offset");
                require(chart.shift(1, 0, 0).shift(2, x, z).aligned() == (x == 0 && z == 0),
                        "Fracture could be registered from the wrong offset");
            }
            var solved = chart.shift(1, 0, 0).shift(2, 0, 0);
            require(solved.revision() == 2 && solved.shift(2, 0, 0) == solved,
                    "A chart revision did not track an actual shift");
        }
        System.out.println("Planeswalker audit passed: authored nodes, resource and rupture rules, and 128 chart layouts.");
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
