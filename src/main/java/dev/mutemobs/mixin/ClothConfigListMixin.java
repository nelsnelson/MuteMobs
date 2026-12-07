package dev.mutemobs.mixin;

import dev.mutemobs.PinnedTypeRow;
import dev.mutemobs.ScrollLimit;
import dev.mutemobs.ScrollRepair;
import me.shedaniel.clothconfig2.gui.widget.DynamicEntryListWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DynamicEntryListWidget.class, remap = false)
abstract class ClothConfigListMixin implements ScrollLimit {
    @Shadow protected abstract int getMaxScroll();
    @Shadow protected abstract void renderList(GuiGraphicsExtractor graphics, int startX, int startY,
                                               int mouseX, int mouseY, float delta);
    @Unique private int mutemobs$nextIndex;
    @Unique private int mutemobs$nextTop;

    @Override
    public int mutemobs$getMaxScroll() {
        return getMaxScroll();
    }

    @Redirect(method = "extractRenderState", at = @At(value = "INVOKE",
        target = "Lme/shedaniel/clothconfig2/gui/widget/DynamicEntryListWidget;renderList(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIF)V"))
    private void mutemobs$renderList(DynamicEntryListWidget<?> list, GuiGraphicsExtractor graphics, int startX, int startY,
                                     int mouseX, int mouseY, float delta) {
        if (PinnedTypeRow.isOverTypeSelector(list, mouseX, mouseY)) {
            mouseX = -1;
            mouseY = -1;
        }
        renderList(graphics, startX, startY, mouseX, mouseY, delta);
    }

    @Inject(method = "renderList", at = @At("HEAD"), require = 0)
    private void mutemobs$beginLayout(GuiGraphicsExtractor graphics, int startX, int startY,
                                      int mouseX, int mouseY, float delta, CallbackInfo ci) {
        mutemobs$nextIndex = 0;
    }

    @Redirect(method = "renderList", at = @At(value = "INVOKE",
        target = "Lme/shedaniel/clothconfig2/gui/widget/DynamicEntryListWidget;getRowTop(I)I"), require = 0)
    private int mutemobs$rowTop(DynamicEntryListWidget<?> list, int index) {
        if (!ScrollRepair.appliesTo(list)) return list.getRowTop(index);
        if (index == 0 || index != mutemobs$nextIndex) mutemobs$nextTop = list.getRowTop(index);
        else mutemobs$nextTop += list.visibleChildren().get(index - 1).getItemHeight();
        mutemobs$nextIndex = index + 1;
        return mutemobs$nextTop;
    }
}
