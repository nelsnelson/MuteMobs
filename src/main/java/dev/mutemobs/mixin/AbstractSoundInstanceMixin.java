package dev.mutemobs.mixin;

import dev.mutemobs.LiveSounds;
import dev.mutemobs.MuteMobs;
import dev.mutemobs.MinecartDiagnostics;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSoundInstance.class)
abstract class AbstractSoundInstanceMixin {
    @Inject(method = "getVolume", at = @At("RETURN"), cancellable = true)
    private void mutemobs$minecartVolume(CallbackInfoReturnable<Float> result) {
        if ((Object) this instanceof LiveSounds.MinecartSound sound) {
            float original = result.getReturnValueF();
            float adjusted = original * MuteMobs.volume(sound.mutemobs$minecart());
            MinecartDiagnostics.volume(sound, original, adjusted);
            result.setReturnValue(adjusted);
        }
    }
}
