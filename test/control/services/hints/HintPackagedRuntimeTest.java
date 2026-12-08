package control.services.hints;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HintPackagedRuntimeTest {
    @TempDir Path temporary;

    @Test void hintsOpenWithTheInstallersReducedModuleSet() throws Exception {
        String workflow = Files.readString(Path.of(".github/workflows/jpackage.yml"));
        var modules = Pattern.compile("--add-modules ([a-zA-Z0-9.,]+)").matcher(workflow);
        assertTrue(modules.find(), "installer module list missing");
        String classpath = Arrays.stream(System.getProperty("java.class.path").split(Pattern.quote(File.pathSeparator)))
                .map(p -> Path.of(p).toAbsolutePath().normalize().toString())
                .collect(java.util.stream.Collectors.joining(File.pathSeparator));
        String java = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").toString();
        var command = new ArrayList<String>();
        command.add(java); command.add("--limit-modules"); command.add(modules.group(1));
        command.add("--add-modules"); command.add(modules.group(1));
        for (String module : new String[]{"java.util", "java.lang", "java.lang.reflect", "java.text", "java.util.concurrent"}) {
            command.add("--add-opens"); command.add("java.base/" + module + "=ALL-UNNAMED");
        }
        command.add("-Dsun.java2d.d3d=false");
        command.add("-cp"); command.add(classpath); command.add(Probe.class.getName());
        Path output = temporary.resolve("reduced-runtime.log");
        Process child = new ProcessBuilder(command).directory(temporary.toFile()).redirectErrorStream(true)
                .redirectOutput(output.toFile()).start();
        try {
            assertTrue(child.waitFor(45, TimeUnit.SECONDS), "reduced-runtime probe timed out");
            assertEquals(0, child.exitValue(), () -> {
                try { return Files.readString(output); } catch (Exception ex) { return ex.toString(); }
            });
            assertTrue(Files.readString(output).contains("PASS: hint selection and help windows"));
        } finally { if (child.isAlive()) child.destroyForcibly(); }
    }

    /** Also usable with a report argument for an isolated, offscreen real-game reproduction. */
    public static final class Probe {
        public static void main(String[] args) throws Exception {
            if (args.length > 0) control.facade.WorldFacadeCounselor.getInstance().doStart(new File(args[0]));
            var history = HintHistory.local();
            if (history.chooseAutomatic(HintContext.empty()) == null) throw new AssertionError("No loading hint");
            if (!java.awt.GraphicsEnvironment.isHeadless()) {
                javax.swing.SwingUtilities.invokeAndWait(() -> {
                    var hints = new gui.accessories.DidYouKnowDialog((java.awt.Window) null, false, HintContexts::current, d -> { });
                    var news = new gui.accessories.DidYouKnowDialog((java.awt.Window) null, true, HintContexts::current, d -> { });
                    try {
                        if (hints.isModal() || news.isModal()) throw new AssertionError("Help became modal");
                    } finally { hints.dispose(); news.dispose(); }
                });
            }
            System.out.println("PASS: hint selection and help windows; jdk.random=" + ModuleLayer.boot().findModule("jdk.random").isPresent());
            System.exit(0);
        }
    }
}
