package dev.mutemobs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public final class LogicTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void invalidBackup(String text) throws Exception {
        try {
            RuleBackup.decode(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            throw new AssertionError("Invalid backup accepted");
        } catch (java.io.IOException expected) {
            // Invalid input must never result in a partial configuration.
        }
    }

    private static void backupTests() throws Exception {
        UUID id = UUID.fromString("12345678-1234-1234-1234-123456789abc");
        Rules source = new Rules();
        source.enabled = false;
        source.individuals.put(id, "Caf\u00e9 \ud83d\udc08");
        source.individualVolumes.put(id, 75);
        Rules.Named named = new Rules.Named("minecraft:zombie", "\u732b");
        source.names.add(named);
        source.nameVolumes.put(named, 50);
        source.types.add("minecraft:zombie");
        source.typeVolumes.put("minecraft:zombie", 25);
        byte[] data = RuleBackup.encode(source);
        for (byte b : data) check(b >= 0);
        Rules decoded = RuleBackup.decode(data);
        check(!decoded.enabled && decoded.individuals.equals(source.individuals));
        check(decoded.names.equals(source.names) && decoded.types.equals(source.types));
        check(decoded.individualVolume(id) == 75 && decoded.nameVolume(named) == 50 && decoded.typeVolume("minecraft:zombie") == 25);
        Rules current = new Rules();
        current.individuals.put(id, "Old");
        current.individualVolumes.put(id, 10);
        current.names.add(named);
        current.nameVolumes.put(named, 11);
        current.types.add("minecraft:zombie");
        current.typeVolumes.put("minecraft:zombie", 12);
        current.types.add("minecraft:cow");
        Rules keep = RuleBackup.combine(current, decoded, RuleBackup.Mode.MERGE_KEEP);
        check(keep.enabled && keep.individualVolume(id) == 10 && keep.nameVolume(named) == 11 && keep.typeVolume("minecraft:zombie") == 12);
        Rules replace = RuleBackup.combine(current, decoded, RuleBackup.Mode.MERGE_REPLACE);
        check(replace.enabled && replace.individualVolume(id) == 75 && replace.nameVolume(named) == 50 && replace.typeVolume("minecraft:zombie") == 25);
        check(replace.types.contains("minecraft:cow") && current.individualVolume(id) == 10);
        check(RuleBackup.combine(current, decoded, RuleBackup.Mode.REPLACE) == decoded);
        String json = new String(data, java.nio.charset.StandardCharsets.US_ASCII);
        invalidBackup(json.replace("\"version\": 1", "\"version\": 2"));
        invalidBackup(json.replace("\"volume\": 75", "\"volume\": 101"));
        invalidBackup(json.replace("\"version\": 1", "\"version\": 1, \"version\": 1"));
        invalidBackup(json + "{}");
        try {
            RuleBackup.read(new java.io.ByteArrayInputStream(new byte[RuleBackup.MAX_BYTES + 1]));
            throw new AssertionError("Oversized backup accepted");
        } catch (java.io.IOException expected) { }
        check(!BackupDownload.publicAddress(java.net.InetAddress.getByName("127.0.0.1")));
        check(!BackupDownload.publicAddress(java.net.InetAddress.getByName("10.1.2.3")));
        check(!BackupDownload.publicAddress(java.net.InetAddress.getByName("169.254.169.254")));
        check(!BackupDownload.publicAddress(java.net.InetAddress.getByName("::1")));
        check(BackupDownload.publicAddress(java.net.InetAddress.getByName("8.8.8.8")));
    }

    public static void main(String[] args) throws Exception {
        backupTests();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        Rules rules = new Rules();
        rules.individuals.put(a, "Bob");
        check(rules.matches(a, "minecraft:zombie", "Bob"));
        check(!rules.matches(b, "minecraft:zombie", "Bob"));
        rules.names.add(new Rules.Named("minecraft:zombie", "Bob"));
        check(rules.matches(b, "minecraft:zombie", "Bob"));
        check(!rules.matches(b, "minecraft:zombie", "bob"));
        check(!rules.matches(b, "minecraft:husk", "Bob"));
        check(!rules.matches(b, "minecraft:zombie", null));
        Rules individualRules = new Rules();
        Rules.Named named = new Rules.Named("minecraft:zombie", "Bob");
        individualRules.individuals.put(a, "Bob");
        individualRules.names.add(named);
        individualRules.unmutedIndividuals.add(a);
        individualRules.unmutedNames.add(named);
        check(!individualRules.active());
        check(!individualRules.matches(a, "minecraft:zombie", "Bob"));
        individualRules.types.add("minecraft:zombie");
        check(individualRules.matches(a, "minecraft:zombie", "Bob"));
        individualRules.types.clear();
        Rules typeRules = new Rules();
        check(!typeRules.active());
        check(Rules.displayType("minecraft:zombie").equals("zombie"));
        check(Rules.displayType("example:custom_mob").equals("example:custom_mob"));
        check(Rules.canonicalType("minecraft:zombie").equals("minecraft:zombie"));
        check(Rules.canonicalType("example:custom_mob").equals("example:custom_mob"));
        typeRules.types.add(Rules.canonicalType("zombie"));
        check(typeRules.active());
        check(typeRules.matches(b, "minecraft:zombie", null));
        check(typeRules.matches(b, "minecraft:zombie", "Any name"));
        check(!typeRules.matches(b, "minecraft:husk", null));
        typeRules.unmutedTypes.add("minecraft:zombie");
        check(!typeRules.active());
        check(!typeRules.matches(b, "minecraft:zombie", null));
        typeRules.names.add(new Rules.Named("minecraft:zombie", "Bob"));
        check(typeRules.matches(b, "minecraft:zombie", "Bob"));
        typeRules.names.clear();
        typeRules.unmutedTypes.clear();
        typeRules.enabled = false;
        check(!typeRules.active());
        check(!typeRules.matches(b, "minecraft:zombie", null));
        Path dir = Files.createTempDirectory("mutemobs-test");
        Path file = dir.resolve("rules.properties");
        Files.writeString(file, "mob." + a + "=Bob\nunmutedMob." + a + "=true\n"
            + "type.0=minecraft:zombie\nunmutedType.0=minecraft:zombie\n"
            + "rule.0.type=minecraft:zombie\nrule.0.name=Bob\nrule.0.unmuted=true\n"
            + "rule.1.type=minecraft:husk\nrule.1.name=Alice\n");
        Rules legacy = Rules.load(file);
        check(legacy.individualVolume(a) == 100);
        check(legacy.typeVolume("minecraft:zombie") == 100);
        check(legacy.nameVolume(named) == 100);
        check(legacy.nameVolume(new Rules.Named("minecraft:husk", "Alice")) == 0);
        legacy.save(file);
        check(Rules.load(file).individualVolume(a) == 100);
        individualRules.save(file);
        Rules restoredIndividuals = Rules.load(file);
        check(restoredIndividuals.unmutedIndividuals.equals(individualRules.unmutedIndividuals));
        check(restoredIndividuals.unmutedNames.equals(individualRules.unmutedNames));
        check(!restoredIndividuals.active());
        restoredIndividuals.unmutedIndividuals.clear();
        restoredIndividuals.unmutedNames.clear();
        restoredIndividuals.individualVolumes.clear();
        restoredIndividuals.nameVolumes.clear();
        check(restoredIndividuals.matches(a, "minecraft:husk", null));
        check(restoredIndividuals.matches(b, "minecraft:zombie", "Bob"));
        rules.save(file);
        Rules restored = Rules.load(file);
        check(restored.individuals.equals(rules.individuals));
        check(restored.names.equals(rules.names));
        check(restored.types.isEmpty());
        rules.types.add("minecraft:zombie");
        rules.types.add("example:custom_mob");
        rules.save(file);
        restored = Rules.load(file);
        check(restored.types.equals(rules.types));
        check(restored.matches(b, "example:custom_mob", null));
        rules.unmutedTypes.add("example:custom_mob");
        rules.save(file);
        restored = Rules.load(file);
        check(restored.types.equals(rules.types));
        check(restored.unmutedTypes.equals(rules.unmutedTypes));
        check(!restored.matches(b, "example:custom_mob", null));
        check(restored.matches(b, "minecraft:zombie", null));
        restored.types.remove("example:custom_mob");
        restored.unmutedTypes.remove("example:custom_mob");
        restored.save(file);
        check(!Rules.load(file).types.contains("example:custom_mob"));
        restored.enabled = false;
        check(!restored.matches(a, "minecraft:zombie", "Bob"));
        check(!restored.matches(b, "example:custom_mob", null));
        Rules volumes = new Rules();
        volumes.individuals.put(a, "Bob");
        volumes.names.add(named);
        volumes.types.add("minecraft:zombie");
        volumes.individualVolumes.put(a, 75);
        volumes.nameVolumes.put(named, 40);
        volumes.typeVolumes.put("minecraft:zombie", 60);
        check(volumes.volume(a, "minecraft:zombie", "Bob") == 40);
        check(volumes.volume(a, "minecraft:zombie", null) == 60);
        check(volumes.volume(b, "minecraft:husk", null) == 100);
        volumes.save(file);
        Rules restoredVolumes = Rules.load(file);
        check(restoredVolumes.volume(a, "minecraft:zombie", "Bob") == 40);
        check(restoredVolumes.individualVolume(a) == 75);
        check(restoredVolumes.typeVolume("minecraft:zombie") == 60);
        restoredVolumes.enabled = false;
        check(restoredVolumes.volume(a, "minecraft:zombie", "Bob") == 100);
        Files.delete(file);
        Files.delete(dir);
        check(SoundMatch.matchesFamily("minecraft:entity.zombie.ambient", "minecraft:zombie"));
        check(!SoundMatch.matchesFamily("minecraft:entity.zombie.ambient", "minecraft:skeleton"));
        check(SoundMatch.matchesFamily("minecraft:entity.minecart.inside", "minecraft:hopper_minecart"));
        check(SoundMatch.matchesFamily("minecraft:entity.minecart.riding", "minecraft:chest_minecart"));
        check(!SoundMatch.matchesFamily("minecraft:entity.minecart.riding", "minecraft:boat"));
        check(!SoundMatch.matchesFamily("minecraft:entity.minecart.riding", "example:hopper_minecart"));
        check(SoundMatch.matchesFamily("minecraft:entity.boat.paddle_water", "minecraft:oak_boat"));
        check(SoundMatch.matchesFamily("minecraft:entity.boat.paddle_land", "minecraft:oak_chest_boat"));
        check(SoundMatch.matchesFamily("minecraft:entity.boat.paddle_water", "minecraft:bamboo_raft"));
        check(SoundMatch.matchesFamily("minecraft:entity.boat.paddle_water", "minecraft:bamboo_chest_raft"));
        check(!SoundMatch.matchesFamily("minecraft:entity.boat.paddle_water", "minecraft:minecart"));
        check(!SoundMatch.matchesFamily("minecraft:entity.boat.paddle_water", "example:oak_boat"));
        for (String variant : List.of("angry", "big", "cute", "grumpy", "puglin", "sad")) {
            check(SoundMatch.matchesFamily("minecraft:entity.wolf_" + variant + ".ambient", "minecraft:wolf"));
        }
        check(SoundMatch.matchesFamily("minecraft:entity.wolf.pant", "minecraft:wolf"));
        check(SoundMatch.matchesFamily("minecraft:entity.baby_wolf.whine", "minecraft:wolf"));
        check(SoundMatch.matchesFamily("minecraft:entity.cat_royal.ambient", "minecraft:cat"));
        check(SoundMatch.matchesFamily("minecraft:entity.baby_cat.purr", "minecraft:cat"));
        for (String type : List.of("cat", "wolf", "chicken", "horse", "pig", "nautilus")) {
            check(SoundMatch.matchesFamily("minecraft:entity.baby_" + type + ".ambient", "minecraft:" + type));
            check(!SoundMatch.matchesFamily("minecraft:entity.baby_" + type + ".ambient", "example:" + type));
        }
        check(SoundMatch.matchesFamily("example:entity.baby_custom_mob.ambient", "example:custom_mob"));
        check(!SoundMatch.matchesFamily("example:entity.baby_pig.ambient", "minecraft:pig"));
        check(!SoundMatch.matchesFamily("minecraft:entity.baby_piglin.ambient", "minecraft:pig"));
        for (String event : List.of("ambient", "death", "hurt", "spawn")) {
            check(SoundMatch.matchesFamily("minecraft:entity.ghastling." + event, "minecraft:happy_ghast"));
        }
        check(SoundMatch.matchesFamily("minecraft:entity.happy_ghast.ambient", "minecraft:happy_ghast"));
        check(!SoundMatch.matchesFamily("minecraft:entity.ghastling.ambient", "minecraft:ghast"));
        check(!SoundMatch.matchesFamily("minecraft:entity.ghastling.ambient", "example:happy_ghast"));
        check("minecraft:happy_ghast".equals(SoundMatch.unambiguousType("minecraft:entity.happy_ghast.ambient")));
        check("minecraft:happy_ghast".equals(SoundMatch.unambiguousType("minecraft:entity.ghastling.ambient")));
        check(SoundMatch.unambiguousType("minecraft:entity.ghast.ambient") == null);
        check(SoundMatch.unambiguousType("example:entity.happy_ghast.ambient") == null);
        Rules distantGhast = new Rules();
        String ghastType = SoundMatch.unambiguousType("minecraft:entity.happy_ghast.ambient");
        check(distantGhast.effectiveTypeVolume(ghastType) == 100);
        distantGhast.types.add(ghastType);
        check(distantGhast.effectiveTypeVolume(ghastType) == 0);
        distantGhast.typeVolumes.put(ghastType, 45);
        check(distantGhast.effectiveTypeVolume(ghastType) == 45);
        distantGhast.enabled = false;
        check(distantGhast.effectiveTypeVolume(ghastType) == 100);
        check(!SoundMatch.matchesFamily("minecraft:entity.wolf_unknown.ambient", "minecraft:wolf"));
        check(!SoundMatch.matchesFamily("minecraft:entity.cat_royal.ambient", "minecraft:wolf"));
        check(!SoundMatch.matchesFamily("minecraft:entity.baby_cat.purr", "example:cat"));
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(0, 0.0), new SoundMatch.Candidate(100, 1.0))) == 0);
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(0, 0.0), new SoundMatch.Candidate(100, 0.0))) == 100);
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(0, 3.0))) == 100);
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(0, 1.0), new SoundMatch.Candidate(100, 0.0))) == 100);
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(35, 0.0), new SoundMatch.Candidate(75, 1.0))) == 35);
        check(SoundMatch.volume(List.of(new SoundMatch.Candidate(35, 0.0), new SoundMatch.Candidate(75, 0.01))) == 100);
        check(SoundMatch.volume(List.of()) == 100);
        Rules liveRules = new Rules();
        liveRules.types.add("minecraft:zombie");
        var nearby = List.of(new SoundMatch.LiveCandidate<>(a, 0.1), new SoundMatch.LiveCandidate<>(b, 0.12));
        java.util.function.ToIntFunction<UUID> liveVolume = id -> liveRules.volume(id, "minecraft:zombie", null);
        check(SoundMatch.liveVolume(nearby, liveVolume) == 0);
        liveRules.typeVolumes.put("minecraft:zombie", 55);
        check(SoundMatch.liveVolume(nearby, liveVolume) == 55);
        liveRules.individuals.put(a, "Bob");
        check(SoundMatch.liveVolume(nearby, liveVolume) == 100);
        liveRules.enabled = false;
        check(SoundMatch.liveVolume(nearby, liveVolume) == 100);
        System.out.println("MuteMobs logic checks passed.");
    }
}
