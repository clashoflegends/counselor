package control.services.map3d;

import business.MovimentoPersonagem;
import business.converter.ConverterFactory;
import control.MapaControler;
import e2e.TestWorld;
import gui.subtabs.SubTabCoordenadas;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import model.Local;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapInputParityTest {
    @BeforeAll static void load() throws Exception { TestWorld.load(); }
    static class Map extends MapaControler {
        final AtomicReference<MovimentoPersonagem> move=new AtomicReference<>();
        Map(){super(new JPanel());}
        @Override public void addMovementTag(MovimentoPersonagem value){move.set(value);}
    }
    @Test void physicalAndCompanionClicksUseTheSameOneShotCallback() throws Exception {
        SwingUtilities.invokeAndWait(()->{
            Map map=new Map();Local hex=persistence.local.WorldManager.getInstance().getLocais().values().iterator().next();
            AtomicReference<Local> picked=new AtomicReference<>();map.armCityPick(picked::set);long before=map.getInteractionRevision();
            map.acceptMapClick(hex,false);assertSame(hex,picked.get());assertTrue(map.getInteractionRevision()>before);
            picked.set(null);map.armCityPick(picked::set);var point=ConverterFactory.localToPoint(hex);
            map.mouseClicked(new java.awt.event.MouseEvent(new JPanel(),java.awt.event.MouseEvent.MOUSE_CLICKED,0,0,point.x+30,point.y+30,1,false,1));
            assertSame(hex,picked.get());
            Local stale=new Local();stale.setCodigo(hex.getCodigo());map.armCityPick(picked::set);picked.set(null);
            map.acceptMapClick(stale,false);assertNull(picked.get(),"same code from an old world is not an authorized local");map.cancelCityPick();
        });
    }
    @Test void coordinatePickerValidationAndAutoConfirmAreRetained() throws Exception {
        var settings=persistenceCommons.SettingsManager.getInstance();String previous=settings.getConfig("AutoSaveOnMapPick");
        AtomicInteger saves=new AtomicInteger();
        try{
            settings.setConfig("AutoSaveOnMapPick","1");
            SwingUtilities.invokeAndWait(()->{
                Map map=new Map();Local hex=persistence.local.WorldManager.getInstance().getLocais().values().stream().filter(l->l.getTerreno()!=null).findFirst().orElseThrow();
                SubTabCoordenadas picker=new SubTabCoordenadas("",hex,1,false,true,0,map){@Override public boolean isShowing(){return true;}};
                picker.setAutoSaveOnPick(saves::incrementAndGet);
                try{var field=SubTabCoordenadas.class.getDeclaredField("mapBtn");field.setAccessible(true);((JToggleButton)field.get(picker)).doClick();}
                catch(Exception failure){throw new AssertionError(failure);}
                map.acceptMapClick(hex,false);assertEquals(hex.getCodigo(),map.move.get().getDestino().getCodigo());
            });
            SwingUtilities.invokeAndWait(()->{});assertEquals(1,saves.get(),"the existing auto-confirm callback is not bypassed");
        }finally{if(previous==null)settings.removeConfig("AutoSaveOnMapPick");else settings.setConfig("AutoSaveOnMapPick",previous);}
    }
    @Test void recordIsDetachedAndCumulativeBudgetsAreNotInvented() {
        MapViewState state=new MapViewState();state.cost(60,45,9,24,true);state.cost(120,90,14,null,false);
        var snapshot=state.snapshot();assertEquals(24,snapshot.costs().getFirst().budget());assertNull(snapshot.costs().get(1).budget());
        state.clear();assertEquals(2,snapshot.costs().size());assertTrue(state.snapshot().costs().isEmpty());
        assertThrows(UnsupportedOperationException.class,()->snapshot.costs().clear());
    }
    @Test void contourHolesAndProgrammaticContextChangesArePreserved(){
        java.awt.geom.Path2D path=new java.awt.geom.Path2D.Double();path.moveTo(30,30);path.lineTo(90,30);path.lineTo(60,90);path.closePath();
        path.moveTo(45,45);path.lineTo(60,45);path.lineTo(45,60);path.closePath();
        assertEquals(2,MapViewState.contours(path).size());
        long before=MapInputContext.revision();MapInputContext.changed();assertTrue(MapInputContext.revision()>before);
    }
}
