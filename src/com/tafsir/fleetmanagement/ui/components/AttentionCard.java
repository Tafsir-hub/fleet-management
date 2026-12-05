package com.tafsir.fleetmanagement.ui.components;

import java.util.List;
import java.util.function.IntFunction;

import com.tafsir.fleetmanagement.logic.QuickStats.Attention;
import com.tafsir.fleetmanagement.model.HealthStatus;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

//>> Needs attention card: up to 5 vehicles, worst first, each with a bar of how much of its service interval is used.
//>> Red = service due, amber = monitor. "nameOf" turns a vehicle number into text such as "Ford F-150 (V-004)".
public class AttentionCard extends VBox {

	private static final int LIMIT = 4;
	private static final String RED = "#C0392B";
	private static final String AMBER = "#E8A33D";

	private final VBox rows = new VBox(12);

	public AttentionCard() {
		super(12);
		getStyleClass().add("card");
		Label title = new Label("NEEDS ATTENTION");
		title.getStyleClass().add("section-caption");
		getChildren().addAll(title, rows);
	}

	public void show(List<Attention> list, IntFunction<String> nameOf) {
		rows.getChildren().clear();
		if (list.isEmpty()) {
			Label ok = new Label("All vehicles are in good shape.");
			ok.getStyleClass().add("muted");
			rows.getChildren().add(ok);
			return;
		}
		for (int i = 0; i < list.size() && i < LIMIT; i++) rows.getChildren().add(row(list.get(i), nameOf));
		if (list.size() > LIMIT) {
			Label more = new Label("+" + (list.size() - LIMIT) + " more, see Reports > Health Score");
			more.getStyleClass().add("muted");
			rows.getChildren().add(more);
		}
	}

	private HBox row(Attention a, IntFunction<String> nameOf) {
		boolean due = a.getHealth() == HealthStatus.MAINTENANCE;
		String colorClass = due ? "attention-maintenance" : "attention-monitor";

		Label name = new Label(nameOf.apply(a.getVehicleId()));
		name.getStyleClass().add("attention-name");
		Label detail = new Label(detailText(a, due));
		detail.getStyleClass().add(colorClass);
		VBox text = new VBox(1, name, detail);
		text.setMinWidth(0);
		text.setMaxWidth(Double.MAX_VALUE);
		HBox.setHgrow(text, Priority.ALWAYS);

		Meter bar = new Meter(a.getBarFill(), due ? RED : AMBER);
		bar.setMinWidth(80);
		bar.setPrefWidth(170);
		bar.setMaxWidth(170);

		Label percent = new Label(a.getIntervalUsed() == null ? "Never" : String.format("%.0f%%", a.getIntervalUsed() * 100));
		percent.getStyleClass().add(colorClass);
		percent.setMinWidth(56);
		percent.setPrefWidth(56);
		percent.setAlignment(Pos.CENTER_RIGHT);

		HBox row = new HBox(14, text, bar, percent);
		row.setAlignment(Pos.CENTER_LEFT);
		return row;
	}

	private String detailText(Attention a, boolean due) {
		if (a.getIntervalUsed() == null) return "Service due - never serviced";
		return String.format("%s - %.0f%% of service interval used", due ? "Service due" : "Monitor", a.getIntervalUsed() * 100);
	}
}