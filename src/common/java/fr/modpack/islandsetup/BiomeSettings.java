package fr.modpack.islandsetup;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

final class BiomeSettings {
    static final String NATURAL = "natural";
    static final String ADMIN_HELP = "Biome IDs offered in the admin editor. An empty list allows all registered biomes.";
    static final String APPEARANCE_HELP = "Customize both menus with: biome ID | item ID | name | description. "
            + "Use natural for the Natural option. Empty fields use the defaults. "
            + "Use @translation.key for translated text.";

    private static final Pattern ID = Pattern.compile("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+");

    private BiomeSettings() {
    }

    static boolean isStringList(Object value) {
        return value instanceof List<?> && ((List<?>) value).stream().allMatch(String.class::isInstance);
    }

    private static String canonicalId(String value) {
        String id = value.trim();
        if (!ID.matcher(id).matches()) {
            return "";
        }
        return id.indexOf(':') < 0 ? "minecraft:" + id : id;
    }

    static <T> List<T> starterBiomes(List<? extends String> configured, Function<String, T> parse, Predicate<T> registered) {
        List<T> biomes = new ArrayList<>();
        for (String id : configuredIds(configured)) {
            T biome = parse.apply(id);
            if (biome != null && registered.test(biome)) {
                biomes.add(biome);
            }
        }
        return biomes;
    }

    static <T extends Comparable<? super T>> List<T> adminBiomes(Collection<T> registered, List<? extends String> configured) {
        boolean all = usesAllBiomes(configured);
        Set<String> allowed = configuredIds(configured);
        List<T> biomes = new ArrayList<>();
        for (T id : registered) {
            if (all || allowed.contains(id.toString())) {
                biomes.add(id);
            }
        }
        biomes.sort(null);
        return biomes;
    }

    static boolean isAdminBiome(String id, List<? extends String> configured) {
        return usesAllBiomes(configured) || configuredIds(configured).contains(id);
    }

    private static boolean usesAllBiomes(List<? extends String> configured) {
        return configured == null || configured.isEmpty();
    }

    private static Set<String> configuredIds(List<? extends String> configured) {
        Set<String> ids = new LinkedHashSet<>();
        if (configured != null) {
            for (String entry : configured) {
                String id = canonicalId(entry);
                if (!id.isEmpty()) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    static Map<String, Appearance> appearances(List<? extends String> configured) {
        Map<String, Appearance> appearances = new HashMap<>();
        if (configured != null) {
            for (String row : configured) {
                String[] fields = row.split("\\|", 4);
                String key = fields[0].trim();
                String id = NATURAL.equals(key) ? NATURAL : canonicalId(key);
                if (!id.isEmpty() && fields.length > 1) {
                    appearances.put(id, new Appearance(canonicalId(fields[1]), field(fields, 2), field(fields, 3)));
                }
            }
        }
        return appearances;
    }

    private static String field(String[] fields, int index) {
        return index < fields.length ? fields[index].trim() : "";
    }

    static final class Appearance {
        final String itemId;
        final String name;
        final String description;

        private Appearance(String itemId, String name, String description) {
            this.itemId = itemId;
            this.name = name;
            this.description = description;
        }
    }
}
