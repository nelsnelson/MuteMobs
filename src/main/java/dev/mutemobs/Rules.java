package dev.mutemobs;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

final class Rules {
    record Named(String type, String name) {}
    final Map<UUID, String> individuals = new LinkedHashMap<>();
    final List<Named> names = new ArrayList<>();
    final Set<UUID> unmutedIndividuals = new LinkedHashSet<>();
    final Set<Named> unmutedNames = new LinkedHashSet<>();
    final Set<String> types = new LinkedHashSet<>();
    final Set<String> unmutedTypes = new LinkedHashSet<>();
    final Map<UUID, Integer> individualVolumes = new LinkedHashMap<>();
    final Map<Named, Integer> nameVolumes = new LinkedHashMap<>();
    final Map<String, Integer> typeVolumes = new LinkedHashMap<>();
    boolean enabled = true;

    static String canonicalType(String type) {
        return type.contains(":") ? type : "minecraft:" + type;
    }

    static String displayType(String type) {
        return type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type;
    }

    boolean matches(UUID id, String type, String name) {
        return volume(id, type, name) < 100;
    }

    int individualVolume(UUID id) { return individualVolumes.getOrDefault(id, unmutedIndividuals.contains(id) ? 100 : 0); }
    int nameVolume(Named rule) { return nameVolumes.getOrDefault(rule, unmutedNames.contains(rule) ? 100 : 0); }
    int typeVolume(String type) { return typeVolumes.getOrDefault(type, unmutedTypes.contains(type) ? 100 : 0); }

    int effectiveTypeVolume(String type) {
        return enabled && types.contains(type) ? typeVolume(type) : 100;
    }

    int volume(UUID id, String type, String name) {
        if (!enabled) return 100;
        int volume = 100;
        if (individuals.containsKey(id)) volume = Math.min(volume, individualVolume(id));
        if (types.contains(type)) volume = Math.min(volume, typeVolume(type));
        Named rule = new Named(type, name);
        if (name != null && names.contains(rule)) volume = Math.min(volume, nameVolume(rule));
        return volume;
    }

    boolean mutesIndividual(UUID id) {
        return individuals.containsKey(id) && individualVolume(id) < 100;
    }

    boolean mutesType(String type) {
        return types.contains(type) && typeVolume(type) < 100;
    }

    boolean matchesName(String type, String name) {
        Named rule = new Named(type, name);
        return name != null && names.contains(rule) && nameVolume(rule) < 100;
    }

    boolean active() {
        return enabled && (individuals.keySet().stream().anyMatch(this::mutesIndividual)
            || names.stream().anyMatch(rule -> nameVolume(rule) < 100) || types.stream().anyMatch(this::mutesType));
    }

    private static int readVolume(Properties p, String key, int fallback) {
        try {
            int value = Integer.parseInt(p.getProperty(key, Integer.toString(fallback)));
            return value >= 0 && value <= 100 ? value : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    static Rules load(Path file) throws IOException {
        Rules result = new Rules();
        if (!Files.exists(file)) return result;
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            p.load(in);
        }
        result.enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
        for (String key : p.stringPropertyNames().stream().sorted().toList()) {
            if (key.startsWith("mob.")) {
                try {
                    result.individuals.put(UUID.fromString(key.substring(4)), p.getProperty(key));
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed individual identifiers without losing other rules.
                }
            } else if (key.startsWith("unmutedMob.")) {
                try {
                    result.unmutedIndividuals.add(UUID.fromString(key.substring("unmutedMob.".length())));
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed individual identifiers without losing other rules.
                }
            } else if (key.startsWith("type.")) {
                String type = p.getProperty(key);
                if (!type.isEmpty() && !key.endsWith(".volume")) result.types.add(type);
            } else if (key.startsWith("unmutedType.")) {
                String type = p.getProperty(key);
                if (!type.isEmpty()) result.unmutedTypes.add(type);
            } else if (key.startsWith("rule.") && key.endsWith(".type")) {
                String type = p.getProperty(key);
                String name = p.getProperty(key.substring(0, key.length() - 4) + "name", "");
                if (!name.isEmpty() && !type.isEmpty()) {
                    Named rule = new Named(type, name);
                    result.names.add(rule);
                    if (Boolean.parseBoolean(p.getProperty(key.substring(0, key.length() - 4) + "unmuted", "false"))) {
                        result.unmutedNames.add(rule);
                    }
                    result.nameVolumes.put(rule, readVolume(p, key.substring(0, key.length() - 4) + "volume",
                        result.unmutedNames.contains(rule) ? 100 : 0));
                }
            }
        }
        result.unmutedTypes.retainAll(result.types);
        result.unmutedIndividuals.retainAll(result.individuals.keySet());
        result.individuals.keySet().forEach(id -> result.individualVolumes.put(id,
            readVolume(p, "volumeMob." + id, result.unmutedIndividuals.contains(id) ? 100 : 0)));
        for (String key : p.stringPropertyNames()) {
            if (key.startsWith("type.") && !key.endsWith(".volume")) {
                String type = p.getProperty(key);
                if (result.types.contains(type)) result.typeVolumes.put(type,
                    readVolume(p, key + ".volume", result.unmutedTypes.contains(type) ? 100 : 0));
            }
        }
        return result;
    }

    void save(Path file) throws IOException {
        Properties p = new Properties();
        p.setProperty("enabled", Boolean.toString(enabled));
        individuals.forEach((id, label) -> p.setProperty("mob." + id, label));
        individuals.keySet().forEach(id -> {
            if (unmutedIndividuals.contains(id)) p.setProperty("unmutedMob." + id, "true");
            p.setProperty("volumeMob." + id, Integer.toString(individualVolume(id)));
        });
        int typeIndex = 0;
        for (String type : types) {
            String key = "type." + typeIndex++;
            p.setProperty(key, type);
            p.setProperty(key + ".volume", Integer.toString(typeVolume(type)));
        }
        int unmutedIndex = 0;
        for (String type : types) {
            if (unmutedTypes.contains(type)) p.setProperty("unmutedType." + unmutedIndex++, type);
        }
        for (int i = 0; i < names.size(); i++) {
            Named rule = names.get(i);
            p.setProperty("rule." + i + ".type", rule.type());
            p.setProperty("rule." + i + ".name", rule.name());
            p.setProperty("rule." + i + ".volume", Integer.toString(nameVolume(rule)));
            if (unmutedNames.contains(rule)) p.setProperty("rule." + i + ".unmuted", "true");
        }
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "mutemobs-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                p.store(out, "MuteMobs client settings");
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
