package me.shedaniel.clothconfig2.gui.widget;
public abstract class DynamicEntryListWidget<E extends DynamicEntryListWidget.Entry<E>> {
    public int top, left, width;
    public int getItemWidth() { return 0; }
    public int getRowTop(int index) { return 0; }
    public java.util.List<E> visibleChildren() { return null; }
    public void capYPosition(double position) {}
    public double getScroll() { return 0; }
    public abstract static class Entry<E extends Entry<E>> { public abstract int getItemHeight(); }
}
