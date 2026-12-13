package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.*;
import dev.freebuff.launcher.config.LauncherSettings.WindowState;
import javafx.animation.PauseTransition;
import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Rectangle2D;
import javafx.stage.*;
import javafx.util.Duration;
import java.util.*;

/** Normal bounds are saved after a drag settles; minimized/maximized bounds never replace them. */
public final class WindowPlacement implements AutoCloseable {
    private final Stage stage;private final SettingsStore settings;
    private WindowState normal;
    private boolean closed;
    private final PauseTransition settle=new PauseTransition(Duration.millis(350));
    private final InvalidationListener moved=ignored->schedule();
    private final ChangeListener<Boolean> preference=(o,a,b)->{if(b)schedule();else settle.stop();};
    private final javafx.event.EventHandler<WindowEvent> hiding=e->flush();
    private final javafx.event.EventHandler<WindowEvent> shown=e->{cacheInitialNormal();schedule();};
    public WindowPlacement(Stage stage,SettingsStore settings){
        this.stage=stage;this.settings=settings;
        WindowState saved=settings.windowState();
        if(settings.rememberWindowProperty().get()&&saved!=null&&saved.valid()){
            normal=fit(saved,screens());
            stage.setMinWidth(Math.min(stage.getMinWidth(),normal.width()));
            stage.setMinHeight(Math.min(stage.getMinHeight(),normal.height()));
            stage.setWidth(normal.width());stage.setHeight(normal.height());stage.setX(normal.x());stage.setY(normal.y());stage.setMaximized(normal.maximized());
        }
        settle.setOnFinished(e->flush());
        stage.xProperty().addListener(moved);stage.yProperty().addListener(moved);
        stage.widthProperty().addListener(moved);stage.heightProperty().addListener(moved);
        stage.maximizedProperty().addListener(moved);stage.iconifiedProperty().addListener(moved);stage.fullScreenProperty().addListener(moved);
        stage.showingProperty().addListener(moved);settings.rememberWindowProperty().addListener(preference);
        stage.addEventHandler(WindowEvent.WINDOW_HIDING,hiding);stage.addEventHandler(WindowEvent.WINDOW_SHOWN,shown);cacheInitialNormal();schedule();
    }
    private void cacheInitialNormal(){
        if(normal==null&&settings.rememberWindowProperty().get()&&stage.isShowing()&&!stage.isMaximized()&&!stage.isIconified()){
            WindowState current=new WindowState(stage.getX(),stage.getY(),stage.getWidth(),stage.getHeight(),false);
            if(current.valid())normal=current;
        }
    }
    private void schedule(){if(!closed&&settings.rememberWindowProperty().get())settle.playFromStart();}
    private static List<Rectangle2D> screens(){
        List<Rectangle2D> bounds=new ArrayList<>();bounds.add(Screen.getPrimary().getVisualBounds());
        for(Screen screen:Screen.getScreens())if(!bounds.contains(screen.getVisualBounds()))bounds.add(screen.getVisualBounds());
        return bounds;
    }
    static WindowState fit(WindowState saved,List<Rectangle2D> screens){
        if(saved==null||!saved.valid())return null;
        if(screens.isEmpty())screens=List.of(new Rectangle2D(0,0,1920,1080));
        Rectangle2D best=screens.getFirst();double area=0;
        for(Rectangle2D screen:screens){
            double overlap=Math.max(0,Math.min(saved.x()+saved.width(),screen.getMaxX())-Math.max(saved.x(),screen.getMinX()))
                *Math.max(0,Math.min(saved.y()+saved.height(),screen.getMaxY())-Math.max(saved.y(),screen.getMinY()));
            if(overlap>area){area=overlap;best=screen;}
        }
        double width=Math.min(best.getWidth(),Math.max(900,saved.width()));
        double height=Math.min(best.getHeight(),Math.max(600,saved.height()));
        double x=Math.max(best.getMinX(),Math.min(saved.x(),best.getMaxX()-width));
        double y=Math.max(best.getMinY(),Math.min(saved.y(),best.getMaxY()-height));
        return new WindowState(x,y,width,height,saved.maximized());
    }
    public void flush(){
        if(closed||!settings.rememberWindowProperty().get()||stage.isIconified()||stage.isFullScreen())return;
        if(!stage.isMaximized()){
            WindowState value=new WindowState(stage.getX(),stage.getY(),stage.getWidth(),stage.getHeight(),false);
            if(value.valid())normal=value;
        }
        if(normal!=null&&normal.valid())settings.saveWindowState(new WindowState(normal.x(),normal.y(),normal.width(),normal.height(),stage.isMaximized()));
    }
    @Override public void close(){
        if(closed)return;settle.stop();flush();closed=true;
        stage.xProperty().removeListener(moved);stage.yProperty().removeListener(moved);stage.widthProperty().removeListener(moved);stage.heightProperty().removeListener(moved);
        stage.maximizedProperty().removeListener(moved);stage.iconifiedProperty().removeListener(moved);stage.fullScreenProperty().removeListener(moved);stage.showingProperty().removeListener(moved);
        settings.rememberWindowProperty().removeListener(preference);stage.removeEventHandler(WindowEvent.WINDOW_HIDING,hiding);stage.removeEventHandler(WindowEvent.WINDOW_SHOWN,shown);
    }
}
