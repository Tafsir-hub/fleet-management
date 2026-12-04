package com.tafsir.fleetmanagement.app;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.tafsir.fleetmanagement.dao.CostDAO;
import com.tafsir.fleetmanagement.dao.MaintenanceDueDAO;
import com.tafsir.fleetmanagement.logic.QuickStats;
import com.tafsir.fleetmanagement.logic.QuickStats.Attention;
import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> Console check of the Main Menu numbers (groundwork for the Main Menu screen).
//>> Part A uses made-up vehicles and a fixed date. Part B reads the real database and cross-checks in plain Java.
//>> It only reads, so there is nothing to reset afterwards.
public class QuickStatsTest {

	static int failures = 0;

	static void check(String name, boolean ok) {
		System.out.println((ok ? "PASS " : "FAIL ") + name);
		if (!ok) failures++;
	}

	static String ids(List<Attention> list) {
		StringBuilder sb = new StringBuilder();
		for (Attention a : list) sb.append(a.getVehicleId()).append(' ');
		return sb.toString().trim();
	}

	static void madeUpChecks() {
		LocalDate today = LocalDate.of(2026, 12, 4);
		QuickStats q = new QuickStats();
		List<ServiceStatus> all = new ArrayList<>();
		// good: 1,000 miles and 30 days since service (20% / 17%)
		all.add(new ServiceStatus(1, VehicleStatus.ACTIVE, 11000, today.minusDays(30), 10000));
		// monitor: 4,200 miles since service (84%)
		all.add(new ServiceStatus(2, VehicleStatus.ACTIVE, 14200, today.minusDays(30), 10000));
		// due: 5,000 miles since service
		all.add(new ServiceStatus(3, VehicleStatus.ACTIVE, 15000, today.minusDays(30), 10000));
		// due: never serviced, in repair
		all.add(new ServiceStatus(4, VehicleStatus.IN_REPAIR, 9000, null, null));
		// retired: old and never serviced, but not counted anywhere
		all.add(new ServiceStatus(5, VehicleStatus.RETIRED, 90000, null, null));
		// due by days: 181 days
		all.add(new ServiceStatus(6, VehicleStatus.ACTIVE, 10500, today.minusDays(181), 10000));

		check("active vehicles: 1, 2, 3 and 6 are Active (4 is In Repair, 5 is Retired)", q.activeVehicles(all) == 4);
		check("due for maintenance: 3, 4 and 6 (retired 5 is not counted)", q.dueForMaintenance(all, today) == 3);
		check("needing attention: due first (3 4 6), then monitor (2); good and retired are left out",
				ids(q.needingAttention(all, today)).equals("3 4 6 2"));
		check("never serviced has no interval percentage", q.needingAttention(all, today).get(1).getIntervalUsed() == null);
		check("no vehicles: no active, no due, nothing needing attention",
				q.activeVehicles(new ArrayList<ServiceStatus>()) == 0
				&& q.dueForMaintenance(new ArrayList<ServiceStatus>(), today) == 0
				&& q.needingAttention(new ArrayList<ServiceStatus>(), today).isEmpty());
		check("month start of 2026-12-04 is 2026-12-01", QuickStats.monthStart(today).equals(LocalDate.of(2026, 12, 1)));
		check("month start of the 1st is the same day", QuickStats.monthStart(LocalDate.of(2026, 3, 1)).equals(LocalDate.of(2026, 3, 1)));

		List<CostSummary> costs = new ArrayList<>();
		costs.add(new CostSummary(1, 100.10, 50.20));
		costs.add(new CostSummary(2, 0, 25.05));
		check("operating cost adds fuel and maintenance of all vehicles (175.35)", q.operatingCost(costs) == 175.35);
		check("operating cost with no rows is 0", q.operatingCost(new ArrayList<CostSummary>()) == 0.0);
	}

	static void databaseChecks() throws Exception {
		LocalDate today = LocalDate.now();
		QuickStats q = new QuickStats();
		List<ServiceStatus> all = new MaintenanceDueDAO().findServiceStatus();

		int active = 0;
		for (ServiceStatus s : all) if (s.getStatus() == VehicleStatus.ACTIVE) active++;
		System.out.println("INFO " + all.size() + " vehicles, " + active + " Active, "
				+ q.dueForMaintenance(all, today) + " due, " + q.needingAttention(all, today).size() + " needing attention");

		check("active vehicles matches the plain count", q.activeVehicles(all) == active);
		check("every vehicle due for service is also on the attention list",
				q.needingAttention(all, today).size() >= q.dueForMaintenance(all, today));

		List<CostSummary> month = new CostDAO().findCosts(null, QuickStats.monthStart(today), today);
		double sum = 0;
		for (CostSummary c : month) sum += c.getFuelCost() + c.getMaintenanceCost();
		System.out.println(String.format("INFO operating cost this month so far: $%,.2f", q.operatingCost(month)));
		check("operating cost matches the plain-Java sum", Math.abs(q.operatingCost(month) - sum) < 0.01);
	}

	public static void main(String[] args) throws Exception {
		System.out.println("--- Part A: made-up vehicles ---");
		madeUpChecks();
		System.out.println("--- Part B: the database ---");
		databaseChecks();
		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
	}
}