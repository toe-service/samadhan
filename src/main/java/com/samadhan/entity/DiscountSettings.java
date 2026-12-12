package com.samadhan.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

// Single editable row (always id=1, see DiscountSettingsService) controlling the first-order
// discount end to end: whether it's on, what % the customer gets off (discountRate, capped at
// discountCapRupees), and what % of the ORIGINAL ride cost TransferEaze itself funds
// (platformShareRate). The vendor's wallet bonus is NOT a separate stored rate -- it's always
// "whatever's left of the capped discount after TransferEaze's share" (see
// TransferRequestServiceImpl#firstOrderWalletCreditTotal), which is what naturally keeps the
// bonus bounded by the same cap instead of needing its own. Edited straight in the DB today; no
// admin endpoint wraps it yet.
@Entity
@Table(name = "discount_settings")
public class DiscountSettings {

	@Id
	private Long id;

	@Column(name = "enabled")
	private boolean enabled = true;

	// Fraction of ride cost given as a discount, e.g. 0.30 = 30%.
	@Column(name = "discount_rate")
	private double discountRate = 0.30;

	@Column(name = "discount_cap_rupees")
	private double discountCapRupees = 1000.0;

	// Fraction of the ORIGINAL (pre-discount) ride cost that TransferEaze itself funds/absorbs —
	// NOT an actual charge to the vendor's wallet, just the portion of the capped discount budget
	// TransferEaze's share consumes before whatever's left goes to the vendor as a bonus. Boxed
	// Double, not primitive: a column added to an ALREADY-existing table/row (ALTER TABLE ADD
	// COLUMN) comes back NULL for that pre-existing row until explicitly set, and a primitive
	// double can't hold that — see DiscountSettingsService#getSettings for the null fallback.
	@Column(name = "platform_share_rate")
	private Double platformShareRate = 0.10;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public double getDiscountRate() {
		return discountRate;
	}

	public void setDiscountRate(double discountRate) {
		this.discountRate = discountRate;
	}

	public double getDiscountCapRupees() {
		return discountCapRupees;
	}

	public void setDiscountCapRupees(double discountCapRupees) {
		this.discountCapRupees = discountCapRupees;
	}

	public Double getPlatformShareRate() {
		return platformShareRate;
	}

	public void setPlatformShareRate(Double platformShareRate) {
		this.platformShareRate = platformShareRate;
	}
}
