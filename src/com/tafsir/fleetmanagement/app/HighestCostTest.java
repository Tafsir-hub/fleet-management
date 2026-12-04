package com.tafsir.fleetmanagement.app;

import java.util.ArrayList;
import java.util.List;

import com.tafsir.fleetmanagement.dao.CostDAO;
import com.tafsir.fleetmanagement.dao.VehicleDAO;
import com.tafsir.fleetmanagement.logic.CostRanking;
import com.tafsir.fleetmanagement.model.CostSummary;

//>> Console check of the highest-cost ranking (groundwork for TC-25).
//>> Part A tests the ranking with made-up costs. Part B ranks the real database and checks it against totals added up in plain Java.
//>> It only reads, so there is nothing to reset afterwards.
public class HighestCostTest {

	static int failures = 0;

	static void check(String name, boolean ok) {
		System.out.println((ok ? "PASS " : "FAIL ") + name);
		if (!ok) failures++;
	}

	static String ids(List<CostSummary> list) {
		StringBuilder sb = new StringBuilder();
		for (CostSummary c : list) sb.append(c.getVehicleId()).append(' ');
		return sb.toString().trim();
	}

	static void rankingChecks() {
		List<CostSummary> in = new ArrayList<>();
		in.add(new CostSummary(1, 100, 0));
		in.add(new CostSummary(2, 200, 100));
		in.add(new CostSummary(3, 0, 200));
		check("highest total first: 300, 200, 100 gives vehicles 2 3 1", ids(CostRanking.rank(in)).equals("2 3 1"));
		check("the list that was passed in is not changed", ids(in).equals("1 2 3"));

		List<CostSummary> mix = new ArrayList<>();
		mix.add(new CostSummary(1, 50, 400));    // total 450
		mix.add(new CostSummary(2, 500, 0));     // total 500
		check("the total is fuel plus maintenance (450 vs 500): vehicle 2 first", ids(CostRanking.rank(mix)).equals("2 1"));

		List<CostSummary> tie = new ArrayList<>();
		tie.add(new CostSummary(7, 100, 100));
		tie.add(new CostSummary(3, 150, 50));
		tie.add(new CostSummary(5, 0, 200));
		check("equal totals are ordered by vehicle number: 3 5 7", ids(CostRanking.rank(tie)).equals("3 5 7"));

		List<CostSummary> zero = new ArrayList<>();
		zero.add(new CostSummary(1, 0, 0));
		zero.add(new CostSummary(2, 10, 0));
		check("a vehicle with no cost goes last", ids(CostRanking.rank(zero)).equals("2 1"));

		check("an empty list gives an empty ranking", CostRanking.rank(new ArrayList<CostSummary>()).isEmpty());
		check("fleet total adds the totals (100 + 300 + 200 = 600)", CostRanking.fleetTotal(in) == 600.0);
		check("share of the fleet: 300 of 600 is 50%", CostRanking.share(300, 600) == 0.5);
		check("share is 0 when the fleet has no cost", CostRanking.share(0, 0) == 0);
	}

	// Part B: the real database, compared with totals added up in plain Java (same method as CostDAOTest)
	static void databaseChecks() throws Exception {
		List<CostSummary> ranked = CostRanking.rank(new CostDAO().findCosts(null, null, null));

		boolean descending = true;
		boolean totalsMatch = true;
		System.out.println("INFO ranking today:");
		for (int i = 0; i < ranked.size(); i++) {
			CostSummary c = ranked.get(i);
			System.out.println(String.format("  %2d. V-%03d  fuel $%,.2f + maintenance $%,.2f = $%,.2f",
					i + 1, c.getVehicleId(), c.getFuelCost(), c.getMaintenanceCost(), c.getTotal()));
			if (i > 0 && ranked.get(i - 1).getTotal() < c.getTotal()) descending = false;
			if (Math.abs(c.getTotal() - CostDAOTest.expected(c.getVehicleId(), null, null)) > 0.01) totalsMatch = false;
		}
		check("every vehicle is ranked once (" + ranked.size() + " vehicles)",
				ranked.size() == new VehicleDAO().findAll(null, null).size());
		check("the ranking is highest total first", descending);
		check("every total matches the plain-Java total (fuel + maintenance)", totalsMatch);
	}

	public static void main(String[] args) throws Exception {
		System.out.println("--- Part A: the ranking ---");
		rankingChecks();
		System.out.println("--- Part B: the database ---");
		databaseChecks();
		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
	}
}