package dev.mutemobs.mixin;

import dev.mutemobs.LiveSoundController;
import dev.mutemobs.LiveSounds;
import dev.mutemobs.MinecartDiagnostics;
import dev.mutemobs.MuteMobs;
import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
abstract class SoundEngineMixin implements LiveSoundController {
    @Shadow @Final private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;
    @Shadow private float calculateVolume(SoundInstance sound) { throw new AssertionError(); }

    @Inject(method = "play", at = @At("HEAD"))
    private void mutemobs$diagnoseMinecartSound(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> result) {
        MinecartDiagnostics.played(sound);
    }

    @Override
    public void mutemobs$refreshVolumes() {
        boolean diagnose = MinecartDiagnostics.beginRefresh();
        int[] minecarts = {0};
        StringBuilder details = new StringBuilder();
        instanceToChannel.forEach((sound, channel) -> {
            if (sound instanceof LiveSounds.Managed) {
                float volume = calculateVolume(sound);
                if (diagnose && sound instanceof LiveSounds.MinecartSound minecart) {
                    minecarts[0]++;
                    details.append(" [channelVolume=").append(volume).append(' ')
                        .append(MuteMobs.minecartDiagnostic(minecart.mutemobs$minecart())).append(']');
                }
                channel.execute(audio -> audio.setVolume(volume));
            }
        });
        if (diagnose) MinecartDiagnostics.refresh(minecarts[0], details.toString());
    }
}
