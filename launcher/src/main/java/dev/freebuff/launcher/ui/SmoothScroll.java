package dev.freebuff.launcher.ui;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.util.Duration;

final class SmoothScroll {
    private SmoothScroll() { }

    static void install(ScrollPane pane) {
        Timeline animation = new Timeline();
        double[] target = {0};
        pane.sceneProperty().addListener((o,old,scene)->{if(scene==null)animation.stop();});
        pane.addEventFilter(ScrollEvent.SCROLL, event -> {
            // Leave the skin viewport its modified-wheel zoom gesture.
            if(event.isControlDown()&&event.getTarget() instanceof javafx.scene.Node scrollTarget)for(var node=scrollTarget;node!=null&&node!=pane;node=node.getParent())if(node instanceof SkinPreview3D)return;
            if(!UiMotion.allowed(pane)){animation.stop();return;}
            if (event.isDirect() || event.isInertia() || event.getDeltaY() == 0 || pane.getContent() == null) { return; }
            double overflow = pane.getContent().getLayoutBounds().getHeight() - pane.getViewportBounds().getHeight();
            if (overflow <= 0) { return; }
            if (animation.getStatus() != javafx.animation.Animation.Status.RUNNING) { target[0] = pane.getVvalue(); }
            target[0] = Math.max(0, Math.min(1, target[0] - event.getDeltaY() * 1.6 / overflow));
            animation.stop();
            animation.getKeyFrames().setAll(new KeyFrame(Duration.millis(160),
                    new KeyValue(pane.vvalueProperty(), target[0], Interpolator.EASE_OUT)));
            animation.play();
            event.consume();
        });
    }
}