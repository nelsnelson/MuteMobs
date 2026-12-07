package dev.mutemobs;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import me.shedaniel.clothconfig2.gui.widget.DynamicEntryListWidget;
import me.shedaniel.clothconfig2.gui.widget.SearchFieldEntry;
import me.shedaniel.math.Rectangle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;

public final class PinnedTypeRow {
    private static final Map<ClothConfigScreen, List<WeakReference<AbstractConfigListEntry<?>>>> ROWS = new WeakHashMap<>();

    private PinnedTypeRow() {}

    public static boolean isAddNameRow(Object row) {
        return row instanceof SettingsScreen.AddNameEntry;
    }

    @SuppressWarnings("deprecation")
    public static boolean isOverTypeSelector(DynamicEntryListWidget<?> list, int mouseX, int mouseY) {
        for (var entry : ROWS.entrySet()) {
            if (entry.getKey().listWidget == list) {
                for (var reference : entry.getValue()) {
                    if (reference.get() instanceof DropdownBoxEntry<?> row) {
                        return row.getSelectionElement().isMouseOver(mouseX, mouseY);
                    }
                }
            }
        }
        return false;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void install(ClothConfigScreen screen, AbstractConfigListEntry<?> row) {
        screen.listWidget.top += 28;
        row.setScreen(screen);
        ((AbstractConfigListEntry) row).setParent(screen.listWidget);
        screen.childrenL().add(0, row);
        ROWS.computeIfAbsent(screen, ignored -> new ArrayList<>()).add(new WeakReference<>(row));
    }

    static void clear(ClothConfigScreen screen) {
        ROWS.remove(screen);
    }

    public static void clearSearchFocusOutside(ClothConfigScreen screen, double mouseX, double mouseY) {
        for (var reference : ROWS.getOrDefault(screen, List.of())) {
            if (reference.get() instanceof SearchFieldEntry search && search.children().get(0) instanceof EditBox box
                && !box.isMouseOver(mouseX, mouseY)) {
                box.setHighlightPos(box.getCursorPosition());
                search.setFocused(null);
                box.setFocused(false);
                if (screen.getFocused() == search) screen.setFocused(null);
            }
        }
    }

    public static List<DropdownBoxEntry<?>> typeSelectors(ClothConfigScreen screen) {
        List<DropdownBoxEntry<?>> selectors = new ArrayList<>();
        for (var reference : ROWS.getOrDefault(screen, List.of())) {
            if (reference.get() instanceof DropdownBoxEntry<?> row) selectors.add(row);
        }
        return selectors;
    }

    @SuppressWarnings("deprecation")
    public static DropdownBoxEntry.SelectionElement<?> resultsAt(ClothConfigScreen screen, double mouseX, double mouseY) {
        for (var selector : typeSelectors(screen)) {
            var selection = selector.getSelectionElement();
            if (selection.isMouseOver(mouseX, mouseY) && !selection.getTopRenderer().isMouseOver(mouseX, mouseY)) {
                return selection;
            }
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    public static void clearTypeFocusOutside(List<DropdownBoxEntry<?>> selectors, double mouseX, double mouseY) {
        for (var selector : selectors) {
            var selection = selector.getSelectionElement();
            if (selector.getFocused() == selection && !selection.getTopRenderer().isMouseOver(mouseX, mouseY)) {
                selector.setFocused(null);
            }
        }
    }

    @SuppressWarnings("deprecation")
    public static void render(ClothConfigScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        var rows = ROWS.getOrDefault(screen, List.of());
        var results = resultsAt(screen, mouseX, mouseY);
        int width = screen.listWidget.getItemWidth();
        int x = screen.listWidget.left + (screen.listWidget.width - width) / 2 + 2;
        int y = screen.listWidget.top - rows.size() * 28 + 4;
        for (var reference : rows) {
            AbstractConfigListEntry<?> row = reference.get();
            if (row != null) {
                boolean covered = results != null && (!(row instanceof DropdownBoxEntry<?> selector)
                    || selector.getSelectionElement() != results);
                int rowMouseX = covered ? -1 : mouseX;
                int rowMouseY = covered ? -1 : mouseY;
                row.setBounds(new Rectangle(x, y, width, 20));
                row.updateSelected(screen.getFocused() == row);
                row.extractRenderState(graphics, 0, y, x, width, 20, rowMouseX, rowMouseY, row.isMouseOver(rowMouseX, rowMouseY), delta);
            }
            y += 28;
        }
        for (var reference : rows) {
            AbstractConfigListEntry<?> row = reference.get();
            if (row != null) {
                boolean covered = results != null && (!(row instanceof DropdownBoxEntry<?> selector)
                    || selector.getSelectionElement() != results);
                row.lateRender(graphics, covered ? -1 : mouseX, covered ? -1 : mouseY, delta);
            }
        }
    }
}
