package com.samadhan.service;

import java.time.LocalDate;
import java.util.List;

import com.samadhan.entity.Lead;
import com.samadhan.enums.LeadServiceTypeEnum;
import com.samadhan.response.LeadResponse;

public interface LeadService {

	Lead submitLead(String source, String sourceLatitude, String sourceLongitude, String destination,
			String destinationLatitude, String destinationLongitude, String mobileNumber, LocalDate serviceDate,
			LeadServiceTypeEnum serviceType, String serviceDetail);

	// Scoped to the requesting vendor's city (TransferVendor.vendorCity matched against each
	// lead's pickup address) and tagged with whether that vendor has already unlocked each one.
	List<LeadResponse> getLeadsForVendor(Long vendorId);

	long getLeadCountForVendor(Long vendorId);

	LeadResponse unlockLead(Long vendorId, Long leadId);
}
