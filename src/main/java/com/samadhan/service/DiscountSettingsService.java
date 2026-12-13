package com.samadhan.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.samadhan.entity.DiscountSettings;
import com.samadhan.repository.DiscountSettingsRepository;

@Service
public class DiscountSettingsService {

	// Single editable row — there's only ever one first-order discount config, not one per
	// anything, so a fixed id keeps lookups trivial (no "find the active one" query needed).
	private static final long SETTINGS_ID = 1L;

	@Autowired
	private DiscountSettingsRepository discountSettingsRepository;

	// Auto-creates the row with today's values (30% off, capped Rs 1000, 20% vendor bonus, on)
	// the first time anything asks for it, so the promo keeps behaving exactly as before until
	// someone actually edits this row in the DB.
	public DiscountSettings getSettings() {
		return discountSettingsRepository.findById(SETTINGS_ID)
				.orElseGet(() -> {
					DiscountSettings defaults = new DiscountSettings();
					defaults.setId(SETTINGS_ID);
					return discountSettingsRepository.save(defaults);
				});
	}
}
