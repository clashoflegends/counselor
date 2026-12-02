package gui.services;

import business.converter.ConverterFactory;
import control.services.CityDevelopment;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.text.AttributedString;
import control.services.CityDevelopmentText;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import persistenceCommons.SettingsManager;

/** Geometry cached once per planning snapshot; painting never reads or changes the world. */
public final class CityDevelopmentOverlay {
    public static final Color METROPOLIS = Color.WHITE;
    public static final Color BURGH = new Color(80, 230, 110);
    public static final Color TOWN = new Color(255, 195, 65);
    public static final String SHOW_TOWNS = "cityDevelopmentShowTown";
    private record Mark(int potential, Shape outline) { }
    private record Region(int potential, Shape outline) { }
    private final List<Mark> marks = new ArrayList<>();
    private final List<Region> regions = new ArrayList<>();

    public CityDevelopmentOverlay(CityDevelopment.Coverage coverage) {
        this(coverage, showTowns());
    }

    public static boolean showTowns() {
        return "1".equals(SettingsManager.getInstance().getConfig(SHOW_TOWNS, "0"));
    }

    public static boolean visible(CityDevelopment.Entry entry, boolean includeTowns) {
        return entry.potential() > entry.size() && entry.potential() >= (includeTowns ? 3 : 4);
    }

    public CityDevelopmentOverlay(CityDevelopment.Coverage coverage, boolean includeTowns) {
        Map<Integer, List<model.Local>> empty = new LinkedHashMap<>();
        for (var entry : coverage.entries().values()) {
            if (!visible(entry, includeTowns)) continue;
            if (entry.relation() == CityDevelopment.Relation.EMPTY) {
                // A letter on every empty hex buries the map. Aggregate potential into faint
                // regions; each individual hex still has its full hover explanation.
                if (coverage.proximity()) empty.computeIfAbsent(entry.potential(), key -> new ArrayList<>()).add(entry.local());
                continue;
            }
            var point = ConverterFactory.localToPoint(entry.local());
            Shape hex = HexRangeOutline.build(List.of(entry.local()));
            int x = point.x + 30, y = point.y + 30;
            marks.add(new Mark(entry.potential(), inset(hex, x, y, .88)));
        }
        empty.forEach((potential, hexes) -> {
            // The edge walk can include holes: even-odd fill keeps cities and water unpainted.
            Path2D region = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            region.append(HexRangeOutline.build(hexes), false);
            regions.add(new Region(potential, region));
        });
    }

    private static Shape inset(Shape shape, int x, int y, double amount) {
        var transform = new AffineTransform();
        transform.translate(x, y); transform.scale(amount, amount); transform.translate(-x, -y);
        return transform.createTransformedShape(shape);
    }

    public void paint(Graphics2D g, double zoom) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        for (Region region : regions) {
            Color color = color(region.potential());
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 24));
            g.fill(region.outline());
            outline(g, region.outline(), color, (float)(1 / zoom), null);
        }
        for (Mark mark : marks) {
            if (g.getClip() != null && !g.getClipBounds().intersects(mark.outline().getBounds2D())) continue;
            outline(g, mark.outline(), color(mark.potential()), (float)(2.5 / zoom), null);
        }
    }

    private static Color color(int potential) {
        return potential == 5 ? METROPOLIS : potential == 4 ? BURGH : TOWN;
    }

    /** A shared image must carry the assumptions that are otherwise shown by the toolbar/hover. */
    public static BufferedImage withLegend(BufferedImage map, CityDevelopment.Coverage coverage) {
        List<String> paragraphs = new ArrayList<>();
        paragraphs.add(CityDevelopmentText.text("CITYDEV.TITLE") + " — "
                + CityDevelopmentText.text(coverage.preview() ? "CITYDEV.PREVIEW" : "CITYDEV.CURRENT")
                + " — " + CityDevelopmentText.profile(coverage));
        if (!coverage.proximity()) paragraphs.add(CityDevelopmentText.text("CITYDEV.NOCAP"));
        for (String key : List.of("CITYDEV.LEGEND.M", "CITYDEV.LEGEND.B", "CITYDEV.LEGEND.REL",
                "CITYDEV.LEGEND.EMPTY", "CITYDEV.CAVEAT")) paragraphs.add(CityDevelopmentText.text(key));
        paragraphs.add(CityDevelopmentText.text(showTowns() ? "CITYDEV.TOWNS.SHOWN" : "CITYDEV.TOWNS.HIDDEN"));
        if (coverage.preview()) paragraphs.add(CityDevelopmentText.text("CITYDEV.PREVIEW.ASSUMPTION"));
        for (String key : coverage.notices()) paragraphs.add(CityDevelopmentText.text(key));
        List<TextLayout> lines = new ArrayList<>();
        Graphics2D measuring = map.createGraphics();
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
        for (String paragraph : paragraphs) {
            AttributedString attributed = new AttributedString(paragraph);
            attributed.addAttribute(TextAttribute.FONT, font);
            var measurer = new LineBreakMeasurer(attributed.getIterator(), measuring.getFontRenderContext());
            while (measurer.getPosition() < paragraph.length()) lines.add(measurer.nextLayout(Math.max(30, map.getWidth() - 24)));
        }
        measuring.dispose();
        BufferedImage result = new BufferedImage(map.getWidth(), map.getHeight() + 24 + lines.size() * 19,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.drawImage(map, 0, 0, null);
        graphics.setColor(new Color(22, 28, 38));
        graphics.fillRect(0, map.getHeight(), result.getWidth(), result.getHeight() - map.getHeight());
        graphics.setColor(Color.WHITE);
        float y = map.getHeight() + 21;
        for (TextLayout line : lines) { line.draw(graphics, 12, y); y += 19; }
        graphics.dispose();
        return result;
    }

    private static void outline(Graphics2D g, Shape shape, Color color, float width, float[] dash) {
        g.setStroke(new BasicStroke(width * 1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, dash, 0));
        g.setColor(new Color(0, 0, 0, 210)); g.draw(shape);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, dash, 0));
        g.setColor(color); g.draw(shape);
    }
}
