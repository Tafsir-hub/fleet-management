package com.tafsir.fleetmanagement.app;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import com.tafsir.fleetmanagement.dao.CostDAO;
import com.tafsir.fleetmanagement.dao.MaintenanceDueDAO;
import com.tafsir.fleetmanagement.dao.MpgDAO;
import com.tafsir.fleetmanagement.logic.CostRanking;
import com.tafsir.fleetmanagement.logic.QuickStats;
import com.tafsir.fleetmanagement.logic.QuickStats.Attention;
import com.tafsir.fleetmanagement.logic.QuickStats.HealthCounts;
import com.tafsir.fleetmanagement.model.CostSummary;
import com.tafsir.fleetmanagement.model.MpgSummary;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> Console check of the new Main Menu numbers: health counts, weekly spend, comparisons, MPG, greeting, highest cost.
//>> Part A uses made-up data and a fixed date (Friday, Dec 4, 2026). Part B reads the real database and cross-checks in plain Java.
//>> It only reads, so there is nothing to reset afterwards.
public class MenuStatsTest {

	static int failures = 0;

	static void check(String name, boolean ok) {
		System.out.println((ok ? "PASS " : "FAIL ") + name);
		if (!ok) failures++;
	}

	static void madeUpChecks() {
		LocalDate today = LocalDate.of(2026, 12, 4);
		QuickStats q = new QuickStats();

		// weeks
		check("week starts on Monday: Fri Dec 4 gives Mon Nov 30", QuickStats.weekStart(today).equals(LocalDate.of(2026, 11, 30)));
		check("a Monday is its own week start", QuickStats.weekStart(LocalDate.of(2026, 11, 30)).equals(LocalDate.of(2026, 11, 30)));
		check("a Sunday belongs to the week before it", QuickStats.weekStart(LocalDate.of(2026, 12, 6)).equals(LocalDate.of(2026, 11, 30)));
		List<LocalDate> weeks = QuickStats.weekStarts(today, 8);
		check("8 weeks, oldest first: Oct 12 to Nov 30", weeks.size() == 8 && weeks.get(0).equals(LocalDate.of(2026, 10, 12))
				&& weeks.get(7).equals(LocalDate.of(2026, 11, 30)));
		check("the current week ends today, not on Sunday", QuickStats.weekEnd(LocalDate.of(2026, 11, 30), today).equals(today));
		check("an older week ends on its Sunday", QuickStats.weekEnd(LocalDate.of(2026, 10, 12), today).equals(LocalDate.of(2026, 10, 18)));

		// same days last month
		LocalDate[] r = QuickStats.sameDaysLastMonth(today);
		check("same days last month: Dec 4 gives Nov 1 to Nov 4", r[0].equals(LocalDate.of(2026, 11, 1)) && r[1].equals(LocalDate.of(2026, 11, 4)));
		r = QuickStats.sameDaysLastMonth(LocalDate.of(2027, 3, 31));
		check("Mar 31 is cut at the end of February (Feb 1 to Feb 28)", r[0].equals(LocalDate.of(2027, 2, 1)) && r[1].equals(LocalDate.of(2027, 2, 28)));
		r = QuickStats.sameDaysLastMonth(LocalDate.of(2027, 1, 15));
		check("January goes back to December of the year before", r[0].equals(LocalDate.of(2026, 12, 1)) && r[1].equals(LocalDate.of(2026, 12, 15)));

		// percent change
		check("112 against 100 is up 12%", Math.abs(QuickStats.percentChange(112, 100) - 0.12) < 0.0001);
		check("0 against 100 is down 100%", Math.abs(QuickStats.percentChange(0, 100) + 1.0) < 0.0001);
		check("nothing to compare with (previous 0) gives no percentage", QuickStats.percentChange(50, 0) == null);

		// MPG
		List<MpgSummary> mpg = new ArrayList<>();
		mpg.add(new MpgSummary(1, 300, 20));
		mpg.add(new MpgSummary(2, 100, 5));
		check("fleet MPG is all miles / all gallons: 400 / 25 = 16.0", QuickStats.fleetMpg(mpg) == 16.0);
		check("no rows gives no MPG", QuickStats.fleetMpg(new ArrayList<MpgSummary>()) == null);
		List<MpgSummary> noFuel = new ArrayList<>();
		noFuel.add(new MpgSummary(1, 300, 0));
		check("miles but no fuel gives no MPG", QuickStats.fleetMpg(noFuel) == null);

		// greeting
		check("8:00 is morning", QuickStats.greeting(LocalTime.of(8, 0)).equals("Good morning"));
		check("12:00 is afternoon", QuickStats.greeting(LocalTime.of(12, 0)).equals("Good afternoon"));
		check("17:59 is still afternoon", QuickStats.greeting(LocalTime.of(17, 59)).equals("Good afternoon"));
		check("18:00 is evening", QuickStats.greeting(LocalTime.of(18, 0)).equals("Good evening"));

		// health counts and bar fill
		List<ServiceStatus> all = new ArrayList<>();
		all.add(new ServiceStatus(1, VehicleStatus.ACTIVE, 11000, today.minusDays(30), 10000));       // good
		all.add(new ServiceStatus(2, VehicleStatus.ACTIVE, 14200, today.minusDays(30), 10000));       // monitor 84%
		all.add(new ServiceStatus(3, VehicleStatus.ACTIVE, 15000, today.minusDays(30), 10000));       // due
		all.add(new ServiceStatus(4, VehicleStatus.IN_REPAIR, 9000, null, null));                     // never serviced
		all.add(new ServiceStatus(5, VehicleStatus.RETIRED, 90000, null, null));                      // retired
		all.add(new ServiceStatus(6, VehicleStatus.ACTIVE, 10500, today.minusDays(181), 10000));      // due by days
		HealthCounts hc = q.healthCounts(all, today);
		check("health counts: 1 good, 1 monitor, 3 maintenance, 1 retired", hc.getGood() == 1 && hc.getMonitor() == 1
				&& hc.getMaintenance() == 3 && hc.getRetired() == 1);
		check("scored = good + monitor + maintenance (retired is not scored)", hc.getScored() == 5);
		List<Attention> att = q.needingAttention(all, today);
		check("bar fill: never serviced is a full bar", att.get(1).getBarFill() == 1.0);
		check("bar fill: 84% is 0.84", Math.abs(att.get(3).getBarFill() - 0.84) < 0.0001);
		check("bar fill: over the interval stops at a full bar", att.get(0).getBarFill() == 1.0);

		// top costs
		List<CostSummary> costs = new ArrayList<>();
		costs.add(new CostSummary(1, 100, 0));
		costs.add(new CostSummary(2, 300, 200));
		costs.add(new CostSummary(3, 0, 0));
		costs.add(new CostSummary(4, 50, 100));
		List<CostSummary> top = q.topCosts(costs, 3);
		check("top costs: 2, 4, 1 (the vehicle with no cost is left out)", top.size() == 3 && top.get(0).getVehicleId() == 2
				&& top.get(1).getVehicleId() == 4 && top.get(2).getVehicleId() == 1);
		check("top 2 stops at 2", q.topCosts(costs, 2).size() == 2);
	}

	static void databaseChecks() throws Exception {
		LocalDate today = LocalDate.now();
		QuickStats q = new QuickStats();
		List<ServiceStatus> all = new MaintenanceDueDAO().findServiceStatus();

		HealthCounts hc = q.healthCounts(all, today);
		System.out.println("INFO health: " + hc.getGood() + " good, " + hc.getMonitor() + " monitor, "
				+ hc.getMaintenance() + " maintenance, " + hc.getRetired() + " retired");
		check("every vehicle is counted once in the health groups", hc.getScored() + hc.getRetired() == all.size());
		check("maintenance count equals the due count", hc.getMaintenance() == q.dueForMaintenance(all, today));
		check("attention list = monitor + maintenance", q.needingAttention(all, today).size() == hc.getMonitor() + hc.getMaintenance());

		// weekly spend: the 8 weeks added together equal one query over the whole stretch
		CostDAO costDAO = new CostDAO();
		List<LocalDate> weeks = QuickStats.weekStarts(today, 8);
		double sumOfWeeks = 0;
		for (LocalDate w : weeks) {
			double fuel = 0, maint = 0;
			for (CostSummary c : costDAO.findCosts(null, w, QuickStats.weekEnd(w, today))) {
				fuel += c.getFuelCost();
				maint += c.getMaintenanceCost();
			}
			System.out.println(String.format("INFO week of %s: fuel $%,.2f, maintenance $%,.2f", w, fuel, maint));
			sumOfWeeks += fuel + maint;
		}
		double whole = CostRanking.fleetTotal(costDAO.findCosts(null, weeks.get(0), today));
		check("the 8 weeks add up to the whole period (" + String.format("$%,.2f", whole) + ")", Math.abs(sumOfWeeks - whole) < 0.05);

		// this month against the same days last month
		LocalDate[] last = QuickStats.sameDaysLastMonth(today);
		double now = q.operatingCost(costDAO.findCosts(null, QuickStats.monthStart(today), today));
		double before = q.operatingCost(costDAO.findCosts(null, last[0], last[1]));
		Double change = QuickStats.percentChange(now, before);
		System.out.println(String.format("INFO this month $%,.2f, same days last month $%,.2f, change %s", now, before,
				change == null ? "none" : String.format("%+.1f%%", change * 100)));
		check("the change matches the plain formula", change == null ? before <= 0 : Math.abs(change - (now - before) / before) < 0.0001);

		// MPG, last 30 days against the 30 days before
		MpgDAO mpgDAO = new MpgDAO();
		Double mpgNow = QuickStats.fleetMpg(mpgDAO.findMpg(null, today.minusDays(29), today));
		Double mpgBefore = QuickStats.fleetMpg(mpgDAO.findMpg(null, today.minusDays(59), today.minusDays(30)));
		System.out.println("INFO fleet MPG last 30 days: " + mpgNow + ", the 30 days before: " + mpgBefore);
		check("fleet MPG last 30 days is a sensible number or none", mpgNow == null || (mpgNow > 0 && mpgNow < 100));

		// highest cost
		List<CostSummary> allCosts = costDAO.findCosts(null, null, null);
		List<CostSummary> top = q.topCosts(allCosts, 3);
		boolean descending = true;
		for (int i = 1; i < top.size(); i++) if (top.get(i - 1).getTotal() < top.get(i).getTotal()) descending = false;
		System.out.println("INFO top costs: " + top.size() + " vehicles");
		check("top costs are in order, highest first", descending);
	}

	public static void main(String[] args) throws Exception {
		System.out.println("--- Part A: made-up data ---");
		madeUpChecks();
		System.out.println("--- Part B: the database ---");
		databaseChecks();
		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
	}
}