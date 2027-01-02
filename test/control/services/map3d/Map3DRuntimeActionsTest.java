package control.services.map3d;

import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class Map3DRuntimeActionsTest {
    @TempDir Path temp;
    @Test void savedMatisseFormWiresInstallerAndStatusTextFitsItsColumn()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            var settings=persistenceCommons.SettingsManager.getInstance();String language=settings.getConfig("language","en");
            try{
                var form=new gui.accessories.MainSettingsGui(null);
                var buttonField=form.getClass().getDeclaredField("map3DRuntimeButton");buttonField.setAccessible(true);var button=(JButton)buttonField.get(form);
                var statusField=form.getClass().getDeclaredField("map3DRuntimeStatusLabel");statusField.setAccessible(true);var status=(JLabel)statusField.get(form);
                var panelField=form.getClass().getDeclaredField("mapPanel");panelField.setAccessible(true);var panel=(JPanel)panelField.get(form);
                assertEquals(OptionalMap3D.text("installButton"),button.getText());assertEquals(1,button.getActionListeners().length);assertTrue(status.getText().isBlank());
                panel.setSize(750,500);
                for(String locale:new String[]{"en","pt","es","it","ca"}){
                    settings.setConfig("language",locale);
                    for(String key:new String[]{"installBusy","installChecking","installVerifying","installActivating","installDone","installFailed"}){
                        status.setText(OptionalMap3D.text(key));((GroupLayout)panel.getLayout()).invalidateLayout(panel);panel.doLayout();
                        assertTrue(status.getFontMetrics(status.getFont()).stringWidth(status.getText())<=status.getWidth(),locale+" "+key+" clipped");
                    }
                }
            }catch(Exception error){throw new AssertionError(error);}
            finally{settings.setConfig("language",language);}
        });
    }
    @Test void bindsOnlyProvidedControlsAndFormatsProgressWithoutAddingUi()throws Exception{
        SwingUtilities.invokeAndWait(()->{
            JPanel panel=new JPanel();JButton button=new JButton();JLabel status=new JLabel();panel.add(button);panel.add(status);
            Map3DRuntimeActions.bind(panel,button,status);
            assertEquals(2,panel.getComponentCount());assertEquals(OptionalMap3D.text("installButton"),button.getText());
            assertFalse(Map3DRuntimeActions.progressText(new Map3DRuntimeInstaller.Progress(Map3DRuntimeInstaller.Phase.EXTRACTING,1,2)).contains("{0}"));
            assertEquals(OptionalMap3D.text("installDone"),Map3DRuntimeActions.progressText(new Map3DRuntimeInstaller.Progress(Map3DRuntimeInstaller.Phase.DONE,2,2)));
            assertEquals("map3d",OptionalMap3D.installDirectory().getFileName().toString());assertTrue(OptionalMap3D.installDirectory().isAbsolute());
        });
    }
    @Test void invalidPackageCompletesOffEdtAndReportsLocalizedFailureOnEdt()throws Exception{
        CountDownLatch finished=new CountDownLatch(1);AtomicBoolean edt=new AtomicBoolean();
        JButton button=new JButton();JLabel status=new JLabel();
        SwingUtilities.invokeAndWait(()->{
            status.addPropertyChangeListener("text",event->{if(OptionalMap3D.text("installFailed").equals(event.getNewValue())){edt.set(SwingUtilities.isEventDispatchThread());finished.countDown();}});
            assertTrue(Map3DRuntimeActions.start(temp.resolve("missing.zip"),temp.resolve("map3d"),button,status));
        });
        assertTrue(finished.await(5,TimeUnit.SECONDS));assertTrue(edt.get());
        SwingUtilities.invokeAndWait(()->assertEquals(OptionalMap3D.supported(),button.isEnabled()));
        assertFalse(Files.exists(temp.resolve("map3d/active-runtime.txt")));
    }
    @Test void anotherSettingsWindowCannotStartAConcurrentInstall()throws Exception{
        var field=Map3DRuntimeActions.class.getDeclaredField("INSTALLING");field.setAccessible(true);var guard=(AtomicBoolean)field.get(null);
        assertFalse(guard.getAndSet(true));
        try{
            SwingUtilities.invokeAndWait(()->{
                JLabel status=new JLabel();assertFalse(Map3DRuntimeActions.start(temp.resolve("missing.zip"),temp.resolve("map3d"),new JButton(),status));
                assertEquals(OptionalMap3D.text("installBusy"),status.getText());
            });
        }finally{guard.set(false);}
    }
}
