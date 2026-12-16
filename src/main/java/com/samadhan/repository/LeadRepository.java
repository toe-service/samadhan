package com.samadhan.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.samadhan.entity.Lead;

public interface LeadRepository extends JpaRepository<Lead, Long> {

	List<Lead> findAllByOrderByCreatedDateDesc();
}
