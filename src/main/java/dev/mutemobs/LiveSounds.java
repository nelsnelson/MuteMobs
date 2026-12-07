package dev.mutemobs;

import java.util.function.DoubleSupplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

public final class LiveSounds {
    private LiveSounds() {}

    public interface Managed {}

    public interface MinecartSound extends Managed {
        Entity mutemobs$minecart();
    }

    public static EntityBoundSoundInstance entity(SoundEvent event, SoundSource source, float volume, float pitch,
                                                   Entity entity, long seed) {
        if (!MuteMobs.supported(entity)) return new EntityBoundSoundInstance(event, source, volume, pitch, entity, seed);
        return new LiveEntitySound(event, source, volume, pitch, entity, seed);
    }

    public static SimpleSoundInstance position(ClientLevel level, SoundEvent event, SoundSource source, float volume,
                                                float pitch, RandomSource random, double x, double y, double z) {
        DoubleSupplier factor = MuteMobs.positionVolume(level, event, source, x, y, z);
        if (factor == null) return new SimpleSoundInstance(event, source, volume, pitch, random, x, y, z);
        return new LivePositionSound(event, source, volume, pitch, random, x, y, z, factor);
    }

    private static final class LiveEntitySound extends EntityBoundSoundInstance implements Managed {
        private final Entity entity;

        LiveEntitySound(SoundEvent event, SoundSource source, float volume, float pitch, Entity entity, long seed) {
            super(event, source, volume, pitch, entity, seed);
            this.entity = entity;
        }

        @Override public float getVolume() { return super.getVolume() * MuteMobs.volume(entity); }
        @Override public boolean canStartSilent() { return MuteMobs.volume(entity) == 0; }
    }

    private static final class LivePositionSound extends SimpleSoundInstance implements Managed {
        private final DoubleSupplier factor;

        LivePositionSound(SoundEvent event, SoundSource source, float volume, float pitch, RandomSource random,
                          double x, double y, double z, DoubleSupplier factor) {
            super(event, source, volume, pitch, random, x, y, z);
            this.factor = factor;
        }

        @Override public float getVolume() { return super.getVolume() * (float) factor.getAsDouble(); }
        @Override public boolean canStartSilent() { return factor.getAsDouble() == 0; }
    }
}
