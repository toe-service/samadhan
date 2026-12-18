package com.samadhan.controller;

import java.time.LocalDate;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.samadhan.entity.Lead;
import com.samadhan.enums.LeadServiceTypeEnum;
import com.samadhan.response.LeadResponse;
import com.samadhan.security.TokenApi;
import com.samadhan.service.LeadService;

@RestController
@RequestMapping("/lead")
public class V1LeadController {

	@Autowired
	LeadService leadService;

	@Autowired
	TokenApi tokenApi;

	private Long extractVendorId(HttpServletRequest httpRequest) {
		String authHeader = httpRequest.getHeader("Authorization");
		String jwt = (authHeader != null && authHeader.startsWith("Bearer ")) ? authHeader.substring(7) : null;
		return jwt != null ? tokenApi.extractUserId(jwt) : null;
	}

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

	// Leads aren't assigned to a specific vendor (unlike bookings/rides) — every vendor sees the
	// pool of quote requests matching their own vendorCity (see LeadServiceImpl), with contact
	// details masked until they spend wallet balance to unlock a specific one. Requires vendor
	// auth by falling through to SecurityConfig's anyRequest().authenticated(), same as every
	// other vendor-dashboard read endpoint not explicitly permitAll'd.
	@GetMapping(value = "/all")
	public List<LeadResponse> getAllLeads(HttpServletRequest httpRequest) {
		return leadService.getLeadsForVendor(extractVendorId(httpRequest));
	}

	// Lightweight poll target for the vendor dashboard's "new lead" notification — avoids
	// re-fetching the full lead list every 10s just to detect a count change. Scoped to the same
	// vendor-city filter as getAllLeads so the notification count matches what the tab shows.
	@GetMapping(value = "/count")
	public long getLeadCount(HttpServletRequest httpRequest) {
		return leadService.getLeadCountForVendor(extractVendorId(httpRequest));
	}

	@PostMapping(value = "/{leadId}/unlock")
	public LeadResponse unlockLead(@PathVariable Long leadId, HttpServletRequest httpRequest) {
		Long vendorId = extractVendorId(httpRequest);
		if (vendorId == null) {
			throw new AccessDeniedException("Vendor authentication required");
		}
		return leadService.unlockLead(vendorId, leadId);
	}
}
