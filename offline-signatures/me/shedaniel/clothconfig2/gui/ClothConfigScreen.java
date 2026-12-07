package me.shedaniel.clothconfig2.gui;
public class ClothConfigScreen extends AbstractConfigScreen {
 public ListWidget listWidget;
 public net.minecraft.network.chat.Component getSelectedCategory(){return null;}
 public java.util.Map<net.minecraft.network.chat.Component,java.util.List<me.shedaniel.clothconfig2.api.AbstractConfigEntry<?>>> getCategorizedEntries(){return null;}
 public static class ListWidget extends me.shedaniel.clothconfig2.gui.widget.DynamicEntryListWidget {
  public java.util.function.UnaryOperator<java.util.List<me.shedaniel.clothconfig2.api.AbstractConfigEntry<?>>> entriesTransformer;
  public java.util.List<me.shedaniel.clothconfig2.api.AbstractConfigEntry<?>> children(){return null;}
 }
}
