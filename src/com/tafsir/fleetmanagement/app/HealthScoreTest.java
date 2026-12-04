package com.tafsir.fleetmanagement.app;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.tafsir.fleetmanagement.dao.MaintenanceDueDAO;
import com.tafsir.fleetmanagement.logic.HealthScoreCalculator;
import com.tafsir.fleetmanagement.logic.MaintenanceRule;
import com.tafsir.fleetmanagement.model.DueVehicle;
import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> Console check of the health score (groundwork for TC-23 and TC-24).
//>> Part A tests the score with made-up vehicles and a fixed date. Part B runs it on the real database.
//>> It only reads, so there is nothing to reset afterwards.
public class HealthScoreTest {

	static int failures = 0;

	static void check(String name, boolean ok) {
		System.out.println((ok ? "PASS " : "FAIL ") + name);
		if (!ok) failures++;
	}

	// A vehicle serviced at odometer 10,000 on the given number of days before today, now at the given odometer
	static ServiceStatus car(int id, VehicleStatus st, int odometer, int daysAgo, LocalDate today) {
		return new ServiceStatus(id, st, odometer, today.minusDays(daysAgo), 10000);
	}

	static void scoreChecks() {
		HealthScoreCalculator calc = new HealthScoreCalculator();
		LocalDate today = LocalDate.of(2026, 6, 1);
		VehicleStatus A = VehicleStatus.ACTIVE;

		check("serviced 10 days ago, 100 miles: GOOD", calc.score(car(1, A, 10100, 10, today), today) == HealthStatus.GOOD);
		check("3,999 miles since service: GOOD", calc.score(car(2, A, 13999, 10, today), today) == HealthStatus.GOOD);
		check("4,000 miles since service: MONITOR", calc.score(car(3, A, 14000, 10, today), today) == HealthStatus.MONITOR);
		check("4,999 miles since service: MONITOR", calc.score(car(4, A, 14999, 10, today), today) == HealthStatus.MONITOR);
		check("5,000 miles since service: MAINTENANCE", calc.score(car(5, A, 15000, 10, today), today) == HealthStatus.MAINTENANCE);
		check("143 days since service: GOOD", calc.score(car(6, A, 10100, 143, today), today) == HealthStatus.GOOD);
		check("144 days since service: MONITOR", calc.score(car(7, A, 10100, 144, today), today) == HealthStatus.MONITOR);
		check("179 days since service: MONITOR", calc.score(car(8, A, 10100, 179, today), today) == HealthStatus.MONITOR);
		check("180 days since service: MAINTENANCE", calc.score(car(9, A, 10100, 180, today), today) == HealthStatus.MAINTENANCE);
		check("never serviced: MAINTENANCE", calc.score(new ServiceStatus(10, A, 500, null, null), today) == HealthStatus.MAINTENANCE);
		check("retired vehicle: no score", calc.score(car(11, VehicleStatus.RETIRED, 90000, 900, today), today) == null);
		check("in repair vehicle is scored like any other",
				calc.score(car(12, VehicleStatus.IN_REPAIR, 10100, 10, today), today) == HealthStatus.GOOD);
		check("high odometer but just serviced: GOOD (the score looks at service, not odometer)",
				calc.score(new ServiceStatus(13, A, 190000, today.minusDays(5), 189900), today) == HealthStatus.GOOD);
		check("high odometer and overdue: MAINTENANCE",
				calc.score(new ServiceStatus(14, A, 190000, today.minusDays(300), 175000), today) == HealthStatus.MAINTENANCE);
		check("label of MAINTENANCE reads MAINTENANCE RECOMMENDED", HealthStatus.MAINTENANCE.getLabel().equals("MAINTENANCE RECOMMENDED"));
	}

	// Part B: the real database. Every vehicle that the maintenance-due rule lists must score MAINTENANCE, and no other.
	static void databaseChecks() throws Exception {
		LocalDate today = LocalDate.now();
		HealthScoreCalculator calc = new HealthScoreCalculator();
		List<ServiceStatus> statuses = new MaintenanceDueDAO().findServiceStatus();

		Set<Integer> due = new HashSet<>();
		for (DueVehicle d : new MaintenanceRule().findDue(statuses, today)) due.add(d.getVehicleId());

		boolean agree = true;
		boolean retiredOk = true;
		System.out.println("INFO health today (" + today + "):");
		for (ServiceStatus s : statuses) {
			HealthStatus h = calc.score(s, today);
			Double used = calc.intervalUsed(s, today);
			System.out.println("  V-" + String.format("%03d", s.getVehicleId()) + "  " + s.getStatus() + "  odometer "
					+ s.getMileage() + "  " + (h == null ? "no score" : h.getLabel())
					+ (used == null ? "" : String.format("  (%.0f%% of the interval)", used * 100)));
			if (s.getStatus() == VehicleStatus.RETIRED) {
				if (h != null) retiredOk = false;
			} else if ((h == HealthStatus.MAINTENANCE) != due.contains(s.getVehicleId())) {
				agree = false;
			}
		}
		check("MAINTENANCE vehicles are exactly the maintenance-due list (" + due.size() + " due)", agree);
		check("retired vehicles have no score", retiredOk);
	}

	public static void main(String[] args) throws Exception {
		System.out.println("--- Part A: the score ---");
		scoreChecks();
		System.out.println("--- Part B: the database ---");
		databaseChecks();
		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
	}
}