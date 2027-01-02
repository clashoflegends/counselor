package gui.services;

import gui.MainResultWindowGui;
import java.awt.Component;
import java.awt.Container;
import java.awt.datatransfer.DataFlavor;
import java.io.File;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

public class EgfDropHandler extends TransferHandler {

    /** Registers this handler on every JComponent in the tree so drops work regardless of which child is under the cursor. */
    public static void install(Container root, MainResultWindowGui gui) {
        EgfDropHandler handler = new EgfDropHandler(gui);
        installOn(root, handler);
    }

    private static void installOn(Component c, EgfDropHandler handler) {
        if (c instanceof JComponent) {
            ((JComponent) c).setTransferHandler(handler);
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                installOn(child, handler);
            }
        }
    }

    private final MainResultWindowGui gui;

    public EgfDropHandler(MainResultWindowGui gui) {
        this.gui = gui;
    }

    @Override
    public boolean canImport(TransferSupport support) {
        return support.isDrop() && support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
    }

    @Override
    @SuppressWarnings("unchecked")
    public boolean importData(TransferSupport support) {
        if (!canImport(support)) {
            return false;
        }
        try {
            List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
            return importFiles(files);
        } catch (Exception ex) {
            // drop silently failed
        }
        return false;
    }

    /** Shared entry for Swing transfers and the embedded browser's native file drop. */
    public boolean importFiles(List<File> files) {
        return importFiles(files, () -> true);
    }

    /** Recheck a native renderer's activation after the queued Swing handoff. */
    public boolean importFiles(List<File> files, java.util.function.BooleanSupplier stillValid) {
        try {
            for (File f : files) {
                String name = f.getName();
                if (name.endsWith(".egf")) {
                    final File target;
                    if (name.endsWith(".rc.egf")) {
                        java.util.regex.Matcher m = java.util.regex.Pattern
                                .compile("^orders_(\\d+)_(\\d+)\\.(.+)\\.rc\\.egf$")
                                .matcher(name);
                        if (m.matches()) {
                            int turn = Integer.parseInt(m.group(2)) - 1;
                            target = new File(f.getParent(), "game_" + m.group(1) + "_" + turn + "." + m.group(3) + ".rr.egf");
                        } else {
                            target = new File(f.getParent(), name.substring(0, name.length() - 7) + ".rr.egf");
                        }
                    } else {
                        target = f;
                    }
                    SwingUtilities.invokeLater(() -> {
                        if (stillValid.getAsBoolean()) gui.openEgfFile(target);
                    });
                    return true;
                }
            }
        } catch (Exception ex) {
            // drop silently failed
        }
        return false;
    }
}
