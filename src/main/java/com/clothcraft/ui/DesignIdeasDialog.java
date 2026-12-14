package com.clothcraft.ui;

import com.clothcraft.command.ApplyDesignCommand;
import com.clothcraft.model.PrintArea;
import com.clothcraft.model.Sticker;
import com.clothcraft.service.DesignIdeas;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Shows automatic design ideas for one print as 3D previews. Clicking an idea applies it
 * (one undo step brings the previous design back).
 */
public class DesignIdeasDialog extends JDialog {

    private final DesignController controller;
    private final SelectionModel selection;

    public DesignIdeasDialog(Window owner, DesignController controller, SelectionModel selection, Sticker print) {
        super(owner, "Design ideas", ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.selection = selection;
        List<DesignIdeas.Idea> ideas = new DesignIdeas().generate(controller.getModel().getShirt(), print);

        JPanel grid = new JPanel(new GridLayout(0, 3, 14, 14));
        grid.setBackground(Theme.LIGHT_BG);
        grid.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        IdeaCard[] cards = new IdeaCard[ideas.size()];
        for (int i = 0; i < ideas.size(); i++) {
            cards[i] = new IdeaCard(ideas.get(i));
            grid.add(cards[i]);
        }

        JLabel title = new JLabel("Design ideas for “" + niceName(print) + "”", Icons.sparkle(20, Theme.ACCENT_TEXT), JLabel.LEADING);
        title.setFont(Theme.SECTION.deriveFont(17f));
        title.setForeground(Theme.TEXT);
        JLabel sub = Theme.muted("Click an idea to use it. Ctrl+Z brings your design back.");
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setBackground(Theme.LIGHT_BG);
        header.setBorder(BorderFactory.createEmptyBorder(16, 18, 0, 18));
        header.add(title, BorderLayout.NORTH);
        header.add(sub, BorderLayout.SOUTH);

        FlatButton close = new FlatButton("Close", FlatButton.Style.GHOST);
        close.addActionListener(e -> dispose());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        south.setBackground(Theme.LIGHT_BG);
        south.add(close);

        JScrollPane scroll = new JScrollPane(grid);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Theme.LIGHT_BG);
        content.add(header, BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        setContentPane(content);
        setSize(900, 720);
        setLocationRelativeTo(owner);

        // render the 3D previews in the background, one after another
        new SwingWorker<Void, Object[]>() {
            @Override
            protected Void doInBackground() {
                ShirtRenderer3D renderer = new ShirtRenderer3D();
                for (int i = 0; i < ideas.size(); i++) {
                    DesignIdeas.Idea idea = ideas.get(i);
                    renderer.update(idea.design(), null);
                    double yaw = switch (idea.showSide()) {
                        case BACK -> 200;
                        case LEFT_SLEEVE -> -55;
                        case RIGHT_SLEEVE -> 55;
                        default -> -18;
                    };
                    BufferedImage img = renderer.render(460, 520, yaw, 5, 1.0).image;
                    publish(new Object[]{i, img.getScaledInstance(230, 260, Image.SCALE_SMOOTH)});
                }
                return null;
            }

            @Override
            protected void process(List<Object[]> chunks) {
                for (Object[] c : chunks) {
                    cards[(Integer) c[0]].setPicture((Image) c[1]);
                }
            }
        }.execute();
    }

    private void apply(DesignIdeas.Idea idea) {
        selection.setSelected(null);
        if (controller.execute(new ApplyDesignCommand(controller.getModel(), idea.design().copy()))) {
            if (idea.showSide() != PrintArea.FRONT) {
                selection.setActiveArea(idea.showSide());
            }
            Toast.show(getOwner(), "“" + idea.name() + "” applied  ·  Ctrl+Z to undo");
            dispose();
        }
    }

    /** One idea: preview, name and description; glows on hover. */
    private class IdeaCard extends JPanel {
        private final JLabel picture = new JLabel("Rendering…", SwingConstants.CENTER);
        private boolean hover;

        IdeaCard(DesignIdeas.Idea idea) {
            super(new BorderLayout(0, 6));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 8, 10, 8));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            picture.setForeground(Theme.MUTED);
            picture.setPreferredSize(new Dimension(230, 260));
            JLabel name = new JLabel(idea.name());
            name.setFont(Theme.BOLD);
            name.setForeground(Theme.TEXT);
            JLabel desc = Theme.muted("<html>" + idea.description() + "</html>");
            JPanel text = new JPanel(new BorderLayout(0, 2));
            text.setOpaque(false);
            text.add(name, BorderLayout.NORTH);
            text.add(desc, BorderLayout.CENTER);
            add(picture, BorderLayout.CENTER);
            add(text, BorderLayout.SOUTH);
            MouseAdapter m = new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    apply(idea);
                }
            };
            addMouseListener(m);
            picture.addMouseListener(m);
        }

        void setPicture(Image img) {
            picture.setText(null);
            picture.setIcon(new ImageIcon(img));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D r = new RoundRectangle2D.Double(1, 1, getWidth() - 2, getHeight() - 2, 16, 16);
            g.setColor(hover ? Theme.CARD_HOVER : Theme.CARD);
            g.fill(r);
            if (hover) {
                g.setPaint(Theme.accentPaint(0, getWidth()));
                g.setStroke(new BasicStroke(2f));
            } else {
                g.setColor(Theme.BORDER);
            }
            g.draw(r);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** A short, readable name: "ai-retro-sunset-cutout-1795…" becomes "retro sunset". */
    static String niceName(com.clothcraft.model.Sticker print) {
        String n = print.getDisplayName()
                .replaceAll("^ai-", "")
                .replaceAll("-(cutout|pasted|ink)(-\\d+)?", "")
                .replaceAll("-\\d{6,}$", "")
                .replace('-', ' ').replace('_', ' ').trim();
        if (n.isEmpty()) {
            n = "your print";
        }
        return n.length() > 28 ? n.substring(0, 27).trim() + "…" : n;
    }
}
