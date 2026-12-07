package dev.mutemobs;

import net.minecraft.client.resources.sounds.MinecartSoundInstance;
import net.minecraft.client.resources.sounds.RidingMinecartSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MinecartDiagnostics {
    private static final Logger LOG = LoggerFactory.getLogger("MuteMobs-MinecartDiagnostic");
    private static long nextVolumeLog;
    private static long nextRefreshLog;

    private MinecartDiagnostics() {}

    public static void initialized() {
        LOG.info("Minecart diagnostic build loaded");
    }

    public static void played(SoundInstance sound) {
        if (sound instanceof MinecartSoundInstance || sound instanceof RidingMinecartSoundInstance) {
            String detail = sound instanceof LiveSounds.MinecartSound managed
                ? MuteMobs.minecartDiagnostic(managed.mutemobs$minecart()) : "minecart mixin missing";
            LOG.info("Playing {} {}", sound.getClass().getName(), detail);
        }
    }

    public static void volume(LiveSounds.MinecartSound sound, float original, float adjusted) {
        long now = System.nanoTime();
        if (now < nextVolumeLog) return;
        nextVolumeLog = now + 2_000_000_000L;
        LOG.info("Volume original={} adjusted={} {}", original, adjusted,
            MuteMobs.minecartDiagnostic(sound.mutemobs$minecart()));
    }

    public static boolean beginRefresh() {
        long now = System.nanoTime();
        if (now < nextRefreshLog) return false;
        nextRefreshLog = now + 1_000_000_000L;
        return true;
    }

    public static void refresh(int minecarts, String details) {
        LOG.info("Slider refresh minecartChannels={}{}", minecarts, details);
    }
}
