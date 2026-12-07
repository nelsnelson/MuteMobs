package dev.mutemobs;

import java.util.List;
import java.util.function.ToIntFunction;

final class SoundMatch {
    private SoundMatch() {}

    record Candidate(int volume, double distanceSquared) {}
    record LiveCandidate<T>(T subject, double distanceSquared) {}

    static <T> int liveVolume(List<LiveCandidate<T>> candidates, ToIntFunction<T> volume) {
        return volume(candidates.stream()
            .map(candidate -> new Candidate(volume.applyAsInt(candidate.subject()), candidate.distanceSquared()))
            .toList());
    }

    // Ordinary sounds are position-only; don't mute a nearby unmuted mob on a tie.
    static int volume(List<Candidate> candidates) {
        Candidate nearest = null;
        for (Candidate candidate : candidates) {
            if (nearest == null || candidate.distanceSquared() < nearest.distanceSquared()) nearest = candidate;
        }
        if (nearest == null || nearest.distanceSquared() > 1.5 * 1.5) return 100;
        for (Candidate candidate : candidates) {
            if (candidate.volume() != nearest.volume() && candidate.distanceSquared() <= nearest.distanceSquared() + 0.04) return 100;
        }
        return nearest.volume();
    }

    static boolean matchesFamily(String sound, String type) {
        int split = type.indexOf(':');
        if (split < 0) return false;
        String namespace = type.substring(0, split);
        String path = type.substring(split + 1);
        String soundPath = path.replace('/', '.');
        if (sound.startsWith(namespace + ":entity." + soundPath + ".")
            || sound.startsWith(namespace + ":entity.baby_" + soundPath + ".")) return true;
        if (!namespace.equals("minecraft")) return false;
        if ((path.equals("minecart") || path.endsWith("_minecart"))
            && sound.startsWith("minecraft:entity.minecart.")) return true;
        if ((path.equals("boat") || path.endsWith("_boat") || path.equals("raft") || path.endsWith("_raft"))
            && sound.startsWith("minecraft:entity.boat.")) return true;
        if (path.equals("wolf") && sound.matches("minecraft:entity\\.wolf_(angry|big|cute|grumpy|puglin|sad)\\..+")) return true;
        if (path.equals("cat") && sound.startsWith("minecraft:entity.cat_royal.")) return true;
        if (path.equals("happy_ghast") && sound.startsWith("minecraft:entity.ghastling.")) return true;
        String shared = switch (path) {
            case "husk", "drowned", "zombie_villager" -> "zombie";
            case "stray", "bogged", "wither_skeleton", "parched" -> "skeleton";
            case "cave_spider" -> "spider";
            case "magma_cube" -> "slime";
            case "trader_llama" -> "llama";
            case "mooshroom" -> "cow";
            case "piglin_brute" -> "piglin";
            default -> "";
        };
        return !shared.isEmpty() && sound.startsWith("minecraft:entity." + shared + ".");
    }

    static boolean genericMobSound(String sound) {
        return sound.startsWith("minecraft:entity.generic.")
            || sound.startsWith("minecraft:entity.hostile.")
            || (sound.startsWith("minecraft:block.") && sound.endsWith(".step"));
    }

    static String unambiguousType(String sound) {
        if (sound.startsWith("minecraft:entity.happy_ghast.")
            || sound.startsWith("minecraft:entity.ghastling.")) return "minecraft:happy_ghast";
        return null;
    }
}
