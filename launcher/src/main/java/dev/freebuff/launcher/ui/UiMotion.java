package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.config.SettingsStore;
import javafx.animation.*;
import javafx.scene.*;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.CheckBox;
import javafx.beans.property.DoubleProperty;
import javafx.event.ActionEvent;
import javafx.scene.input.MouseEvent;
import javafx.stage.Window;
import javafx.util.Duration;

/** Short, interruptible feedback only: no perpetual animation or layout-size changes. */
final class UiMotion {
    private static final Object SETTINGS=new Object(),STATE=new Object(),ANIMATION=new Object(),SWITCH_ANIMATION=new Object(),SWITCH_POSITION=new Object();
    private static final Interpolator SOFT=Interpolator.SPLINE(0.2,0.75,0.25,1);
    private static final class SystemMotion { static final boolean ENABLED=systemAnimations(); }
    private UiMotion(){}
    private interface SystemPreferences extends com.sun.jna.win32.StdCallLibrary {
        boolean SystemParametersInfoW(int action,int parameter,com.sun.jna.ptr.IntByReference value,int flags);
    }
    private static boolean systemAnimations(){
        if(!System.getProperty("os.name","").toLowerCase(java.util.Locale.ROOT).startsWith("windows"))return true;
        try{
            var api=com.sun.jna.Native.load("user32",SystemPreferences.class,com.sun.jna.win32.W32APIOptions.UNICODE_OPTIONS);
            var value=new com.sun.jna.ptr.IntByReference(1);
            return !api.SystemParametersInfoW(0x1042,0,value,0)||value.getValue()!=0;
        }catch(RuntimeException|LinkageError unavailable){return true;}
    }
    static SettingsStore settings(Window window){
        return window==null||window.getScene()==null?null:settings(window.getScene().getRoot());
    }
    private static SettingsStore settings(Node node){
        for(Node current=node;current!=null;current=current.getParent()){
            Object value=current.getProperties().get(SETTINGS);if(value instanceof SettingsStore store)return store;
        }
        if(node.getScene()!=null&&node.getScene().getRoot()!=node){
            Object value=node.getScene().getRoot().getProperties().get(SETTINGS);if(value instanceof SettingsStore store)return store;
        }
        return null;
    }
    static boolean allowed(Node node){return allowed(settings(node));}
    private static boolean allowed(SettingsStore settings){return (settings==null||!settings.reducedMotion())&&SystemMotion.ENABLED;}
    static void install(Node root,SettingsStore settings){
        if(settings!=null)root.getProperties().put(SETTINGS,settings);
        if(root.getProperties().containsKey(STATE))return;
        MotionState state=new MotionState(root,settings);root.getProperties().put(STATE,state);
    }
    private static final class MotionState {
        final Node root;ButtonBase pressed;
        final javafx.beans.InvalidationListener preference;
        javafx.scene.Scene scene;Window window;
        final javafx.beans.value.ChangeListener<Boolean> focus=(o,old,focused)->{if(!focused)release(false);};
        final javafx.beans.value.ChangeListener<Window> windowChanged=(o,old,next)->attachWindow(next);
        MotionState(Node root,SettingsStore settings){
            this.root=root;
            preference=ignored->{if(!allowed(root)){release(false);cancelTree(root);}};
            root.addEventFilter(MouseEvent.MOUSE_PRESSED,event->{
                if(!owns(event.getTarget())||!allowed(root)||event.getButton()!=javafx.scene.input.MouseButton.PRIMARY)return;
                Node target=event.getTarget() instanceof Node node?node:null;
                while(target!=null&&target!=root&&!(target instanceof ButtonBase))target=target.getParent();
                if(target instanceof ButtonBase button&&!button.isDisabled()){
                    release(false);pressed=button;scale(button,0.975);
                }
            });
            root.addEventFilter(MouseEvent.MOUSE_RELEASED,event->{if(owns(event.getTarget()))release(true);});
            root.addEventFilter(ActionEvent.ACTION,event->{
                if(owns(event.getTarget())&&allowed(root)&&event.getTarget() instanceof ButtonBase button&&!button.isDisabled()){
                    button.setScaleX(Math.min(button.getScaleX(),0.985));button.setScaleY(Math.min(button.getScaleY(),0.985));scale(button,1);
                }
            });
            root.sceneProperty().addListener((o,old,next)->attachScene(next));
            attachScene(root.getScene());
            if(settings!=null)settings.reducedMotionProperty().addListener(new javafx.beans.WeakInvalidationListener(preference));
        }
        boolean owns(Object target){
            for(Node node=target instanceof Node n?n:null;node!=null;node=node.getParent())
                if(node.getProperties().containsKey(STATE))return node==root;
            return false;
        }
        void attachScene(javafx.scene.Scene next){
            if(scene!=null)scene.windowProperty().removeListener(windowChanged);
            scene=next;if(scene!=null)scene.windowProperty().addListener(windowChanged);
            attachWindow(scene==null?null:scene.getWindow());if(scene==null)release(false);
        }
        void attachWindow(Window next){
            if(window!=null)window.focusedProperty().removeListener(focus);
            window=next;if(window!=null)window.focusedProperty().addListener(focus);
        }
        void release(boolean animate){
            ButtonBase button=pressed;pressed=null;if(button==null)return;
            if(animate&&allowed(root))scale(button,1);else{cancel(button);button.setScaleX(1);button.setScaleY(1);}
        }
    }
    private static void scale(Node node,double value){
        cancelAnimation(node);
        ScaleTransition animation=new ScaleTransition(Duration.millis(value==1?155:90),node);
        animation.setToX(value);animation.setToY(value);animation.setInterpolator(SOFT);
        play(node,animation);
    }
    static void switchTo(CheckBox node,DoubleProperty position,double target,boolean animate){
        Object old=node.getProperties().remove(SWITCH_ANIMATION);if(old instanceof Animation animation)animation.stop();
        node.getProperties().put(SWITCH_POSITION,position);
        if(!animate||!allowed(node)){position.set(target);return;}
        Timeline animation=new Timeline(new KeyFrame(Duration.millis(170),new KeyValue(position,target,SOFT)));
        node.getProperties().put(SWITCH_ANIMATION,animation);
        animation.setOnFinished(e->{if(node.getProperties().get(SWITCH_ANIMATION)==animation)node.getProperties().remove(SWITCH_ANIMATION);});
        animation.play();
    }
    static ParallelTransition enter(Node node,SettingsStore settings){
        cancel(node);
        if(!allowed(settings))return null;
        node.setOpacity(0.94);node.setTranslateY(4);
        FadeTransition fade=new FadeTransition(Duration.millis(130),node);fade.setToValue(1);
        TranslateTransition move=new TranslateTransition(Duration.millis(130),node);move.setToY(0);move.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition animation=new ParallelTransition(fade,move);play(node,animation);return animation;
    }
    private static void play(Node node,Animation animation){
        node.getProperties().put(ANIMATION,animation);
        animation.setOnFinished(e->{if(node.getProperties().get(ANIMATION)==animation){node.getProperties().remove(ANIMATION);node.setOpacity(1);node.setTranslateY(0);}});
        animation.play();
    }
    private static void cancelAnimation(Node node){
        Object value=node.getProperties().remove(ANIMATION);if(value instanceof Animation animation)animation.stop();
    }
    static void cancel(Node node){cancelAnimation(node);
        Object motion=node.getProperties().remove(SWITCH_ANIMATION);if(motion instanceof Animation animation)animation.stop();
        Object position=node.getProperties().get(SWITCH_POSITION);if(position instanceof DoubleProperty value&&node instanceof CheckBox checkbox)value.set(checkbox.isSelected()?1:0);
node.setOpacity(1);node.setTranslateY(0);node.setScaleX(1);node.setScaleY(1);}
    private static void cancelTree(Node node){
        if(node.getProperties().containsKey(ANIMATION)||node.getProperties().containsKey(SWITCH_ANIMATION))cancel(node);
        if(node instanceof Parent parent)for(Node child:parent.getChildrenUnmodifiable())cancelTree(child);
    }
}
