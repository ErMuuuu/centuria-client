package dev.freebuff.launcher.ui;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;

/** Uses the native checkbox behavior/accessibility with a sliding, fixed-width thumb. */
final class ModStateSwitch extends CheckBox {
    private final DoubleProperty position=new SimpleDoubleProperty();
    private Node thumb;
    private boolean entering;

    ModStateSwitch(boolean enabled) {
        getStyleClass().add("mod-state-switch");
        setSelected(enabled);
        position.set(enabled?1:0);
        position.addListener((o,a,b)->paint());
        selectedProperty().addListener((o,a,b)->UiMotion.switchTo(this,position,b?1:0,true));
        skinProperty().addListener((o,a,b)->thumb=null);
        sceneProperty().addListener((o,a,b)->{
            if(b==null)UiMotion.cancel(this);
            else if(entering){entering=false;UiMotion.switchTo(this,position,isSelected()?1:0,true);}
        });
    }

    void animateFrom(boolean previous) {
        if(previous==isSelected()||!UiMotion.allowed(this))return;
        position.set(previous?1:0);
        if(getScene()==null)entering=true;
        else UiMotion.switchTo(this,position,isSelected()?1:0,true);
    }

    private void paint() {
        if(thumb==null)thumb=lookup(".mark");
        if(thumb!=null)thumb.setTranslateX(-6+12*position.get());
    }

    @Override protected void layoutChildren(){super.layoutChildren();paint();}
}
