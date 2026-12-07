package dev.mutemobs.mixin;

import dev.mutemobs.PinnedTypeRow;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = DropdownBoxEntry.class, remap = false)
abstract class DropdownBoxEntryMixin {
    @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 150, ordinal = 0))
    private int mutemobs$positionTypeSelector(int original, GuiGraphicsExtractor graphics, int index, int y, int x,
                                              int width, int height, int mouseX, int mouseY, boolean hovered, float delta) {
        DropdownBoxEntry<?> entry = (DropdownBoxEntry<?>) (Object) this;
        if (!Minecraft.getInstance().font.isBidirectional()
            && PinnedTypeRow.isAddNameRow(this)) {
            return width - Minecraft.getInstance().font.width(entry.getDisplayedFieldName()) - 4;
        }
        return mutemobs$expandTypeSelector(original, graphics, index, y, x, width, height, mouseX, mouseY, hovered, delta);
    }

    @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 150, ordinal = 1))
    private int mutemobs$expandTypeSelector(int original, GuiGraphicsExtractor graphics, int index, int y, int x,
                                            int width, int height, int mouseX, int mouseY, boolean hovered, float delta) {
        if (Minecraft.getInstance().font.isBidirectional()) return original;
        DropdownBoxEntry<?> entry = (DropdownBoxEntry<?>) (Object) this;
        if (PinnedTypeRow.isAddNameRow(this)) {
            return Math.max(45, width - Minecraft.getInstance().font.width(entry.getDisplayedFieldName()));
        }
        return original;
    }
}
