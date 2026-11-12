package com.bannerclaim.ascendancy.lycanthrope;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Shared authored catalogue for the server and the Moon Ledger. */
public final class LycanthropeDesign {
    public record Choice(String title, String description) {}
    public record Form(String id, String title, String description) {}
    public record Coat(String id, String title, String color) {}
    public record Path(String id, String title, String description, List<String> skills) {}
    public record Skill(String id, String title, String description, String path,
                        List<Choice> modulations, List<Choice> tertiaries) {
        public String key() { return "lycan_" + id; }
    }
    public record Catalogue(List<Form> forms, List<Coat> coats, List<Path> paths, List<Skill> skills) {}
    public static final Catalogue CATALOGUE = load();
    private static final Map<String, Skill> SKILLS = CATALOGUE.skills().stream()
            .collect(Collectors.toUnmodifiableMap(Skill::id, Function.identity()));

    private static Catalogue load() {
        try (var stream = LycanthropeDesign.class.getResourceAsStream("/assets/bannerclaim/lycanthrope/design.json")) {
            if (stream == null) throw new IllegalStateException("Missing Lycanthrope design");
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), Catalogue.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Unable to read Lycanthrope design", e);
        }
    }

    public static Skill skill(String id) { return SKILLS.get(id); }

    private LycanthropeDesign() {}
}
