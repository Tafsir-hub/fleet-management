package com.tafsir.fleetmanagement.ui.components;

import com.tafsir.fleetmanagement.logic.QuickStats.HealthCounts;

import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

//>> Fleet health card: a donut (one thick arc per group) with the number of scored vehicles in the middle,
//>> and a legend beside it. The counts come from QuickStats.healthCounts.
public class HealthCard extends VBox {

	private static final String GOOD = "#1E7F4F";
	private static final String MONITOR = "#E8A33D";
	private static final String DUE = "#C0392B";
	private static final String EMPTY = "#EDF0F5";
	private static final double RADIUS = 76;
	private static final double RING = 26;

	private final Group ring = new Group();
	private final Label centerNumber = new Label("0");
	private final VBox legend = new VBox(14);
	private final Label footnote = new Label();

	public HealthCard() {
		super(12);
		getStyleClass().add("card");
		setMinWidth(430);

		Label title = new Label("FLEET HEALTH");
		title.getStyleClass().add("section-caption");

		centerNumber.getStyleClass().add("donut-number");
		Label centerText = new Label("scored");
		centerText.getStyleClass().add("muted");
		VBox center = new VBox(0, centerNumber, centerText);
		center.setAlignment(Pos.CENTER);

		StackPane donut = new StackPane(ring, center);
		double size = 2 * (RADIUS + RING / 2) + 6;
		donut.setMinSize(size, size);
		donut.setPrefSize(size, size);

		legend.setAlignment(Pos.CENTER_LEFT);
		HBox body = new HBox(28, donut, legend);
		body.setAlignment(Pos.CENTER_LEFT);
		VBox.setVgrow(body, Priority.ALWAYS);

		footnote.getStyleClass().add("muted");
		getChildren().addAll(title, body, footnote);
	}

	public void show(HealthCounts c) {
		ring.getChildren().clear();
		int total = c.getScored();
		centerNumber.setText(String.valueOf(total));

		if (total == 0) {
			ring.getChildren().add(arc(90, -359.99, EMPTY));
		} else {
			// Start at the top and go clockwise (a negative length goes clockwise)
			double start = 90;
			int[] counts = { c.getGood(), c.getMonitor(), c.getMaintenance() };
			String[] colors = { GOOD, MONITOR, DUE };
			for (int i = 0; i < counts.length; i++) {
				if (counts[i] == 0) continue;
				double length = counts[i] == total ? -359.99 : -360.0 * counts[i] / total;
				ring.getChildren().add(arc(start, length, colors[i]));
				start += length;
			}
		}

		legend.getChildren().setAll(
				legendRow("GOOD", c.getGood(), GOOD),
				legendRow("MONITOR", c.getMonitor(), MONITOR),
				legendRow("SERVICE DUE", c.getMaintenance(), DUE));

		int r = c.getRetired();
		footnote.setText(r == 0 ? "" : r + (r == 1 ? " retired vehicle is" : " retired vehicles are") + " not scored");
	}

	private Arc arc(double start, double length, String color) {
		Arc arc = new Arc(0, 0, RADIUS, RADIUS, start, length);
		arc.setType(ArcType.OPEN);
		arc.setFill(Color.TRANSPARENT);
		arc.setStroke(Color.web(color));
		arc.setStrokeWidth(RING);
		arc.setStrokeLineCap(StrokeLineCap.BUTT);
		return arc;
	}

	private HBox legendRow(String name, int n, String color) {
		Region swatch = new Region();
		swatch.setMinSize(14, 14);
		swatch.setPrefSize(14, 14);
		swatch.setMaxSize(14, 14);
		swatch.setStyle("-fx-background-color: " + color + "; -fx-background-radius: 3;");

		Label nameLabel = new Label(name);
		nameLabel.getStyleClass().add("legend-name");
		Label count = new Label(n + (n == 1 ? " vehicle" : " vehicles"));
		count.getStyleClass().add("muted");

		HBox row = new HBox(10, swatch, new VBox(2, nameLabel, count));
		row.setAlignment(Pos.CENTER_LEFT);
		return row;
	}
}