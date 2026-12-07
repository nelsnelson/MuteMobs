package dev.mutemobs.mixin;

import dev.mutemobs.PinnedTypeRow;
import dev.mutemobs.TitleToggleHost;
import java.util.HashMap;
import java.util.Map;
import me.shedaniel.clothconfig2.gui.AbstractTabbedConfigScreen;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClothConfigScreen.class, remap = false)
abstract class ClothConfigScreenMixin extends AbstractTabbedConfigScreen implements TitleToggleHost {
    @Unique private final Map<Integer, DropdownBoxEntry.SelectionElement<?>> mutemobs$capturedButtons = new HashMap<>();
    @Unique private int mutemobs$mouseX;
    @Unique private int mutemobs$mouseY;
    @Unique private boolean mutemobs$overResults;
    @Unique private Runnable mutemobs$onClose;

    protected ClothConfigScreenMixin(Component title) { super(null, title, null); }

    @Override
    public void mutemobs$enableLiveSettings(Runnable onClose) {
        mutemobs$onClose = onClose;
    }

    @Override
    public boolean isPauseScreen() {
        return mutemobs$onClose == null && super.isPauseScreen();
    }

    @Override
    public void removed() {
        super.removed();
        if (mutemobs$onClose != null) mutemobs$onClose.run();
    }

    @Override
    public void mutemobs$addTitleToggle(Button button) {
        addRenderableWidget(button);
    }

    @Override
    public void mutemobs$replaceFooter(Button button) {
        children().stream().filter(Button.class::isInstance).map(Button.class::cast)
            .filter(existing -> existing.getY() == height - 26).toList().forEach(this::removeWidget);
        addRenderableWidget(button);
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        ClothConfigScreen screen = (ClothConfigScreen) (Object) this;
        var selectors = PinnedTypeRow.typeSelectors(screen);
        PinnedTypeRow.clearSearchFocusOutside(screen, event.x(), event.y());
        var selection = PinnedTypeRow.resultsAt(screen, event.x(), event.y());
        if (selection != null) {
            mutemobs$capturedButtons.put(event.button(), selection);
            selection.mouseClicked(event, doubleClick);
            return true;
        }
        boolean handled = super.mouseClicked(event, doubleClick);
        PinnedTypeRow.clearTypeFocusOutside(selectors, event.x(), event.y());
        return handled;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        var selection = mutemobs$capturedButtons.get(event.button());
        if (selection == null) selection = PinnedTypeRow.resultsAt((ClothConfigScreen) (Object) this, event.x(), event.y());
        if (selection != null) {
            selection.mouseDragged(event, dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        var selection = mutemobs$capturedButtons.remove(event.button());
        if (selection == null) {
            selection = PinnedTypeRow.resultsAt((ClothConfigScreen) (Object) this, event.x(), event.y());
            if (selection != null && event.button() == 0) setDragging(false);
        }
        if (selection != null) {
            selection.mouseReleased(event);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void mutemobs$scrollResults(double mouseX, double mouseY, double amountX, double amountY,
                                        CallbackInfoReturnable<Boolean> cir) {
        var selection = PinnedTypeRow.resultsAt((ClothConfigScreen) (Object) this, mouseX, mouseY);
        if (selection != null) {
            selection.mouseScrolled(mouseX, mouseY, amountX, amountY);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void mutemobs$saveMousePosition(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        mutemobs$mouseX = mouseX;
        mutemobs$mouseY = mouseY;
        mutemobs$overResults = PinnedTypeRow.resultsAt((ClothConfigScreen) (Object) this, mouseX, mouseY) != null;
    }

    @ModifyVariable(method = "extractRenderState", index = 2, argsOnly = true, at = @At(value = "INVOKE",
        target = "Lme/shedaniel/clothconfig2/gui/ClothConfigScreen$ListWidget;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", shift = At.Shift.AFTER))
    private int mutemobs$hideMouseX(int mouseX) {
        return mutemobs$overResults ? -1 : mouseX;
    }

    @ModifyVariable(method = "extractRenderState", index = 3, argsOnly = true, at = @At(value = "INVOKE",
        target = "Lme/shedaniel/clothconfig2/gui/ClothConfigScreen$ListWidget;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V", shift = At.Shift.AFTER))
    private int mutemobs$hideMouseY(int mouseY) {
        return mutemobs$overResults ? -1 : mouseY;
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mutemobs$renderPinnedRow(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        PinnedTypeRow.render((ClothConfigScreen) (Object) this, graphics, mutemobs$mouseX, mutemobs$mouseY, delta);
    }
}
