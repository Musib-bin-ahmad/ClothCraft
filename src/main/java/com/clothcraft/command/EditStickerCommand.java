package com.clothcraft.command;

import com.clothcraft.model.DesignModel;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.model.TextSticker;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * Changes how one print looks or where it sits (rotate, mirror, centre, fit, text outline,
 * arch ...). The state of the print is remembered before the change, so undo puts back
 * exactly what was there.
 */
public class EditStickerCommand implements Command {

    /** Everything an edit may change. */
    private record State(PrintArea area, double x, double y, double scale, double rotation, boolean flipH, boolean flipV,
                         Integer tint, Integer outline, boolean arched, int opacity, boolean wrap, TextState text,
                         double stretch) {

        static State of(Sticker s) {
            TextSticker t = s instanceof TextSticker ts ? ts : null;
            return new State(s.getArea(), s.getX(), s.getY(), s.getScale(), s.getRotation(), s.isFlippedH(), s.isFlippedV(),
                    s.getTintRgb(), t == null ? null : t.getOutlineRgb(), t != null && t.isArched(),
                    s.getOpacity(), s.isWrapAllowed(), t == null ? null : TextState.of(t), s.getStretch());
        }

        void applyTo(Sticker s) {
            s.moveTo(area, x, y);
            s.setOpacity(opacity);
            s.setStretch(stretch);
            s.setWrapAllowed(wrap);
            s.setScale(scale);
            s.setRotation(rotation);
            s.setFlippedH(flipH);
            s.setFlippedV(flipV);
            s.setTintRgb(tint);
            if (s instanceof TextSticker t) {
                t.setOutlineRgb(outline);
                t.setArched(arched);
                if (text != null) {
                    text.applyTo(t);
                }
            }
        }
    }

    /** The words and the typography of a text layer. */
    private record TextState(String text, String font, boolean bold, boolean italic, boolean upper,
                             int align, double spacing, java.util.List<com.clothcraft.model.TextRun> runs) {

        static TextState of(TextSticker t) {
            return new TextState(t.getText(), t.getFontName(), t.isBold(), t.isItalic(), t.isUpperCase(),
                    t.getAlign(), t.getLineSpacing(), new java.util.ArrayList<>(t.getRuns()));
        }

        void applyTo(TextSticker t) {
            t.setText(text);
            t.setRuns(runs);
            t.setStyle(font, bold, italic, upper);
            t.setAlign(align);
            t.setLineSpacing(spacing);
        }
    }

    private final DesignModel model;
    private final Sticker sticker;
    private final Consumer<Sticker> change;
    private final String name;
    private State before;
    private State after;

    public EditStickerCommand(DesignModel model, Sticker sticker, String name, Consumer<Sticker> change) {
        this.model = Objects.requireNonNull(model, "model");
        this.sticker = Objects.requireNonNull(sticker, "sticker");
        this.change = Objects.requireNonNull(change, "change");
        this.name = name == null ? "Edit print" : name;
    }

    @Override
    public void execute() {
        if (after == null) {
            before = State.of(sticker);
            change.accept(sticker);
            after = State.of(sticker);
        } else {
            after.applyTo(sticker); // redo
        }
        model.fireDesignChanged();
    }

    @Override
    public void undo() {
        before.applyTo(sticker);
        model.fireDesignChanged();
    }

    @Override
    public String getName() {
        return name;
    }

    // ------------------------------------------------------------------ ready-made edits

    /** Changes the words and typography of a text layer (one undo step). */
    public static EditStickerCommand editText(DesignModel model, TextSticker t, String text, String font, boolean bold,
                                              boolean italic, boolean upper, int align, double spacing) {
        return editText(model, t, text, font, bold, italic, upper, align, spacing, t.getRuns());
    }

    /** Like above, with styled parts (words in another size / colour). */
    public static EditStickerCommand editText(DesignModel model, TextSticker t, String text, String font, boolean bold,
                                              boolean italic, boolean upper, int align, double spacing,
                                              java.util.List<com.clothcraft.model.TextRun> runs) {
        java.util.List<com.clothcraft.model.TextRun> copy = new java.util.ArrayList<>(runs);
        return new EditStickerCommand(model, t, "Edit text", p -> {
            TextSticker x = (TextSticker) p;
            x.setText(text);
            x.setRuns(copy);
            x.setStyle(font, bold, italic, upper);
            x.setAlign(align);
            x.setLineSpacing(spacing);
        });
    }

    /** Stretches a print: a new width (scale) and / or height stretch, one undo step. */
    public static EditStickerCommand stretch(DesignModel model, Sticker s, double scale, double stretch) {
        return new EditStickerCommand(model, s, "Stretch", p -> {
            p.setScale(scale);
            p.setStretch(stretch);
        });
    }

    public static EditStickerCommand rotate(DesignModel model, Sticker s, double degrees) {
        return new EditStickerCommand(model, s, "Rotate", p -> p.setRotation(p.getRotation() + degrees));
    }

    public static EditStickerCommand setRotation(DesignModel model, Sticker s, double degrees) {
        return new EditStickerCommand(model, s, "Rotate", p -> p.setRotation(degrees));
    }

    public static EditStickerCommand flipHorizontal(DesignModel model, Sticker s) {
        return new EditStickerCommand(model, s, "Mirror", p -> p.setFlippedH(!p.isFlippedH()));
    }

    public static EditStickerCommand flipVertical(DesignModel model, Sticker s) {
        return new EditStickerCommand(model, s, "Flip", p -> p.setFlippedV(!p.isFlippedV()));
    }

    /**
     * Quick placement (Chest, Left chest, Back, sleeves, Label): moves the print to that
     * piece, position and size in one undo step.
     */
    public static EditStickerCommand place(DesignModel model, Sticker s, String name, PrintArea area,
                                           double x, double y, double scale) {
        return new EditStickerCommand(model, s, "Place: " + name, p -> {
            p.moveTo(area, x, y);
            p.setScale(scale);
        });
    }

    /** Centres the print left-right in its print area. */
    public static EditStickerCommand centreHorizontally(DesignModel model, Sticker s) {
        return new EditStickerCommand(model, s, "Centre", p -> p.setPosition(p.getArea().defaultX(), p.getY()));
    }

    /** Moves the print to the usual height of its area (chest / back / sleeve). */
    public static EditStickerCommand centreVertically(DesignModel model, Sticker s) {
        return new EditStickerCommand(model, s, "Centre", p -> p.setPosition(p.getX(), p.getArea().defaultY()));
    }

    /**
     * Makes the print as big as the print area allows (like "fill" in print-on-demand
     * editors) and centres it.
     *
     * @param printWidthAtScale1  width of the drawn print at scale 1 (shirt units)
     * @param printHeightAtScale1 height of the drawn print at scale 1 (shirt units)
     */
    public static EditStickerCommand fit(DesignModel model, Sticker s, double printWidthAtScale1, double printHeightAtScale1) {
        return new EditStickerCommand(model, s, "Fit to print area", p -> {
            var a = p.getArea();
            double availW = a.fitWidth() + 2 * 6;
            double availH = (a.getMaxY() - a.getMinY()) + 2 * 6;
            double scale = Math.min(availW / Math.max(1e-6, printWidthAtScale1), availH / Math.max(1e-6, printHeightAtScale1));
            p.setScale(scale * 0.96);
            p.setPosition(a.defaultX(), (a.getMinY() + a.getMaxY()) / 2);
        });
    }
}
