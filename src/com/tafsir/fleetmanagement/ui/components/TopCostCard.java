package com.tafsir.fleetmanagement.ui.components;

import java.util.List;
import java.util.function.IntFunction;

import com.tafsir.fleetmanagement.model.CostSummary;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

//>> Highest cost card: the top vehicles by total cost (fuel plus maintenance, all dates) with a bar
//>> that is full for the highest one and shorter for the others.
public class TopCostCard extends VBox {

	private final VBox rows = new VBox(10);

	public TopCostCard() {
		super(12);
		getStyleClass().add("card");
		Label title = new Label("HIGHEST COST  (all time)");
		title.getStyleClass().add("section-caption");
		getChildren().addAll(title, rows);
	}

	public void show(List<CostSummary> top, IntFunction<String> nameOf) {
		rows.getChildren().clear();
		if (top.isEmpty()) {
			Label none = new Label("No cost recorded yet.");
			none.getStyleClass().add("muted");
			rows.getChildren().add(none);
			return;
		}
		double max = top.get(0).getTotal();
		for (CostSummary c : top) {
			Label name = new Label(nameOf.apply(c.getVehicleId()));
			name.getStyleClass().add("legend-name");
			name.setMinWidth(190);
			name.setPrefWidth(190);

			Meter bar = new Meter(max <= 0 ? 0 : c.getTotal() / max, "#1E2761");
			bar.setMinWidth(60);
			bar.setMaxWidth(Double.MAX_VALUE);
			HBox.setHgrow(bar, Priority.ALWAYS);

			Label amount = new Label(String.format("$%,.0f", c.getTotal()));
			amount.getStyleClass().add("legend-name");
			amount.setMinWidth(70);
			amount.setPrefWidth(70);
			amount.setAlignment(Pos.CENTER_RIGHT);

			HBox row = new HBox(12, name, bar, amount);
			row.setAlignment(Pos.CENTER_LEFT);
			rows.getChildren().add(row);
		}
	}
}