package dev.freebuff.launcher.ui;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Pos;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Bundled legal texts are available offline; canonical public copies live in docs/legal. */
final class LegalInfo {
    static final String PUBLISHER="Er_Mu1",CONTACT="erimu5460@gmail.com";
    private LegalInfo(){}
    static HBox footer(){
        Label notice=Lang.label("legal.disclaimer");notice.setWrapText(true);notice.getStyleClass().add("legal-disclaimer");notice.setMinWidth(0);HBox.setHgrow(notice,Priority.ALWAYS);
        Button open=Lang.button("legal.information");open.setId("legal-information");open.getStyleClass().add("home-text-button");open.setOnAction(e->show(open,"PRIVACY.md"));
        HBox box=new HBox(14,notice,open);box.setAlignment(Pos.CENTER_LEFT);box.getStyleClass().add("legal-footer");return box;
    }
    static FlowPane links(Node owner){
        FlowPane links=new FlowPane(8,8);
        for(String key:List.of("privacy","terms","licenses")){Button button=Lang.button("legal."+key);button.getStyleClass().add("action-button");button.setId("legal-"+key);button.setOnAction(e->show(owner,key.equals("privacy")?"PRIVACY.md":key.equals("terms")?"TERMS.md":"licenses/THIRD-PARTY-NOTICES.txt"));links.getChildren().add(button);}return links;
    }
    static void show(Node owner,String initial){
        ComboBox<String> documents=new ComboBox<>();documents.getItems().addAll("PRIVACY.md","TERMS.md","LICENSE.txt","licenses/THIRD-PARTY-NOTICES.txt","licenses/Apache-2.0.txt","licenses/MinecraftAuth-LGPL-3.0.txt","licenses/GPL-3.0.txt");documents.setCellFactory(v->documentCell());documents.setButtonCell(documentCell());documents.setMaxWidth(Double.MAX_VALUE);documents.setId("legal-document");
        TextArea text=new TextArea();text.setEditable(false);text.setWrapText(true);text.setPrefRowCount(16);text.setMinHeight(130);text.setId("legal-text");
        documents.valueProperty().addListener((o,a,b)->text.setText(read(b)));documents.setValue(initial);
        Label publisher=new Label(PUBLISHER+" · "+CONTACT);publisher.setWrapText(true);publisher.setId("legal-publisher");
        VBox body=new VBox(10,publisher,documents,text);VBox.setVgrow(text,Priority.ALWAYS);
        if(owner.getScene()!=null&&owner.getScene().getRoot() instanceof StackPane layer){var dialog=new OverlayDialogs.Overlay().compact().wide().header(Lang.tr("legal.information"),Lang.tr("legal.disclaimer")).row(body);dialog.setId("legal-overlay");dialog.addButton(Lang.tr("common.close"),false,null);dialog.show(layer);}
        else{Dialog<Void> dialog=new Dialog<>();dialog.setTitle(Lang.tr("legal.information"));if(owner.getScene()!=null)dialog.initOwner(owner.getScene().getWindow());dialog.getDialogPane().setContent(body);dialog.setResizable(true);dialog.getDialogPane().setPrefWidth(740);if(owner.getScene()!=null)Theme.styleDialog(dialog.getDialogPane(),owner.getScene());dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);dialog.show();}
    }
    private static ListCell<String> documentCell(){return new ListCell<>(){protected void updateItem(String name,boolean empty){super.updateItem(name,empty);setText(empty||name==null?null:switch(name){case "PRIVACY.md"->Lang.tr("legal.privacy");case "TERMS.md"->Lang.tr("legal.terms");case "LICENSE.txt"->"MIT · Centuria";case "licenses/THIRD-PARTY-NOTICES.txt"->Lang.tr("legal.licenses");default->name.substring(name.lastIndexOf('/')+1).replace(".txt","");});}};}
    private static String read(String name){
        if(name==null||name.contains(".."))return "";
        try(InputStream in=LegalInfo.class.getResourceAsStream("/legal/"+name)){if(in==null)return Lang.tr("legal.unavailable");return new String(in.readNBytes(256*1024),StandardCharsets.UTF_8);}
        catch(IOException failure){return Lang.tr("legal.unavailable");}
    }
}
