package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.auth.AccountStore;
import dev.freebuff.launcher.auth.MicrosoftAccount;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;

/**
 * The global top-right account widget, visible on every tab: the active
 * account's skin head, the username and a dropdown arrow. Clicking opens a
 * quick-switch popup listing all saved accounts (activate with one click)
 * plus a shortcut to the Account tab. Updates live from
 * {@link AccountStore#activeProperty()}.
 */
public final class AccountWidget extends HBox {

    private final AccountStore store;
    private final Runnable openAccountTab;

    private final ImageView head = new ImageView();
    private final Label name = new Label();

    public AccountWidget(AccountStore store, Runnable openAccountTab) {
        this.store = store;
        this.openAccountTab = openAccountTab;

        getStyleClass().add("account-widget");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(8);

        this.head.setFitWidth(24);
        this.head.setFitHeight(24);
        this.head.setSmooth(false);
        this.name.getStyleClass().add("account-widget-name");

        Label arrow = new Label("\u25BE");
        arrow.getStyleClass().add("account-widget-arrow");

        getChildren().addAll(this.head, this.name, arrow);

        setOnMouseClicked(e -> showQuickSwitchMenu());

        this.store.activeProperty().addListener((obs, old, account) ->
                Platform.runLater(this::update));
        store.skinRevisionProperty().addListener((o,a,b)->update());
        update();
    }

    private void update() {
        MicrosoftAccount active = this.store.active();
        this.head.imageProperty().unbind();
        if (active == null) {
            this.head.setImage(Skins.steveHead(24));
            this.name.setText("\u2014");
            if (!this.name.getStyleClass().contains("muted")) {
                this.name.getStyleClass().add("muted");
            }
            return;
        }
        this.name.getStyleClass().remove("muted");
        this.name.setText(active.username);
        var skin=store.auth().skins().cached(active);var prepared=PreparedSkinAssets.cached(skin);this.head.setImage(prepared!=null?prepared.head24():skin==null?Skins.steveHead(24):Skins.profileHead(skin.preview(),24));
    }

    /** Rebuilt on every open so entries and localization stay current. */
    private void showQuickSwitchMenu() {
        ContextMenu menu = new ContextMenu();
        menu.getStyleClass().add("account-menu");
        for (MicrosoftAccount account : this.store.accounts()) {
            boolean isActive = account == this.store.active();
            MenuItem item = new MenuItem((isActive ? "\u2713  " : "") + account.username);
            item.getStyleClass().add("account-menu-item");
            item.setDisable(isActive);
            item.setOnAction(e -> this.store.setActive(account));
            menu.getItems().add(item);
        }
        menu.getItems().add(new SeparatorMenuItem());
        MenuItem manage = new MenuItem(Lang.tr("auth.accountsTitle"));
        manage.setOnAction(e -> this.openAccountTab.run());
        menu.getItems().add(manage);
        menu.show(this, javafx.geometry.Side.BOTTOM, 0, 4);
    }
}
