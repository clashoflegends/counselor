package map3d.desktop;

import java.nio.file.Path;
import java.util.List;
import me.friwi.jcefmaven.CefAppBuilder;

/** Build-only Windows extraction from the previously verified native distribution JAR. */
public final class NativeRuntimeSetup {
    public static void main(String[] args) throws Exception {
        if (args.length != 1 || NativePlatform.current() != NativePlatform.WINDOWS_X64) {
            throw new IllegalArgumentException("Offline extraction requires Windows x64 and one output directory");
        }
        CefAppBuilder builder = new CefAppBuilder();
        builder.setInstallDir(Path.of(args[0]).toFile());
        builder.setMirrors(List.of());
        builder.setProgressHandler((step, progress) -> { });
        builder.install();
        System.out.println("Verified offline native setup completed.");
    }
}
