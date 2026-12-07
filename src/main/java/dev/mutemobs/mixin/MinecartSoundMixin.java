package dev.mutemobs.mixin;

import dev.mutemobs.LiveSounds;
import net.minecraft.client.resources.sounds.MinecartSoundInstance;
import net.minecraft.client.resources.sounds.RidingMinecartSoundInstance;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({MinecartSoundInstance.class, RidingMinecartSoundInstance.class})
abstract class MinecartSoundMixin implements LiveSounds.MinecartSound {
    @Shadow(remap = false) @Final private AbstractMinecart minecart;

    @Override
    public AbstractMinecart mutemobs$minecart() {
        return minecart;
    }
}
