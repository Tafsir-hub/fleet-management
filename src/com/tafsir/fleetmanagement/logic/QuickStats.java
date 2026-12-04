package com.tafsir.fleetmanagement.logic;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.MpgSummary;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> The numbers on the Main Menu: tiles, fleet health, weekly spend, vehicles needing attention, highest cost.
//>> The screen only shows them.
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

		// How full the progress bar is, from 0 to 1. Never serviced or over the interval = a full bar.
		public double getBarFill() {
			if (intervalUsed == null) return 1.0;
			return Math.max(0, Math.min(1.0, intervalUsed));
		}
	}

	// How many vehicles are in each health group (retired vehicles are counted but not scored)
	public static class HealthCounts {
		private final int good, monitor, maintenance, retired;

		HealthCounts(int good, int monitor, int maintenance, int retired) {
			this.good = good;
			this.monitor = monitor;
			this.maintenance = maintenance;
			this.retired = retired;
		}

		public int getGood() { return good; }
		public int getMonitor() { return monitor; }
		public int getMaintenance() { return maintenance; }
		public int getRetired() { return retired; }
		public int getScored() { return good + monitor + maintenance; }
	}

	private final MaintenanceRule rule = new MaintenanceRule();
	private final HealthScoreCalculator calculator = new HealthScoreCalculator();

	//---------Tiles----------------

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

	// The same days of the previous month: day 1 up to the same day number, never past the end of that month.
	// Example: Dec 4 gives Nov 1 to Nov 4. Mar 31 gives Feb 1 to Feb 28.
	public static LocalDate[] sameDaysLastMonth(LocalDate today) {
		LocalDate start = today.withDayOfMonth(1).minusMonths(1);
		LocalDate end = start.plusDays(today.getDayOfMonth() - 1);
		LocalDate lastDay = start.with(TemporalAdjusters.lastDayOfMonth());
		return new LocalDate[] { start, end.isAfter(lastDay) ? lastDay : end };
	}

	// Change from before to now as a fraction (0.12 = up 12%). null when there is nothing to compare with.
	public static Double percentChange(double current, double previous) {
		if (previous <= 0) return null;
		return (current - previous) / previous;
	}

	// Miles per gallon for a group of vehicles: all miles / all gallons. null when no fuel was bought.
	public static Double fleetMpg(List<MpgSummary> rows) {
		double miles = 0, gallons = 0;
		for (MpgSummary m : rows) {
			miles += m.getMiles();
			gallons += m.getGallons();
		}
		if (gallons <= 0) return null;
		return Math.round(miles / gallons * 10.0) / 10.0;
	}

	//---------Greeting----------------

	public static String greeting(LocalTime time) {
		if (time.getHour() < 12) return "Good morning";
		if (time.getHour() < 18) return "Good afternoon";
		return "Good evening";
	}

	//---------Weekly spend----------------

	// Monday of the week that contains the date
	public static LocalDate weekStart(LocalDate date) {
		return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	// The Mondays of the last "weeks" weeks, oldest first. The last one is the current (unfinished) week.
	public static List<LocalDate> weekStarts(LocalDate today, int weeks) {
		List<LocalDate> list = new ArrayList<>();
		LocalDate current = weekStart(today);
		for (int i = weeks - 1; i >= 0; i--) list.add(current.minusWeeks(i));
		return list;
	}

	// Sunday of that week, but never after today
	public static LocalDate weekEnd(LocalDate weekStart, LocalDate today) {
		LocalDate sunday = weekStart.plusDays(6);
		return sunday.isAfter(today) ? today : sunday;
	}

	//---------Fleet health----------------

	public HealthCounts healthCounts(List<ServiceStatus> all, LocalDate today) {
		int good = 0, monitor = 0, maintenance = 0, retired = 0;
		for (ServiceStatus s : all) {
			HealthStatus h = calculator.score(s, today);
			if (h == null) retired++;
			else if (h == HealthStatus.GOOD) good++;
			else if (h == HealthStatus.MONITOR) monitor++;
			else maintenance++;
		}
		return new HealthCounts(good, monitor, maintenance, retired);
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

	//---------Highest cost----------------

	// The first "n" vehicles by total cost. Vehicles with no cost at all are left out.
	public List<CostSummary> topCosts(List<CostSummary> costs, int n) {
		List<CostSummary> top = new ArrayList<>();
		for (CostSummary c : CostRanking.rank(costs)) {
			if (top.size() >= n || c.getTotal() <= 0) break;
			top.add(c);
		}
		return top;
	}
}