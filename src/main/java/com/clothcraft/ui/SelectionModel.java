package com.clothcraft.ui;

import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * View state shared by the editor, the 3D view and the sidebar:
 * which layer is selected and which print area new prints go to.
 * It lives in the ui package because it is not part of the saved design.
 */
public class SelectionModel {

    private Sticker selected;
    private PrintArea activeArea = PrintArea.FRONT;
    private final List<Consumer<Sticker>> listeners = new ArrayList<>();
    private final List<Consumer<PrintArea>> areaListeners = new ArrayList<>();

    public Sticker getSelected() {
        return selected;
    }

    public void setSelected(Sticker sticker) {
        if (sticker == selected) {
            return;
        }
        selected = sticker;
        if (sticker != null) {
            setActiveArea(sticker.getArea());
        }
        for (Consumer<Sticker> l : new ArrayList<>(listeners)) {
            l.accept(sticker);
        }
    }

    public PrintArea getActiveArea() {
        return activeArea;
    }

    public void setActiveArea(PrintArea area) {
        if (area == null || area == activeArea) {
            return;
        }
        activeArea = area;
        for (Consumer<PrintArea> l : new ArrayList<>(areaListeners)) {
            l.accept(area);
        }
    }

    public void addListener(Consumer<Sticker> listener) {
        listeners.add(listener);
    }

    public void addAreaListener(Consumer<PrintArea> listener) {
        areaListeners.add(listener);
    }
}
