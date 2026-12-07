package dev.mutemobs.mixin;

import dev.mutemobs.ScrollLimit;
import dev.mutemobs.ScrollRepair;
import me.shedaniel.clothconfig2.gui.widget.DynamicSmoothScrollingEntryListWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DynamicSmoothScrollingEntryListWidget.class, remap = false)
abstract class ClothConfigScrollMixin {
    @Redirect(method = "mouseScrolled", at = @At(value = "INVOKE",
        target = "Lme/shedaniel/clothconfig2/gui/widget/DynamicSmoothScrollingEntryListWidget;offset(DZ)V"), require = 0)
    private void mutemobs$scrollDirectly(DynamicSmoothScrollingEntryListWidget<?> list, double amount, boolean animated) {
        if (ScrollRepair.appliesTo(list)) {
            int maxScroll = ((ScrollLimit) list).mutemobs$getMaxScroll();
            list.capYPosition(Math.max(0, Math.min(maxScroll, list.getScroll() + amount)));
        } else {
            list.offset(amount, animated);
        }
    }
}
