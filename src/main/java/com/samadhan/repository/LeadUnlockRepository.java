package com.samadhan.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.samadhan.entity.LeadUnlock;

public interface LeadUnlockRepository extends JpaRepository<LeadUnlock, Long> {

	Optional<LeadUnlock> findByVendor_IdAndLead_Id(Long vendorId, Long leadId);

	@Query("select lu.lead.id from LeadUnlock lu where lu.vendor.id = :vendorId")
	List<Long> findUnlockedLeadIdsByVendorId(@Param("vendorId") Long vendorId);
}
