package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.config.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Compact sidebar entry; changes apply to the next Minecraft launch. */
final class ProxyControl {
    static Button button(LauncherPaths paths, StackPane root) {
        Button button=Lang.button("proxy.title");button.setId("game-proxy-button");
        button.getStyleClass().add("sidebar-item");button.setGraphic(UiIcon.of("world",22));button.setMaxWidth(Double.MAX_VALUE);button.setMinHeight(40);
        button.setOnAction(e->show(paths,root));return button;
    }
    private static void show(LauncherPaths paths, StackPane root) {
        ComboBox<GameProxy.Type> type=new ComboBox<>();type.getItems().setAll(GameProxy.Type.values());type.setId("proxy-type");type.setMaxWidth(Double.MAX_VALUE);
        type.setConverter(new javafx.util.StringConverter<>(){
            public String toString(GameProxy.Type t){return t==GameProxy.Type.OFF?Lang.tr("proxy.off"):t==GameProxy.Type.HTTP?"HTTP CONNECT":t==GameProxy.Type.SOCKS4?"SOCKS4 / SOCKS4a":"SOCKS5";}
            public GameProxy.Type fromString(String s){return GameProxy.Type.OFF;}
        });
        TextField host=new TextField();host.setId("proxy-host");host.setPromptText("proxy.example.com");
        TextField port=new TextField();port.setId("proxy-port");port.setPromptText("1080");
        Label status=new Label();status.setWrapText(true);status.getStyleClass().add("support-note");
        try{GameProxy current=GameProxy.load(paths);type.setValue(current.type());host.setText(current.host());port.setText(current.port()==0?"":Integer.toString(current.port()));}
        catch(Exception invalid){type.setValue(GameProxy.Type.OFF);status.setText(Lang.tr("proxy.invalid"));}
        host.disableProperty().bind(type.valueProperty().isEqualTo(GameProxy.Type.OFF));port.disableProperty().bind(host.disableProperty());
        var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("proxy.title"),Lang.tr("proxy.help"));dialog.setId("game-proxy-overlay");
        dialog.row(new VBox(7,Lang.label("proxy.type"),type,Lang.label("proxy.host"),host,Lang.label("proxy.port"),port,status));
        dialog.addButton(Lang.tr("common.cancel"),false,null);
        dialog.addButton(Lang.tr("proxy.save"),true,()->{
            try{new GameProxy(type.getValue(),host.getText(),type.getValue()==GameProxy.Type.OFF?0:Integer.parseInt(port.getText().trim())).save(paths);return true;}
            catch(Exception invalid){status.setText(Lang.tr("proxy.invalid"));return false;}
        },null);dialog.show(root);
    }
}
