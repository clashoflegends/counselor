package gui.services;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Procedural Anel Um symbols, positioned in the existing 61px hex coordinate space. */
final class A1CitySymbols {

    private static final int[] CITY_WIDTH = {0, 8, 12, 16, 20, 26};
    private static final int[] ROOFS = {0, 1, 2, 2, 2, 3};
    private static final int[] BODY_HEIGHT = {0, 4, 5, 5, 6, 7};
    private static final Font COORDINATE_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 9);

    private A1CitySymbols() { }

    private static Graphics2D at(Graphics2D parent, int x, int y) {
        Graphics2D graphics = (Graphics2D) parent.create();
        graphics.translate(x, y);
        graphics.setStroke(new BasicStroke(1f));
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        return graphics;
    }

    static void fortification(Graphics2D parent, int x, int y, int level, boolean ruin) {
        Graphics2D graphics = at(parent, x, y);
        try {
            if (ruin && level > 0) {
                graphics.setColor(new Color(0x787878));
                graphics.fillOval(22, 30, 16, 16);
                graphics.setColor(Color.BLACK);
                graphics.drawOval(22, 30, 16, 16);
            }
            if (level == 0) return;
            int span = level * 5 + 3, left = 30 - span / 2;
            graphics.setColor(Color.WHITE);
            graphics.fillRect(left, 25, span, 8);
            graphics.setColor(Color.BLACK);
            graphics.drawRect(left, 25, span, 8);
            for (int slit = 0; slit < level; slit++) {
                graphics.fillRect(left + 3 + slit * 5, 25, 2, 5);
            }
        } finally {
            graphics.dispose();
        }
    }

    static void settlement(Graphics2D parent, int x, int y, int size, boolean hidden, Color fill, Color border) {
        if (size == 0) return;
        Graphics2D graphics = at(parent, x, y);
        try {
            int width = CITY_WIDTH[size], left = 30 - width / 2;
            int bodyTop = 45 - BODY_HEIGHT[size], roofTop = bodyTop - (size < 3 ? 3 : 4);
            if (hidden) {
                graphics.translate(0, roofTop + 45);
                graphics.scale(1, -1);
            }
            Path2D.Double outline = new Path2D.Double();
            outline.moveTo(left, 45);
            outline.lineTo(left, bodyTop);
            double roofWidth = (double) width / ROOFS[size];
            for (int roof = 0; roof < ROOFS[size]; roof++) {
                outline.lineTo(left + (roof + .5) * roofWidth, roofTop);
                outline.lineTo(left + (roof + 1) * roofWidth, bodyTop);
            }
            outline.lineTo(left + width, 45);
            outline.closePath();
            graphics.setColor(fill);
            graphics.fill(outline);
            graphics.setColor(border);
            graphics.draw(outline);
            graphics.drawLine(left, bodyTop, left + width, bodyTop);
            if (size == 3 || size == 4) graphics.drawLine(30, bodyTop, 30, 45);
        } finally {
            graphics.dispose();
        }
    }

    static void docks(Graphics2D parent, int x, int y, int level) {
        if (level == 0) return;
        Graphics2D graphics = at(parent, x, y + 3);
        try {
            // Small pixel-letter paths avoid platform font clipping above the coordinate label.
            graphics.setColor(Color.WHITE);
            graphics.fillRect(27, 0, 7, 6);
            graphics.setColor(Color.BLACK);
            graphics.drawLine(28, 0, 28, 5);
            if (level == 1) {
                graphics.drawLine(32, 0, 32, 5);
                graphics.drawLine(28, 2, 32, 2);
            } else {
                graphics.drawLine(28, 0, 31, 0);
                graphics.drawLine(31, 0, 31, 2);
                graphics.drawLine(28, 2, 31, 2);
            }
        } finally {
            graphics.dispose();
        }
    }

    static void capital(Graphics2D parent, int x, int y) {
        Graphics2D graphics = at(parent, x, y);
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setStroke(new BasicStroke(1.5f));
            graphics.setColor(Color.CYAN);
            graphics.draw(new Ellipse2D.Double(10.5, 17.5, 39, 39));
        } finally {
            graphics.dispose();
        }
    }

    static void coordinates(Graphics2D parent, int x, int y, String text) {
        Graphics2D graphics = at(parent, x, y);
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            Font font = COORDINATE_FONT;
            Rectangle ink = font.createGlyphVector(graphics.getFontRenderContext(), text).getVisualBounds().getBounds();
            while (ink.height > 7 && font.getSize() > 5) {
                font = font.deriveFont((float) font.getSize() - 1);
                ink = font.createGlyphVector(graphics.getFontRenderContext(), text).getVisualBounds().getBounds();
            }
            graphics.setFont(font);
            FontMetrics metrics = graphics.getFontMetrics();
            int left = 30 - metrics.stringWidth(text) / 2;
            graphics.setColor(Color.WHITE);
            graphics.fillRect(left - 1, 9, metrics.stringWidth(text) + 2, ink.height + 1);
            graphics.setColor(Color.BLACK);
            graphics.drawString(text, left, 9 - ink.y);
        } finally {
            graphics.dispose();
        }
    }

    static BufferedImage legendImage(int index) {
        BufferedImage image = new BufferedImage(61, 61, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            if (index < 6) fortification(graphics, 0, 0, index, false);
            else if (index == 6) fortification(graphics, 0, 0, 1, true);
            else if (index < 12) settlement(graphics, 0, 0, index - 6, false, Color.GRAY, Color.BLACK);
            else if (index < 15) docks(graphics, 0, 0, index - 12);
            else if (index == 15) capital(graphics, 0, 0);
            else settlement(graphics, 0, 0, index - 15, true, Color.GRAY, Color.BLACK);
        } finally {
            graphics.dispose();
        }
        // Compact only generated glyph padding: full-hex icons would overflow the existing legend.
        int left = 61, top = 61, right = -1, bottom = -1;
        for (int y = 0; y < 61; y++) {
            for (int x = 0; x < 61; x++) {
                if ((image.getRGB(x, y) >>> 24) == 0) continue;
                left = Math.min(left, x); right = Math.max(right, x);
                top = Math.min(top, y); bottom = Math.max(bottom, y);
            }
        }
        if (right < left) return new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        left = Math.max(0, left - 1); top = Math.max(0, top - 1);
        right = Math.min(60, right + 1); bottom = Math.min(60, bottom + 1);
        BufferedImage compact = new BufferedImage(right - left + 1, bottom - top + 1, BufferedImage.TYPE_INT_ARGB);
        Graphics2D cropped = compact.createGraphics();
        try {
            cropped.drawImage(image, -left, -top, null);
        } finally {
            cropped.dispose();
        }
        return compact;
    }
}
