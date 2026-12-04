package com.tafsir.fleetmanagement.ui;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.tafsir.fleetmanagement.dao.CostDAO;
import com.tafsir.fleetmanagement.dao.MpgDAO;
import com.tafsir.fleetmanagement.dao.VehicleDAO;
import com.tafsir.fleetmanagement.logic.CostRanking;
import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.MpgSummary;
import com.tafsir.fleetmanagement.model.Vehicle;
import com.tafsir.fleetmanagement.ui.components.TableColumns;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

//>> Highest-cost report (UC-15): every vehicle ranked by total operating cost (fuel + maintenance), highest first.
//>> The ranking itself lives in CostRanking; this screen only shows the result. The list loads when the report opens.
public class HighestCostPane extends BorderPane {

	private static final String ALL = "All vehicles";
	private static final String TOP3 = "Top 3";
	private static final String TOP5 = "Top 5";

	// One table row: the rank number plus the vehicle's costs
	public static class RankedRow {
		private final int rank;
		private final CostSummary cost;

		RankedRow(int rank, CostSummary cost) {
			this.rank = rank;
			this.cost = cost;
		}
	}

	private final ComboBox<String> showBox = new ComboBox<>();
	private final Button runButton = new Button("Run Report");

	private final TableView<RankedRow> table = new TableView<>();
	private final Label summaryLabel = new Label();
	private final MessageBar messageBar = new MessageBar();

	private final VehicleDAO vehicleDAO = new VehicleDAO();
	private final CostDAO costDAO = new CostDAO();
	private final MpgDAO mpgDAO = new MpgDAO();
	private final Map<Integer, Double> milesByVehicle = new HashMap<>();
	private double fleetTotal = 0;
	private List<Vehicle> vehicles = new ArrayList<>();

	public HighestCostPane() {
		setPadding(new Insets(24));
		setTop(buildForm());
		setCenter(buildResults());

		loadVehicles();
		runButton.setOnAction(e -> runReport());
		runReport();   // the ranking is useful straight away, so it loads when the report opens
	}

	private VBox buildForm() {
		showBox.setItems(FXCollections.observableArrayList(ALL, TOP3, TOP5));
		showBox.getSelectionModel().selectFirst();
		showBox.setPrefWidth(320);
		VBox showField = new VBox(4, new Label("SHOW"), showBox);

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		HBox row = new HBox(16, showField, spacer, runButton);
		row.setAlignment(Pos.BOTTOM_LEFT);

		Label formTitle = new Label("HIGHEST-COST REPORT");
		formTitle.getStyleClass().add("section-title");
		Label hint = new Label("Every vehicle ranked by total operating cost (fuel plus maintenance, all dates), "
				+ "highest first. Vehicles with the same total are ordered by vehicle number.");
		hint.getStyleClass().add("muted");
		hint.setWrapText(true);

		VBox formBox = new VBox(12, formTitle, hint, row);
		formBox.setPadding(new Insets(0, 0, 20, 0));
		return formBox;
	}

	private VBox buildResults() {
		table.getColumns().add(TableColumns.<RankedRow> formatted("Rank", r -> String.valueOf(r.rank), 70));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Vehicle", r -> vehicleLabel(r.cost.getVehicleId()), 300));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Fuel", r -> String.format("$%,.2f", r.cost.getFuelCost()), 120));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Maintenance", r -> String.format("$%,.2f", r.cost.getMaintenanceCost()), 120));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Total", r -> String.format("$%,.2f", r.cost.getTotal()), 120));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Share of fleet",
				r -> fleetTotal <= 0 ? "\u2014" : String.format("%.1f%%", CostRanking.share(r.cost.getTotal(), fleetTotal) * 100), 110));
		table.getColumns().add(TableColumns.<RankedRow> formatted("Cost per mile",
				r -> perMile(r.cost.getTotal(), milesByVehicle.get(r.cost.getVehicleId())), 110));
		for (TableColumn<RankedRow, ?> col : table.getColumns()) col.setSortable(false);   // sorting would break the ranking
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
		table.setPlaceholder(new Label("No vehicles to rank"));

		Label resultsTitle = new Label("VEHICLES BY OPERATING COST");
		resultsTitle.getStyleClass().add("section-title");

		summaryLabel.getStyleClass().add("muted");
		VBox footer = new VBox(8, messageBar, summaryLabel);
		footer.setPadding(new Insets(8, 0, 0, 0));

		VBox results = new VBox(8, resultsTitle, table, footer);
		VBox.setVgrow(table, Priority.ALWAYS);
		return results;
	}

	//---------Actions--------------

	private void runReport() {
		try {
			List<CostSummary> ranked = CostRanking.rank(costDAO.findCosts(null, null, null));
			fleetTotal = CostRanking.fleetTotal(ranked);

			// Trip miles per vehicle, for the Cost per mile column
			milesByVehicle.clear();
			for (MpgSummary m : mpgDAO.findMpg(null, null, null)) milesByVehicle.put(m.getVehicleId(), m.getMiles());

			int limit = limitOf(showBox.getValue());
			List<RankedRow> rows = new ArrayList<>();
			for (int i = 0; i < ranked.size() && i < limit; i++) rows.add(new RankedRow(i + 1, ranked.get(i)));
			table.setItems(FXCollections.observableArrayList(rows));

			if (ranked.isEmpty()) {
				summaryLabel.setText("There are no vehicles to rank.");
			} else if (fleetTotal <= 0) {
				summaryLabel.setText("No fuel or maintenance cost has been recorded yet.");
			} else {
				CostSummary top = ranked.get(0);
				String text = String.format("Highest cost: %s at $%,.2f, %.1f%% of the fleet total of $%,.2f.",
						vehicleLabel(top.getVehicleId()), top.getTotal(),
						CostRanking.share(top.getTotal(), fleetTotal) * 100, fleetTotal);
				if (rows.size() < ranked.size()) text += String.format("   Showing the top %d of %d vehicles.", rows.size(), ranked.size());
				summaryLabel.setText(text);
			}
			messageBar.hide();
		} catch (SQLException e) {
			e.printStackTrace();
			messageBar.error("Could not run the report");
		}
	}

	//---------Helpers---------------

	private int limitOf(String choice) {
		if (TOP3.equals(choice)) return 3;
		if (TOP5.equals(choice)) return 5;
		return Integer.MAX_VALUE;
	}

	// Cost divided by trip miles; no miles means no cost per mile
	private String perMile(double cost, Double miles) {
		if (miles == null || miles <= 0) return "\u2014";
		return String.format("$%.2f", cost / miles);
	}

	// Every vehicle (including Retired ones): their past cost still counts
	private void loadVehicles() {
		try {
			vehicles = vehicleDAO.findAll(null, null);
		} catch (SQLException e) {
			e.printStackTrace();
			vehicles = new ArrayList<>();
			messageBar.error("Could not load the vehicles");
		}
	}

	private String vehicleLabel(int vehicleId) {
		for (Vehicle v : vehicles) {
			if (v.getVehicleId() == vehicleId)
				return v.getMakeModel() + " (" + String.format("V-%03d", vehicleId) + ")";
		}
		return String.format("V-%03d", vehicleId);
	}
}