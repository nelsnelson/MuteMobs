package dev.mutemobs;

import net.minecraft.client.gui.components.Button;

public interface TitleToggleHost {
    void mutemobs$addTitleToggle(Button button);
    void mutemobs$replaceFooter(Button button);
    void mutemobs$enableLiveSettings(Runnable onClose);
}
