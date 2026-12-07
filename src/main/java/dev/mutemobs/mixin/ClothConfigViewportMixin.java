package dev.mutemobs.mixin;

import dev.mutemobs.ScrollRepair;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClothConfigScreen.ListWidget.class, remap = false)
abstract class ClothConfigViewportMixin {
    @Inject(method = "getScrollbarPosition", at = @At("HEAD"), cancellable = true)
    private void mutemobs$scrollbarAtRight(CallbackInfoReturnable<Integer> cir) {
        var list = (ClothConfigScreen.ListWidget<?>) (Object) this;
        if (ScrollRepair.appliesTo(list)) cir.setReturnValue(list.right - 6);
    }
}
