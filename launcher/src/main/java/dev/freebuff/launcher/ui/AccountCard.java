package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.auth.*;
import javafx.beans.binding.*;
import javafx.css.PseudoClass;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Pos;

/** Public identity and fast selection; no UUID or credential controls. */
public final class AccountCard extends VBox {
    private final BooleanBinding selected;
    private final javafx.beans.InvalidationListener avatarListener;
    public AccountCard(MicrosoftAccount account,AccountStore store,java.util.function.Consumer<String> status){
        getStyleClass().addAll("account-card","profile-card");setSpacing(18);setPrefHeight(184);
        selected=store.activeProperty().isEqualTo(account);
        Label initial=new Label(account.username.substring(0,1).toUpperCase(java.util.Locale.ROOT));initial.getStyleClass().add("account-avatar-letter");
        StackPane avatar=new StackPane(initial);avatar.getStyleClass().add("account-monogram");avatar.setMinSize(56,56);avatar.setPrefSize(56,56);avatar.setMaxSize(56,56);
        var face=new javafx.scene.image.ImageView();face.setFitWidth(48);face.setFitHeight(48);face.setSmooth(false);avatarListener=obs->{var skin=store.auth().skins().cached(account);if(skin==null){avatar.getChildren().setAll(initial);}else{var prepared=PreparedSkinAssets.cached(skin);face.setImage(prepared==null?Skins.profileHead(skin.preview(),48):prepared.head48());avatar.getChildren().setAll(face);}};store.skinRevisionProperty().addListener(new javafx.beans.WeakInvalidationListener(avatarListener));avatarListener.invalidated(null);
        Label name=new Label(account.username);name.getStyleClass().add("account-name");name.setWrapText(true);name.setTextOverrun(OverrunStyle.CLIP);name.setMaxWidth(Double.MAX_VALUE);
        Label provider=new Label(store.auth().temporarySession(account.uuid)?Lang.tr("auth.sessionOnly.badge"):"Microsoft");provider.getStyleClass().add("account-provider-small");
        Label badge=Lang.label("auth.page.active");badge.getStyleClass().add("account-active-badge");badge.visibleProperty().bind(selected);badge.managedProperty().bind(selected);
        HBox meta=new HBox(8,provider,badge);meta.setAlignment(Pos.CENTER_LEFT);
        VBox identity=new VBox(5,name,meta);identity.setMinWidth(0);HBox.setHgrow(identity,Priority.ALWAYS);
        MenuButton menu=new MenuButton();menu.setGraphic(UiIcon.of("more",20));menu.getStyleClass().add("account-menu");menu.setAccessibleText(Lang.tr("auth.page.actions"));
        MenuItem logout=new MenuItem();logout.textProperty().bind(Lang.bindingText("auth.signOut"));logout.setId("account-sign-out");logout.setOnAction(e->{
            try{store.signOut(account);status.accept(Lang.tr("auth.signedOut"));}
            catch(AuthException ex){status.accept(Lang.authError(ex));}
            catch(RuntimeException ex){status.accept(Lang.tr("auth.error.STORAGE"));}
        });MenuItem forget=new MenuItem(Lang.tr("privacy.forgetAccount"));forget.setId("account-forget-local");forget.setOnAction(e->{
            if(!(getScene().getRoot() instanceof StackPane layer))return;
            Label warning=Lang.label("privacy.forgetHint",account.username);warning.setWrapText(true);var dialog=new OverlayDialogs.Overlay().compact().header(Lang.tr("privacy.forgetAccount"),account.username).row(warning);
            dialog.setId("account-forget-confirm");dialog.addButton(Lang.tr("common.cancel"),false,null);dialog.addButton(Lang.tr("privacy.forgetAccount"),true,()->{
                var skin=store.auth().skins().cached(account);dialog.busy(true);dev.freebuff.launcher.LauncherApp.invokeAsync(()->{try{Runnable commit=store.prepareForget(account);javafx.application.Platform.runLater(()->{commit.run();PreparedSkinAssets.forget(skin);dialog.dismiss();status.accept(Lang.tr("privacy.forgotten"));});}catch(Exception failure){javafx.application.Platform.runLater(()->{dialog.busy(false);status.accept(failure instanceof AuthException auth?Lang.authError(auth):Lang.tr("history.error"));});}});return false;
            },null);dialog.show(layer);
        });menu.getItems().addAll(logout,forget);
        HBox top=new HBox(14,avatar,identity,menu);top.setAlignment(Pos.CENTER_LEFT);
        Button activate=new Button();activate.getStyleClass().addAll("action-button","account-use");activate.setMaxWidth(Double.MAX_VALUE);activate.setId("account-use");activate.textProperty().bind(Bindings.createStringBinding(()->Lang.tr(selected.get()?"auth.page.current":"auth.page.use"),selected,Lang.strings()));activate.disableProperty().bind(selected);activate.setOnAction(e->store.setActive(account));
        pseudoClassStateChanged(PseudoClass.getPseudoClass("selected-account"),selected.get());selected.addListener((o,old,value)->pseudoClassStateChanged(PseudoClass.getPseudoClass("selected-account"),value));
        Region space=new Region();VBox.setVgrow(space,Priority.ALWAYS);getChildren().addAll(top,space,activate);
    }
}
