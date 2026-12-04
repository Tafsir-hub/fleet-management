package com.tafsir.fleetmanagement.ui;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tafsir.fleetmanagement.dao.MaintenanceDueDAO;
import com.tafsir.fleetmanagement.dao.VehicleDAO;
import com.tafsir.fleetmanagement.logic.HealthScoreCalculator;
import com.tafsir.fleetmanagement.logic.MaintenanceRule;
import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.Vehicle;
import com.tafsir.fleetmanagement.ui.components.TableColumns;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

//>> Health score report (UC-14): a GOOD / MONITOR / MAINTENANCE RECOMMENDED rating for each vehicle.
//>> The rating itself lives in HealthScoreCalculator; this screen only shows the result.
//>> The list loads when the report opens, worst vehicles first.
public class HealthScorePane extends BorderPane {

	// One table row: the vehicle's service facts plus its score
	public static class HealthRow {
		private final ServiceStatus status;
		private final HealthStatus health;   // null = retired, no score
		private final Double intervalUsed;   // null = never serviced
		private final Integer milesSince;    // null = never serviced

		HealthRow(ServiceStatus status, HealthStatus health, Double intervalUsed, LocalDate today) {
			this.status = status;
			this.health = health;
			this.intervalUsed = intervalUsed;
			boolean serviced = status.getLastServiceDate() != null && status.getLastServiceMileage() != null;
			this.milesSince = serviced ? Math.max(0, status.getMileage() - status.getLastServiceMileage()) : null;
		}

		// Worst first: MAINTENANCE, MONITOR, GOOD, then retired (no score)
		int rank() {
			if (health == null) return 3;
			switch (health) {
			case MAINTENANCE: return 0;
			case MONITOR: return 1;
			default: return 2;
			}
		}
	}

	private final ComboBox<String> vehicleBox = new ComboBox<>();
	private final Button runButton = new Button("Run Report");

	private final TableView<HealthRow> table = new TableView<>();
	private final Label summaryLabel = new Label();
	private final MessageBar messageBar = new MessageBar();

	private final VehicleDAO vehicleDAO = new VehicleDAO();
	private final MaintenanceDueDAO dueDAO = new MaintenanceDueDAO();
	private final HealthScoreCalculator calculator = new HealthScoreCalculator();
	private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MM/dd/yyyy");
	private static final String NO_SCORE = "No score (retired)";
	private List<Vehicle> vehicles = new ArrayList<>();

	public HealthScorePane() {
		setPadding(new Insets(24));
		setTop(buildForm());
		setCenter(buildResults());

		loadVehicles();
		runButton.setOnAction(e -> runReport());
		runReport();   // the scores are useful straight away, so they load when the report opens
	}

	private VBox buildForm() {
		vehicleBox.setPrefWidth(320);
		VBox vehicleField = new VBox(4, new Label("VEHICLE"), vehicleBox);

		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);
		HBox row = new HBox(16, vehicleField, spacer, runButton);
		row.setAlignment(Pos.BOTTOM_LEFT);

		Label formTitle = new Label("HEALTH SCORE REPORT");
		formTitle.getStyleClass().add("section-title");
		Label hint = new Label(String.format(
				"The score shows how much of the service interval is used up since the last service "
				+ "(%,d miles or %d days, whichever is further along). Under %.0f%% is GOOD, from %.0f%% it is MONITOR, "
				+ "and at 100%% or never serviced it is MAINTENANCE RECOMMENDED. Retired vehicles are not scored.",
				MaintenanceRule.MILES_LIMIT, MaintenanceRule.DAYS_LIMIT,
				HealthScoreCalculator.MONITOR_CUTOFF * 100, HealthScoreCalculator.MONITOR_CUTOFF * 100));
		hint.getStyleClass().add("muted");
		hint.setWrapText(true);

		VBox formBox = new VBox(12, formTitle, hint, row);
		formBox.setPadding(new Insets(0, 0, 20, 0));
		return formBox;
	}

	private VBox buildResults() {
		table.getColumns().add(TableColumns.<HealthRow> formatted("Vehicle", r -> vehicleLabel(r.status.getVehicleId()), 280));
		table.getColumns().add(TableColumns.<HealthRow> formatted("Odometer",
				r -> String.format("%,d", r.status.getMileage()), 110));
		table.getColumns().add(TableColumns.<HealthRow> formatted("Last service",
				r -> r.status.getLastServiceDate() == null ? "Never" : r.status.getLastServiceDate().format(DATE_FMT), 120));
		table.getColumns().add(TableColumns.<HealthRow> formatted("Interval used",
				r -> (r.health == null || r.intervalUsed == null) ? "—" : String.format("%.0f%%", r.intervalUsed * 100), 110));
		table.getColumns().add(TableColumns.<HealthRow> formatted("Miles since",
				r -> r.milesSince == null ? "—" : String.format("%,d", r.milesSince), 100));
		table.getColumns().add(healthColumn());
		table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
		table.setPlaceholder(new Label("No vehicles to score"));

		Label resultsTitle = new Label("VEHICLE HEALTH");
		resultsTitle.getStyleClass().add("section-title");

		summaryLabel.getStyleClass().add("muted");
		VBox footer = new VBox(8, messageBar, summaryLabel);
		footer.setPadding(new Insets(8, 0, 0, 0));

		VBox results = new VBox(8, resultsTitle, table, footer);
		VBox.setVgrow(table, Priority.ALWAYS);
		return results;
	}

	// The score text is coloured by its rating (the words carry the meaning, the colour only helps)
	private TableColumn<HealthRow, String> healthColumn() {
		TableColumn<HealthRow, String> column = TableColumns.<HealthRow> formatted("Health",
				r -> r.health == null ? NO_SCORE : r.health.getLabel(), 220);
		column.setCellFactory(col -> new TableCell<HealthRow, String>() {
			@Override
			protected void updateItem(String item, boolean empty) {
				super.updateItem(item, empty);
				getStyleClass().removeAll("health-good", "health-monitor", "health-maintenance");
				if (empty || item == null) {
					setText(null);
					return;
				}
				setText(item);
				if (item.equals(HealthStatus.GOOD.getLabel())) getStyleClass().add("health-good");
				else if (item.equals(HealthStatus.MONITOR.getLabel())) getStyleClass().add("health-monitor");
				else if (item.equals(HealthStatus.MAINTENANCE.getLabel())) getStyleClass().add("health-maintenance");
			}
		});
		return column;
	}

	//---------Actions--------------

	private void runReport() {
		// First item is "All vehicles", so the vehicle list is shifted by one
		int pick = vehicleBox.getSelectionModel().getSelectedIndex();
		Integer vehicleId = pick <= 0 ? null : vehicles.get(pick - 1).getVehicleId();
		LocalDate today = LocalDate.now();

		try {
			List<HealthRow> rows = new ArrayList<>();
			for (ServiceStatus s : dueDAO.findServiceStatus()) {
				if (vehicleId != null && s.getVehicleId() != vehicleId) continue;
				rows.add(new HealthRow(s, calculator.score(s, today), calculator.intervalUsed(s, today), today));
			}
			rows.sort(Comparator.comparingInt(HealthRow::rank).thenComparingInt(r -> r.status.getVehicleId()));
			table.setItems(FXCollections.observableArrayList(rows));

			if (vehicleId != null && rows.size() == 1) {
				summaryLabel.setText(describe(rows.get(0)));
			} else {
				int good = 0, monitor = 0, maintenance = 0;
				for (HealthRow r : rows) {
					if (r.health == HealthStatus.GOOD) good++;
					else if (r.health == HealthStatus.MONITOR) monitor++;
					else if (r.health == HealthStatus.MAINTENANCE) maintenance++;
				}
				summaryLabel.setText(String.format("%d vehicles scored today (%s): %d GOOD, %d MONITOR, %d MAINTENANCE RECOMMENDED. "
						+ "Retired vehicles are not scored.", good + monitor + maintenance, today.format(DATE_FMT),
						good, monitor, maintenance));
			}
			messageBar.hide();
		} catch (SQLException e) {
			e.printStackTrace();
			messageBar.error("Could not run the report");
		}
	}

	// One sentence for a single vehicle
	private String describe(HealthRow r) {
		String name = vehicleLabel(r.status.getVehicleId());
		if (r.health == null) return name + " is retired, so it has no score.";
		if (r.intervalUsed == null) return name + ": " + r.health.getLabel() + ". It has never been serviced.";
		return String.format("%s: %s. %.0f%% of its service interval is used.", name, r.health.getLabel(), r.intervalUsed * 100);
	}

	//---------Helpers---------------

	private void loadVehicles() {
		try {
			vehicles = vehicleDAO.findAll(null, null);
		} catch (SQLException e) {
			e.printStackTrace();
			vehicles = new ArrayList<>();
			messageBar.error("Could not load the vehicles");
		}
		List<String> labels = new ArrayList<>();
		labels.add("All vehicles");
		for (Vehicle v : vehicles) labels.add(vehicleLabel(v.getVehicleId()));
		vehicleBox.setItems(FXCollections.observableArrayList(labels));
		vehicleBox.getSelectionModel().selectFirst();
	}

	private String vehicleLabel(int vehicleId) {
		for (Vehicle v : vehicles) {
			if (v.getVehicleId() == vehicleId)
				return v.getMakeModel() + " (" + String.format("V-%03d", vehicleId) + ")";
		}
		return String.format("V-%03d", vehicleId);
	}
}