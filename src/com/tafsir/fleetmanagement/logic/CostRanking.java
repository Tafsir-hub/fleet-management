package com.tafsir.fleetmanagement.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.tafsir.fleetmanagement.model.CostSummary;

public class CostRanking {
	
	// A new sorted list; the list that was passed in is left as it was
	public static List<CostSummary> rank(List<CostSummary> costs) {
		List<CostSummary> sorted = new ArrayList<>(costs);
		sorted.sort(Comparator.comparingDouble(CostSummary::getTotal).reversed().thenComparingInt(CostSummary::getVehicleId));
		
		return sorted;	
	}
	
	// Total operating cost of all the vehicles in the list
	public static double fleetTotal(List<CostSummary> costs) {
		double sum = 0;
		for (CostSummary c : costs) sum += c.getTotal();
		return Math.round(sum*100.0) / 100.0;
	}
	
	// A vehicle's share of the fleet total e.g. 0.25 = 25%. If the fleet has no cost yet the share is 0.
	public static double share(double total, double fleetTotal) {
		return fleetTotal <= 0 ? 0 : total / fleetTotal;
	}

}
