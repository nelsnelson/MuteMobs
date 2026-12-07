package net.minecraft.client.gui.components;
public class Button implements net.minecraft.client.gui.components.events.GuiEventListener, net.minecraft.client.gui.narration.NarratableEntry {
 public interface OnPress { void onPress(Button button); }
 public static Builder builder(net.minecraft.network.chat.Component text, OnPress action){return null;}
 public void setX(int x) {} public void setY(int y) {} public void setMessage(net.minecraft.network.chat.Component text) {}
 public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics,int x,int y,float delta) {}
 public static class Builder { public Builder bounds(int x,int y,int width,int height){return this;} public Button build(){return null;} }
}
