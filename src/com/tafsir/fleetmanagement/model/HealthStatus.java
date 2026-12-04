package com.tafsir.fleetmanagement.model;

public enum HealthStatus {
	GOOD("GOOD"),
	MONITOR("MONITOR"),
	MAINTENANCE("MAINTENANCE RECOMMENDED");
	
	private final String label;
	
	HealthStatus(String label) {
		this.label = label;
	}
	
	public String getLabel() {
		return label;
	}
	@Override
	public String toString() {
		return label;
	}

}
