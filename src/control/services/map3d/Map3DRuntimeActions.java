package control.services.map3d;

import java.awt.Component;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Wires designer-provided controls only. Installation is independent of Settings Save/Cancel. */
public final class Map3DRuntimeActions {
    private static final AtomicBoolean INSTALLING=new AtomicBoolean();
    private Map3DRuntimeActions(){ }
    public static void bind(Component parent,JButton button,JLabel status){
        bind(parent,button,status,OptionalMap3D.bundled());
    }
    static void bind(Component parent,JButton button,JLabel status,boolean bundled){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("EDT required");
        if(bundled){button.setVisible(false);status.setVisible(false);return;}
        button.setText(OptionalMap3D.text("installButton"));button.setToolTipText(OptionalMap3D.text("installTooltip"));
        button.setEnabled(OptionalMap3D.supported());status.setText(" ");
        button.addActionListener(event->{
            if(!INSTALLING.compareAndSet(false,true)){status.setText(OptionalMap3D.text("installBusy"));return;}
            boolean handedOff=false;
            try{
                JFileChooser chooser=new JFileChooser();chooser.setDialogTitle(OptionalMap3D.text("installChoose"));
                chooser.setFileFilter(new FileNameExtensionFilter("ZIP (*.zip)","zip"));chooser.setAcceptAllFileFilterUsed(false);
                if(chooser.showOpenDialog(parent)!=JFileChooser.APPROVE_OPTION)return;
                handedOff=launch(chooser.getSelectedFile().toPath(),OptionalMap3D.installDirectory(),button,status);
            }catch(RuntimeException failure){status.setText(OptionalMap3D.text("installFailed"));}
            finally{if(!handedOff)INSTALLING.set(false);}
        });
    }
    static boolean start(Path archive,Path destination,JButton button,JLabel status){
        if(!SwingUtilities.isEventDispatchThread())throw new IllegalStateException("EDT required");
        if(!INSTALLING.compareAndSet(false,true)){status.setText(OptionalMap3D.text("installBusy"));return false;}
        return launch(archive,destination,button,status);
    }
    private static boolean launch(Path archive,Path destination,JButton button,JLabel status){
        button.setEnabled(false);status.setText(OptionalMap3D.text("installChecking"));
        var buttonRef=new WeakReference<>(button);var statusRef=new WeakReference<>(status);
        Thread worker=new Thread(()->{
            boolean succeeded=false;long[] last={0};Map3DRuntimeInstaller.Phase[] phase={null};
            try{
                Map3DRuntimeInstaller.install(archive,destination,event->{
                    long now=System.nanoTime();if(event.phase()==phase[0]&&now-last[0]<100_000_000L)return;last[0]=now;phase[0]=event.phase();
                    SwingUtilities.invokeLater(()->{var label=statusRef.get();if(label!=null)label.setText(progressText(event));});
                });succeeded=true;
            }catch(java.io.IOException|RuntimeException failed){/* Generic localized feedback; never expose report paths or native details. */}
            finally{
                boolean installed=succeeded;INSTALLING.set(false);
                SwingUtilities.invokeLater(()->{
                    var control=buttonRef.get();if(control!=null)control.setEnabled(OptionalMap3D.supported());
                    var label=statusRef.get();if(label!=null){label.setText(OptionalMap3D.text(installed?"installDone":"installFailed"));label.setToolTipText(OptionalMap3D.text(installed?"installDoneDetail":"installFailedDetail"));}
                });
            }
        },"Counselor-3d-install");
        try{var app=baseLib.Application.getInstance();if(app!=null)app.registerThread(worker);worker.start();return true;}
        catch(RuntimeException failure){INSTALLING.set(false);button.setEnabled(OptionalMap3D.supported());status.setText(OptionalMap3D.text("installFailed"));return false;}
    }
    static String progressText(Map3DRuntimeInstaller.Progress event){
        return switch(event.phase()){
            case CHECKING -> OptionalMap3D.text("installChecking");
            case EXTRACTING -> MessageFormat.format(OptionalMap3D.text("installProgress"),event.total()==0?0:Math.min(100,event.completed()*100/event.total()));
            case VERIFYING -> OptionalMap3D.text("installVerifying");
            case ACTIVATING -> OptionalMap3D.text("installActivating");
            case DONE -> OptionalMap3D.text("installDone");
        };
    }
}
