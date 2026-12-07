package me.shedaniel.clothconfig2.gui.entries;
public class DropdownBoxEntry<T> extends me.shedaniel.clothconfig2.api.AbstractConfigListEntry<T> {
 protected net.minecraft.client.gui.components.Button resetButton;
 protected SelectionElement<T> selectionElement;
 public DropdownBoxEntry(net.minecraft.network.chat.Component name, net.minecraft.network.chat.Component reset, java.util.function.Supplier<java.util.Optional<net.minecraft.network.chat.Component[]>> tooltip, boolean restart, java.util.function.Supplier<T> defaultValue, java.util.function.Consumer<T> save, Iterable<T> selections, SelectionTopCellElement<T> top, SelectionCellCreator<T> creator) {}
 public void setSuggestionMode(boolean value) {}
 public boolean isEdited(){return false;}
 public java.util.Optional<net.minecraft.network.chat.Component> getError(){return null;}
 public static class SelectionElement<T> { public SelectionTopCellElement<T> getTopRenderer(){return null;} }
 public static class SelectionTopCellElement<T> { public net.minecraft.network.chat.Component getSearchTerm(){return null;} }
 public static class SelectionCellCreator<T> { }
}
