package com.samadhan.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.PrePersist;
import javax.persistence.Table;

import com.samadhan.enums.LeadServiceTypeEnum;

@Entity
// "lead" is a reserved word in MySQL 8.0.14+ (the LEAD() window function) — an unquoted
// CREATE TABLE/INSERT against that name fails with a SQLGrammarException, so this uses the
// plural instead of needing every query to backtick-quote the identifier.
@Table(name = "leads")
public class Lead {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "source")
	private String source;

	@Column(name = "source_latitude")
	private String sourceLatitude;

	@Column(name = "source_longitude")
	private String sourceLongitude;

	@Column(name = "destination")
	private String destination;

	@Column(name = "destination_latitude")
	private String destinationLatitude;

	@Column(name = "destination_longitude")
	private String destinationLongitude;

	@Column(name = "mobile_number")
	private String mobileNumber;

	@Column(name = "service_type")
	private LeadServiceTypeEnum serviceType;

	@Column(name = "service_date")
	private LocalDate serviceDate;

	// Car/Bike -> engine CC, Package -> weight + unit (e.g. "50 KG"), Home Shifting -> BHK,
	// Book Vehicle -> vehicle type. One free-text column since each service type needs a
	// different kind of detail and this is a lightweight lead-capture table, not a booking.
	@Column(name = "service_detail")
	private String serviceDetail;

	@Column(name = "created_date")
	private LocalDateTime createdDate;

	@PrePersist
	private void onCreate() {
		createdDate = LocalDateTime.now();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public String getSourceLatitude() {
		return sourceLatitude;
	}

	public void setSourceLatitude(String sourceLatitude) {
		this.sourceLatitude = sourceLatitude;
	}

	public String getSourceLongitude() {
		return sourceLongitude;
	}

	public void setSourceLongitude(String sourceLongitude) {
		this.sourceLongitude = sourceLongitude;
	}

	public String getDestination() {
		return destination;
	}

	public void setDestination(String destination) {
		this.destination = destination;
	}

	public String getDestinationLatitude() {
		return destinationLatitude;
	}

	public void setDestinationLatitude(String destinationLatitude) {
		this.destinationLatitude = destinationLatitude;
	}

	public String getDestinationLongitude() {
		return destinationLongitude;
	}

	public void setDestinationLongitude(String destinationLongitude) {
		this.destinationLongitude = destinationLongitude;
	}

	public String getMobileNumber() {
		return mobileNumber;
	}

	public void setMobileNumber(String mobileNumber) {
		this.mobileNumber = mobileNumber;
	}

	public LeadServiceTypeEnum getServiceType() {
		return serviceType;
	}

	public void setServiceType(LeadServiceTypeEnum serviceType) {
		this.serviceType = serviceType;
	}

	public LocalDate getServiceDate() {
		return serviceDate;
	}

	public void setServiceDate(LocalDate serviceDate) {
		this.serviceDate = serviceDate;
	}

	public String getServiceDetail() {
		return serviceDetail;
	}

	public void setServiceDetail(String serviceDetail) {
		this.serviceDetail = serviceDetail;
	}

	public LocalDateTime getCreatedDate() {
		return createdDate;
	}

	public void setCreatedDate(LocalDateTime createdDate) {
		this.createdDate = createdDate;
	}
}
