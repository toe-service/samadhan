package com.samadhan.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.samadhan.entity.Lead;
import com.samadhan.enums.LeadServiceTypeEnum;
import com.samadhan.service.LeadService;

@RestController
@RequestMapping("/lead")
public class V1LeadController {

	@Autowired
	LeadService leadService;

	@PostMapping(value = "/submitLead")
	public Lead submitLead(@RequestParam String source, @RequestParam(required = false) String sourceLatitude,
			@RequestParam(required = false) String sourceLongitude, @RequestParam String destination,
			@RequestParam(required = false) String destinationLatitude,
			@RequestParam(required = false) String destinationLongitude, @RequestParam String mobileNumber,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate serviceDate,
			@RequestParam LeadServiceTypeEnum serviceType, @RequestParam(required = false) String serviceDetail) {

		return leadService.submitLead(source, sourceLatitude, sourceLongitude, destination, destinationLatitude,
				destinationLongitude, mobileNumber, serviceDate, serviceType, serviceDetail);
	}

	// Leads aren't assigned to a specific vendor (unlike bookings/rides) — any logged-in vendor
	// can see the shared pool of quote requests and follow up directly. Requires vendor auth by
	// falling through to SecurityConfig's anyRequest().authenticated(), same as every other
	// vendor-dashboard read endpoint not explicitly permitAll'd.
	@GetMapping(value = "/all")
	public List<Lead> getAllLeads() {
		return leadService.getAllLeads();
	}

	// Lightweight poll target for the vendor dashboard's "new lead" notification — avoids
	// re-fetching the full lead list every 10s just to detect a count change.
	@GetMapping(value = "/count")
	public long getLeadCount() {
		return leadService.getLeadCount();
	}
}
