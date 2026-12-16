package com.samadhan.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.samadhan.entity.Lead;
import com.samadhan.enums.LeadServiceTypeEnum;
import com.samadhan.repository.LeadRepository;

@Service
public class LeadServiceImpl implements LeadService {

	@Autowired
	LeadRepository leadRepository;

	@Override
	public Lead submitLead(String source, String sourceLatitude, String sourceLongitude, String destination,
			String destinationLatitude, String destinationLongitude, String mobileNumber, LocalDate serviceDate,
			LeadServiceTypeEnum serviceType, String serviceDetail) {

		Lead lead = new Lead();
		lead.setSource(source);
		lead.setSourceLatitude(sourceLatitude);
		lead.setSourceLongitude(sourceLongitude);
		lead.setDestination(destination);
		lead.setDestinationLatitude(destinationLatitude);
		lead.setDestinationLongitude(destinationLongitude);
		lead.setMobileNumber(mobileNumber);
		lead.setServiceDate(serviceDate);
		lead.setServiceType(serviceType);
		lead.setServiceDetail(serviceDetail);

		return leadRepository.save(lead);
	}

	@Override
	public List<Lead> getAllLeads() {
		return leadRepository.findAllByOrderByCreatedDateDesc();
	}

	@Override
	public long getLeadCount() {
		return leadRepository.count();
	}
}
