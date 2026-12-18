package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.auth.*;
import javafx.collections.ListChangeListener;
import javafx.geometry.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/** Focused account selection; protocol details stay out of the primary UI. */
public final class AccountView extends VBox {
    private final AccountStore store;
    private AccountSkinPane studio;
    private final javafx.collections.ObservableList<MicrosoftAccount> profiles;
    private final VBox body=new VBox(20);
    private final FlowPane cards=new FlowPane(16,16);
    private final HBox headerActions=new HBox(12);
    private final Label status=new Label(),count=new Label();
    private final Button login=Lang.button("auth.signIn");
    public AccountView(AccountStore store){
        this.store=store;this.profiles=store.accounts();getStyleClass().addAll("view","accounts-page");setPadding(new Insets(24));setSpacing(22);
        Label title=Lang.label("auth.accountsTitle");title.getStyleClass().add("view-title");
        count.getStyleClass().add("account-count");count.setId("account-count");
        Region spring=new Region();HBox.setHgrow(spring,Priority.ALWAYS);
        HBox header=new HBox(12,title,count,spring,headerActions);header.setAlignment(Pos.CENTER_LEFT);headerActions.setAlignment(Pos.CENTER_RIGHT);
        login.setId("microsoft-sign-in");login.setOnAction(e->new AddAccountDialog(store,getScene().getWindow()).showAndCreate());
        body.setFillWidth(true);body.setMaxWidth(Double.MAX_VALUE);
        cards.getStyleClass().add("account-grid");cards.setMaxWidth(1100);cards.widthProperty().addListener((o,old,width)->layoutCards());
        ScrollPane scroll=new ScrollPane(body);scroll.setFitToWidth(true);scroll.setFitToHeight(true);scroll.setMinHeight(0);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);scroll.getStyleClass().add("card-scroller");SmoothScroll.install(scroll);VBox.setVgrow(scroll,Priority.ALWAYS);
        status.setWrapText(true);status.getStyleClass().add("support-note");status.setId("account-status");status.managedProperty().bind(status.textProperty().isNotEmpty());status.visibleProperty().bind(status.managedProperty());
        getChildren().addAll(header,scroll,status);
        store.activeProperty().addListener((o,a,b)->{if(studio!=null)studio.setAccount(b);});
        profiles.addListener((ListChangeListener<MicrosoftAccount>)c->rebuild());Lang.languageProperty().addListener((o,a,b)->rebuild());rebuild();
    }
    private void rebuild(){
        if(login.getParent() instanceof Pane old)old.getChildren().remove(login);
        body.getChildren().clear();cards.getChildren().clear();headerActions.getChildren().clear();
        boolean empty=store.accounts().isEmpty();count.setText(Integer.toString(store.accounts().size()));count.setVisible(!empty);count.setManaged(!empty);
        status.setText(store.accounts().stream().anyMatch(a->store.auth().temporarySession(a.uuid))?Lang.tr("auth.sessionOnly.help"):"");
        if(empty){
            body.setAlignment(Pos.CENTER);Lang.bind(login,"auth.signIn");login.getStyleClass().setAll("button","install-button","account-connect-button");login.setGraphic(microsoftMark(18));
            if(studio!=null)studio.setAccount(null);
            body.getChildren().add(welcome());
        }else{
            body.setAlignment(Pos.TOP_CENTER);Lang.bind(login,"auth.page.add");login.getStyleClass().setAll("button","action-button","account-add-button");login.setGraphic(UiIcon.of("account",18));headerActions.getChildren().add(login);
            for(var account:store.accounts())cards.getChildren().add(new AccountCard(account,store,status::setText));
            if(studio==null){studio=new AccountSkinPane(store,()->(StackPane)getScene().getRoot());studio.setMaxWidth(1100);}
            studio.setAccount(store.active());
            Label saved=Lang.label("studio.accounts");saved.getStyleClass().add("section-title");
            body.getChildren().addAll(studio,saved,cards);javafx.application.Platform.runLater(this::layoutCards);
        }
    }
    private HBox welcome(){
        Label provider=new Label("Microsoft",microsoftMark(16));provider.getStyleClass().add("account-provider");provider.setGraphicTextGap(8);
        Label heading=Lang.label("auth.page.welcome");heading.getStyleClass().add("account-welcome-title");heading.setWrapText(true);
        Label help=Lang.label("auth.page.welcomeHelp");help.getStyleClass().add("account-welcome-help");help.setWrapText(true);
        VBox copy=new VBox(14,provider,heading,help,login);copy.setAlignment(Pos.CENTER_LEFT);copy.setMinWidth(0);HBox.setHgrow(copy,Priority.ALWAYS);
        StackPane artwork=illustration();artwork.visibleProperty().bind(widthProperty().greaterThan(780));artwork.managedProperty().bind(artwork.visibleProperty());
        HBox welcome=new HBox(36,copy,artwork);welcome.setAlignment(Pos.CENTER_LEFT);welcome.setMinHeight(340);welcome.setPrefHeight(360);welcome.setMaxHeight(420);welcome.setMaxWidth(1100);welcome.getStyleClass().add("account-welcome");welcome.setId("account-welcome");return welcome;
    }
    private static StackPane illustration(){
        Region back=new Region();back.getStyleClass().add("account-art-back");back.setPrefSize(168,194);back.setMaxSize(168,194);back.setRotate(9);back.setTranslateX(20);
        StackPane portrait=new StackPane(UiIcon.of("account",66));portrait.getStyleClass().add("account-art-portrait");portrait.setMinSize(104,104);portrait.setMaxSize(104,104);
        Region line=new Region();line.getStyleClass().add("account-art-line");line.setMinHeight(7);line.setPrefWidth(84);line.setMaxWidth(84);
        VBox front=new VBox(18,portrait,line);front.setAlignment(Pos.CENTER);front.getStyleClass().add("account-art-front");front.setMaxSize(168,194);front.setPrefSize(168,194);front.setRotate(-5);
        StackPane art=new StackPane(back,front);art.setMinSize(220,230);art.setPrefSize(220,230);art.setMaxSize(220,230);art.setMouseTransparent(true);art.setId("account-illustration");return art;
    }
    static GridPane microsoftMark(double size){
        GridPane mark=new GridPane();mark.add(UiIcon.of("account",size),0,0);mark.setMinSize(size,size);mark.setMaxSize(size,size);mark.setMouseTransparent(true);return mark;
    }
    public void onShown(){if(studio!=null){studio.setAccount(store.active());studio.onShown();}}
    public void onHidden(){if(studio!=null)studio.onHidden();}
    private void layoutCards(){
        double width=cards.getWidth();if(width<=0)return;int columns=width>=650?2:1;double size=Math.floor((width-(columns-1)*16)/columns)-1;
        for(var node:cards.getChildren())if(node instanceof Region card){card.setMinWidth(0);card.setPrefWidth(size);card.setMaxWidth(size);}
    }
}
