package dev.freebuff.launcher.ui;
import dev.freebuff.launcher.game.LoaderCatalog;
import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.scene.shape.*;import javafx.scene.Group;
/** Small vector identities, no external logo downloads and no font glyph dependency. */
final class LoaderBadge {
 static StackPane icon(String id,double size){
  var kind=LoaderCatalog.get(id);String[] paths=switch(kind.symbol()){
   case "fabric"->new String[]{"M8 3 L20 15 L12 23 L0 11 Z M5 6 L17 18 M15 2 L21 8 L18 11"};
   case "forge"->new String[]{"M2 5 H22 L19 11 H14 V16 L19 20 H5 L10 16 V11 H5 Z M8 2 H17"};
   case "fox"->new String[]{"M3 3 L9 7 H15 L21 3 L20 14 L16 20 L12 23 L8 20 L4 14 Z M5 12 L9 13 M19 12 L15 13 M10 17 L12 19 L14 17"};
   case "bta"->new String[]{"M8 3 L20 15 L12 23 L0 11 Z M5 6 L17 18 M15 2 L21 8 L18 11","M9 9 L16 12 L12 16 Z"};
   case "agent"->new String[]{"M4 18 L16 6 L20 10 L8 22 Z M2 23 L5 20 M13 3 L22 12 M18 2 L22 6 M16 13 L12 9"};
   case "feather"->new String[]{"M4 22 L19 3 C24 8 18 18 10 17 Z M8 18 L14 10 M11 13 L17 13 M7 19 L14 19"};
   case "modloader"->new String[]{"M2 19 V5 H6 L9 10 L12 5 H16 V15 H22 V19 H12 V11 L9 16 L6 11 V19 Z"};
   case "nil"->new String[]{"M17 3 L7 23 M18 12 C18 22 6 22 6 12 C6 2 18 2 18 12 Z"};
   case "bird"->new String[]{"M21 3 C9 1 5 12 11 18 L19 21 L16 14 L22 11 L17 9 Z M10 18 L7 23 M3 11 L7 13 M17 5 H17.1"};
   case "quilt"->new String[]{"M2 2 H10 V10 H2 Z M14 2 H22 V10 H14 Z M2 14 H10 V22 H2 Z M18 13 L23 18 L18 23 L13 18 Z"};
   default->new String[]{"M12 2 L22 7 V18 L12 23 L2 18 V7 Z M2 7 L12 12 L22 7 M12 12 V23"};
  };
  Group group=new Group();for(String path:paths){SVGPath svg=new SVGPath();svg.setContent(path);svg.setFill(null);svg.setStyle("-loader-accent: "+kind.color()+";");svg.getStyleClass().add("loader-stroke");svg.setStrokeWidth(1.7);svg.setStrokeLineCap(StrokeLineCap.ROUND);svg.setStrokeLineJoin(StrokeLineJoin.ROUND);group.getChildren().add(svg);}group.setScaleX(size/24);group.setScaleY(size/24);
  StackPane node=new StackPane(group);node.setMinSize(size,size);node.setPrefSize(size,size);node.setMaxSize(size,size);node.setMouseTransparent(true);node.getStyleClass().add("loader-icon");return node;
 }
 static Label of(String id){var kind=LoaderCatalog.get(id);Label badge=new Label(kind.title(),icon(id,14));badge.getStyleClass().addAll("loader-badge","loader-"+kind.id());badge.setStyle("-loader-accent: "+kind.color()+";");badge.setGraphicTextGap(5);badge.setAccessibleText(kind.title());Hints.set(badge,new Tooltip(kind.title()));return badge;}
 static FlowPane row(java.util.Collection<String> loaders){FlowPane row=new FlowPane(5,5);row.getStyleClass().add("loader-badges");row.setMinWidth(0);if(loaders!=null)loaders.stream().map(LoaderCatalog::canonical).filter(LoaderCatalog::known).distinct().forEach(id->row.getChildren().add(of(id)));return row;}
 static FlowPane compactRow(java.util.Collection<String> loaders){var ids=loaders==null?java.util.List.<String>of():loaders.stream().map(LoaderCatalog::canonical).filter(LoaderCatalog::known).distinct().toList();FlowPane row=row(ids.stream().limit(2).toList());if(ids.size()>2){Label more=new Label("+"+(ids.size()-2));more.getStyleClass().add("loader-badge");Hints.set(more,new Tooltip(ids.stream().skip(2).map(id->LoaderCatalog.get(id).title()).collect(java.util.stream.Collectors.joining(", "))));row.getChildren().add(more);}return row;}
 static void cells(ComboBox<String> box,boolean packDefault){box.setCellFactory(v->cell(packDefault));box.setButtonCell(cell(packDefault));}
 private static ListCell<String> cell(boolean packDefault){return new ListCell<>(){protected void updateItem(String id,boolean empty){super.updateItem(id,empty);setText(empty||id==null?null:id.isBlank()?Lang.tr("loaders.packDefault"):LoaderCatalog.get(id).title());setGraphic(empty||id==null||id.isBlank()?null:icon(id,16));if(!empty&&id!=null&&!id.isBlank())setStyle("");else setStyle("");}};}
 private LoaderBadge(){}
}
