package com.tafsir.fleetmanagement.ui;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.tafsir.fleetmanagement.dao.CostDAO;
import com.tafsir.fleetmanagement.dao.MaintenanceDueDAO;
import com.tafsir.fleetmanagement.dao.MpgDAO;
import com.tafsir.fleetmanagement.dao.VehicleDAO;
import com.tafsir.fleetmanagement.logic.QuickStats;
import com.tafsir.fleetmanagement.logic.QuickStats.Attention;
import com.tafsir.fleetmanagement.logic.QuickStats.HealthCounts;
import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.Vehicle;
import com.tafsir.fleetmanagement.ui.components.HealthCard;
import com.tafsir.fleetmanagement.ui.components.SpendCard;
import com.tafsir.fleetmanagement.ui.components.StatTile;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

//>> Main Menu: greeting, four number tiles, fleet health, weekly spend, quick actions and the vehicles needing attention.
//>> The numbers come from QuickStats; this screen only shows them. They load when the screen opens.
public class MainMenuScreen extends VBox {

	private static final String[] QUICK_ACTIONS = {"Add Vehicle", "Log Trip", "Record Fuel", "Maintenance"};
	private static final int ATTENTION_LIMIT = 5;
	private static final int WEEKS = 8;
	private static final String NO_VALUE = "\u2014";

	private final QuickStats quickStats = new QuickStats();
	private List<Vehicle> vehicles = new ArrayList<>();

	private final Label greeting = new Label();
	private final Label summary = new Label();
	private final StatTile activeTile = new StatTile("Active Vehicles", "navy");
	private final StatTile dueTile = new StatTile("Due for Maintenance", "red");
	private final StatTile costTile = new StatTile("Operating Cost (MTD)", "navy");
	private final StatTile mpgTile = new StatTile("Fleet MPG (30 days)", "teal");
	private final HealthCard healthCard = new HealthCard();
	private final SpendCard spendCard = new SpendCard();
	private final VBox attentionBox = new VBox(6);

	public MainMenuScreen(Consumer<String> onQuickAction) {
		super(18);
		getStyleClass().add("menu-page");
		setPadding(new Insets(24, 28, 20, 28));

		greeting.getStyleClass().add("menu-welcome");
		summary.getStyleClass().add("muted");
		VBox header = new VBox(4, greeting, summary);

		HBox tiles = new HBox(18, activeTile, dueTile, costTile, mpgTile);
		for (StatTile tile : new StatTile[] { activeTile, dueTile, costTile, mpgTile }) {
			tile.setMaxWidth(Double.MAX_VALUE);
			tile.setMinWidth(0);
			tile.setPrefWidth(100);
			HBox.setHgrow(tile, Priority.ALWAYS);
		}

		HBox middle = new HBox(18, healthCard, spendCard);
		spendCard.setMaxWidth(Double.MAX_VALUE);
		HBox.setHgrow(spendCard, Priority.ALWAYS);
		VBox.setVgrow(middle, Priority.ALWAYS);

		HBox actions = new HBox(16);
		for (String action : QUICK_ACTIONS) {
			Button button = new Button("+ " + action);
			button.getStyleClass().add("quick-action");
			button.setMaxWidth(Double.MAX_VALUE);
			button.setMinWidth(0);
			button.setPrefWidth(100);
			HBox.setHgrow(button, Priority.ALWAYS);
			button.setOnAction(e -> onQuickAction.accept(action));
			actions.getChildren().add(button);
		}

		getChildren().addAll(header, tiles, middle, caption("QUICK ACTIONS"), actions,
				caption("VEHICLES NEEDING ATTENTION"), attentionBox);

		loadNumbers();
	}

	//---------Loading---------------

	private void loadNumbers() {
		LocalDate today = LocalDate.now();
		greeting.setText(QuickStats.greeting(LocalTime.now()) + ", Fleet Manager");
		try {
			List<ServiceStatus> all = new MaintenanceDueDAO().findServiceStatus();
			vehicles = new VehicleDAO().findAll();
			CostDAO costDAO = new CostDAO();
			MpgDAO mpgDAO = new MpgDAO();

			int active = quickStats.activeVehicles(all);
			int due = quickStats.dueForMaintenance(all, today);
			HealthCounts health = quickStats.healthCounts(all, today);

			summary.setText(String.format("%s  \u00B7  %d of %d vehicles active  \u00B7  %d need service now",
					today.format(DateTimeFormatter.ofPattern("EEEE, MMMM d")), active, all.size(), due));

			// Tiles
			activeTile.set(String.valueOf(active), (all.size() - active) + " in repair or retired");
			dueTile.set(String.valueOf(due), health.getMonitor() + " more to monitor");
			dueTile.setAccent(due > 0 ? "red" : "green");

			double monthNow = quickStats.operatingCost(costDAO.findCosts(null, QuickStats.monthStart(today), today));
			LocalDate[] lastMonth = QuickStats.sameDaysLastMonth(today);
			double monthBefore = quickStats.operatingCost(costDAO.findCosts(null, lastMonth[0], lastMonth[1]));
			Double change = QuickStats.percentChange(monthNow, monthBefore);
			costTile.set(String.format("$%,.0f", monthNow), change == null
					? "No spend in the same days last month"
					: String.format("%+.0f%% vs same days last month", change * 100));

			Double mpgNow = QuickStats.fleetMpg(mpgDAO.findMpg(null, today.minusDays(29), today));
			Double mpgBefore = QuickStats.fleetMpg(mpgDAO.findMpg(null, today.minusDays(59), today.minusDays(30)));
			String mpgSub = mpgNow == null ? "No fuel bought in the last 30 days"
					: mpgBefore == null ? "No earlier 30 days to compare"
					: String.format("%+.1f vs previous 30 days", mpgNow - mpgBefore);
			mpgTile.set(mpgNow == null ? NO_VALUE : String.format("%.1f", mpgNow), mpgSub);

			// Fleet health and weekly spend
			healthCard.show(health);

			List<LocalDate> weeks = QuickStats.weekStarts(today, WEEKS);
			List<Double> fuel = new ArrayList<>();
			List<Double> maintenance = new ArrayList<>();
			for (LocalDate week : weeks) {
				double f = 0, m = 0;
				for (CostSummary c : costDAO.findCosts(null, week, QuickStats.weekEnd(week, today))) {
					f += c.getFuelCost();
					m += c.getMaintenanceCost();
				}
				fuel.add(f);
				maintenance.add(m);
			}
			spendCard.show(weeks, fuel, maintenance);

			showAttention(quickStats.needingAttention(all, today));
		} catch (SQLException e) {
			e.printStackTrace();
			summary.setText("Could not load the numbers.");
			for (StatTile tile : new StatTile[] { activeTile, dueTile, costTile, mpgTile }) tile.set(NO_VALUE, "");
		}
	}

	private void showAttention(List<Attention> list) {
		attentionBox.getChildren().clear();
		if (list.isEmpty()) {
			attentionBox.getChildren().add(muted("All vehicles are in good shape."));
			return;
		}
		for (int i = 0; i < list.size() && i < ATTENTION_LIMIT; i++) {
			Attention a = list.get(i);
			String detail = a.getIntervalUsed() == null ? "never serviced"
					: String.format("%.0f%% of service interval used", a.getIntervalUsed() * 100);
			Label row = new Label(vehicleLabel(a.getVehicleId()) + " - " + a.getHealth().getLabel() + " (" + detail + ")");
			row.getStyleClass().add(a.getHealth() == HealthStatus.MAINTENANCE ? "attention-maintenance" : "attention-monitor");
			attentionBox.getChildren().add(row);
		}
		if (list.size() > ATTENTION_LIMIT)
			attentionBox.getChildren().add(muted("+" + (list.size() - ATTENTION_LIMIT) + " more, see Reports > Health Score"));
	}

	//---------Helpers---------------

	private String vehicleLabel(int vehicleId) {
		for (Vehicle v : vehicles) {
			if (v.getVehicleId() == vehicleId)
				return v.getMakeModel() + " (" + String.format("V-%03d", vehicleId) + ")";
		}
		return String.format("V-%03d", vehicleId);
	}

	private Label caption(String text) {
		Label label = new Label(text);
		label.getStyleClass().add("section-caption");
		return label;
	}

	private Label muted(String text) {
		Label label = new Label(text);
		label.getStyleClass().add("muted");
		return label;
	}
}