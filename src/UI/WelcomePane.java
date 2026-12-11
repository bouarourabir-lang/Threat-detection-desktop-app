package UI;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

/**
 * First screen of the app. "Get Started" runs the given action
 * (InputPane uses it to switch to the main screen in the same window).
 */
public class WelcomePane {

    private final StackPane view;

    public WelcomePane(Runnable onGetStarted) {

        // ===== Decorative background shapes =====
        Pane background = new Pane();
        background.setMouseTransparent(true);

        addShape(background, 0.00, 0.12, 210, "shape-light");
        addShape(background, 0.04, 1.02, 130, "shape-mid");
        addShape(background, 1.00, 0.98, 300, "shape-mid");
        addShape(background, 0.97, 1.08, 190, "shape-dark");

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(background.widthProperty());
        clip.heightProperty().bind(background.heightProperty());
        background.setClip(clip);

        // ===== Center content =====
        Label title = new Label("Security Analyzer");
        title.getStyleClass().add("welcome-hero-title");

        Label subtitle = new Label("Detect threats in URLs, messages and CSV files\nfast, simple and secure.");
        subtitle.getStyleClass().add("welcome-hero-subtitle");
        subtitle.setAlignment(Pos.CENTER);
        subtitle.setWrapText(true);

        HBox chips = new HBox(10,
                chip("URLs"),
                chip("Messages"),
                chip("CSV files"));
        chips.setAlignment(Pos.CENTER);

        Button start = new Button("Get Started");
        start.getStyleClass().add("start-button");
        start.setDefaultButton(true);
        start.setOnAction(e -> onGetStarted.run());

        VBox content = new VBox(18, title, subtitle, chips, start);
        content.setAlignment(Pos.CENTER);
        content.setMaxWidth(Region.USE_PREF_SIZE);
        content.setMaxHeight(Region.USE_PREF_SIZE);
        VBox.setMargin(start, new Insets(10, 0, 0, 0));

        // ===== Logo (top right) =====
        StackPane logo = new StackPane(Icons.create(Icons.SHIELD, 24, "icon-white"));
        logo.getStyleClass().add("welcome-logo");
        logo.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(logo, Pos.TOP_RIGHT);
        StackPane.setMargin(logo, new Insets(22));

        // ===== Version =====
        Label version = new Label("Version 1.0.0");
        version.getStyleClass().add("welcome-version");
        StackPane.setAlignment(version, Pos.BOTTOM_CENTER);
        StackPane.setMargin(version, new Insets(0, 0, 28, 0));

        view = new StackPane(background, content, logo, version);
    }

    private static Label chip(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("feature-chip");
        return l;
    }

    private static void addShape(Pane pane, double xRatio, double yRatio, double radius, String styleClass) {
        Circle c = new Circle(radius);
        c.getStyleClass().add(styleClass);
        c.centerXProperty().bind(pane.widthProperty().multiply(xRatio));
        c.centerYProperty().bind(pane.heightProperty().multiply(yRatio));
        pane.getChildren().add(c);
    }

    public StackPane getView() {
        return view;
    }
}