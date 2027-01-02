package control.services.map3d;

import business.converter.ConverterFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import model.Cidade;
import model.Local;
import model.Terreno;
import model.Nacao;
import model.Exercito;
import model.World;
import model.Partida;
import model.Jogador;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MapSceneSnapshotTest {
    @Test
    void citiesAndForcesUseCurrentTwoDimensionalAccessibilityColorsAndKeepSnapshotsDetached() {
        var settings=persistenceCommons.SettingsManager.getInstance();
        String unknown=settings.getConfig("ColorUnknown"),barbarian=settings.getConfig("ColorBarbarian");
        try {
            settings.setConfig("ColorUnknown","123456");settings.setConfig("ColorBarbarian","abcdef");
            for(int code:new int[]{0,14,5}) {
                Nacao nation=new Nacao();nation.setCodigo(String.valueOf(code));nation.setNome(code==14?"Barbarians":"Known nation");
                Jogador owner=new Jogador();owner.setId(1);nation.setOwner(owner);
                nation.setFillColor(java.awt.Color.PINK);nation.setBorderColor(java.awt.Color.CYAN);
                Local local=hex("5050","P",true);Cidade city=new Cidade();city.setNacao(nation);city.setTamanho(3);local.setCidade(city);
                Exercito army=new Exercito();army.setNacao(nation);local.getExercitos().put("army",army);
                var first=MapSceneSnapshot.from(List.of(local));var tile=first.tiles().getFirst();
                var colors=new business.facade.CidadeFacade();
                assertEquals(MapSceneSnapshot.color(colors.getNacaoColorFill(city)),tile.city().fill());
                assertEquals(MapSceneSnapshot.color(colors.getNationColorFill(nation)),tile.forces().getFirst().fill());
                assertEquals("#00ffff",tile.city().border());assertEquals("#00ffff",tile.forces().getFirst().border());
                String before=first.toJson();settings.setConfig(code==14?"ColorBarbarian":"ColorUnknown","654321");
                var refreshed=MapSceneSnapshot.from(List.of(local)).tiles().getFirst();
                assertEquals(code==5?"#ffafaf":"#654321",refreshed.city().fill());
                World world=new World();world.setPartida(new Partida());world.addLocal(local);world.getNacoes().put(nation.getCodigo(),nation);
                var captured=MapSceneCapture.from(world);String direct=MapSceneSnapshot.from(world).toJson();
                assertEquals(direct,captured.finish().toJson(),"detached planning must preserve the captured accessibility colors");
                assertEquals(before,first.toJson(),"an old frame must not read later settings");
                assertEquals(java.awt.Color.PINK,nation.getFillColor());
                settings.setConfig("ColorUnknown","123456");settings.setConfig("ColorBarbarian","abcdef");
            }
        } finally {
            if(unknown==null)settings.removeConfig("ColorUnknown");else settings.setConfig("ColorUnknown",unknown);
            if(barbarian==null)settings.removeConfig("ColorBarbarian");else settings.setConfig("ColorBarbarian",barbarian);
        }
    }
    private Local hex(String id, String terrain, boolean visible) {
        Local hex = new Local(); hex.setCodigo(id); hex.setCoordenadas(id); hex.setVisible(visible);
        if (terrain != null) { Terreno type = new Terreno(); type.setCodigo(terrain); hex.setTerreno(type); }
        return hex;
    }

    @Test
    void coordinateDigitsAndOddRowOffsetMatchTheExistingMap() {
        for (String id : List.of("0101", "0201", "0102", "0202", "1552", "9999")) {
            Local hex = hex(id, "P", true);
            var tile = MapSceneSnapshot.from(List.of(hex)).tiles().getFirst();
            var point = ConverterFactory.localToPoint(hex);
            assertEquals(point.x / 30.0, tile.col() * 2.0 + tile.row() % 2);
            assertEquals(point.y / 30.0, tile.row() * 1.5);
        }
    }

    @Test
    void hiddenCityExportsIdenticallyToNoCity() {
        Local hex = hex("0101", "P", true);
        String absent = MapSceneSnapshot.from(List.of(hex)).toJson();
        Cidade secret = new Cidade(); secret.setNome("CANARY_PRIVATE_CITY");
        secret.setTamanho(5); secret.setFortificacao(5); secret.setOculto(true); hex.setCidade(secret);
        assertEquals(absent, MapSceneSnapshot.from(List.of(hex)).toJson());
        assertEquals("CANARY_PRIVATE_CITY", secret.getNome());
    }

    @Test
    void knownCityHistoryIsRetainedButUnknownTerrainStaysUnknown() {
        Local hex = hex("0101", "P", false);
        String absent = MapSceneSnapshot.from(List.of(hex)).toJson();
        Cidade city = new Cidade(); city.setTamanho(5); city.setFortificacao(4); hex.setCidade(city);
        assertNotEquals(absent, MapSceneSnapshot.from(List.of(hex)).toJson());
        assertEquals(5, MapSceneSnapshot.from(List.of(hex)).tiles().getFirst().settlement());
        hex.setVisible(true); hex.getTerreno().setCodigo("not-a-known-terrain");
        var tile = MapSceneSnapshot.from(List.of(hex)).tiles().getFirst();
        assertEquals("?", tile.terrain()); assertFalse(tile.visible());
        assertEquals(0, tile.settlement()); assertEquals(0, tile.fort());
    }

    @Test
    void visibleCityExportsOnlyBoundedVisualLevels() {
        Local hex = hex("0101", "F", true);
        Cidade city = new Cidade(); city.setNome("CANARY_NAME"); city.setCodigo("CANARY_ID");
        city.setTamanho(9); city.setFortificacao(-1); hex.setCidade(city);
        var snapshot = MapSceneSnapshot.from(List.of(hex));
        assertEquals(5, snapshot.tiles().getFirst().settlement());
        assertEquals(0, snapshot.tiles().getFirst().fort());
        assertTrue(snapshot.toJson().contains("CANARY_NAME"));
        assertFalse(snapshot.toJson().contains("CANARY_ID"));
        assertFalse(snapshot.toJson().contains("owner")); assertFalse(snapshot.toJson().contains("orders"));
        assertEquals(9, city.getTamanho());
    }

    @Test
    void outputIsDeterministicAndListsCannotMutateTheSnapshot() {
        List<Local> input = new ArrayList<>(List.of(hex("0202", "E", true), hex("0101", "P", true)));
        var snapshot = MapSceneSnapshot.from(input); Collections.reverse(input);
        assertEquals(snapshot.toJson(), MapSceneSnapshot.from(input).toJson());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.tiles().clear());
    }

    @Test
    void invalidCoordinatesAreSkippedAndDuplicateCoordinatesRejected() {
        Local valid = hex("0101", null, true);
        assertEquals(1, MapSceneSnapshot.from(List.of(valid, hex("0000", "P", true), hex("bad", "P", true))).tiles().size());
        assertEquals("?", MapSceneSnapshot.from(List.of(valid)).tiles().getFirst().terrain());
        assertThrows(IllegalArgumentException.class, () -> MapSceneSnapshot.from(List.of(valid, valid)));
        assertThrows(IllegalArgumentException.class, () -> MapSceneSnapshot.from(List.of()));
    }

    @Test
    void networksFollowAllSixExistingDirectionFlagsWithoutChangingTheSource() {
        for (String coordinate : List.of("1552", "1553")) {
            Local local = hex(coordinate, "P", true);
            local.setEstrada("6632154"); local.setRio("641"); local.setRiacho("532");
            local.setPonte("62"); local.setVau("51");
            var tile = MapSceneSnapshot.from(List.of(local)).tiles().getFirst();
            assertEquals("123456", tile.roads()); assertEquals("146", tile.rivers());
            assertEquals("235", tile.streams()); assertEquals("26", tile.bridges());
            assertEquals("15", tile.crossings()); assertEquals("6632154", local.getEstrada());
            for (int direction = 1; direction <= 6; direction++) {
                assertEquals(local.isEstrada(direction), tile.roads().contains("" + direction));
                assertEquals(local.isRio(direction), tile.rivers().contains("" + direction));
                List<String> expected = coordinate.equals("1552")
                        ? List.of("1551", "1651", "1652", "1653", "1553", "1452")
                        : List.of("1452", "1552", "1653", "1554", "1454", "1453");
                assertEquals(expected.get(direction - 1), ConverterFactory.getCodigoVizinho(local, direction));
            }
        }
    }

    @Test
    void unknownTerrainDoesNotRevealNetworksButKnownHistoricalTerrainRetainsReportedFlags() {
        Local local = hex("1552", "?", true);
        local.setEstrada("123456"); local.setRio("123456"); local.setRiacho("123456");
        local.setPonte("123456"); local.setVau("123456");
        var tile = MapSceneSnapshot.from(List.of(local)).tiles().getFirst();
        assertEquals("", tile.roads() + tile.rivers() + tile.streams() + tile.bridges() + tile.crossings());
        local.getTerreno().setCodigo("P"); local.setVisible(false);
        tile = MapSceneSnapshot.from(List.of(local)).tiles().getFirst();
        assertFalse(tile.visible()); assertEquals("123456", tile.roads());
        assertEquals("123456", tile.rivers()); assertEquals("123456", tile.bridges());
    }

    @Test
    void nullAndMalformedNetworkFieldsExportOnlyTheExistingValidDirectionFlags() {
        Local local = hex("1552", "P", true);
        assertEquals("", MapSceneSnapshot.from(List.of(local)).tiles().getFirst().roads());
        local.setEstrada("0;662x;9"); local.setRio("CANARY_PRIVATE_TEXT");
        var snapshot = MapSceneSnapshot.from(List.of(local));
        assertEquals("26", snapshot.tiles().getFirst().roads());
        assertEquals("", snapshot.tiles().getFirst().rivers());
        assertFalse(snapshot.toJson().contains("CANARY")); assertTrue(snapshot.toJson().startsWith("{\"schema\":5,"));
    }

    @Test
    void hiddenOwnCityUsesTheExistingObserverRuleAndEverySuppressedFieldIsAbsent() {
        Local local = hex("1552", "P", false);
        Nacao mine = new Nacao(); mine.setCodigo("1"); mine.setNome("Known nation");
        Cidade city = new Cidade(); city.setNacao(mine); city.setNome("Private hidden city");
        city.setOculto(true); city.setTamanho(4); city.setFortificacao(3); city.setDocas(2);
        city.setCapital(true);
        local.setCidade(city);
        String denied = MapSceneSnapshot.from(List.of(local)).toJson();
        var allowed = MapSceneSnapshot.from(List.of(local), List.of(mine)).tiles().getFirst();
        assertNotNull(allowed.city()); assertTrue(allowed.city().hidden());
        assertEquals("Private hidden city", allowed.city().name()); assertEquals(2, allowed.city().docks());
        assertTrue(allowed.city().capital());
        local.setCidade(null);
        assertEquals(denied, MapSceneSnapshot.from(List.of(local)).toJson());
    }

    @Test
    void nullPlayerAndNullNationMustNeverAuthorizeHiddenCities() {
        Local local = hex("1552", "P", true);
        Cidade city = new Cidade(); city.setOculto(true); city.setNome("CANARY_HIDDEN"); city.setFortificacao(5);
        local.setCidade(city);
        World world = new World(); world.addLocal(local);
        Nacao unowned = new Nacao(); unowned.setCodigo("1");
        world.getNacoes().put("1", unowned);
        assertNull(MapSceneSnapshot.from(world).tiles().getFirst().city());
        assertNull(MapSceneSnapshot.from(List.of(local), java.util.Arrays.asList((Nacao) null)).tiles().getFirst().city());
        Partida game = new Partida(); world.setPartida(game);
        city.setNacao(unowned);
        assertFalse(MapSceneSnapshot.from(world).toJson().contains("CANARY_HIDDEN"));
        Jogador player = new Jogador(); game.setJogadorAtivo(player); unowned.setOwner(player);
        assertEquals("CANARY_HIDDEN", MapSceneSnapshot.from(world).tiles().getFirst().city().name());
    }

    @Test
    void reportedForcesRespectIndividualGroupingPreferenceWithoutStrengthOrCommanders() {
        Local local = hex("1552", "P", true);
        for (int i=0;i<3;i++) {
            Exercito army = new Exercito(); army.setTamanhoEsquadra(i==2?1:0);
            local.getExercitos().put("CANARY_ARMY_ID"+i,army);
        }
        var settings=persistenceCommons.SettingsManager.getInstance();String before=settings.getConfig("DrawAllArmyIcons","1");
        settings.setConfig("DrawAllArmyIcons","1");
        var snapshot=MapSceneSnapshot.from(List.of(local));
        assertEquals(3,snapshot.tiles().getFirst().forces().size());
        assertEquals(3,snapshot.tiles().getFirst().forces().stream().mapToInt(MapSceneSnapshot.Force::count).sum());
        assertFalse(snapshot.toJson().contains("CANARY_ARMY_ID"));
        assertThrows(UnsupportedOperationException.class,()->snapshot.tiles().getFirst().forces().clear());
        settings.setConfig("DrawAllArmyIcons","0");var grouped=MapSceneSnapshot.from(List.of(local)).tiles().getFirst().forces();
        assertEquals(1,grouped.size());assertEquals("navy",grouped.getFirst().kind());assertEquals(3,grouped.getFirst().count());
        settings.setConfig("DrawAllArmyIcons",before);
        local.setVisible(false);
        assertTrue(MapSceneSnapshot.from(List.of(local)).tiles().getFirst().forces().isEmpty());
        local.setVisible(true); local.getTerreno().setCodigo("?");
        assertTrue(MapSceneSnapshot.from(List.of(local)).tiles().getFirst().forces().isEmpty());
    }

    @Test
    void displayTextIsBoundedAndEscapedWithoutChangingTheSource() {
        Local local=hex("1552","P",true); Cidade city=new Cidade();
        String name="Água \"quoted\" \\ path\n東京 🐉";
        city.setNome(name); local.setCidade(city);
        var snapshot=MapSceneSnapshot.from(List.of(local));
        assertEquals(name,city.getNome());
        assertEquals("Água \"quoted\" \\ path 東京 🐉",snapshot.tiles().getFirst().city().name());
        assertTrue(snapshot.toJson().contains("\\\"quoted\\\"")); assertTrue(snapshot.toJson().contains("\\\\ path"));
        city.setNome("x".repeat(200));
        assertEquals(96,MapSceneSnapshot.from(List.of(local)).tiles().getFirst().city().name().length());
    }

    @Test
    void identicalNationLabelsDoNotMergeDifferentNationIdentitiesAndMalformedForcesStayUnknown() {
        Local local=hex("1552","P",true);
        for(int i=0;i<2;i++) {
            Nacao nation=new Nacao();nation.setCodigo(""+(i+1));nation.setNome("Same label");
            Exercito army=new Exercito();army.setNacao(nation);local.getExercitos().put(""+i,army);
        }
        Exercito incomplete=new Exercito();incomplete.getPelotoes().put("broken",null);local.getExercitos().put("broken",incomplete);
        var snapshot=MapSceneSnapshot.from(List.of(local));
        assertEquals(3,snapshot.tiles().getFirst().forces().size());
        assertTrue(snapshot.tiles().getFirst().forces().stream().anyMatch(f->f.kind().equals("unknown")));
        assertEquals(3,local.getExercitos().size());
    }
}
