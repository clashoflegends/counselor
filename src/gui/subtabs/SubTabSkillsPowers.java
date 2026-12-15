package gui.subtabs;

import control.services.inspection.Inspection;
import control.services.inspection.InspectionExpansion;
import control.services.inspection.CharacterInspection;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Rectangle;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import model.Partida;
import model.Personagem;
import persistenceCommons.SettingsManager;

/** Read-only inspector built programmatically; rows follow the selected character. */
public final class SubTabSkillsPowers extends JPanel {
    private final Rows content = new Rows();
    private final JScrollPane scroll = new JScrollPane(content);
    private final InspectionExpansion expansion = new InspectionExpansion();

    public SubTabSkillsPowers() {
        super(new BorderLayout());
        scroll.setBorder(null);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);
        setMinimumSize(new Dimension(100, 50));
    }

    public void showCharacter(Personagem person, Partida game) {
        Locale locale = Locale.forLanguageTag(SettingsManager.getInstance().getConfig("language", "en"));
        showInspection(new CharacterInspection(locale).describe(person, game));
    }

    public void showInspection(Inspection inspection) {
        content.removeAll();
        if (inspection != null) {
            JLabel name = new JLabel(inspection.subject());
            name.putClientProperty("html.disable", Boolean.TRUE);
            name.setFont(name.getFont().deriveFont(Font.BOLD));
            name.setBorder(BorderFactory.createEmptyBorder(4, 2, 0, 2));
            content.add(name);
            if (!inspection.subtitle().isEmpty()) content.add(text(inspection.subtitle()));
            if (!inspection.notice().isEmpty()) content.add(text(inspection.notice()));
            for (Inspection.Entry entry : inspection.entries()) content.add(row(entry));
        }
        content.revalidate();
        content.repaint();
        scroll.getVerticalScrollBar().setValue(0);
    }

    private JPanel row(Inspection.Entry entry) {
        JPanel row = new JPanel(new BorderLayout());
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setOpaque(false);
        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
        JTextField value = new JTextField(entry.value());
        value.setEditable(false);
        value.setOpaque(false);
        value.setBorder(BorderFactory.createEmptyBorder(3, 2, 3, 4));
        value.setHorizontalAlignment(SwingConstants.RIGHT);
        value.setFont(value.getFont().deriveFont(Font.BOLD));
        value.getAccessibleContext().setAccessibleName(entry.label());
        header.add(value, BorderLayout.EAST);
        boolean expandable = !entry.children().isEmpty() || !entry.detail().isEmpty();
        if (expandable) {
            JPanel details = new JPanel();
            details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
            details.setOpaque(false);
            details.setBorder(BorderFactory.createEmptyBorder(0, 18, 6, 0));
            if (!entry.detail().isEmpty()) details.add(text(entry.detail()));
            for (Inspection.Entry child : entry.children()) details.add(row(child));
            details.setVisible(expansion.isExpanded(entry));
            JButton toggle = new JButton();
            toggle.putClientProperty("html.disable", Boolean.TRUE);
            toggle.setHorizontalAlignment(SwingConstants.LEFT);
            toggle.setContentAreaFilled(false);
            toggle.setBorder(BorderFactory.createEmptyBorder(5, 2, 5, 2));
            toggle.setName(entry.key());
            updateToggle(toggle, entry, details.isVisible());
            toggle.addActionListener(event -> {
                boolean open = !details.isVisible();
                expansion.choose(entry.key(), open);
                details.setVisible(open);
                updateToggle(toggle, entry, open);
                content.revalidate();
                content.repaint();
            });
            header.add(toggle, BorderLayout.CENTER);
            row.add(details, BorderLayout.CENTER);
        } else {
            JLabel label = new JLabel(entry.label());
            label.putClientProperty("html.disable", Boolean.TRUE);
            label.setBorder(BorderFactory.createEmptyBorder(5, 16, 5, 2));
            header.add(label, BorderLayout.CENTER);
        }
        row.add(header, BorderLayout.NORTH);
        return row;
    }

    private static void updateToggle(JButton button, Inspection.Entry entry, boolean expanded) {
        button.setText((expanded ? "▾ " : "▸ ") + entry.label());
        button.setToolTipText(entry.label());
        button.putClientProperty("inspection.expanded", expanded);
        button.getAccessibleContext().setAccessibleName(entry.label() + " " + entry.value());
    }

    private static JTextArea text(String value) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setFont(UIManager.getFont("Label.font"));
        text.setForeground(UIManager.getColor("Label.foreground"));
        text.setBorder(BorderFactory.createEmptyBorder(2, 2, 4, 2));
        text.setAlignmentX(LEFT_ALIGNMENT);
        return text;
    }

    private static final class Rows extends JPanel implements Scrollable {
        Rows() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        }
        @Override public Dimension getPreferredScrollableViewportSize() { return new Dimension(440, 280); }
        @Override public int getScrollableUnitIncrement(Rectangle bounds, int orientation, int direction) { return 18; }
        @Override public int getScrollableBlockIncrement(Rectangle bounds, int orientation, int direction) { return Math.max(18, bounds.height - 18); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
