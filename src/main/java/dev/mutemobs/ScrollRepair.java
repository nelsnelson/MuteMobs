package dev.mutemobs;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import net.minecraft.client.gui.screens.Screen;

public final class ScrollRepair {
    private static final Set<Object> LISTS = Collections.newSetFromMap(new WeakHashMap<>());

    private ScrollRepair() {}

    static void register(Screen screen) {
        if (screen instanceof ClothConfigScreen configScreen) LISTS.add(configScreen.listWidget);
    }

    public static boolean appliesTo(Object list) {
        return LISTS.contains(list);
    }
}
