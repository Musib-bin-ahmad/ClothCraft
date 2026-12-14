package com.clothcraft.model;

import java.io.Serial;

/**
 * A text layer, e.g. a brand name or a slogan. It behaves exactly like an image
 * sticker (position, scale, ink color, undo), only the GUI draws text instead of
 * loading a picture. This is a small example of inheritance and polymorphism:
 * every place that works with a {@link Sticker} also works with a TextSticker.
 */
public class TextSticker extends Sticker {

    @Serial
    private static final long serialVersionUID = 1L;

    /** At most this many characters (all lines together) and lines. */
    public static final int MAX_LENGTH = 120;
    public static final int MAX_LINES = 6;

    /** Alignment of the lines. */
    public static final int ALIGN_LEFT = 0, ALIGN_CENTER = 1, ALIGN_RIGHT = 2;
    public static final String PATH_PREFIX = "text:";

    private String text;

    public TextSticker(String text, PrintArea area, double x, double y, double scale, int inkRgb) {
        super(PATH_PREFIX + requireText(text), area, x, y, scale);
        this.text = clean(text);
        setTintRgb(inkRgb);
    }

    /** A text layer on the front. */
    public TextSticker(String text, double x, double y, double scale, int inkRgb) {
        this(text, PrintArea.FRONT, x, y, scale, inkRgb);
    }

    /** A text layer at the default place of the area. */
    public TextSticker(String text, PrintArea area, int inkRgb) {
        this(text, area, area.defaultX(), area.defaultY(), area.isSleeve() ? 0.9 : 1.6, inkRgb);
    }

    /** A text layer in the middle of the chest. */
    public TextSticker(String text, int inkRgb) {
        this(text, PrintArea.FRONT, inkRgb);
    }

    private static String requireText(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("The text must not be empty");
        }
        String t = clean(text);
        if (t.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("The text can be at most " + MAX_LENGTH + " characters long");
        }
        if (t.split("\n", -1).length > MAX_LINES) {
            throw new IllegalArgumentException("The text can have at most " + MAX_LINES + " lines");
        }
        return t;
    }

    /** Unix line breaks, no empty lines at the start or end (spaces inside a line are kept). */
    private static String clean(String text) {
        String t = text.replace("\r\n", "\n").replace('\r', '\n');
        t = t.replaceAll("^[\\s&&[^ ]]+|[\\s&&[^ ]]+$", "");
        return t.strip();
    }

    /** Changes the text (line breaks with \n are allowed); styled parts are kept where they still fit. */
    public void setText(String text) {
        this.text = requireText(text);
        setRuns(getRuns());
    }

    /** The styled parts (bigger / coloured / bold words), in order; empty if all text looks the same. */
    public java.util.List<TextRun> getRuns() {
        return runs == null ? java.util.List.of() : java.util.Collections.unmodifiableList(runs);
    }

    /** Sets the styled parts; parts outside the text are cut, plain parts are left out. */
    public void setRuns(java.util.List<TextRun> list) {
        java.util.ArrayList<TextRun> clean = new java.util.ArrayList<>();
        if (list != null) {
            for (TextRun r : list) {
                int end = Math.min(r.end(), text.length());
                if (r.start() < end && !r.isPlain()) {
                    clean.add(new TextRun(r.start(), end, r.size(), r.rgb(), r.bold()));
                }
            }
        }
        clean.sort(java.util.Comparator.comparingInt(TextRun::start));
        this.runs = clean.isEmpty() ? null : clean;
    }

    /** The lines of the text. */
    public String[] getLines() {
        return text.split("\n", -1);
    }

    public String getText() {
        return text;
    }

    // ---- text style (font, bold, italic, capitals) ----
    // Boolean objects instead of boolean: designs saved before this change have no value
    // here (null), and null simply means "use the default".
    private String fontName;     // null = the default bold block font
    private Boolean bold;        // null = true
    private Boolean italic;      // null = false
    private Boolean upperCase;   // null = true
    private Integer outlineRgb;  // null = no outline
    private Boolean arched;      // null = straight text
    private Integer align;       // null = centred
    private java.util.ArrayList<TextRun> runs; // null = all words look the same
    private Double lineSpacing;  // null = 1.0

    public String getFontName() {
        return fontName;
    }

    public boolean isBold() {
        return bold == null || bold;
    }

    public boolean isItalic() {
        return italic != null && italic;
    }

    public boolean isUpperCase() {
        return upperCase == null || upperCase;
    }

    /** Changes how the text looks. fontName null means the default font. */
    public void setStyle(String fontName, boolean bold, boolean italic, boolean upperCase) {
        this.fontName = fontName;
        this.bold = bold;
        this.italic = italic;
        this.upperCase = upperCase;
    }

    /** Colour of the outline around the letters (like on sports jerseys), or null for none. */
    public Integer getOutlineRgb() {
        return outlineRgb;
    }

    public void setOutlineRgb(Integer rgb) {
        this.outlineRgb = rgb == null ? null : rgb & 0xFFFFFF;
    }

    /** True if the text is bent into an arch (college / team style). */
    public boolean isArched() {
        return arched != null && arched;
    }

    public void setArched(boolean arched) {
        this.arched = arched ? Boolean.TRUE : null;
    }

    /** {@link #ALIGN_LEFT}, {@link #ALIGN_CENTER} or {@link #ALIGN_RIGHT}. */
    public int getAlign() {
        return align == null ? ALIGN_CENTER : align;
    }

    public void setAlign(int a) {
        this.align = a == ALIGN_CENTER || a < 0 || a > 2 ? null : a;
    }

    /** Space between lines (1 = normal). */
    public double getLineSpacing() {
        return lineSpacing == null ? 1.0 : lineSpacing;
    }

    public void setLineSpacing(double spacing) {
        double v = Math.max(0.6, Math.min(2.5, spacing));
        this.lineSpacing = Math.abs(v - 1.0) < 1e-9 ? null : v;
    }

    @Override
    public String getDisplayName() {
        String first = getLines()[0];
        return "“" + first + (getLines().length > 1 ? " …" : "") + "”";
    }

    @Override
    public Sticker placedAt(PrintArea area, double x, double y, double scale) {
        TextSticker c = new TextSticker(text, area, x, y, scale, getTintRgb() == null ? 0xFFFFFF : getTintRgb());
        c.setStyle(fontName, isBold(), isItalic(), isUpperCase());
        copyLookTo(c);
        c.setOutlineRgb(outlineRgb);
        c.setArched(isArched());
        c.setAlign(getAlign());
        c.setLineSpacing(getLineSpacing());
        c.setRuns(getRuns());
        return c;
    }

    @Override
    public Sticker copy() {
        int ink = getTintRgb() == null ? 0 : getTintRgb();
        TextSticker copy = new TextSticker(text, getArea(), getX(), getY(), getScale(), ink);
        copy.setStyle(fontName, isBold(), isItalic(), isUpperCase());
        copyLookTo(copy);
        copy.setOutlineRgb(outlineRgb);
        copy.setArched(isArched());
        copy.setAlign(getAlign());
        copy.setLineSpacing(getLineSpacing());
        copy.setRuns(getRuns());
        return copy;
    }

    @Override
    public String toString() {
        return String.format("TextSticker[%s at (%.0f, %.0f) x%.2f]", text.replace("\n", " / "), getX(), getY(), getScale());
    }
}
