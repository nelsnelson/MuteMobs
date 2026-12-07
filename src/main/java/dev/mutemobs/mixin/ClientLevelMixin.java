package dev.mutemobs.mixin;

import dev.mutemobs.LiveSounds;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
    @Redirect(method = {
        "playSeededSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V",
        "playLocalSound(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"
    }, at = @At(value = "NEW", target = "(Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFLnet/minecraft/world/entity/Entity;J)Lnet/minecraft/client/resources/sounds/EntityBoundSoundInstance;"))
    private EntityBoundSoundInstance mutemobs$entitySound(SoundEvent event, SoundSource source, float volume,
                                                          float pitch, Entity entity, long seed) {
        return LiveSounds.entity(event, source, volume, pitch, entity, seed);
    }

    @Redirect(method = "playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V",
        at = @At(value = "NEW", target = "(Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFLnet/minecraft/util/RandomSource;DDD)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;"))
    private SimpleSoundInstance mutemobs$positionalSound(SoundEvent event, SoundSource source, float volume,
                                                        float pitch, RandomSource random, double x, double y, double z) {
        return LiveSounds.position((ClientLevel) (Object) this, event, source, volume, pitch, random, x, y, z);
    }
}
