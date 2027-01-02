package control.services.map3d;

import java.awt.Color;
import javax.swing.UIManager;
import persistenceCommons.SettingsManager;

/** Effective Swing appearance, not a pending Settings choice. Terrain lighting remains daylight. */
public record MapAppearance(boolean dark,String background,String panel,String foreground,String muted,String accent,boolean fog,boolean pastTravel,String range,String coordinate) {
    public static MapAppearance capture(){
        Color background=color("Panel.background",new Color(0xf1f2ed));
        Color foreground=color("Label.foreground",Color.BLACK);
        boolean dark=background.getRed()*.2126+background.getGreen()*.7152+background.getBlue()*.0722<128;
        Color panel=color("TextArea.background",background);
        Color muted=new Color((int)(foreground.getRed()*.8+background.getRed()*.2),
                (int)(foreground.getGreen()*.8+background.getGreen()*.2),(int)(foreground.getBlue()*.8+background.getBlue()*.2));
        return new MapAppearance(dark,MapSceneSnapshot.color(background),MapSceneSnapshot.color(panel),MapSceneSnapshot.color(foreground),
                MapSceneSnapshot.color(muted),dark?"#8fd8ff":"#235f99",SettingsManager.getInstance().isConfig("fogOfWarType","1","1"),
                java.util.Set.of("1","2").contains(SettingsManager.getInstance().getConfig("drawPcPath","1")),
                MapSceneSnapshot.color(control.MapaControler.getRangeOutlineColor()),coordinateColor());
    }
    private static String coordinateColor(){
        String hex=SettingsManager.getInstance().getConfig("MapColorCoordinate","efefef");
        return hex!=null&&hex.matches("(?i)[0-9a-f]{6}")?"#"+hex.toLowerCase(java.util.Locale.ROOT):"#efefef";
    }
    private static Color color(String key,Color fallback){Color value=UIManager.getColor(key);return value==null?fallback:value;}
    public String toJson(){return "{\"dark\":"+dark+",\"background\":"+MapSceneSnapshot.quoted(background)+",\"panel\":"+MapSceneSnapshot.quoted(panel)
            +",\"foreground\":"+MapSceneSnapshot.quoted(foreground)+",\"muted\":"+MapSceneSnapshot.quoted(muted)+",\"accent\":"+MapSceneSnapshot.quoted(accent)+",\"fog\":"+fog+",\"pastTravel\":"+pastTravel
            +",\"range\":"+MapSceneSnapshot.quoted(range)+",\"coordinate\":"+MapSceneSnapshot.quoted(coordinate)+"}";}
}
