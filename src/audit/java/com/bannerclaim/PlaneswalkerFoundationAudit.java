package com.bannerclaim;

import com.bannerclaim.ascendancy.planeswalker.AlignmentPuzzle;
import com.bannerclaim.ascendancy.planeswalker.PlanarResources;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog;
import com.bannerclaim.ascendancy.planeswalker.PlaneswalkerCatalog.Node;

import java.io.StringReader;
import java.util.HashMap;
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

        var solutionLengths = new HashMap<String, Integer>();
        for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) for (int c = 0; c < 4; c++) {
            var puzzle = new AlignmentPuzzle(0, 0, 0, AlignmentPuzzle.TURN_BUDGET);
            for (int i = 0; i < a; i++) puzzle = puzzle.turn(0);
            for (int i = 0; i < b; i++) puzzle = puzzle.turn(1);
            for (int i = 0; i < c; i++) puzzle = puzzle.turn(2);
            solutionLengths.merge(String.join("", puzzle.positions()), a + b + c, Math::min);
        }
        require(solutionLengths.size() == 64, "Some ring positions cannot be reached or solved");
        require(solutionLengths.values().stream().allMatch(length -> length < AlignmentPuzzle.TURN_BUDGET),
                "Some alignments exceed the game's turn budget");
        System.out.println("Planeswalker audit passed: 5/25/75/450 authored nodes, resource and rupture rules, all 64 ring states.");
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
