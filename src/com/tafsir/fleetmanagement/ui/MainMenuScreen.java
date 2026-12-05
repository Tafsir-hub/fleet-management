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
import com.tafsir.fleetmanagement.logic.QuickStats.HealthCounts;
import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.Vehicle;
import com.tafsir.fleetmanagement.model.VehicleStatus;
import com.tafsir.fleetmanagement.ui.components.AttentionCard;
import com.tafsir.fleetmanagement.ui.components.HealthCard;
import com.tafsir.fleetmanagement.ui.components.SpendCard;
import com.tafsir.fleetmanagement.ui.components.StatTile;
import com.tafsir.fleetmanagement.ui.components.TopCostCard;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

//>> Main Menu: greeting, four number tiles, fleet health, weekly spend, vehicles needing attention,
//>> highest cost and quick actions. The numbers come from QuickStats; this screen only shows them.
//>> They load when the screen opens. The page scrolls when the window is too small for everything.
public class MainMenuScreen extends ScrollPane {

	private static final String[] QUICK_ACTIONS = {"Add Vehicle", "Log Trip", "Record Fuel", "Maintenance"};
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
	private final AttentionCard attentionCard = new AttentionCard();
	private final TopCostCard topCostCard = new TopCostCard();

	public MainMenuScreen(Consumer<String> onQuickAction) {
		getStyleClass().add("menu-scroll");
		setFitToWidth(true);
		setFitToHeight(true);
		setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
		setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

		VBox content = new VBox(12);
		content.getStyleClass().add("menu-page");
		content.setPadding(new Insets(12, 24, 12, 24));
		
		content.setMinHeight(javafx.scene.layout.Region.USE_COMPUTED_SIZE);

		greeting.getStyleClass().add("menu-welcome");
		summary.getStyleClass().add("muted");
		VBox header = new VBox(2, greeting, summary);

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
		middle.setMinHeight(200);
		VBox.setVgrow(middle, Priority.ALWAYS);

		VBox rightColumn = new VBox(12, topCostCard, quickActionsCard(onQuickAction));
		rightColumn.setMinWidth(420);
		rightColumn.setPrefWidth(440);
		attentionCard.setMaxWidth(Double.MAX_VALUE);
		HBox bottom = new HBox(18, attentionCard, rightColumn);
		HBox.setHgrow(attentionCard, Priority.ALWAYS);

		content.getChildren().addAll(header, tiles, middle, bottom);
		setContent(content);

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
			activeTile.set(String.valueOf(active), countLabel(all));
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

			// Needs attention and highest cost
			attentionCard.show(quickStats.needingAttention(all, today), this::vehicleLabel);
			topCostCard.show(quickStats.topCosts(costDAO.findCosts(null, null, null), 3), this::vehicleLabel);
		} catch (SQLException e) {
			e.printStackTrace();
			summary.setText("Could not load the numbers.");
			for (StatTile tile : new StatTile[] { activeTile, dueTile, costTile, mpgTile }) tile.set(NO_VALUE, "");
		}
	}

	//---------Helpers---------------

	private VBox quickActionsCard(Consumer<String> onQuickAction) {
		Label title = new Label("QUICK ACTIONS");
		title.getStyleClass().add("section-caption");

		GridPane grid = new GridPane();
		grid.setHgap(12);
		grid.setVgap(10);
		ColumnConstraints half = new ColumnConstraints();
		half.setPercentWidth(50);
		grid.getColumnConstraints().addAll(half, half);
		for (int i = 0; i < QUICK_ACTIONS.length; i++) {
			String action = QUICK_ACTIONS[i];
			Button button = new Button("+ " + action);
			button.getStyleClass().add("quick-action");
			button.setMaxWidth(Double.MAX_VALUE);
			button.setOnAction(e -> onQuickAction.accept(action));
			grid.add(button, i % 2, i / 2);
		}

		VBox card = new VBox(12, title, grid);
		card.getStyleClass().add("card");
		return card;
	}
	
	private String countLabel(List<ServiceStatus> all) {
		int repair = 0, retired = 0;
		for (ServiceStatus s : all) {
			if (s.getStatus() == VehicleStatus.IN_REPAIR) repair++;
			else if (s.getStatus() == VehicleStatus.RETIRED) retired++;
		}
		if (repair == 0 && retired == 0) return "All vehicles in service";
		if (retired == 0) return repair + " in repair";
		if (repair == 0) return retired + " retired";
		return repair + " in repair \u00B7 " + retired + " retired";
	}

	private String vehicleLabel(int vehicleId) {
		for (Vehicle v : vehicles) {
			if (v.getVehicleId() == vehicleId)
				return v.getMakeModel() + " (" + String.format("V-%03d", vehicleId) + ")";
		}
		return String.format("V-%03d", vehicleId);
	}
}