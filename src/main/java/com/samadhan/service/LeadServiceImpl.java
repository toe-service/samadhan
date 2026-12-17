package com.samadhan.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.samadhan.entity.Lead;
import com.samadhan.entity.LeadUnlock;
import com.samadhan.entity.TransferVendor;
import com.samadhan.entity.VendorWallet;
import com.samadhan.entity.WalletTransaction;
import com.samadhan.enums.LeadServiceTypeEnum;
import com.samadhan.exception.ResourceNotFoundException;
import com.samadhan.exception.WalletLowBalanceException;
import com.samadhan.repository.LeadRepository;
import com.samadhan.repository.LeadUnlockRepository;
import com.samadhan.repository.TransferVendorRepository;
import com.samadhan.repository.VendorWalletRepository;
import com.samadhan.repository.WalletTransactionRepo;
import com.samadhan.response.LeadResponse;

@Service
public class LeadServiceImpl implements LeadService {

	// What unlocking a single lead's contact details costs a vendor.
	private static final double LEAD_UNLOCK_FEE = 20.0;

	@Autowired
	LeadRepository leadRepository;

	@Autowired
	LeadUnlockRepository leadUnlockRepository;

	@Autowired
	TransferVendorRepository transferVendorRepository;

	@Autowired
	VendorWalletRepository vendorWalletRepository;

	@Autowired
	WalletTransactionRepo walletTransactionRepo;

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
	public List<LeadResponse> getLeadsForVendor(Long vendorId) {
		List<Lead> leads = leadsForVendorCity(vendorId);
		Set<Long> unlockedLeadIds = vendorId != null
				? new HashSet<>(leadUnlockRepository.findUnlockedLeadIdsByVendorId(vendorId))
				: new HashSet<>();

		return leads.stream()
				.map(lead -> LeadResponse.from(lead, unlockedLeadIds.contains(lead.getId())))
				.toList();
	}

	@Override
	public long getLeadCountForVendor(Long vendorId) {
		return leadsForVendorCity(vendorId).size();
	}

	// Leads don't carry a dedicated "city" column (source is a free-text address from the
	// pickup-location autocomplete) — a vendor without vendorCity configured sees every lead
	// rather than silently seeing none, since that's a safer default for an incomplete profile.
	private List<Lead> leadsForVendorCity(Long vendorId) {
		List<Lead> allLeads = leadRepository.findAllByOrderByCreatedDateDesc();

		TransferVendor vendor = vendorId != null ? transferVendorRepository.findById(vendorId).orElse(null) : null;
		String vendorCity = vendor != null ? vendor.getVendorCity() : null;

		if (vendorCity == null || vendorCity.isBlank()) {
			return allLeads;
		}

		// Both vendorCity and lead.source are full free-text addresses (e.g. "Sector 73, Noida,
		// Uttar Pradesh, India"), not bare city names — comparing the whole strings would only
		// ever match an identical address. Extracting just the city segment (the part right before
		// "State, India") lets a vendor in "Sector 73, Noida, ..." match a lead from
		// "Sector 18, Noida, ...": same city, different sector.
		String vendorCityToken = extractCityToken(vendorCity);
		if (vendorCityToken == null || vendorCityToken.isBlank()) {
			return allLeads;
		}

		return allLeads.stream()
				.filter(lead -> vendorCityToken.equalsIgnoreCase(extractCityToken(lead.getSource())))
				.toList();
	}

	// "Sector 73, Noida, Uttar Pradesh, India" -> "Noida". Assumes the Indian-address convention
	// of trailing "..., State, Country" — picks the segment third from the end so it still lands
	// on the city regardless of how many area/sector segments come before it. Falls back to the
	// first segment for shorter addresses (e.g. "Noida, Uttar Pradesh, India" or just "Noida").
	private String extractCityToken(String address) {
		if (address == null || address.isBlank()) {
			return null;
		}
		String[] parts = address.split(",");
		for (int i = 0; i < parts.length; i++) {
			parts[i] = parts[i].trim();
		}
		if (parts.length >= 3) {
			return parts[parts.length - 3];
		}
		return parts[0];
	}

	@Override
	public LeadResponse unlockLead(Long vendorId, Long leadId) {
		Lead lead = leadRepository.findById(leadId)
				.orElseThrow(() -> new ResourceNotFoundException("Lead not found"));

		// Already unlocked by this vendor — return it as-is rather than charging again. This is
		// the actual duplicate-charge guard: the unique (vendor_id, lead_id) constraint on
		// lead_unlocks backs it up at the DB level too, in case of a race between two near-
		// simultaneous unlock calls for the same lead.
		Optional<LeadUnlock> existing = leadUnlockRepository.findByVendor_IdAndLead_Id(vendorId, leadId);
		if (existing.isPresent()) {
			return LeadResponse.from(lead, true);
		}

		TransferVendor vendor = transferVendorRepository.findById(vendorId)
				.orElseThrow(() -> new ResourceNotFoundException("Vendor not found"));

		VendorWallet wallet = vendorWalletRepository.findByVendor(vendorId);
		if (wallet == null || wallet.getBalance() == null || wallet.getBalance() < LEAD_UNLOCK_FEE) {
			throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet to unlock this lead.");
		}

		wallet.setBalance(wallet.getBalance() - LEAD_UNLOCK_FEE);
		vendorWalletRepository.save(wallet);

		WalletTransaction walletTransaction = new WalletTransaction();
		walletTransaction.setAmount(LEAD_UNLOCK_FEE);
		walletTransaction.setTransactionType("Lead Unlock Fee");
		walletTransaction.setDescription("Unlocked lead #" + lead.getId() + " (" + lead.getSource() + " -> "
				+ lead.getDestination() + ")");
		walletTransaction.setReferenceId(lead.getId());
		walletTransaction.setVendor(vendor);
		walletTransactionRepo.save(walletTransaction);

		LeadUnlock unlock = new LeadUnlock();
		unlock.setVendor(vendor);
		unlock.setLead(lead);
		leadUnlockRepository.save(unlock);

		return LeadResponse.from(lead, true);
	}
}
