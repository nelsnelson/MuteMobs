package dev.mutemobs.mixin;

import dev.mutemobs.MuteMobs;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void mutemobs$select(CallbackInfo ci) {
        if (MuteMobs.select((Minecraft) (Object) this)) ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void mutemobs$tick(CallbackInfo ci) {
        MuteMobs.tick((Minecraft) (Object) this);
    }
}
