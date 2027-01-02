import control.services.map3d.MapSceneSnapshot;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import model.World;
import persistenceCommons.XmlManager;

/** Development-only reader: existing EGF loader -> explicitly allowlisted display snapshot. */
public final class ExportMapScene {
    public static void main(String[] args) {
        if (args.length != 2 || !args[0].toLowerCase(java.util.Locale.ROOT).endsWith(".egf")
                || !args[1].toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
            System.err.println("Usage: ExportMapScene input.egf output.json"); System.exit(2);
        }
        try {
            // Compatibility-reader conversion errors may include raw XML/player details.
            org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.OFF);
            Path output = Path.of(args[1]).toAbsolutePath();
            Object loaded = XmlManager.getInstance().get(Path.of(args[0]).toFile());
            if (!(loaded instanceof World world)) throw new IllegalArgumentException("Expected a results world");
            var snapshot = MapSceneSnapshot.from(world);
            Files.createDirectories(output.getParent());
            Files.writeString(output, snapshot.toJson(), StandardCharsets.UTF_8);
            long visible = snapshot.tiles().stream().filter(MapSceneSnapshot.Tile::visible).count();
            System.out.println("Exported " + snapshot.tiles().size() + " hexes; " + visible + " currently visible.");
        } catch (Exception failure) {
            // Loader errors can contain XML/player data: do not echo their messages or object graphs.
            System.err.println("Map export failed (" + failure.getClass().getSimpleName() + ")."); System.exit(1);
        }
    }
}
