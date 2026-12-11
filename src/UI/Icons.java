package UI;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.SVGPath;

/**
 * Small icon set (SVG paths on a 24x24 grid). Colors come from style.css (.icon).
 */
public final class Icons {

    public static final String SHIELD  = "M12 2 L20 5 V11 C20 16 16.5 20 12 22 C7.5 20 4 16 4 11 V5 Z M9 12 L11 14 L15 10";
    public static final String LINK    = "M10 13 a5 5 0 0 0 7.54 .54 l3 -3 a5 5 0 0 0 -7.07 -7.07 l-1.72 1.71 M14 11 a5 5 0 0 0 -7.54 -.54 l-3 3 a5 5 0 0 0 7.07 7.07 l1.71 -1.71";
    public static final String MAIL    = "M4 4 h16 c1.1 0 2 .9 2 2 v12 c0 1.1 -.9 2 -2 2 H4 c-1.1 0 -2 -.9 -2 -2 V6 c0 -1.1 .9 -2 2 -2 z M22 6 l-10 7 L2 6";
    public static final String FILE    = "M13 2 H6 a2 2 0 0 0 -2 2 v16 a2 2 0 0 0 2 2 h12 a2 2 0 0 0 2 -2 V9 z M13 2 v7 h7";
    public static final String UPLOAD  = "M21 15 v4 a2 2 0 0 1 -2 2 H5 a2 2 0 0 1 -2 -2 v-4 M17 8 l-5 -5 l-5 5 M12 3 v12";
    public static final String SEARCH  = "M11 3 a8 8 0 1 0 0 16 a8 8 0 0 0 0 -16 z M21 21 l-4.35 -4.35";
    public static final String BELL    = "M18 8 A6 6 0 0 0 6 8 c0 7 -3 9 -3 9 h18 s-3 -2 -3 -9 M13.73 21 a2 2 0 0 1 -3.46 0";
    public static final String CHART   = "M18 20 V10 M12 20 V4 M6 20 V14";
    public static final String EYE     = "M1 12 s4 -8 11 -8 s11 8 11 8 s-4 8 -11 8 s-11 -8 -11 -8 z M12 9 a3 3 0 1 0 0 6 a3 3 0 0 0 0 -6 z";
    public static final String CHECK   = "M20 6 L9 17 L4 12";
    public static final String WARNING = "M10.29 3.86 L1.82 18 a2 2 0 0 0 1.71 3 h16.94 a2 2 0 0 0 1.71 -3 L13.71 3.86 a2 2 0 0 0 -3.42 0 z M12 9 v4 M12 17 h.01";
    public static final String CLOSE   = "M18 6 L6 18 M6 6 L18 18";
    public static final String MOON    = "M21 12.79 A9 9 0 1 1 11.21 3 A7 7 0 0 0 21 12.79 z";
    public static final String SUN     = "M12 8 a4 4 0 1 0 0 8 a4 4 0 0 0 0 -8 z M12 1 v2 M12 21 v2 M4.22 4.22 l1.42 1.42 M18.36 18.36 l1.42 1.42 M1 12 h2 M21 12 h2 M4.22 19.78 l1.42 -1.42 M18.36 5.64 l1.42 -1.42";

    private Icons() {
    }

    /**
     * Creates an icon node of the given pixel size.
     * Extra style classes (e.g. "icon-white") change its color from CSS.
     */
    public static Node create(String content, double size, String... extraStyleClasses) {
        SVGPath path = new SVGPath();
        path.setContent(content);
        path.getStyleClass().add("icon");
        path.getStyleClass().addAll(extraStyleClasses);

        double scale = size / 24.0;
        path.setScaleX(scale);
        path.setScaleY(scale);

        // A Group makes the layout use the scaled size
        return new Group(path);
    }
}