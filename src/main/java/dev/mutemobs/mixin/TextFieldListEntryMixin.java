package dev.mutemobs.mixin;

import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.TextFieldListEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = TextFieldListEntry.class, remap = false)
abstract class TextFieldListEntryMixin {
    @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 148, ordinal = 0))
    private int mutemobs$positionNameField(int original, GuiGraphicsExtractor graphics, int index, int y, int x,
                                            int width, int height, int mouseX, int mouseY, boolean hovered, float delta) {
        TextFieldListEntry<?> entry = (TextFieldListEntry<?>) (Object) this;
        if (!Minecraft.getInstance().font.isBidirectional()
            && entry.getConfigScreen() instanceof ClothConfigScreen screen
            && screen.getSelectedCategory().getString().equals("Add name rule")
            && entry.getFieldName().getString().equals("Name tag")) {
            return width - Minecraft.getInstance().font.width(entry.getDisplayedFieldName()) - 5;
        }
        return original;
    }
}
