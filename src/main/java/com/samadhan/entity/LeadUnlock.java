package com.samadhan.entity;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;

// One row per (vendor, lead) that a vendor has paid to unlock — the unique constraint is what
// stops the same vendor being charged twice for the same lead (unlockLead checks for an existing
// row here before ever touching the wallet).
@Entity
@Table(name = "lead_unlocks", uniqueConstraints = @UniqueConstraint(columnNames = { "vendor_id", "lead_id" }))
public class LeadUnlock {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne
	@JoinColumn(name = "vendor_id")
	private TransferVendor vendor;

	@ManyToOne
	@JoinColumn(name = "lead_id")
	private Lead lead;

	@Column(name = "unlocked_at")
	private LocalDateTime unlockedAt;

	@PrePersist
	private void onCreate() {
		unlockedAt = LocalDateTime.now();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public TransferVendor getVendor() {
		return vendor;
	}

	public void setVendor(TransferVendor vendor) {
		this.vendor = vendor;
	}

	public Lead getLead() {
		return lead;
	}

	public void setLead(Lead lead) {
		this.lead = lead;
	}

	public LocalDateTime getUnlockedAt() {
		return unlockedAt;
	}

	public void setUnlockedAt(LocalDateTime unlockedAt) {
		this.unlockedAt = unlockedAt;
	}
}
