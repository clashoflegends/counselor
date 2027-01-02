import control.services.map3d.Map3DBootstrap;
import control.services.map3d.OptionalMap3D;

/** Native-free packaged startup regression. Configuration is read only from the isolated test profile. */
public final class BundledStartupCheck {
    public static void main(String[] args)throws Exception{
        if(args.length!=1||!java.util.Set.of("default-off","unavailable").contains(args[0]))throw new IllegalArgumentException();
        var settings=persistenceCommons.SettingsManager.getInstance();settings.setConfigurationMode("Client");
        boolean requested="1".equals(settings.getConfig(OptionalMap3D.CONFIG,"0"));
        if(requested!=args[0].equals("unavailable"))throw new AssertionError("Isolated saved preference was not read");
        if(!OptionalMap3D.bundled())throw new AssertionError("Managed bundle marker not detected");
        Map3DBootstrap.prepareAtStartup();
        var owner=Map3DBootstrap.class.getDeclaredField("owner");owner.setAccessible(true);
        if(owner.get(null)!=null)throw new AssertionError("Native runtime unexpectedly initialized");
        if(requested){var feedback=Map3DBootstrap.class.getDeclaredMethod("feedbackKey");feedback.setAccessible(true);
            if(!feedback.invoke(null).equals("bundledFailed"))throw new AssertionError("Managed repair guidance missing");}
        System.out.println("Bundled startup check passed: "+args[0]+"; no native loading or preference rewrite.");
    }
}
