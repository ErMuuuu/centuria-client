package dev.freebuff.launcher.ui;

import dev.freebuff.launcher.LauncherApp;
import dev.freebuff.launcher.auth.*;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.input.*;

/** Three clear device-code steps; the authentication backend and security gates stay unchanged. */
public final class AddAccountDialog extends Dialog<MicrosoftAccount> {
    private final AccountStore store;
    private final MicrosoftAuthService.LoginAttempt attempt=new MicrosoftAuthService.LoginAttempt();
    private final Label status=new Label(Lang.tr("auth.ui.preparing")),code=new Label();
    private final Label title=Lang.label("auth.ui.title"),subtitle=Lang.label("auth.ui.subtitle");
    private final Label codePlaceholder=new Label("•••• ••••");
    private final ProgressIndicator spinner=new ProgressIndicator();
    private final Button browser=Lang.button("auth.ui.openBrowser"),copy=Lang.button("auth.ui.copy");
    private final VBox firstStep=new VBox(8),secondStep=new VBox(8),stateBox=new VBox(8),body=new VBox(16);
    private final ScrollPane scroll=new ScrollPane(body);
    private final javafx.animation.PauseTransition copyFeedback=new javafx.animation.PauseTransition(javafx.util.Duration.seconds(1.5));
    private MicrosoftAuthService.DeviceCode device;
    private boolean failed,started,resizePending,stylePending;
    private final javafx.beans.InvalidationListener themeListener=observable->requestStyle();

    public AddAccountDialog(AccountStore store){this(store,null);}
    public AddAccountDialog(AccountStore store,javafx.stage.Window owner){
        if(owner!=null)initOwner(owner);
        this.store=store;setTitle(Lang.tr("auth.signIn"));setResultConverter(button->null);setResizable(true);
        DialogPane pane=getDialogPane();pane.getStyleClass().add("microsoft-dialog");
        pane.getButtonTypes().add(ButtonType.CANCEL);pane.setPrefWidth(500);
        pane.setMinWidth(390);
        title.getStyleClass().add("auth-title");title.setId("auth-heading");title.setWrapText(true);
        subtitle.getStyleClass().add("auth-subtitle");subtitle.setWrapText(true);
        VBox heading=new VBox(5,title,subtitle);heading.setMinWidth(0);
        GridPane mark=new GridPane();mark.add(UiIcon.of("account",28),0,0);
        HBox header=new HBox(14,mark,heading);header.setAlignment(javafx.geometry.Pos.CENTER_LEFT);HBox.setHgrow(heading,Priority.ALWAYS);
        Label codeHeading=Lang.label("auth.ui.codeTitle");codeHeading.getStyleClass().add("auth-code-heading");
        code.setId("auth-device-code");code.getStyleClass().add("auth-device-code");code.setAccessibleText("Microsoft device code");code.setVisible(false);
        codePlaceholder.getStyleClass().add("auth-code-placeholder");
        StackPane codeHost=new StackPane(codePlaceholder,code);codeHost.setAlignment(javafx.geometry.Pos.CENTER_LEFT);codeHost.setMinWidth(0);HBox.setHgrow(codeHost,Priority.ALWAYS);
        copy.setId("auth-copy-code");copy.getStyleClass().add("action-button");copy.setMinHeight(40);copy.setDisable(true);
        HBox codeRow=new HBox(12,codeHost,copy);codeRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        Label codeHelp=Lang.label("auth.ui.codeHelp");codeHelp.getStyleClass().add("auth-subtitle");codeHelp.setWrapText(true);
        secondStep.getChildren().setAll(codeHeading,codeRow,codeHelp);secondStep.setSpacing(10);secondStep.getStyleClass().add("auth-code-box");
        browser.setId("auth-open-browser");browser.getStyleClass().add("install-button");browser.setMaxWidth(Double.MAX_VALUE);browser.setMinHeight(48);browser.setDisable(true);browser.setDefaultButton(true);
        firstStep.getChildren().setAll(browser);
        spinner.setPrefSize(16,16);spinner.setMaxSize(16,16);spinner.managedProperty().bind(spinner.visibleProperty());
        status.setId("auth-status");status.setWrapText(true);status.setMinHeight(Region.USE_PREF_SIZE);status.setMaxWidth(Double.MAX_VALUE);status.getStyleClass().add("auth-subtitle");HBox.setHgrow(status,Priority.ALWAYS);
        HBox progress=new HBox(9,spinner,status);progress.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        stateBox.getChildren().setAll(progress);stateBox.getStyleClass().add("auth-status-box");
        Label privacy=Lang.label("auth.ui.privacy");privacy.getStyleClass().add("auth-privacy");privacy.setWrapText(true);
        body.getChildren().setAll(header,secondStep,firstStep,stateBox,privacy,LegalInfo.links(pane));body.setSpacing(20);body.setFillWidth(true);body.getStyleClass().add("auth-body");
        for(VBox step:new VBox[]{firstStep,secondStep})step.managedProperty().bind(step.visibleProperty());
        scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);scroll.getStyleClass().addAll("card-scroller","auth-scroll");
        scroll.setPrefViewportWidth(440);scroll.setPrefViewportHeight(390);pane.setContent(scroll);SmoothScroll.install(scroll);
        browser.setOnAction(e->{if(device!=null)try{dev.freebuff.launcher.util.DesktopIntegration.browse(device.verificationUri());}catch(Exception ex){status.setText(Lang.tr("auth.browserHelp",device.verificationUri()));}});
        copy.setOnAction(e->{
            if(device==null)return;ClipboardContent content=new ClipboardContent();content.putString(device.userCode());Clipboard.getSystemClipboard().setContent(content);
            copy.textProperty().unbind();copy.setText(Lang.tr("auth.ui.copied"));
            copyFeedback.stop();copyFeedback.setOnFinished(done->{if(isShowing())Lang.bind(copy,"auth.ui.copy");});copyFeedback.playFromStart();
        });
        status.textProperty().addListener((o,old,value)->requestResize());code.textProperty().addListener((o,old,value)->requestResize());
        setOnShown(e->{
            styleFromOwner();UiMotion.install(pane,UiMotion.settings(getOwner()));UiMotion.enter(pane,UiMotion.settings(getOwner()));
            if(getOwner()!=null){
                getOwner().getScene().getRoot().styleProperty().addListener(themeListener);
                getOwner().getScene().getRoot().getStyleClass().addListener(themeListener);
                getOwner().getScene().getStylesheets().addListener(themeListener);
            }
            Button cancel=(Button)pane.lookupButton(ButtonType.CANCEL);cancel.setText(Lang.tr("accounts.cancel"));cancel.getStyleClass().add("action-button");
            requestResize();if(started)return;started=true;
            LauncherApp.invokeAsync(()->{
                try{
                    MicrosoftAccount account=store.auth().signIn(attempt,
                        prompt->Platform.runLater(()->{
                            if(!isShowing()||failed)return;device=prompt;code.setText(prompt.userCode());code.setVisible(true);codePlaceholder.setVisible(false);browser.setDisable(false);copy.setDisable(false);
                            status.setText(Lang.tr("auth.ui.waitBrowser"));
                        }),
                        stage->Platform.runLater(()->{if(isShowing()&&!failed)status.setText(Lang.tr("auth.ui.verifying"));}));
                    Platform.runLater(()->{try{store.register(account);setResult(account);close();}catch(RuntimeException ex){showFailure("auth.ui.failed","auth.error.STORAGE");}});
                }catch(AuthException ex){Platform.runLater(()->showFailure("auth.ui.failed",null,Lang.authError(ex)));}
                catch(RuntimeException ex){Platform.runLater(()->showFailure("auth.ui.failed","auth.error.INVALID_RESPONSE"));}
            });
        });
        setOnCloseRequest(e->{if(!failed&&getResult()==null&&!attempt.cancel()&&attempt.completed())e.consume();});
        setOnHidden(e->{
            attempt.cancel();copyFeedback.stop();UiMotion.cancel(pane);
            if(getOwner()!=null){
                getOwner().getScene().getRoot().styleProperty().removeListener(themeListener);
                getOwner().getScene().getRoot().getStyleClass().removeListener(themeListener);
                getOwner().getScene().getStylesheets().removeListener(themeListener);
            }
            if(device!=null&&device.userCode().equals(Clipboard.getSystemClipboard().getString()))Clipboard.getSystemClipboard().clear();
            device=null;code.setText("");
        });
    }
    private void showFailure(String heading,String messageKey){showFailure(heading,messageKey,null);}
    private void showFailure(String heading,String messageKey,String message){
        failed=true;
        if(device!=null&&device.userCode().equals(Clipboard.getSystemClipboard().getString()))Clipboard.getSystemClipboard().clear();
        device=null;code.setText("");browser.setDisable(true);copy.setDisable(true);
        firstStep.setVisible(false);secondStep.setVisible(false);spinner.setVisible(false);
        title.textProperty().unbind();title.setText(Lang.tr(heading));
        subtitle.textProperty().unbind();subtitle.setText(Lang.tr("auth.ui.notAdded"));
        stateBox.getStyleClass().add("auth-error");
        status.setText(message==null?Lang.tr(messageKey):message);
        ((Button)getDialogPane().lookupButton(ButtonType.CANCEL)).setText(Lang.tr("auth.ui.close"));
        scroll.setVvalue(0);requestResize();
    }
    private void requestResize(){if(resizePending)return;resizePending=true;Platform.runLater(()->{resizePending=false;resizeToContent();});}
    private void resizeToContent(){
        if(!isShowing()||getDialogPane().getScene()==null)return;
        double available=getOwner()==null?javafx.stage.Screen.getPrimary().getVisualBounds().getHeight()-180:getOwner().getHeight()-130;
        getDialogPane().applyCss();
        double width=scroll.getViewportBounds().getWidth();
        double height=Math.ceil(body.prefHeight(Math.max(340,width>0?width:scroll.getWidth()-24)))+8;
        scroll.setPrefViewportHeight(Math.min(Math.max(260,available),height));
        getDialogPane().getScene().getWindow().sizeToScene();
    }
    private void requestStyle(){if(stylePending)return;stylePending=true;Platform.runLater(()->{stylePending=false;if(isShowing()){styleFromOwner();requestResize();}});}
    private void styleFromOwner(){
        Theme.styleDialog(getDialogPane(),getOwner()==null?getDialogPane().getScene():getOwner().getScene());
        if(getDialogPane().getScene()!=null&&getDialogPane().getScene().getWindow() instanceof javafx.stage.Stage stage)WindowsTitleBar.apply(stage,!getDialogPane().getStyleClass().contains("light"));
    }
    public MicrosoftAccount showAndCreate(){
        if(getOwner()==null){var owner=javafx.stage.Window.getWindows().stream().filter(w->w.isShowing()&&w.getScene()!=null&&!(w.getScene().getRoot() instanceof DialogPane)).findFirst();owner.ifPresent(this::initOwner);}
        return showAndWait().orElse(null);
    }
}
