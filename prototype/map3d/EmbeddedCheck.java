import com.google.gson.*;
import control.facade.WorldFacadeCounselor;
import control.services.map3d.OptionalMap3D;
import gui.MainResultWindowGui;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.swing.*;
import map3d.desktop.EmbeddedEngine;

/** Hidden realized-peer integration. No visible windows, real client main, user profile or order saves. */
public final class EmbeddedCheck {
    private static final class ShutdownApplication extends client.PbmApplication {
        void finishBackgroundShutdown(){waitForBackgroundThreadsToExit();}
    }
    private static JFrame frame;
    private static MainResultWindowGui main;
    private static EmbeddedCounselor host;
    private static final class MapEvents extends control.support.ControlBase {
        int count;model.Local last;
        MapEvents(){registerDispatchManagerForMsg(control.support.DispatchManager.LOCAL_MAP_CLICK);}
        @Override public void receiveDispatch(int message,model.Local local){count++;last=local;}
    }
    private static int dragonstoneHighlights()throws Exception{
        var tab=(gui.tabs.TabPersonagensGui)field(main,"tabPersonagem");
        var controller=(control.PersonagemControler)field(tab,"personagemControl");
        var data=(gui.MainDadosGui)field(main,"dadosGui");var tabs=(JTabbedPane)field(data,"jTabbedPane1");
        var source=WorldFacadeCounselor.getInstance().getMapaControler();
        var target=persistence.local.WorldManager.getInstance().getWorld().getLocais().get("2117");
        if(target==null)throw new AssertionError("Dragonstone fixture missing");
        int outside=-1;
        for(int i=0;i<controller.getListaExibida().size();i++){
            var pc=(model.Personagem)controller.getListaExibida().get(i);
            if(new business.facade.PersonagemFacade().getLocal(pc)!=target){outside=i;break;}
        }
        if(outside<0)throw new AssertionError("No character outside Dragonstone");final int modelRow=outside;
        edt(()->{tabs.setSelectedComponent(tab);var table=tab.getMainLista();table.clearSelection();
            int row=table.convertRowIndexToView(modelRow);table.setRowSelectionInterval(row,row);});
        edt(()->{});Thread.sleep(750);
        int selectedRow=tab.getMainLista().getSelectedRow();
        var orders=(gui.subtabs.SubTabOrdem)field(tab,"stOrdens");Object actor=orders.getActor();
        var observer=new MapEvents();
        var infoRef=new java.util.concurrent.atomic.AtomicReference<gui.accessories.DialogHexView>();
        edt(()->{try{
            var info=new gui.accessories.DialogHexView(frame,false);infoRef.set(info);
            var infoField=control.MapaControler.class.getDeclaredField("hexView");infoField.setAccessible(true);infoField.set(source,info);
            // First establish the exact 2D event/Hex Info behavior for comparison.
            var point=business.converter.ConverterFactory.localToPoint(target);double zoom=source.getTabGui().getZoom();
            source.mouseClicked(new java.awt.event.MouseEvent(new JPanel(),java.awt.event.MouseEvent.MOUSE_CLICKED,0,0,
                (int)Math.round((point.x+30)*zoom),(int)Math.round((point.y+30)*zoom),1,false,1));
            if(source.getLocal()!=target||observer.last!=target||observer.count!=1)throw new AssertionError("2D reference click did not use the shared event");
            tab.getMainLista().clearSelection();tab.getMainLista().setRowSelectionInterval(selectedRow,selectedRow);
        }catch(Exception ex){throw new AssertionError(ex);}});
        actor=orders.getActor();final Object selectedActor=actor;
        edt(()->{observer.count=0;observer.last=null;});Thread.sleep(750);
        // Native-heavyweight input is not guaranteed to originate in the Swing browser subtree.
        edt(()->{var canvas=new java.awt.Canvas();canvas.dispatchEvent(new java.awt.event.MouseEvent(canvas,
            java.awt.event.MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,20,20,1,false,1));});
        clickHex(target);
        var matches=new java.util.concurrent.atomic.AtomicInteger();
        edt(()->{
            var table=tab.getMainLista();
            for(int row=0;row<table.getRowCount();row++)for(int col=0;col<table.getColumnCount();col++){
                if(table.getColumnClass(col)!=model.Local.class)continue;
                Object value=table.getValueAt(row,col);boolean match=value==target||target.getCoordenadas().equals(value);
                var color=table.prepareRenderer(table.getCellRenderer(row,col),row,col).getBackground();
                if(match){matches.incrementAndGet();if(!color.equals(new java.awt.Color(128,128,255)))throw new AssertionError("A Dragonstone location cell was not highlighted");}
                else if(color.equals(new java.awt.Color(128,128,255)))throw new AssertionError("A different location was highlighted");
            }
            if(matches.get()<2)throw new AssertionError("Fixture must test multiple Dragonstone PCs");
            if(table.getSelectedRow()!=selectedRow||orders.getActor()!=selectedActor)throw new AssertionError("Map browsing changed the selected character");
            if(observer.count!=1||observer.last!=target)throw new AssertionError("3D click did not emit the normal shared map event exactly once");
            var info=infoRef.get();
            try{
                if(!info.getTitle().contains(target.getCoordenadas())
                        ||!((JTextArea)field(info,"jtaTextArea")).getText().equals(control.services.LocalConverter.getInfo(target)))
                    throw new AssertionError("Hex Info did not follow the map click");
                if(field(source.getMapMenuManager().getListener(),"localMenu")!=target)throw new AssertionError("Radial menu subscriber did not receive the clicked hex");
            }catch(Exception ex){throw new AssertionError(ex);}
        });
        String old=evaluate("fetch('/live/status').then(r=>r.json()).then(s=>[s.session,s.mapVersion,s.gesture,crypto.randomUUID(),'SELECT','"+
            new business.facade.PersonagemFacade().getLocal((model.Personagem)controller.getListaExibida().get(modelRow)).getCodigo()+"'].join('|'))").getAsString();
        edt(()->{var button=new JButton();button.dispatchEvent(new java.awt.event.MouseEvent(button,java.awt.event.MouseEvent.MOUSE_PRESSED,0,0,1,1,1,false,1));});
        int stale=evaluate("fetch('/live/command',{method:'POST',headers:{'Content-Type':'text/plain','X-Map-Capability':document.querySelector('meta[name=map-capability]').content},body:'"+old+"'}).then(r=>r.status)").getAsInt();
        if(stale!=409||source.getLocal()!=target)throw new AssertionError("Real Swing input no longer rejects a stale map command");
        return matches.get();
    }
    private static void selected(model.Local local)throws Exception{
        String expected=local==null?"null":"'"+local.getCodigo()+"'";
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(!evaluate("mapPreview.state().selected==="+expected).getAsBoolean()){
            if(System.nanoTime()>deadline)throw new AssertionError("Browser tag did not follow Counselor selection");
            Thread.sleep(30);
        }
    }
    private static void clickHex(model.Local local)throws Exception{
        evaluate("mapPreview.focus('"+local.getCodigo()+"',1);true");
        JsonObject point=evaluate("mapPreview.screenPoint('"+local.getCodigo()+"')").getAsJsonObject();
        for(String type:java.util.List.of("mousePressed","mouseReleased")){
            session().browser.browser().getDevToolsClient().executeDevToolsMethod("Input.dispatchMouseEvent",
                new Gson().toJson(java.util.Map.of("type",type,"x",point.get("x").getAsDouble(),"y",point.get("y").getAsDouble(),
                    "button","left","clickCount",1))).get(5,TimeUnit.SECONDS);
        }
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(WorldFacadeCounselor.getInstance().getMapaControler().getLocal()!=local){
            if(System.nanoTime()>deadline)throw new AssertionError("Actual browser mouse click did not reach the shared selection");
            Thread.sleep(30);
        }
        selected(local);
    }
    private static String directions(Object parameter){
        if(parameter instanceof gui.subtabs.ArmyMovementEditorBase army)return army.getDirecoesIdTipo();
        if(parameter instanceof gui.subtabs.SubTabDirecao pc)return pc.getDirecoesIdTipo();
        return "";
    }
    private static void selectionLoop()throws Exception{
        var data=(gui.MainDadosGui)field(main,"dadosGui");var tabs=(JTabbedPane)field(data,"jTabbedPane1");
        var characters=(gui.tabs.TabPersonagensGui)field(main,"tabPersonagem");
        var controller=(control.PersonagemControler)field(characters,"personagemControl");
        var orders=(gui.subtabs.SubTabOrdem)field(characters,"stOrdens");
        var source=WorldFacadeCounselor.getInstance().getMapaControler();
        var mine=new business.facade.JogadorFacade();int owned=-1;
        for(int i=0;i<controller.getListaExibida().size();i++)if(controller.getListaExibida().get(i) instanceof model.Personagem pc
                &&mine.isMine(pc,WorldFacadeCounselor.getInstance().getJogadorAtivo())){owned=i;break;}
        if(owned<0)throw new AssertionError("No owned PC for selection loop");final int index=owned;
        var pc=(model.Personagem)controller.getListaExibida().get(owned);
        var origin=new business.facade.PersonagemFacade().getLocal(pc);
        edt(()->{tabs.setSelectedComponent(characters);var table=characters.getMainLista();table.clearSelection();
            int row=table.convertRowIndexToView(index);table.setRowSelectionInterval(row,row);});
        edt(()->{});selected(origin);
        var combo=(JComboBox<?>)field(orders,"cbOrdem");
        edt(()->{
            for(int i=0;i<combo.getItemCount();i++){
                Object item=((baseLib.GenericoComboObject)combo.getItemAt(i)).getObject();
                if(item instanceof model.Ordem order&&java.util.stream.IntStream.range(0,order.getParametrosIdeQtd())
                        .mapToObj(order::getParametroIde).anyMatch(p->p!=null&&p.startsWith("Direcao"))){combo.setSelectedIndex(i);break;}
            }
        });
        var parameters=(java.util.List<?>)field(orders,"parametrosCombos");
        Object movement=parameters.stream().filter(p->p instanceof java.awt.Component c&&c.isVisible()
            &&(p instanceof gui.subtabs.ArmyMovementEditorBase||p instanceof gui.subtabs.SubTabDirecao)).findFirst().orElseThrow();
        edt(()->{if(movement instanceof gui.subtabs.ArmyMovementEditorBase army)army.doMovementTagAdd("h");
            else ((gui.subtabs.SubTabDirecao)movement).doMovementTagAdd("h");});
        String route=directions(movement);Object actor=orders.getActor(),comboModel=combo.getModel();int orderIndex=combo.getSelectedIndex();
        var other=persistence.local.WorldManager.getInstance().getWorld().getLocais().values().stream()
            .filter(l->l!=origin&&l.isVisible()).findFirst().orElseThrow();
        Thread.sleep(800);clickHex(other);
        edt(()->{var table=characters.getMainLista();var bounds=table.getCellRect(table.getSelectedRow(),0,true);
            var click=new java.awt.event.MouseEvent(table,java.awt.event.MouseEvent.MOUSE_CLICKED,0,0,bounds.x+2,bounds.y+2,1,false,1);
            for(var listener:table.getMouseListeners())listener.mouseClicked(click);});
        selected(origin);
        java.awt.Component next=null;for(int i=0;i<tabs.getTabCount();i++)if(tabs.getComponentAt(i) instanceof gui.tabs.TabLocationsGui){next=tabs.getComponentAt(i);break;}
        var locations=(gui.tabs.TabLocationsGui)java.util.Objects.requireNonNull(next);
        edt(()->tabs.setSelectedComponent(locations));edt(()->{});
        if(source.getLocal()==origin)throw new AssertionError("Switching tabs did not restore that tab's selected location");
        selected(source.getLocal());
        edt(()->tabs.setSelectedComponent(characters));edt(()->{});selected(origin);
        var armies=java.util.stream.IntStream.range(0,tabs.getTabCount()).mapToObj(tabs::getComponentAt)
            .filter(gui.tabs.TabExercitosGui.class::isInstance).map(gui.tabs.TabExercitosGui.class::cast).findFirst().orElseThrow();
        var armyController=(control.ExercitoControler)field(armies,"exercitoControl");
        if(!armyController.getListaExibida().isEmpty()){
            var army=(model.Exercito)armyController.getListaExibida().get(armies.getMainLista().convertRowIndexToModel(armies.getMainLista().getSelectedRow()));
            var costs=source.getTabGui().previewState().snapshot().costs();
            edt(()->armies.doMudaExercito(army));
            if(source.getLocal()!=origin||!costs.equals(source.getTabGui().previewState().snapshot().costs()))
                throw new AssertionError("A hidden army refresh changed the active selection or draft annotations");
            edt(()->tabs.setSelectedComponent(armies));edt(()->{});selected(army.getLocal());
            edt(()->tabs.setSelectedComponent(characters));edt(()->{});selected(origin);
            if(!costs.equals(source.getTabGui().previewState().snapshot().costs()))throw new AssertionError("Returning from Armies lost draft annotations");
        }
        edt(()->{
            if(orders.getActor()!=actor||combo.getModel()!=comboModel||combo.getSelectedIndex()!=orderIndex
                    ||!directions(movement).equals(route))throw new AssertionError("Tab navigation rebuilt or changed the unsaved order");
            if(source.getTabGui().previewState().snapshot().costs().isEmpty())throw new AssertionError("Draft movement annotations were not restored");
            characters.getMainLista().clearSelection();
            if(source.getLocal()!=null)throw new AssertionError("Cleared PC selection retained the old shared hex");
        });
        selected(null);
        edt(()->{int row=characters.getMainLista().convertRowIndexToView(index);characters.getMainLista().setRowSelectionInterval(row,row);});
        selected(origin);
    }
    private static final class FocusCombo extends JComboBox {
        int requests;
        @Override public boolean isShowing(){return true;}
        @Override public boolean requestFocusInWindow(){requests++;return true;}
    }
    private static Object field(Object object,String name)throws Exception{
        var field=object.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(object);
    }
    /** Observe the focus request without giving this hidden QA frame OS focus. */
    private static void characterFocus()throws Exception{
        var tab=(gui.tabs.TabPersonagensGui)field(main,"tabPersonagem");
        var orders=(gui.subtabs.SubTabOrdem)field(tab,"stOrdens");
        var controller=(control.PersonagemControler)field(tab,"personagemControl");
        var comboField=gui.subtabs.SubTabOrdem.class.getDeclaredField("cbOrdem");comboField.setAccessible(true);
        var original=(JComboBox)comboField.get(orders);var observed=new FocusCombo();
        var people=controller.getListaExibida();var mine=new business.facade.JogadorFacade();
        int row=-1;
        for(int i=0;i<people.size();i++)if(people.get(i) instanceof model.Personagem pc
                &&mine.isMine(pc,WorldFacadeCounselor.getInstance().getJogadorAtivo())){row=i;break;}
        if(row<0)throw new AssertionError("No owned character to test focus");
        final int modelRow=row;
        try{
            edt(()->{try{
                observed.setModel(original.getModel());
                for(var listener:original.getActionListeners())observed.addActionListener(listener);
                for(var listener:original.getItemListeners())observed.addItemListener(listener);
                comboField.set(orders,observed);
                var table=tab.getMainLista();table.clearSelection();
                int view=table.convertRowIndexToView(modelRow);table.setRowSelectionInterval(view,view);
                if(observed.requests!=0)throw new AssertionError("Combo focus requested before table processing finished");
            }catch(Exception ex){throw new AssertionError(ex);}});
            edt(()->{if(observed.requests!=1)throw new AssertionError("Character selection did not defer combo focus");});
            edt(()->{observed.requests=0;orders.doMudaOrdem(0);orders.doMudaOrdem(0);});
            edt(()->{if(observed.requests!=1)throw new AssertionError("Obsolete slot stole focus");});
            edt(()->{observed.requests=0;orders.doMudaOrdem(0);orders.doOrdemClear();});
            edt(()->{if(observed.requests!=0)throw new AssertionError("Cleared orders stole focus");});
        }finally{edt(()->{try{comboField.set(orders,original);}catch(Exception ex){throw new AssertionError(ex);}});}
    }
    private static JsonElement evaluate(String expression)throws Exception{
        var session=session();
        String response=session.browser.browser().getDevToolsClient().executeDevToolsMethod("Runtime.evaluate",
            new Gson().toJson(java.util.Map.of("expression",expression,"awaitPromise",true,"returnByValue",true))).get(30,TimeUnit.SECONDS);
        JsonObject json=JsonParser.parseString(response).getAsJsonObject();
        if(json.has("exceptionDetails"))throw new AssertionError("Embedded JavaScript check failed: "+json.getAsJsonObject("exceptionDetails").get("text"));
        return json.getAsJsonObject("result").get("value");
    }
    private static EmbeddedCounselor.EmbeddedSession session()throws Exception{
        var field=EmbeddedCounselor.class.getDeclaredField("current");field.setAccessible(true);return (EmbeddedCounselor.EmbeddedSession)field.get(host);
    }
    private static void nativeFileDrag(Path file)throws Exception{
        var active=session();var client=(org.cef.CefClient)field(active.browser,"client");
        var drag=org.cef.callback.CefDragData.create();
        try{
            drag.addFile(file.toAbsolutePath().toString(),file.getFileName().toString());
            var paths=new java.util.Vector<String>();
            if(!drag.getFilePaths(paths)||paths.size()!=1)throw new AssertionError("Native drag paths missing");
            client.onDragEnter(active.browser.browser(),drag,1);
        }finally{drag.dispose();}
    }
    private static void chromiumFileDrag(String type,Path file)throws Exception{
        var data=java.util.Map.of("items",java.util.List.of(),"files",java.util.List.of(file.toAbsolutePath().toString()),"dragOperationsMask",1);
        session().browser.browser().getDevToolsClient().executeDevToolsMethod("Input.dispatchDragEvent",new Gson().toJson(
            java.util.Map.of("type",type,"x",120,"y",300,"data",data))).get(10,TimeUnit.SECONDS);
    }
    private static boolean queryFileDrop(Path file)throws Exception{
        String names=new Gson().toJson(java.util.List.of(file.getFileName().toString()));
        return evaluate("new Promise(resolve=>counselorFileDropQuery({request:"+new Gson().toJson(names)+",onSuccess:()=>resolve(true),onFailure:()=>resolve(false)}))").getAsBoolean();
    }
    private static void fileDrops(Path target)throws Exception{
        Object original=persistence.local.WorldManager.getInstance().getWorld();
        if(!evaluate("!!window.__counselorFileDrop").getAsBoolean())throw new AssertionError("Native file-drop listeners not installed");
        if(queryFileDrop(target))throw new AssertionError("JavaScript supplied a file without native drag data");
        nativeFileDrag(target);edt(()->{});
        if(persistence.local.WorldManager.getInstance().getWorld()!=original)throw new AssertionError("Hover opened a report");
        String name=new Gson().toJson(target.getFileName().toString());
        evaluate("(()=>{const data=new DataTransfer();data.items.add(new File([''],"+name+"));window.dispatchEvent(new DragEvent('drop',{dataTransfer:data,bubbles:true}));return true})()");
        edt(()->{});
        if(persistence.local.WorldManager.getInstance().getWorld()!=original)throw new AssertionError("Synthetic drop opened a report");
        evaluate("new Promise(resolve=>counselorFileDropQuery({request:'cancel',onSuccess:()=>resolve(true)}))");
        if(queryFileDrop(target))throw new AssertionError("Canceled drag survived");
        nativeFileDrag(target);session().browser.browser().reload();
        long reloadDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(15);
        while(System.nanoTime()<reloadDeadline){Thread.sleep(100);if(evaluate("!!window.__counselorFileDrop").getAsBoolean()&&field(session().browser,"pendingDrop")==null)break;}
        if(queryFileDrop(target))throw new AssertionError("Drag survived page reload");
        nativeFileDrag(target);
        edt(()->{try{WorldFacadeCounselor.getInstance().doStart(target.toFile());main.iniciaConfig();}catch(Exception error){throw new AssertionError(error);}});
        ready(persistence.local.WorldManager.getInstance().getWorld().getLocais().size());
        if(queryFileDrop(target))throw new AssertionError("Drag survived report reload");
        original=persistence.local.WorldManager.getInstance().getWorld();
        nativeFileDrag(target);session().browser.enableFileDrops(false);session().browser.enableFileDrops(true);
        if(queryFileDrop(target))throw new AssertionError("Paused drag survived reactivation");
        // Exercise the final queued import guard, after the engine's EDT callback.
        var accepted=new AtomicInteger();
        session().browser.onFilesDropped((files,valid)->SwingUtilities.invokeLater(()->{
            new gui.services.EgfDropHandler(main).importFiles(files,()->{accepted.incrementAndGet();return valid.getAsBoolean();});
            OptionalMap3D.setEnabled(false);
        }));
        nativeFileDrag(target);if(!queryFileDrop(target))throw new AssertionError("Native candidate rejected");
        edt(()->{});edt(()->{});edt(()->{});
        if(accepted.get()!=1||persistence.local.WorldManager.getInstance().getWorld()!=original)throw new AssertionError("Queued drop ignored activation guard");
        session().browser.onFilesDropped((files,valid)->new gui.services.EgfDropHandler(main).importFiles(files,valid));
        OptionalMap3D.setEnabled(true);Thread.sleep(750);ready(persistence.local.WorldManager.getInstance().getWorld().getLocais().size());
        chromiumFileDrag("dragEnter",target);chromiumFileDrag("dragOver",target);nativeFileDrag(target);
        chromiumFileDrag("drop",target);
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(25);
        while(persistence.local.WorldManager.getInstance().getWorld()==original&&System.nanoTime()<deadline){Thread.sleep(100);edt(()->{});}
        if(persistence.local.WorldManager.getInstance().getWorld()==original)throw new AssertionError("Trusted Chromium file drop did not open the new report");
        ready(persistence.local.WorldManager.getInstance().getWorld().getLocais().size());
        if(queryFileDrop(target))throw new AssertionError("Completed file drop replayed");
        original=persistence.local.WorldManager.getInstance().getWorld();
        Path orders=target.getParent().resolve("orders_88_21.native-drop.rc.egf");
        Path report=target.getParent().resolve("game_88_20.native-drop.rr.egf");
        Files.copy(target,report);Files.writeString(orders,"not a report: resolve its sibling results instead");
        chromiumFileDrag("dragEnter",orders);chromiumFileDrag("dragOver",orders);nativeFileDrag(orders);chromiumFileDrag("drop",orders);
        deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(25);
        while(persistence.local.WorldManager.getInstance().getWorld()==original&&System.nanoTime()<deadline){Thread.sleep(100);edt(()->{});}
        if(persistence.local.WorldManager.getInstance().getWorld()==original)throw new AssertionError("Orders drop did not resolve the matching turn results");
        ready(persistence.local.WorldManager.getInstance().getWorld().getLocais().size());
    }
    private static EmbeddedCounselor.EmbeddedSession sessionUnchecked(){try{return session();}catch(Exception error){throw new AssertionError(error);}}
    private static void ready(int tiles)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(40);
        while(System.nanoTime()<deadline){try{
            var session=session();if(session!=null&&session.browser.browser().getIdentifier()>0){
                JsonElement count=evaluate("window.mapPreview&&document.querySelector('canvas')?.width>100&&document.querySelector('canvas')?.height>100?mapPreview.state().tiles:-1");
                if(count!=null&&count.getAsInt()==tiles)return;
            }
        }catch(Exception notReady){}Thread.sleep(100);}
        System.err.println("Embedded readiness timeout: expected tiles="+tiles);
        var active=session();if(active!=null)System.err.println("Browser id="+active.browser.browser().getIdentifier()+", attached="+(active.owner!=null)+", viewport="+active.browser.component().getWidth()+"x"+active.browser.component().getHeight());
        try{System.err.println("Browser diagnostics: "+evaluate("JSON.stringify({ready:document.readyState,path:location.pathname,viewer:!!window.mapPreview,canvas:document.querySelector('canvas')?.width||0,error:document.querySelector('#error')?.textContent?.slice(0,200)||''})")+", consoleErrors="+active.browser.errors());}catch(Exception unavailable){System.err.println("DevTools diagnostics unavailable: "+unavailable.getClass().getSimpleName());}
        throw new AssertionError("Embedded map readiness timeout");
    }
    private static void edt(Runnable action)throws Exception{SwingUtilities.invokeAndWait(action);}
    private static java.awt.Component right()throws Exception{
        var field=MainResultWindowGui.class.getDeclaredField("splitMainPanel");field.setAccessible(true);return ((JSplitPane)field.get(main)).getRightComponent();
    }
    public static void main(String[] args)throws Exception{
        Path assets=Path.of(args[0]).toAbsolutePath(),work=Path.of(args[3]).toAbsolutePath();Files.createDirectories(work);
        EmbeddedEngine engine=new EmbeddedEngine(assets.resolve("local/jcef-natives"),work,java.util.Arrays.asList(args).contains("software"));
        host=new EmbeddedCounselor(assets,engine);
        run(args,engine,false);
    }
    public static void runPrepared(String[] args,EmbeddedCounselor prepared)throws Exception{
        host=prepared;var field=EmbeddedCounselor.class.getDeclaredField("engine");field.setAccessible(true);
        run(args,(EmbeddedEngine)field.get(prepared),true);
    }
    private static void run(String[] args,EmbeddedEngine engine,boolean prepared)throws Exception{
        Path work=Path.of(args[3]).toAbsolutePath();Files.createDirectories(work);
        var uncaught=new CopyOnWriteArrayList<String>();Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            uncaught.add(error.getClass().getSimpleName());if(thread.getName().equals("main"))error.printStackTrace(System.err);
        });
        try{
            org.apache.log4j.Logger.getRootLogger().setLevel(org.apache.log4j.Level.OFF);
            var settings=persistenceCommons.SettingsManager.getInstance();settings.setConfigurationMode("Client");settings.setConfig("autoLoad","");
            settings.setConfig("autoLoadOrders","0");settings.setConfig("AutoSaveOnMapPick","0");settings.setConfig(OptionalMap3D.CONFIG,"0");
            com.formdev.flatlaf.FlatDarkLaf.setup();
            ShutdownApplication application=new ShutdownApplication();
            edt(()->{main=new MainResultWindowGui(null);frame=new JFrame("Hidden embedded QA");frame.setAutoRequestFocus(false);frame.setFocusableWindowState(false);
                frame.setContentPane(main);frame.setSize(1400,950);frame.pack();frame.setSize(1400,950);frame.validate();});
            if(!prepared)OptionalMap3D.installEmbeddedFactory(host::open);OptionalMap3D.setEnabled(true);
            long noTurnDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
            while(session()==null&&System.nanoTime()<noTurnDeadline)Thread.sleep(25);
            edt(()->{try{if(session()==null||SwingUtilities.isDescendingFrom(session().browser.component(),main))throw new AssertionError("No-turn teaser was replaced by an empty map");}catch(Exception ex){throw new AssertionError(ex);}});
            if(java.util.Arrays.asList(args).contains("no-turn")){
                shutdown(application);
                if(!uncaught.isEmpty())throw new AssertionError("No-turn shutdown callback errors: "+uncaught);
                Files.writeString(work.resolve("result.json"),"{\"passed\":true,\"noTurnShutdown\":true,\"visibleWindows\":false}");return;
            }
            edt(()->{try{WorldFacadeCounselor.getInstance().doStart(Path.of(args[1]).toFile());main.iniciaConfig();}catch(Exception ex){throw new AssertionError(ex);}});
            int first=persistence.local.WorldManager.getInstance().getWorld().getLocais().size();ready(first);
            if(java.util.Arrays.asList(args).contains("file-drop-only")){
                Path dropTarget=work.resolve("native-drop.rr.egf");Files.copy(Path.of(args[2]),dropTarget);
                fileDrops(dropTarget);shutdown(application);
                if(!uncaught.isEmpty())throw new AssertionError("Native callback errors: "+uncaught);
                Files.writeString(work.resolve("result.json"),"{\"passed\":true,\"nativeFileDrop\":true,\"trustedChromiumDrop\":true,\"ordersResolveSiblingResults\":true,\"reportAndPageReloadRejected\":true,\"hoverSyntheticCancelPauseReplayRejected\":true,\"finalQueuedGuard\":true,\"visibleWindows\":false}");return;
            }
            if(java.util.Arrays.asList(args).contains("highlight-only")){
                int matches=dragonstoneHighlights();shutdown(application);
                if(!uncaught.isEmpty())throw new AssertionError("Native callback errors: "+uncaught);
                Files.writeString(work.resolve("result.json"),new Gson().toJson(java.util.Map.of("passed",true,"dragonstoneCellsHighlighted",matches,
                    "selectedCharacterUnchanged",true,"normalMapEvent",true,"hexInfoUpdated",true,"radialSubscriberUpdated",true,
                    "staleSwingInputRejected",true,"sameJvm",true,"visibleWindows",false)));
                return;
            }
            if(OptionalMap3D.bundled())edt(()->{
                try{var settingsGui=new gui.accessories.MainSettingsGui(null);
                    for(String name:java.util.List.of("map3DRuntimeButton","map3DRuntimeStatusLabel")){
                        var field=gui.accessories.MainSettingsGui.class.getDeclaredField(name);field.setAccessible(true);
                        if(((java.awt.Component)field.get(settingsGui)).isVisible())throw new AssertionError("Manual runtime install visible in managed package");
                    }
                }catch(Exception ex){throw new AssertionError(ex);}
            });
            if(!evaluate("mapPreview.state().appearance.dark&&document.documentElement.dataset.theme==='dark'").getAsBoolean())throw new AssertionError("Effective dark interface not inherited");
            if(!evaluate("mapPreview.snapshot().schema===5&&mapPreview.snapshot().tiles.every(t=>t.visible||t.markers.length===0)").getAsBoolean())throw new AssertionError("Hidden markers exported");
            if(!evaluate("document.querySelectorAll('.map-marker').length>0").getAsBoolean())throw new AssertionError("Visible marker badges missing");
            edt(()->{try{if(!SwingUtilities.isDescendingFrom(session().browser.component(),main)||right()!=session().browser.component())throw new AssertionError("Renderer is not in the real map slot");
                var replacement=new JPanel();main.setMapRenderer(replacement);main.removeMapRenderer(session().browser.component());
                if(right()!=replacement)throw new AssertionError("Late removal detached a newer renderer");main.setMapRenderer(session().browser.component());
            }catch(Exception ex){throw new AssertionError(ex);}});
            var source=WorldFacadeCounselor.getInstance().getMapaControler();Object old2d=source.getTabGui();
            var submit=(JButton)field(main,"jbSend");var submitIcon=submit.getIcon();
            if(!(submitIcon instanceof com.formdev.flatlaf.extras.FlatSVGIcon svg)||!svg.hasFound())throw new AssertionError("Submit SVG not loaded");
            for(var state:control.services.OrdersHashService.OrderSyncState.values()){
                edt(()->main.setOrderSyncState(state));edt(()->{
                    if(submit.getIcon()!=submitIcon)throw new AssertionError("Submit status reloaded its SVG");
                    var image=new java.awt.image.BufferedImage(40,40,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    var graphics=image.createGraphics();try{graphics.scale(1.5,1.5);submitIcon.paintIcon(submit,graphics,0,0);}finally{graphics.dispose();}
                    if((image.getRGB(0,0)>>>24)!=0)throw new AssertionError("Submit icon became a solid error square");
                });
            }
            // A real native-map press also reaches AWT before the browser sends SELECT.
            // Exercise that path, rather than posting directly to the HTTP endpoint only.
            var characterTab=(gui.tabs.TabPersonagensGui)field(main,"tabPersonagem");
            var characterControl=(control.PersonagemControler)field(characterTab,"personagemControl");
            var clicked=characterControl.getListaExibida().stream().filter(model.Personagem.class::isInstance)
                .map(model.Personagem.class::cast).map(pc->new business.facade.PersonagemFacade().getLocal(pc))
                .filter(java.util.Objects::nonNull).filter(l->l.isVisible()).findFirst().orElseThrow();
            var elsewhere=persistence.local.WorldManager.getInstance().getWorld().getLocais().values().stream()
                .filter(l->l!=clicked).findFirst().orElseThrow();
            edt(()->source.printTag(elsewhere));
            Thread.sleep(700);
            edt(()->{try{session().browser.component().dispatchEvent(new java.awt.event.MouseEvent(
                session().browser.component(),java.awt.event.MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,20,20,1,false,1));
            }catch(Exception ex){throw new AssertionError(ex);}});
            evaluate("window.dispatchEvent(new CustomEvent('map-input',{detail:{id:'"+clicked.getCodigo()+"'}}));true");
            long selectionDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
            while(source.getLocal()!=clicked&&System.nanoTime()<selectionDeadline)Thread.sleep(20);
            if(source.getLocal()!=clicked)throw new AssertionError("Native map press did not reach Counselor selection");
            edt(()->{
                var table=characterTab.getMainLista();boolean highlighted=false;
                for(int row=0;row<table.getRowCount();row++)for(int col=0;col<table.getColumnCount();col++){
                    Object value=table.getValueAt(row,col);
                    if(table.getColumnClass(col)!=model.Local.class||value!=clicked&&!clicked.getCoordenadas().equals(value))continue;
                    var cell=table.prepareRenderer(table.getCellRenderer(row,col),row,col);
                    if(!cell.getBackground().equals(new java.awt.Color(128,128,255)))throw new AssertionError("Character location was not highlighted");
                    highlighted=true;
                }
                if(!highlighted)throw new AssertionError("No matching character row highlighted for clicked hex");
            });
            selectionLoop();
            characterFocus();
            edt(()->{try{session().show(false);}catch(Exception ex){throw new AssertionError(ex);}});
            characterFocus();
            edt(()->{try{session().show(true);}catch(Exception ex){throw new AssertionError(ex);}});
            edt(()->{try{
                settings.setConfig("animateMapOverlays","1");settings.setConfig(business.MapaManager.MAP_OVERLAY_STYLE,business.MapaManager.OVERLAY_STYLE_ANIMATED);
                var panel=source.getTabGui();panel.setScoutOverlay(java.util.List.of(new java.awt.geom.Rectangle2D.Double(40,40,50,50)),java.util.List.of(),java.util.List.of());
                var field=gui.MainMapaGui.class.getDeclaredField("overlayAnimator");field.setAccessible(true);
                session().show(false);if(!((Timer)field.get(panel)).isRunning())throw new AssertionError("Restored 2D overlay animation stopped");
                session().show(true);if(((Timer)field.get(panel)).isRunning())throw new AssertionError("Detached 2D animation still running");
                session().show(false);if(!((Timer)field.get(panel)).isRunning())throw new AssertionError("Reinserted 2D animation did not resume");
                panel.setScoutOverlay(java.util.List.of(),java.util.List.of(),java.util.List.of());session().show(true);
            }catch(Exception ex){throw new AssertionError(ex);}});
            var saves=new AtomicInteger();var target=persistence.local.WorldManager.getInstance().getWorld().getLocais().values().stream().filter(l->l.isVisible()).findFirst().orElseThrow();
            edt(()->source.armCityPick(l->{saves.incrementAndGet();}));Thread.sleep(650);
            int result=evaluate("(async()=>{const s=await(await fetch('/live/status')).json();return(await fetch('/live/command',{method:'POST',headers:{'Content-Type':'text/plain','X-Map-Capability':document.querySelector('meta[name=map-capability]').content},body:[s.session,s.mapVersion,s.gesture,crypto.randomUUID(),'SELECT','"+target.getCodigo()+"'].join('|')})).status;})()").getAsInt();
            if(result!=200||saves.get()!=1)throw new AssertionError("Shared picker was bypassed");
            edt(()->{try{session().show(false);if(right()!=source.getTabGui())throw new AssertionError("2D return failed");session().toggle();frame.setSize(1250,880);frame.validate();}catch(Exception ex){throw new AssertionError(ex);}});
            Thread.sleep(400);
            var outgoingData=(gui.MainDadosGui)field(main,"dadosGui");
            var outgoingTabs=(JTabbedPane)field(outgoingData,"jTabbedPane1");
            var outgoingArmyTab=java.util.stream.IntStream.range(0,outgoingTabs.getTabCount()).mapToObj(outgoingTabs::getComponentAt)
                .filter(gui.tabs.TabExercitosGui.class::isInstance).map(gui.tabs.TabExercitosGui.class::cast).findFirst().orElseThrow();
            var outgoingArmyControl=(control.ExercitoControler)field(outgoingArmyTab,"exercitoControl");
            var outgoingArmy=(model.Exercito)outgoingArmyControl.getListaExibida().stream().findFirst().orElseThrow();
            edt(()->{try{
                var oldData=(gui.MainDadosGui)field(main,"dadosGui");var oldTabs=(JTabbedPane)field(oldData,"jTabbedPane1");
                oldTabs.setSelectedIndex((oldTabs.getSelectedIndex()+1)%oldTabs.getTabCount()); // Queue a callback from the outgoing report.
                WorldFacadeCounselor.getInstance().doStart(Path.of(args[2]).toFile());main.iniciaConfig();
            }catch(Exception ex){throw new AssertionError(ex);}});
            edt(()->{var current=persistence.local.WorldManager.getInstance().getWorld();var local=WorldFacadeCounselor.getInstance().getMapaControler().getLocal();
                if(local!=null&&current.getLocais().get(local.getCodigo())!=local)throw new AssertionError("An old tab reasserted a stale report location");});
            edt(()->{
                var map=WorldFacadeCounselor.getInstance().getMapaControler();var local=map.getLocal();
                var costs=map.getTabGui().previewState().snapshot().costs();
                outgoingTabs.setSelectedComponent(outgoingArmyTab);
                outgoingArmyTab.doTagHide();outgoingArmyTab.doMudaExercito(outgoingArmy);
                if(map.getLocal()!=local||!map.getTabGui().previewState().snapshot().costs().equals(costs))
                    throw new AssertionError("Removed report tab cleared the new selection or painted stale army annotations");
            });
            int second=persistence.local.WorldManager.getInstance().getWorld().getLocais().size();ready(second);
            edt(()->{try{session().show(false);if(right()==old2d||right()!=WorldFacadeCounselor.getInstance().getMapaControler().getTabGui())throw new AssertionError("Restored obsolete report map");session().show(true);}catch(Exception ex){throw new AssertionError(ex);}});
            long beforePause=evaluate("fetch('/live/status').then(r=>r.json()).then(s=>s.mapVersion)").getAsLong();
            OptionalMap3D.setEnabled(false);OptionalMap3D.setEnabled(true);
            long resumeDeadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
            while(!evaluate("fetch('/live/status').then(r=>r.json()).then(s=>s.phase==='ready'&&s.mapVersion>"+beforePause+")").getAsBoolean()){
                if(System.nanoTime()>resumeDeadline)throw new AssertionError("Rapid off/on did not publish a fresh active map");Thread.sleep(50);
            }
            for(int i=0;i<10;i++)OptionalMap3D.setEnabled(i%2==0);
            OptionalMap3D.setEnabled(false);Thread.sleep(600);OptionalMap3D.setEnabled(true);Thread.sleep(600);ready(second);
            // A hidden/reparented native window may not produce Chromium compositor frames.
            // Capture the actual freshly rendered WebGL buffer without waiting on that compositor.
            String image=evaluate("mapPreview.captureCanvas()").getAsString();
            if(!image.startsWith("data:image/png;base64,"))throw new AssertionError("Empty rendered canvas");
            Files.write(work.resolve("embedded-map.png"),java.util.Base64.getDecoder().decode(image.substring(image.indexOf(',')+1)));
            String state=evaluate("JSON.stringify(mapPreview.state())").getAsString();Files.writeString(work.resolve("viewer-state.json"),state);
            if(engine.errors()!=0)throw new AssertionError("Embedded browser console errors");
            shutdown(application);
            if(!uncaught.isEmpty())throw new AssertionError("Native callback errors: "+uncaught);
            Files.writeString(work.resolve("result.json"),new Gson().toJson(java.util.Map.of("passed",true,"firstTiles",first,"secondTiles",second,"sameJvm",true,"embeddedInMainMap",true,"visibleWindows",false)));
            System.out.println("Embedded checks passed: real map slot, current-report fallback, shared picker, resize, reload, repeated toggles and shutdown");
        }catch(Throwable failure){failure.printStackTrace(System.err);throw failure;}
        finally{host.close();if(frame!=null)edt(()->frame.dispose());}
    }
    private static void shutdown(ShutdownApplication application)throws Exception{
        edt(()->{control.support.DispatchManager.getInstance().sendDispatchForMsg(control.support.DispatchManager.WINDOWS_CLOSING);
            application.finishBackgroundShutdown();for(var window:java.awt.Window.getWindows())window.dispose();});
    }
}
