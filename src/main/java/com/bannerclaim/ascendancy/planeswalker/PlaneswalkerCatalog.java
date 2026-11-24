package com.bannerclaim.ascendancy.planeswalker;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Authored definitions. Runtime availability is determined by implemented skills and progression. */
public final class PlaneswalkerCatalog {
    public static final String CLASS_ID = "planeswalker";
    public static final String FARSTRIDER = "farstrider";
    public static final String RIFT_STEP = "planeswalker_rift_step";
    private static final String RESOURCE = "/data/bannerclaim/planeswalker/progression.json";
    private static final List<String> SPECIALIZATIONS =
            List.of(FARSTRIDER, "veilwalker", "riftwright", "paradox", "worldbreaker");
    private static final List<String> CHILDREN =
            List.of("ascendancies", "skills", "modifiers", "tertiaries");
    private static final List<String> DESCRIPTIONS =
            List.of("theme", "base_mechanic", "behavior", "effect");
    private static final int[] BRANCH_SIZES = {5, 5, 3, 6};

    public record Node(String id, String name, String description, String parent, int cost) {}
    public record Catalog(Map<String, Node> nodes) {
        public Catalog {
            nodes = Map.copyOf(nodes);
        }
    }

    private static final class Bundled {
        private static final Catalog CATALOG = loadBundled();
    }

    public static Catalog bundled() {
        return Bundled.CATALOG;
    }

    private static Catalog loadBundled() {
        var input = Objects.requireNonNull(PlaneswalkerCatalog.class.getResourceAsStream(RESOURCE), RESOURCE);
        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Could not read Planeswalker catalog", ex);
        }
    }

    public static Catalog parse(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        require("1.0".equals(requiredText(root, "design_version")), "Unknown catalog version");
        require("bannerclaim".equals(requiredText(root, "registry_namespace")), "Wrong namespace");
        require(CLASS_ID.equals(requiredText(root, "ascension_id")), "Wrong Calling");
        Map<String, Node> nodes = new LinkedHashMap<>();
        readChildren(root, CLASS_ID, 0, nodes);
        for (String specialization : SPECIALIZATIONS) {
            require(nodes.containsKey(CLASS_ID + "/" + specialization), "Missing specialization " + specialization);
        }
        require(nodes.containsKey("planeswalker/farstrider/rift_step"), "Missing Farstrider Rift Step");
        return new Catalog(nodes);
    }

    private static void readChildren(JsonObject object, String parent, int depth, Map<String, Node> nodes) {
        var children = object.getAsJsonArray(CHILDREN.get(depth));
        require(children != null && children.size() == BRANCH_SIZES[depth],
                parent + " must provide " + BRANCH_SIZES[depth] + " " + CHILDREN.get(depth));
        for (var entry : children) {
            var child = entry.getAsJsonObject();
            String id = requiredText(child, "id");
            String prefix = parent + "/";
            require(id.startsWith(prefix) && id.substring(prefix.length()).matches("[a-z0-9_]+"),
                    "Invalid child ID " + id + " under " + parent);
            String name = requiredText(child, "name");
            String description = requiredText(child, DESCRIPTIONS.get(depth));
            boolean tertiary = depth == CHILDREN.size() - 1;
            int cost = 0;
            if (tertiary) {
                require(parent.equals(requiredText(child, "requires")), "Wrong prerequisite for " + id);
                var costNode = child.get("default_point_cost");
                require(costNode != null && costNode.isJsonPrimitive() && costNode.getAsJsonPrimitive().isNumber()
                        && costNode.getAsString().matches("[1-9][0-9]{0,3}"), "Invalid cost for " + id);
                cost = costNode.getAsInt();
            }
            require(nodes.putIfAbsent(id, new Node(id, name, description, parent, cost)) == null, "Duplicate node " + id);
            if (!tertiary) readChildren(child, id, depth + 1, nodes);
        }
    }

    private static String requiredText(JsonObject object, String field) {
        var element = object.get(field);
        require(element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                && !element.getAsString().isBlank(), "Missing text field " + field);
        return element.getAsString();
    }

    private static void require(boolean valid, String reason) {
        if (!valid) throw new IllegalArgumentException(reason);
    }

    private PlaneswalkerCatalog() {}
}
