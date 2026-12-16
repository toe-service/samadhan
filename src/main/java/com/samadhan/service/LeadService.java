package com.samadhan.service;

import java.time.LocalDate;
import java.util.List;

import com.samadhan.entity.Lead;
import com.samadhan.enums.LeadServiceTypeEnum;

public interface LeadService {

	Lead submitLead(String source, String sourceLatitude, String sourceLongitude, String destination,
			String destinationLatitude, String destinationLongitude, String mobileNumber, LocalDate serviceDate,
			LeadServiceTypeEnum serviceType, String serviceDetail);

	List<Lead> getAllLeads();

	long getLeadCount();
}
