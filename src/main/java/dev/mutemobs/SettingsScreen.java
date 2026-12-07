package dev.mutemobs;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.UnaryOperator;
import me.shedaniel.clothconfig2.api.AbstractConfigEntry;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.ClothConfigScreen;
import me.shedaniel.clothconfig2.gui.entries.DropdownBoxEntry;
import me.shedaniel.clothconfig2.gui.widget.SearchFieldEntry;
import me.shedaniel.clothconfig2.impl.builders.DropdownMenuBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

final class SettingsScreen {
    private SettingsScreen() {}

    private static final class PressedButton extends Button {
        private final BooleanSupplier pressed;

        PressedButton(int x, int y, int width, Component message, OnPress onPress, BooleanSupplier pressed) {
            super(x, y, width, 20, message, onPress, DEFAULT_NARRATION);
            this.pressed = pressed;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), right = x + getWidth(), bottom = y + getHeight();
            int light = isHoveredOrFocused() ? 0xffeeeeee : 0xffaaaaaa;
            int dark = 0xff333333;
            boolean isPressed = pressed.getAsBoolean();
            graphics.fill(x, y, right, bottom, isPressed ? dark : light);
            graphics.fill(x + 1, y + 1, right - 1, bottom - 1, isPressed ? light : dark);
            graphics.fill(x + 1, y + 1, right - 2, bottom - 2, isPressed ? 0xff444444 : 0xff666666);
            graphics.centeredText(Minecraft.getInstance().font, getMessage(), x + getWidth() / 2,
                y + (getHeight() - 8) / 2, 0xffffffff);
        }
    }

    static final class AddNameEntry extends DropdownBoxEntry<String> {
        private final Set<String> types;
        private final EditBox name;
        private final Button mute;

        @SuppressWarnings("deprecation")
        AddNameEntry(Set<String> types, Consumer<String> addType, Consumer<Rules.Named> addName) {
            super(Component.literal("Mob type"), Component.empty(), null, false, null, null,
                types.stream().map(Rules::displayType).collect(java.util.stream.Collectors.toCollection(TreeSet::new)),
                DropdownMenuBuilder.TopCellElementBuilder.of("zombie", text -> types.contains(Rules.canonicalType(text)) ? text : null),
                DropdownMenuBuilder.CellCreatorBuilder.<String>of(200, 8));
            this.types = types;
            resetButton.visible = false;
            resetButton.setWidth(0);
            name = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 20, Component.literal("Name tag"));
            name.setMaxLength(32767);
            name.setHint(Component.literal("(Optional)"));
            mute = Button.builder(Component.literal("Mute all"), button -> {
                String type = Rules.canonicalType(selectionElement.getTopRenderer().getSearchTerm().getString());
                if (types.contains(type)) {
                    if (name.getValue().isEmpty()) addType.accept(type);
                    else {
                        addName.accept(new Rules.Named(type, name.getValue()));
                        name.setValue("");
                    }
                }
            }).bounds(0, 0, Minecraft.getInstance().font.width("Mute all") + 12, 20).build();
            mute.active = false;
            setSuggestionMode(true);
        }

        @Override public boolean isEdited() { return false; }
        @Override public Optional<Component> getError() { return Optional.empty(); }
        @Override public List<? extends GuiEventListener> children() { return List.of(selectionElement, name, mute); }
        @Override public List<? extends NarratableEntry> narratables() { return List.of(name, mute); }

        @Override
        @SuppressWarnings("deprecation")
        public void extractRenderState(GuiGraphicsExtractor graphics, int index, int y, int x, int width,
                                       int height, int mouseX, int mouseY, boolean hovered, float delta) {
            int labelWidth = Minecraft.getInstance().font.width("Name tag");
            int typeWidth = Math.max(100, (width - labelWidth - mute.getWidth() - 32) / 2);
            super.extractRenderState(graphics, index, y, x, typeWidth, height, mouseX, mouseY, hovered, delta);
            int labelX = x + typeWidth + 20;
            graphics.text(Minecraft.getInstance().font, Component.literal("Name tag"), labelX, y + 6, getPreferredTextColor());
            name.setX(labelX + labelWidth + 4);
            name.setY(y);
            name.setWidth(Math.max(20, x + width - mute.getWidth() - 4 - name.getX()));
            mute.setX(x + width - mute.getWidth());
            mute.setY(y);
            mute.active = types.contains(Rules.canonicalType(selectionElement.getTopRenderer().getSearchTerm().getString()));
            name.extractRenderState(graphics, mouseX, mouseY, delta);
            mute.extractRenderState(graphics, mouseX, mouseY, delta);
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            boolean handled = super.mouseClicked(event, doubleClick);
            var top = selectionElement.getTopRenderer();
            if (event.button() == 0 && top.isMouseOver(event.x(), event.y())
                && top.children().get(0) instanceof EditBox box) {
                setFocused(selectionElement);
                selectionElement.setFocused(top);
                ((ContainerEventHandler) top).setFocused(box);
                return true;
            }
            return handled;
        }
    }

    private static final class VolumeSlider extends AbstractSliderButton {
        private final IntConsumer change;
        private boolean dragging;
        private boolean pendingSave;

        VolumeSlider(int initial, IntConsumer change) {
            super(0, 0, 75, 20, Component.empty(), initial / 100.0);
            this.change = change;
            updateMessage();
        }

        @Override protected void updateMessage() {
            int percent = (int) Math.round(value * 100);
            setMessage(Component.literal(percent == 0 ? "Off" : percent + "%"));
        }

        @Override protected void applyValue() {
            int percent = (int) Math.round(value * 100);
            change.accept(percent);
            MuteMobs.refreshSounds();
            pendingSave = true;
            if (!dragging) savePending();
        }

        @Override public void onClick(MouseButtonEvent event, boolean doubleClick) {
            dragging = true;
            super.onClick(event, doubleClick);
        }

        @Override public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            dragging = false;
            savePending();
        }

        private void savePending() {
            if (pendingSave) {
                MuteMobs.save();
                pendingSave = false;
            }
        }
    }

    private static final class TypeRuleEntry extends IndividualRuleEntry {
        private final String type;

        TypeRuleEntry(Rules rules, String type, Runnable remove) {
            super(Rules.displayType(type), () -> rules.typeVolume(type), value -> rules.typeVolumes.put(type, value), entry -> remove.run());
            this.type = type;
        }
    }

    private static class IndividualRuleEntry extends AbstractConfigListEntry<Integer> {
        private final IntSupplier volume;
        private final VolumeSlider slider;
        private final Button delete;

        IndividualRuleEntry(String label, IntSupplier volume, IntConsumer change, Consumer<IndividualRuleEntry> remove) {
            super(Component.literal(label), false);
            this.volume = volume;
            slider = new VolumeSlider(volume.getAsInt(), change);
            delete = Button.builder(Component.literal("Delete"), button -> remove.accept(this))
                .bounds(0, 0, 55, 20).build();
        }

        @Override public Integer getValue() { return volume.getAsInt(); }
        @Override public Optional<Integer> getDefaultValue() { return Optional.empty(); }
        @Override public List<? extends GuiEventListener> children() { return List.of(slider, delete); }
        @Override public List<? extends NarratableEntry> narratables() { return List.of(slider, delete); }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int index, int y, int x, int width,
                                       int height, int mouseX, int mouseY, boolean hovered, float delta) {
            super.extractRenderState(graphics, index, y, x, width, height, mouseX, mouseY, hovered, delta);
            slider.setX(x + width - 135);
            slider.setY(y);
            int labelX = slider.getX() - Minecraft.getInstance().font.width("Volume:") - 4;
            String name = Minecraft.getInstance().font.plainSubstrByWidth(getDisplayedFieldName().getString(), Math.max(0, labelX - x - 4));
            graphics.text(Minecraft.getInstance().font, Component.literal(name), x, y + 6, getPreferredTextColor());
            graphics.text(Minecraft.getInstance().font, Component.literal("Volume:"),
                labelX, y + 6, getPreferredTextColor());
            delete.setX(x + width - 55);
            delete.setY(y);
            slider.extractRenderState(graphics, mouseX, mouseY, delta);
            delete.extractRenderState(graphics, mouseX, mouseY, delta);
        }
    }

    static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create().setParentScreen(parent).setTitle(Component.literal("MuteMobs"));
        AddNameEntry[] addNameRef = new AddNameEntry[1];
        Rules rules = MuteMobs.rules;
        builder.setAfterInitConsumer(screen -> {
            ScrollRepair.register(screen);
            if (screen instanceof ClothConfigScreen configScreen) {
                int doneWidth = Math.min(150, screen.width - 20);
                ((TitleToggleHost) screen).mutemobs$replaceFooter(Button.builder(Component.literal("Done"),
                    button -> Minecraft.getInstance().gui.setScreen(parent))
                    .bounds((screen.width - doneWidth) / 2, screen.height - 26, doneWidth, 20).build());
                int titleWidth = Minecraft.getInstance().font.width(screen.getTitle());
                ((TitleToggleHost) screen).mutemobs$addTitleToggle(new PressedButton(
                    screen.width / 2 + titleWidth / 2 + 8, configScreen.isShowingTabs() ? 12 : 6, 72,
                    Component.literal(rules.enabled ? "Enabled" : "Disabled"), button -> {
                        rules.enabled = !rules.enabled;
                        button.setMessage(Component.literal(rules.enabled ? "Enabled" : "Disabled"));
                        MuteMobs.save();
                    }, () -> rules.enabled));
                ((TitleToggleHost) screen).mutemobs$addTitleToggle(Button.builder(Component.literal("Import / Export"),
                    button -> Minecraft.getInstance().gui.setScreen(new BackupScreen(parent)))
                    .bounds(4, screen.height - 26, 110, 20).build());
                PinnedTypeRow.clear(configScreen);
                PinnedTypeRow.install(configScreen, addNameRef[0]);
                SearchFieldEntry search = configScreen.listWidget.children().stream()
                    .filter(SearchFieldEntry.class::isInstance).map(SearchFieldEntry.class::cast).findFirst().orElseThrow();
                configScreen.listWidget.children().remove(search);
                PinnedTypeRow.install(configScreen, search);
            }
        });
        ConfigEntryBuilder entries = builder.entryBuilder();
        ConfigCategory typeRules = builder.getOrCreateCategory(Component.literal("Mute mobs"));
        builder.setFallbackCategory(typeRules);
        ConfigCategory individuals = typeRules;
        AbstractConfigListEntry<?> emptyIndividuals = entries.startTextDescription(Component.literal("No individuals or name rules selected.")).build();
        if (rules.individuals.isEmpty() && rules.names.isEmpty()) individuals.addEntry(emptyIndividuals);
        ClothConfigScreen[] screenRef = new ClothConfigScreen[1];
        Consumer<IndividualRuleEntry> removeIndividualEntry = entry -> {
            MuteMobs.save();
            ClothConfigScreen screen = screenRef[0];
            List<AbstractConfigEntry<?>> individualEntries = screen.getCategorizedEntries().get(individuals.getCategoryKey());
            individualEntries.remove(entry);
            screen.listWidget.children().remove(entry);
            if (rules.individuals.isEmpty() && rules.names.isEmpty()) {
                emptyIndividuals.setScreen(screen);
                individualEntries.add(emptyIndividuals);
                addToList(screen, emptyIndividuals);
            }
        };
        rules.individuals.forEach((id, label) -> individuals.addEntry(new IndividualRuleEntry(
            formatIndividualLabel(label) + " (" + id.toString().substring(0, 8) + ")", () -> rules.individualVolume(id),
            value -> rules.individualVolumes.put(id, value), entry -> {
                rules.individuals.remove(id);
                rules.unmutedIndividuals.remove(id);
                rules.individualVolumes.remove(id);
                removeIndividualEntry.accept(entry);
            })));
        rules.names.forEach(rule -> individuals.addEntry(nameRuleEntry(rules, rule, removeIndividualEntry)));

        TreeSet<String> types = new TreeSet<>();
        BuiltInRegistries.ENTITY_TYPE.keySet().forEach(id -> types.add(id.toString()));
        rules.names.forEach(rule -> types.add(rule.type()));
        types.addAll(rules.types);
        AbstractConfigListEntry<?> emptyTypes = entries.startTextDescription(Component.literal("No mob type rules.")).build();
        if (rules.types.isEmpty()) typeRules.addEntry(emptyTypes);
        Consumer<String> removeType = type -> {
            rules.types.remove(type);
            rules.unmutedTypes.remove(type);
            rules.typeVolumes.remove(type);
            MuteMobs.save();
            ClothConfigScreen screen = screenRef[0];
            List<AbstractConfigEntry<?>> typeEntries = screen.getCategorizedEntries().get(typeRules.getCategoryKey());
            AbstractConfigEntry<?> removed = typeEntries.stream()
                .filter(entry -> entry instanceof TypeRuleEntry row && row.type.equals(type)).findFirst().orElseThrow();
            typeEntries.remove(removed);
            screen.listWidget.children().remove(removed);
            if (rules.types.isEmpty()) {
                emptyTypes.setScreen(screen);
                typeEntries.add(emptyTypes);
                addToList(screen, emptyTypes);
            }
        };
        rules.types.forEach(type -> typeRules.addEntry(new TypeRuleEntry(rules, type, () -> removeType.accept(type))));
        addNameRef[0] = new AddNameEntry(types, type -> {
            if (rules.types.add(type)) {
                MuteMobs.save();
                ClothConfigScreen screen = screenRef[0];
                List<AbstractConfigEntry<?>> typeEntries = screen.getCategorizedEntries().get(typeRules.getCategoryKey());
                typeEntries.remove(emptyTypes);
                screen.listWidget.children().remove(emptyTypes);
                AbstractConfigListEntry<?> entry = new TypeRuleEntry(rules, type, () -> removeType.accept(type));
                entry.setScreen(screen);
                typeEntries.add(entry);
                addToList(screen, entry);
            }
        }, rule -> {
            if (!rules.names.contains(rule)) {
                rules.names.add(rule);
                MuteMobs.save();
                ClothConfigScreen screen = screenRef[0];
                List<AbstractConfigEntry<?>> individualEntries = screen.getCategorizedEntries().get(individuals.getCategoryKey());
                individualEntries.remove(emptyIndividuals);
                screen.listWidget.children().remove(emptyIndividuals);
                AbstractConfigListEntry<?> entry = nameRuleEntry(rules, rule, removeIndividualEntry);
                entry.setScreen(screen);
                individualEntries.add(entry);
                addToList(screen, entry);
            }
        });
        builder.setSavingRunnable(MuteMobs::save);
        Screen screen = builder.build();
        screenRef[0] = (ClothConfigScreen) screen;
        ((TitleToggleHost) screen).mutemobs$enableLiveSettings(MuteMobs::save);
        return screen;
    }

    private static String formatIndividualLabel(String label) {
        int typeStart = label.lastIndexOf(" [");
        if (typeStart < 0 || !label.endsWith("]")) return label;
        return Rules.displayType(label.substring(typeStart + 2, label.length() - 1)) + " \"" + label.substring(0, typeStart) + "\"";
    }

    private static AbstractConfigListEntry<?> nameRuleEntry(Rules rules, Rules.Named rule, Consumer<IndividualRuleEntry> remove) {
        return new IndividualRuleEntry(Rules.displayType(rule.type()) + " \"" + rule.name() + "\"", () -> rules.nameVolume(rule),
            value -> rules.nameVolumes.put(rule, value), entry -> {
            rules.names.remove(rule);
            rules.unmutedNames.remove(rule);
            rules.nameVolumes.remove(rule);
            remove.accept(entry);
        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addToList(ClothConfigScreen screen, AbstractConfigListEntry<?> entry) {
        UnaryOperator transformer = screen.listWidget.entriesTransformer;
        try {
            screen.listWidget.entriesTransformer = UnaryOperator.identity();
            ((List) screen.listWidget.children()).add(entry);
        } finally {
            screen.listWidget.entriesTransformer = transformer;
        }
    }
}
