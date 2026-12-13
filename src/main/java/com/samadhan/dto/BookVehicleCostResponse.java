package com.samadhan.dto;


public class BookVehicleCostResponse {

    private String vehicle;

    private Double rideCost;

    private Double gst;

    private Double loadingUnloading;

    private Double packaging;

    private Double totalCost;
    
    private Double helperCharge;
    
    private double laborCost;     // NEW
    private double floorCharge;

    private double distanceInKm;  // NEW

    // Preview-only, populated when a userId was passed in and this would be their first order —
    // see PaymentServiceImpl#getVehicleCostList. totalCost above stays the real/original figure.
    private boolean firstOrderDiscountApplied;
    private double firstOrderDiscountAmount;
    private double finalEstimatedCost;

    // The CONFIGURED discount rate (DiscountSettings.discountRate * 100, e.g. 30.0 for 30%) —
    // see the matching field on RideCostSummary for why this must come from here, not be
    // back-computed as firstOrderDiscountAmount/totalCost*100 on the frontend (that ratio breaks
    // down once the Rs cap kicks in on a big-ticket ride).
    private double firstOrderDiscountRatePercent;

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

	public BookVehicleCostResponse(String vehicle, Double rideCost, Double gst, Double loadingUnloading,
			Double packaging, Double totalCost, Double laborCost, Double floorCharge) {
		this.vehicle = vehicle;
		this.rideCost = rideCost;
		this.gst = gst;
		this.loadingUnloading = loadingUnloading;
		this.packaging = packaging;
		this.totalCost = totalCost;
		this.laborCost = laborCost;
		this.floorCharge = floorCharge;
	}

	public BookVehicleCostResponse() {
		// TODO Auto-generated constructor stub
	}

	public String getVehicle() {
		return vehicle;
	}

	public void setVehicle(String vehicle) {
		this.vehicle = vehicle;
	}

	public Double getRideCost() {
		return rideCost;
	}

	public void setRideCost(Double rideCost) {
		this.rideCost = rideCost;
	}

	public Double getGst() {
		return gst;
	}

	public void setGst(Double gst) {
		this.gst = gst;
	}

	public Double getLoadingUnloading() {
		return loadingUnloading;
	}

	public void setLoadingUnloading(Double loadingUnloading) {
		this.loadingUnloading = loadingUnloading;
	}

	public Double getPackaging() {
		return packaging;
	}

	public void setPackaging(Double packaging) {
		this.packaging = packaging;
	}

	public Double getTotalCost() {
		return totalCost;
	}

	public void setTotalCost(Double totalCost) {
		this.totalCost = totalCost;
	}

	public Double getHelperCharge() {
		return helperCharge;
	}

	public void setHelperCharge(Double helperCharge) {
		this.helperCharge = helperCharge;
	}

	public double getLaborCost() {
		return laborCost;
	}

	public void setLaborCost(double laborCost) {
		this.laborCost = laborCost;
	}

	public double getFloorCharge() {
		return floorCharge;
	}

	public void setFloorCharge(double floorCharge) {
		this.floorCharge = floorCharge;
	}

	public double getDistanceInKm() {
		return distanceInKm;
	}

	public void setDistanceInKm(double distanceInKm) {
		this.distanceInKm = distanceInKm;
	}
}