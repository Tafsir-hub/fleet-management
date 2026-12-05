package com.tafsir.fleetmanagement.ui.components;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javafx.geometry.Side;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.StackedBarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

//>> Weekly spend card: one stacked bar per week, fuel at the bottom and maintenance on top.
//>> The numbers come from the screen (one CostDAO query per week).
public class SpendCard extends VBox {

	private final StackedBarChart<String, Number> chart;

	public SpendCard() {
		super(8);
		getStyleClass().add("card");

		Label title = new Label("WEEKLY SPEND  (weeks start on Monday)");
		title.getStyleClass().add("section-caption");

		CategoryAxis xAxis = new CategoryAxis();
		NumberAxis yAxis = new NumberAxis();
		xAxis.setTickMarkVisible(false);
		xAxis.setTickLabelRotation(0);
		yAxis.setTickMarkVisible(false);
		yAxis.setMinorTickVisible(false);
		yAxis.setTickLabelFormatter(new StringConverter<Number>() {
			@Override
			public String toString(Number n) {
				return String.format("$%,.0f", n.doubleValue());
			}

			@Override
			public Number fromString(String s) {
				return null;
			}
		});

		chart = new StackedBarChart<>(xAxis, yAxis);
		chart.getStyleClass().add("spend-chart");
		chart.setAnimated(false);
		chart.setCategoryGap(20);
		chart.setVerticalGridLinesVisible(false);
		chart.setLegendSide(Side.TOP);
		chart.setMinHeight(150);
		VBox.setVgrow(chart, Priority.ALWAYS);

		getChildren().addAll(title, chart);
	}

	// One entry per week, oldest first. The last week is the current one, so it is called "This week".
	public void show(List<LocalDate> weekStarts, List<Double> fuel, List<Double> maintenance) {
		XYChart.Series<String, Number> fuelSeries = new XYChart.Series<>();
		fuelSeries.setName("Fuel");
		XYChart.Series<String, Number> maintSeries = new XYChart.Series<>();
		maintSeries.setName("Maintenance");

		DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM d");
		for (int i = 0; i < weekStarts.size(); i++) {
			String label = i == weekStarts.size() - 1 ? "This week" : weekStarts.get(i).format(fmt);
			fuelSeries.getData().add(new XYChart.Data<String, Number>(label, fuel.get(i)));
			maintSeries.getData().add(new XYChart.Data<String, Number>(label, maintenance.get(i)));
		}
		chart.getData().clear();
		chart.getData().add(fuelSeries);
		chart.getData().add(maintSeries);
	}
}