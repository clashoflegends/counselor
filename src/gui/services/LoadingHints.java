package gui.services;

import control.services.hints.HintContext;
import control.services.hints.HintHistory;
import java.awt.Component;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.SplashScreen;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.text.AttributedString;
import java.util.ArrayList;

/** Opening a different report must never use the old report's game-specific capabilities. */
public final class LoadingHints {
    private LoadingHints() { }
    /** Uses the launcher's existing splash only. Absence/closure never opens a replacement surface. */
    public static void showSplash() {
        try {
            var splash = SplashScreen.getSplashScreen();
            if (splash == null || !splash.isVisible()) return;
            var history = HintHistory.local();
            var general = HintContext.empty();
            var tip = history.chooseAutomatic(general);
            if (tip == null) return;
            Graphics2D graphics = splash.createGraphics();
            boolean painted;
            try { painted = paintSplashHint(graphics, splash.getSize(), HintText.text("title"), HintText.text(tip.textKey())); }
            finally { graphics.dispose(); }
            if (painted && splash.isVisible()) {
                splash.update();
                history.recordOffered(tip.id(), general);
            }
        } catch (RuntimeException ex) {
            org.apache.commons.logging.LogFactory.getLog(LoadingHints.class).debug("Startup hint unavailable", ex);
        }
    }

    /** Draw a readable footer on a sufficiently large splash; false means skip without changing it. */
    static boolean paintSplashHint(Graphics2D graphics, Dimension size, String title, String text) {
        if (size.width < 440 || size.height < 180) return false;
        var content = new AttributedString(text);
        content.addAttribute(TextAttribute.FONT, new Font(Font.DIALOG, Font.PLAIN, 16));
        var measure = new LineBreakMeasurer(content.getIterator(), graphics.getFontRenderContext());
        var lines = new ArrayList<TextLayout>();
        float width = size.width - 96;
        while (measure.getPosition() < text.length()) {
            lines.add(measure.nextLayout(width));
            if (lines.size() > 3) return false;
        }
        int height = 48 + lines.size() * 21;
        int y = size.height - height - 16;
        if (y < 16) return false;
        graphics.setColor(new Color(16, 22, 30, 235));
        graphics.fillRoundRect(24, y, size.width - 48, height, 12, 12);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font(Font.DIALOG, Font.BOLD, 16));
        graphics.drawString(title, 48, y + 24);
        float baseline = y + 48;
        for (var line : lines) { line.draw(graphics, 48, baseline); baseline += 21; }
        return true;
    }

    public static BusyGlass show(Component parent, String message) {
        try {
            HintHistory history = HintHistory.local();
            HintContext general = HintContext.empty();
            var tip = history.chooseAutomatic(general);
            if (tip != null) return BusyGlass.showWithHint(parent, message, HintText.text(tip.textKey()),
                    () -> history.recordOffered(tip.id(), general));
        } catch (RuntimeException ex) {
            org.apache.commons.logging.LogFactory.getLog(LoadingHints.class).warn("Loading hint unavailable", ex);
        }
        return BusyGlass.show(parent, message, false);
    }
}
