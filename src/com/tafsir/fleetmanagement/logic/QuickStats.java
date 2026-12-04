package com.tafsir.fleetmanagement.logic;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> The numbers on the Main Menu: Active Vehicles, Due for Maintenance, Operating Cost (month to date),
//>> and the list of vehicles needing attention. The screen only shows them.
public class QuickStats {

	// One vehicle on the "needing attention" list
	public static class Attention {
		private final int vehicleId;
		private final HealthStatus health;
		private final Double intervalUsed;   // null = never serviced

		Attention(int vehicleId, HealthStatus health, Double intervalUsed) {
			this.vehicleId = vehicleId;
			this.health = health;
			this.intervalUsed = intervalUsed;
		}

		public int getVehicleId() { return vehicleId; }
		public HealthStatus getHealth() { return health; }
		public Double getIntervalUsed() { return intervalUsed; }
	}

	private final MaintenanceRule rule = new MaintenanceRule();
	private final HealthScoreCalculator calculator = new HealthScoreCalculator();

	// Vehicles whose status is Active (In Repair and Retired are not counted)
	public int activeVehicles(List<ServiceStatus> all) {
		int n = 0;
		for (ServiceStatus s : all) if (s.getStatus() == VehicleStatus.ACTIVE) n++;
		return n;
	}

	// Same rule as the Maintenance Due report
	public int dueForMaintenance(List<ServiceStatus> all, LocalDate today) {
		return rule.findDue(all, today).size();
	}

	// First day of the month up to today; the costs come from CostDAO with these two dates
	public static LocalDate monthStart(LocalDate today) {
		return today.withDayOfMonth(1);
	}

	public double operatingCost(List<CostSummary> monthCosts) {
		return CostRanking.fleetTotal(monthCosts);
	}

	// MAINTENANCE RECOMMENDED first, then MONITOR; same rating as the Health Score report.
	// GOOD and retired vehicles are left out. Ties go by vehicle number.
	public List<Attention> needingAttention(List<ServiceStatus> all, LocalDate today) {
		List<Attention> list = new ArrayList<>();
		for (ServiceStatus s : all) {
			HealthStatus h = calculator.score(s, today);
			if (h == HealthStatus.MAINTENANCE || h == HealthStatus.MONITOR)
				list.add(new Attention(s.getVehicleId(), h, calculator.intervalUsed(s, today)));
		}
		list.sort(Comparator.comparingInt((Attention a) -> a.getHealth() == HealthStatus.MAINTENANCE ? 0 : 1)
				.thenComparingInt(Attention::getVehicleId));
		return list;
	}
}