package com.samadhan.dto;

public class RideCostSummary {
	
	double totalCost;
	double rideCost;
	double gst;
	double packaging;
	double LoadingUnloading;
	double pickupCost;
	String vendorVehicleType;
	double distanceInKm;
	double nonRunningCharge;

	// Preview-only, populated when a userId was passed in and this would be their first order.
	// totalCost above stays the real/original figure (still sent back as rideCost at booking
	// time) — finalEstimatedCost is just what the customer would actually end up paying.
	boolean firstOrderDiscountApplied;
	double firstOrderDiscountAmount;
	double finalEstimatedCost;

	// The CONFIGURED discount rate (DiscountSettings.discountRate * 100, e.g. 30.0 for 30%) —
	// NOT firstOrderDiscountAmount/totalCost*100. Once the Rs cap kicks in on a big-ticket ride,
	// that ratio collapses to whatever the cap works out to (e.g. 5% on a Rs 20,000 ride) even
	// though the configured rate is still 30% — this field is what the frontend should show as
	// the discount label instead of back-computing a misleading "effective %" from the capped amount.
	double firstOrderDiscountRatePercent;

	public boolean isFirstOrderDiscountApplied() {
		return firstOrderDiscountApplied;
	}
	public void setFirstOrderDiscountApplied(boolean firstOrderDiscountApplied) {
		this.firstOrderDiscountApplied = firstOrderDiscountApplied;
	}
	public double getFirstOrderDiscountAmount() {
		return firstOrderDiscountAmount;
	}
	public void setFirstOrderDiscountAmount(double firstOrderDiscountAmount) {
		this.firstOrderDiscountAmount = firstOrderDiscountAmount;
	}
	public double getFirstOrderDiscountRatePercent() {
		return firstOrderDiscountRatePercent;
	}
	public void setFirstOrderDiscountRatePercent(double firstOrderDiscountRatePercent) {
		this.firstOrderDiscountRatePercent = firstOrderDiscountRatePercent;
	}
	public double getFinalEstimatedCost() {
		return finalEstimatedCost;
	}
	public void setFinalEstimatedCost(double finalEstimatedCost) {
		this.finalEstimatedCost = finalEstimatedCost;
	}

	public double getDistanceInKm() {
		return distanceInKm;
	}
	public void setDistanceInKm(double distanceInKm) {
		this.distanceInKm = distanceInKm;
	}
	public String getVendorVehicleType() {
		return vendorVehicleType;
	}
	public void setVendorVehicleType(String vendorVehicleType) {
		this.vendorVehicleType = vendorVehicleType;
	}
	public double getTotalCost() {
		return totalCost;
	}
	public void setTotalCost(double totalCost) {
		this.totalCost = totalCost;
	}
	public double getGst() {
		return gst;
	}
	public void setGst(double gst) {
		this.gst = gst;
	}
	public double getPackaging() {
		return packaging;
	}
	public void setPackaging(double packaging) {
		this.packaging = packaging;
	}
	public double getLoadingUnloading() {
		return LoadingUnloading;
	}
	public void setLoadingUnloading(double loadingUnloading) {
		LoadingUnloading = loadingUnloading;
	}
	public double getPickupCost() {
		return pickupCost;
	}
	public void setPickupCost(double pickupCost) {
		this.pickupCost = pickupCost;
	}
	public double getRideCost() {
		return rideCost;
	}
	public void setRideCost(double rideCost) {
		this.rideCost = rideCost;
	}
	public double getNonRunningCharge() {
		return nonRunningCharge;
	}
	public void setNonRunningCharge(double nonRunningCharge) {
		this.nonRunningCharge = nonRunningCharge;
	}
	
	
	

}
