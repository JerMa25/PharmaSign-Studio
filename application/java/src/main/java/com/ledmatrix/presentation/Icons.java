package com.ledmatrix.presentation;

import javafx.scene.shape.SVGPath;

/** Icônes de la barre d'outils, tracées au trait dans un carré de 16 px ; leur couleur suit le bouton (theme.css). */
final class Icons {

    static final String NEW = "M3 1.5 H9.5 L13 5 V14.5 H3 Z M9.5 1.5 V5 H13 M8 7 V12 M5.5 9.5 H10.5";
    static final String OPEN = "M1.5 13.5 V3 H6 L7.5 5 H13.5 V7 M1.5 13.5 L4 7 H15 L12.5 13.5 Z";
    static final String SAVE = "M2 2 H11.5 L14 4.5 V14 H2 Z M5 2 V6 H10.5 V2 M4.5 14 V9 H11.5 V14";
    static final String UNDO = "M5.5 3 L2 6.5 L5.5 10 M2 6.5 H10 A3.5 3.5 0 0 1 10 13.5 H6";
    static final String REDO = "M10.5 3 L14 6.5 L10.5 10 M14 6.5 H6 A3.5 3.5 0 0 0 6 13.5 H10";

    static final String PENCIL = "M2.5 13.5 L3.5 10 L11 2.5 L13.5 5 L6 12.5 Z M9.5 4 L12 6.5";
    static final String LED_ON = "M8 5 A3 3 0 1 1 7.99 5 Z M8 1.5 V2.5 M8 13.5 V14.5 M1.5 8 H2.5 M13.5 8 H14.5 M3.4 3.4 L4.1 4.1 M11.9 11.9 L12.6 12.6 M3.4 12.6 L4.1 11.9 M11.9 4.1 L12.6 3.4";
    static final String ERASER = "M5.5 13.5 L1.5 9.5 L9 2 L14 7 L7.5 13.5 Z M5 6 L10 11 M7.5 13.5 H14";
    static final String CLEAR = "M2.5 4 H13.5 M6 4 V2 H10 V4 M4 4 L4.7 14 H11.3 L12 4 M6.6 6.5 V11.5 M9.4 6.5 V11.5";
    static final String INVERT = "M2 2 H14 V14 H2 Z M2 14 L14 2 M8.5 11 H12 M10.25 9.25 V12.75 M4 5 H7.5";

    static final String PAUSE = "M5 3 V13 M11 3 V13";
    static final String PLAY = "M4.5 2.5 L13 8 L4.5 13.5 Z";
    static final String CLOSE = "M3.5 3.5 L12.5 12.5 M12.5 3.5 L3.5 12.5";

    private Icons() {
    }

    static SVGPath of(String path) {
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("icone");
        return icon;
    }
}
