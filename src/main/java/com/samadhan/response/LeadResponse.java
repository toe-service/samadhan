package com.samadhan.response;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.samadhan.entity.Lead;

// What a vendor sees in their Leads tab — the raw Lead entity's mobileNumber is never serialized
// directly from a controller; it always goes through this DTO so the masking below can't be
// bypassed by a future endpoint that forgets to mask it.
public class LeadResponse {

	private Long id;
	private String source;
	private String sourceLatitude;
	private String sourceLongitude;
	private String destination;
	private String destinationLatitude;
	private String destinationLongitude;
	private String mobileNumber;
	private String serviceType;
	private LocalDate serviceDate;
	private String serviceDetail;
	private LocalDateTime createdDate;
	private boolean unlocked;

	public static LeadResponse from(Lead lead, boolean unlocked) {
		LeadResponse response = new LeadResponse();
		response.id = lead.getId();
		response.source = lead.getSource();
		response.sourceLatitude = lead.getSourceLatitude();
		response.sourceLongitude = lead.getSourceLongitude();
		response.destination = lead.getDestination();
		response.destinationLatitude = lead.getDestinationLatitude();
		response.destinationLongitude = lead.getDestinationLongitude();
		response.mobileNumber = unlocked ? lead.getMobileNumber() : maskMobileNumber(lead.getMobileNumber());
		response.serviceType = lead.getServiceType() != null ? lead.getServiceType().name() : null;
		response.serviceDate = lead.getServiceDate();
		response.serviceDetail = lead.getServiceDetail();
		response.createdDate = lead.getCreatedDate();
		response.unlocked = unlocked;
		return response;
	}

	private static String maskMobileNumber(String mobileNumber) {
		if (mobileNumber == null || mobileNumber.length() < 4) {
			return "XXXXXXXXXX";
		}
		String first = mobileNumber.substring(0, 2);
		String last = mobileNumber.substring(mobileNumber.length() - 2);
		String middle = "X".repeat(mobileNumber.length() - 4);
		return first + middle + last;
	}

	public Long getId() {
		return id;
	}

	public String getSource() {
		return source;
	}

	public String getSourceLatitude() {
		return sourceLatitude;
	}

	public String getSourceLongitude() {
		return sourceLongitude;
	}

	public String getDestination() {
		return destination;
	}

	public String getDestinationLatitude() {
		return destinationLatitude;
	}

	public String getDestinationLongitude() {
		return destinationLongitude;
	}

	public String getMobileNumber() {
		return mobileNumber;
	}

	public String getServiceType() {
		return serviceType;
	}

	public LocalDate getServiceDate() {
		return serviceDate;
	}

	public String getServiceDetail() {
		return serviceDetail;
	}

	public LocalDateTime getCreatedDate() {
		return createdDate;
	}

	public boolean isUnlocked() {
		return unlocked;
	}
}
