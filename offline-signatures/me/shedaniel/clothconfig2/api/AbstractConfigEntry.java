package me.shedaniel.clothconfig2.api;
public class AbstractConfigEntry<T> implements net.minecraft.client.gui.components.events.GuiEventListener {
 public void setScreen(me.shedaniel.clothconfig2.gui.AbstractConfigScreen screen) {}
 public void setParent(me.shedaniel.clothconfig2.gui.widget.DynamicEntryListWidget parent) {}
 public void setBounds(me.shedaniel.math.Rectangle bounds) {}
 public void updateSelected(boolean selected) {}
 public boolean isMouseOver(double x,double y){return false;}
 public void lateRender(net.minecraft.client.gui.GuiGraphicsExtractor graphics,int x,int y,float delta) {}
 public net.minecraft.network.chat.Component getDisplayedFieldName(){return null;}
 public T getValue(){return null;}
 public java.util.Optional<T> getDefaultValue(){return null;}
 public java.util.List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children(){return null;}
 public java.util.List<? extends net.minecraft.client.gui.narration.NarratableEntry> narratables(){return null;}
 public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor g,int index,int y,int x,int width,int height,int mouseX,int mouseY,boolean hovered,float delta) {}
}
