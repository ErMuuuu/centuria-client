package dev.freebuff.launcher.ui;

import javafx.scene.Group;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

/** Small code-native outline icons; no fonts, bitmap downloads or animation loops. */
final class UiIcon {
    private UiIcon(){}
    static StackPane github(double size) {
        SVGPath mark = new SVGPath();
        mark.setContent("M12 .297C5.37.297 0 5.67 0 12.297c0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.043-1.61-4.043-1.61-.546-1.387-1.333-1.756-1.333-1.756-1.09-.745.084-.729.084-.729 1.205.084 1.839 1.237 1.839 1.237 1.07 1.834 2.807 1.304 3.492.997.108-.775.418-1.305.762-1.605-2.665-.3-5.467-1.334-5.467-5.93 0-1.31.469-2.381 1.236-3.221-.124-.303-.536-1.524.117-3.176 0 0 1.008-.322 3.301 1.23A11.52 11.52 0 0 1 12 6.098c1.02.005 2.047.138 3.006.404 2.291-1.552 3.297-1.23 3.297-1.23.655 1.652.243 2.873.12 3.176.77.84 1.235 1.911 1.235 3.221 0 4.609-2.807 5.625-5.479 5.921.43.372.823 1.102.823 2.222 0 1.606-.015 2.896-.015 3.29 0 .319.216.694.825.576C20.565 22.092 24 17.592 24 12.297 24 5.67 18.627.297 12 .297Z");
        mark.getStyleClass().add("github-mark");
        Group group = new Group(mark);
        group.setScaleX(size / 24);
        group.setScaleY(size / 24);
        StackPane icon = new StackPane(group);
        icon.getStyleClass().add("ui-icon");
        icon.setMinSize(size, size);
        icon.setPrefSize(size, size);
        icon.setMaxSize(size, size);
        icon.setMouseTransparent(true);
        return icon;
    }
    static StackPane of(String name,double size){
        String[] paths=switch(name){
            case "support"->new String[]{"M21 12 A9 9 0 1 1 3 12 A9 9 0 1 1 21 12 Z","M16 12 A4 4 0 1 1 8 12 A4 4 0 1 1 16 12 Z","M6 6 L9 9 M15 15 L18 18 M6 18 L9 15 M15 9 L18 6"};
            case "updates"->new String[]{"M5 3 H19 V21 H5 Z","M9 7 H15 M9 11 H15 M9 15 H13"};
            case "external"->new String[]{"M14 3 H21 V10 M21 3 L10 14","M11 4 H4 V21 H21 V14"};
            case "memory"->new String[]{"M6 6 H18 V18 H6 Z M9 9 H15 V15 H9 Z","M9 2 V6 M15 2 V6 M9 18 V22 M15 18 V22 M2 9 H6 M2 15 H6 M18 9 H22 M18 15 H22"};
            case "shield"->new String[]{"M12 2 L21 6 V12 C21 17 16 21 12 23 C8 21 3 17 3 12 V6 Z","M8 12 L11 15 L17 9"};
            case "edit"->new String[]{"M14 5 L19 10 M4 15 L16 3 L21 8 L9 20 L3 21 Z"};
            case "folder"->new String[]{"M3 7 V4 H10 L13 7 H21 V20 H3 Z"};
            case "world"->new String[]{"M21 12 A9 9 0 1 1 3 12 A9 9 0 1 1 21 12 Z","M3 12 H21 M12 3 C6 8 6 16 12 21 C18 16 18 8 12 3 Z"};
            case "share"->new String[]{"M12 16 V3 M7 8 L12 3 L17 8","M4 14 V21 H20 V14"};
            case "play"->new String[]{"M8 4.5 L20 12 L8 19.5 Z"};
            case "mods"->new String[]{"M4 4 H9 V7 C9 10 15 10 15 7 V4 H20 V9 H17 C14 9 14 15 17 15 H20 V20 H15 V17 C15 14 9 14 9 17 V20 H4 V15 H7 C10 15 10 9 7 9 H4 Z"};
            case "modpacks"->new String[]{"M12 3 L21 8 L12 13 L3 8 Z","M3 12 L12 17 L21 12 M3 16 L12 21 L21 16"};
            case "features"->new String[]{"M5 3 V8 M5 12 V21 M12 3 V14 M12 18 V21 M19 3 V6 M19 10 V21","M2 8 H8 V12 H2 Z M9 14 H15 V18 H9 Z M16 6 H22 V10 H16 Z"};
            case "account"->new String[]{"M16 7 A4 4 0 1 1 8 7 A4 4 0 1 1 16 7 Z","M4 21 V19 C4 12 20 12 20 19 V21"};
            case "settings"->new String[]{"M9 3 H15 L16 6 L19 7 L21 10 V14 L18 15 L17 18 L14 21 H10 L9 18 L6 17 L3 14 V10 L6 9 L7 6 Z","M16 12 A4 4 0 1 1 8 12 A4 4 0 1 1 16 12 Z"};
            case "more"->new String[]{"M5 12 H5.01 M12 12 H12.01 M19 12 H19.01"};
            case "unpin"->new String[]{"M9 3 H15 L14 9 L18 13 V15 H9 M12 15 V22","M3 3 L21 21"};
            case "copy"->new String[]{"M8 8 H21 V21 H8 Z","M16 5 V3 H3 V16 H5"};
            case "export"->new String[]{"M12 16 V3 M7 8 L12 3 L17 8","M4 14 V21 H20 V14"};
            case "backup"->new String[]{"M3 6 H21 V11 H3 Z","M5 11 V21 H19 V11 M9 15 H15"};
            case "restore"->new String[]{"M4 10 A8 8 0 1 1 5 18","M4 3 V10 H11","M12 7 V12 L16 14"};
            case "undo"->new String[]{"M9 4 L3 10 L9 16","M3 10 H14 C23 10 23 21 14 21"};
            case "trash"->new String[]{"M3 6 H21 M8 6 V3 H16 V6","M5 6 L6 21 H18 L19 6 M10 10 V17 M14 10 V17"};
            case "eye"->new String[]{"M2 12 C7 3 17 3 22 12 C17 21 7 21 2 12 Z","M15 12 A3 3 0 1 1 9 12 A3 3 0 1 1 15 12 Z"};
            case "zoom-out"->new String[]{"M17 10 A7 7 0 1 1 3 10 A7 7 0 1 1 17 10 Z","M15 15 L22 22 M6 10 H14"};
            case "zoom"->new String[]{"M17 10 A7 7 0 1 1 3 10 A7 7 0 1 1 17 10 Z","M15 15 L22 22 M10 6 V14 M6 10 H14"};
            case "run"->new String[]{"M16 5 A2 2 0 1 1 12 5 A2 2 0 1 1 16 5 Z","M7 12 L11 9 L15 12 H21 M12 9 L10 16 L5 21 M10 16 H16 L18 21 M2 8 H6 M1 13 H5"};
            case "crouch"->new String[]{"M15 5 A2 2 0 1 1 11 5 A2 2 0 1 1 15 5 Z","M13 9 L9 14 L17 16 L14 21 M9 14 L5 19 H11 M13 10 L18 12 H21"};
            case "sun"->new String[]{"M17 12 A5 5 0 1 1 7 12 A5 5 0 1 1 17 12 Z","M12 1 V4 M12 20 V23 M1 12 H4 M20 12 H23 M4 4 L6 6 M18 18 L20 20 M4 20 L6 18 M18 6 L20 4"};
            case "moon"->new String[]{"M20 15 A9 9 0 1 1 9 3 C5 12 12 19 20 15 Z"};
            case "steady"->new String[]{"M7 6 L9 3 H15 L17 6 H21 V20 H3 V6 Z","M16 13 A4 4 0 1 1 8 13 A4 4 0 1 1 16 13 Z","M1 12 H5 M19 12 H23"};
            case "bulb"->new String[]{"M8 16 C0 8 7 2 12 2 C17 2 24 8 16 16 V19 H8 Z","M9 22 H15 M10 8 L12 11 L14 8 M12 11 V17"};
            case "wave"->new String[]{"M2 12 C5 2 7 2 10 12 C13 22 15 22 18 12 C20 6 21 6 23 12","M2 20 H7 M17 4 H22"};
            case "terminal"->new String[]{"M3 4 H21 V20 H3 Z","M7 9 L10 12 L7 15 M13 15 H17"};
            case "search"->new String[]{"M17 10 A7 7 0 1 1 3 10 A7 7 0 1 1 17 10 Z","M15 15 L22 22"};
            case "download"->new String[]{"M12 3 V15 M7 10 L12 15 L17 10","M4 16 V21 H20 V16"};
            case "check"->new String[]{"M5 12 L10 17 L20 6"};
            case "clock"->new String[]{"M21 12 A9 9 0 1 1 3 12 A9 9 0 1 1 21 12 Z","M12 6 V12 L16 14"};
            case "pin"->new String[]{"M9 3 H15 L14 9 L18 13 V15 H6 V13 L10 9 Z","M12 15 V22"};
            case "back"->new String[]{"M20 12 H4 M10 6 L4 12 L10 18"};
            case "plus"->new String[]{"M12 4 V20 M4 12 H20"};
            case "image"->new String[]{"M3 4 H21 V20 H3 Z","M3 16 L9 10 L14 15 L17 12 L21 16","M17 8 H17.01"};
            default->throw new IllegalArgumentException("Unknown icon");
        };
        Group group=new Group();
        for(String content:paths){SVGPath shape=new SVGPath();shape.setContent(content);shape.getStyleClass().add("icon-stroke");group.getChildren().add(shape);}
        group.setScaleX(size/24);group.setScaleY(size/24);
        StackPane icon=new StackPane(group);icon.getStyleClass().add("ui-icon");icon.setMinSize(size,size);icon.setPrefSize(size,size);icon.setMaxSize(size,size);icon.setMouseTransparent(true);
        return icon;
    }
}
