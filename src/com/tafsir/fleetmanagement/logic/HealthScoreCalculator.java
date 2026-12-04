package com.tafsir.fleetmanagement.logic;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import com.tafsir.fleetmanagement.model.HealthStatus;
import com.tafsir.fleetmanagement.model.ServiceStatus;
import com.tafsir.fleetmanagement.model.VehicleStatus;

//>> The vehicle health score (UC-14), built on the maintenance-due rule so the two reports never disagree.
//>> Look at how much of the service interval is used up since the last service the larger of the miles shared 
//>> or days share): at 100 percent the vehicle is due (MAINTENANCE), from 80% it is MONITOR, below that it is GOOD
//>> A vehicle that was never serviced is MAINTENANCE. Retired vehicles get no score(null)

public class HealthScoreCalculator {
	
	public static final double MONITOR_CUTOFF = 0.8;
	public static final double MAINTENANCE_CUTOFF = 1.0;
	
	private final MaintenanceRule rule = new MaintenanceRule();
	
	// "today is a parameter so tests can use a fixed date
	public HealthStatus score(ServiceStatus s, LocalDate today) {
		if(s.getStatus() == VehicleStatus.RETIRED) return null;
		
		//Due for service per the maintenance rule: MAINTENANCE, whatever the odometer says
		if (rule.check(s, today) != null) return HealthStatus.MAINTENANCE;
		
		double used = intervalUsed(s, today);
		return used >= MONITOR_CUTOFF ? HealthStatus.MONITOR : HealthStatus.GOOD;
	}
	
	// Share of the service interval used since the last service, e.g. 0.54 = 54%.
	// The larger of the miles share and the days share. Null if the vehicle was never serviced.
	public Double intervalUsed(ServiceStatus s, LocalDate today) {
		if (s.getLastServiceDate() == null || s.getLastServiceMileage() == null) return null;
		int milesSince = Math.max(0, s.getMileage() - s.getLastServiceMileage());
		long daysSince = ChronoUnit.DAYS.between(s.getLastServiceDate(), today);
		double mileShare = (double) milesSince/ MaintenanceRule.MILES_LIMIT;
		double dayShare = (double) daysSince / MaintenanceRule.DAYS_LIMIT;
		return Math.max(mileShare, dayShare);
	}
	

}
