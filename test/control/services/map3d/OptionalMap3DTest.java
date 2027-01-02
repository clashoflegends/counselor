package control.services.map3d;

import java.util.Locale;
import java.util.ResourceBundle;
import javax.swing.JComboBox;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OptionalMap3DTest {
    @Test void coalescedOffOnReplacesRevokedActivation() throws Exception {
        OptionalMap3D.setEnabled(false);await(false);
        var factory=OptionalMap3D.class.getDeclaredField("embeddedFactory");factory.setAccessible(true);var previous=factory.get(null);
        var ioField=OptionalMap3D.class.getDeclaredField("IO");ioField.setAccessible(true);
        var io=(java.util.concurrent.ExecutorService)ioField.get(null);
        var entered=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
        var opens=new java.util.concurrent.atomic.AtomicInteger();var revokes=new java.util.concurrent.atomic.AtomicInteger();
        factory.set(null,(java.util.concurrent.Callable<AutoCloseable>)()->{opens.incrementAndGet();return new OptionalMap3D.Activation(){
            public void revoke(){revokes.incrementAndGet();}public void close(){}
        };});
        try {
            OptionalMap3D.setEnabled(true);await(true);
            io.execute(()->{entered.countDown();try{release.await();}catch(InterruptedException ex){Thread.currentThread().interrupt();}});
            assertTrue(entered.await(3,java.util.concurrent.TimeUnit.SECONDS));
            OptionalMap3D.setEnabled(false);assertEquals(1,revokes.get(),"Revoke input before the IO queue runs");
            OptionalMap3D.setEnabled(true);release.countDown();
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
            while(opens.get()<2&&System.nanoTime()<deadline)Thread.sleep(10);
            assertEquals(2,opens.get(),"Coalesced true must resume through a fresh activation");await(true);
        } finally {release.countDown();OptionalMap3D.setEnabled(false);await(false);factory.set(null,previous);}
    }
    @Test void failedEmbeddedFactoryCannotFallBackToAnotherRuntime() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(OptionalMap3D.supported());
        OptionalMap3D.setEnabled(false);await(false);
        var field=OptionalMap3D.class.getDeclaredField("embeddedFactory");field.setAccessible(true);
        var previous=field.get(null);var calls=new java.util.concurrent.atomic.AtomicInteger();
        try {
            OptionalMap3D.installEmbeddedFactory(()->{calls.incrementAndGet();throw new IllegalStateException("Expected factory failure");});
            assertThrows(IllegalStateException.class,()->OptionalMap3D.installEmbeddedFactory(()->()->{}));
            OptionalMap3D.setEnabled(true);
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
            while(calls.get()==0&&System.nanoTime()<deadline)Thread.sleep(10);
            assertEquals(1,calls.get());assertFalse(OptionalMap3D.running(),"Embedded failure must not open the native companion");
        }finally{OptionalMap3D.setEnabled(false);await(false);field.set(null,previous);}
    }
    @Test void cancelUsesTheLatestOtherSettingsWindowsViewAsItsBaseline() throws Exception {
        OptionalMap3D.setEnabled(false);await(false);
        var factory=OptionalMap3D.class.getDeclaredField("embeddedFactory");factory.setAccessible(true);var previous=factory.get(null);
        factory.set(null,(java.util.concurrent.Callable<AutoCloseable>)()->()->{});
        try {
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            var settings=persistenceCommons.SettingsManager.getInstance();
            var facade=control.facade.WorldFacadeCounselor.getInstance();var map=facade.getMapaControler();
            String config=settings.getConfig(OptionalMap3D.CONFIG),tiles=settings.getConfig("MapTiles");
            java.lang.reflect.Field dispatchField;
            var priorDispatch=control.support.DispatchManager.getInstance();
            try {
                // Other tests retain headless map controllers without attached panels. Isolate
                // this pair of real Settings forms from those unrelated redraw receivers.
                dispatchField=control.support.DispatchManager.class.getDeclaredField("instance");dispatchField.setAccessible(true);dispatchField.set(null,null);
            } catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
            facade.setMapaControler(null);
            try {
                for(boolean external:new boolean[]{true,false}) {
                    OptionalMap3D.setEnabled(false);settings.setConfig(OptionalMap3D.CONFIG,external?"0":"1");settings.setConfig("MapTiles","A1");
                    var older=new gui.accessories.MainSettingsGui(null);var newer=new gui.accessories.MainSettingsGui(null);
                    var combo=gui.accessories.MainSettingsGui.class.getDeclaredField("mapTilesComboBox");combo.setAccessible(true);
                    var oldSelect=(JComboBox<?>)combo.get(older);var newSelect=(JComboBox<?>)combo.get(newer);
                    assertEquals(7,oldSelect.getItemCount());assertEquals(OptionalMap3D.STYLE,oldSelect.getItemAt(6));
                    newSelect.setSelectedItem(external?OptionalMap3D.STYLE:"2a");
                    oldSelect.setSelectedItem(external?"2b":OptionalMap3D.STYLE);
                    older.cancelEdits();
                    assertEquals(external?"1":"0",settings.getConfig(OptionalMap3D.CONFIG));
                    var requested=OptionalMap3D.class.getDeclaredField("requested");requested.setAccessible(true);
                    assertEquals(external,requested.getBoolean(null),"Cancel must request the accepted newer view; shutdown is asynchronous");
                    assertEquals(external?"A1":"2a",settings.getConfig("MapTiles"),"3D preserves the selected 2D fallback");
                }
            } catch(Exception failure){throw new AssertionError(failure);}
            finally {
                facade.setMapaControler(map);OptionalMap3D.setEnabled(false);
                if(config==null)settings.removeConfig(OptionalMap3D.CONFIG);else settings.setConfig(OptionalMap3D.CONFIG,config);
                if(tiles==null)settings.removeConfig("MapTiles");else settings.setConfig("MapTiles",tiles);
                try{dispatchField.set(null,priorDispatch);}catch(IllegalAccessException failure){throw new AssertionError(failure);}
            }
        });
        } finally {OptionalMap3D.setEnabled(false);await(false);factory.set(null,previous);}
    }
    @Test void enableDisableAndRapidChangesReleaseTheOptionalLoader() throws Exception {
        var field=OptionalMap3D.class.getDeclaredField("embeddedFactory");field.setAccessible(true);var previous=field.get(null);
        OptionalMap3D.setEnabled(false);await(false);
        field.set(null,(java.util.concurrent.Callable<AutoCloseable>)()->()->{});
        try {
            OptionalMap3D.setEnabled(true);await(true);
            OptionalMap3D.setEnabled(false);await(false);
            for(int i=0;i<20;i++)OptionalMap3D.setEnabled(i%2==0);
            OptionalMap3D.setEnabled(false);await(false);
            OptionalMap3D.setEnabled(true);await(true);
        } finally { OptionalMap3D.setEnabled(false);await(false);field.set(null,previous); }
    }
    private static void await(boolean expected)throws Exception{
        long end=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
        while(OptionalMap3D.running()!=expected&&System.nanoTime()<end)Thread.sleep(20);
        assertEquals(expected,OptionalMap3D.running());
    }
    @Test void defaultOffDoesNotOpenAnExtensionAndBindsOnlyTheProvidedControl() {
        var settings=persistenceCommons.SettingsManager.getInstance();String before=settings.getConfig(OptionalMap3D.CONFIG);
        try {
            settings.setConfig(OptionalMap3D.CONFIG,"0");OptionalMap3D.startConfigured();
            JComboBox<String> selector=new JComboBox<>(new String[]{"2a","3d",OptionalMap3D.STYLE});OptionalMap3D.bind(selector);
            assertEquals("2a",selector.getSelectedItem());assertNotNull(selector.getToolTipText());
            assertFalse(OptionalMap3D.isStyle("3d"));assertTrue(OptionalMap3D.isStyle(OptionalMap3D.STYLE));
            assertEquals(3,selector.getItemCount(),"the designer's model is not changed at runtime");
        } finally { if(before==null)settings.removeConfig(OptionalMap3D.CONFIG);else settings.setConfig(OptionalMap3D.CONFIG,before); }
    }
    @Test void localizedControlsHaveTheSameKeysAndNoReplacementCharacters() {
        var english=ResourceBundle.getBundle("control.services.map3d.optional",Locale.ENGLISH);
        for(String language:new String[]{"pt","es","it","ca"}) {
            var bundle=ResourceBundle.getBundle("control.services.map3d.optional",Locale.forLanguageTag(language));
            assertEquals(english.keySet(),bundle.keySet());
            for(String key:bundle.keySet())assertFalse(bundle.getString(key).contains("\ufffd"));
        }
    }
}
