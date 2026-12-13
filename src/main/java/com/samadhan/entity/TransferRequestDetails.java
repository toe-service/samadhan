package com.samadhan.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import javax.persistence.CascadeType;
import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;
import javax.persistence.OneToOne;
import javax.persistence.PrePersist;
import javax.persistence.PreUpdate;
import javax.persistence.Table;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.samadhan.enums.DimensionUnit;
import com.samadhan.enums.ParcelTypeEnum;
import com.samadhan.enums.VehicleCategoryEnum;
import com.samadhan.enums.VehicleTypeEnum;
import com.samadhan.enums.VendorPickupVehicleEnum;
import com.samadhan.enums.rideStatusEnum;
import com.samadhan.enums.serviceTypeEnum;

@Entity
@Table(name="transfer_request_details")
public class TransferRequestDetails {
	

	public DimensionUnit getDimensionUnit() {
		return dimensionUnit;
	}

	public void setDimensionUnit(DimensionUnit dimensionUnit) {
		this.dimensionUnit = dimensionUnit;
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	// Not persisted — populated only when this ride is returned from the vendor-availability
	// matching endpoint, to say why it matched (POSTING_ROUTE vs RETURN_TRIP) without changing
	// the response shape every other consumer of this entity already relies on.
	@javax.persistence.Transient
	private String matchType;

	@javax.persistence.Transient
	private Double matchDistanceKm;

	// How close the match is, as a percentage (100 = right at the endpoint/on the route line,
	// 0 = at the edge of the matching radius) — see VendorAvailabilityServiceImpl for the
	// distance-to-percent conversion. Same not-persisted reasoning as matchType above.
	@javax.persistence.Transient
	private Integer matchScorePercent;

	// How closely sized the posting's vehicle is to what this request actually needs (100 = exact
	// capacity, dropping as the posting's vehicle is oversized for the job) — null when the check
	// doesn't apply (posting has no specific vehicleType, request isn't a whole-vehicle service,
	// or either side's vehicle size isn't known). Same not-persisted reasoning as matchType above;
	// already folded into matchScorePercent's overall average, exposed separately here so the
	// frontend can show it on its own instead of only as part of the combined score.
	@javax.persistence.Transient
	private Integer vehicleMatchPercent;

	public String getMatchType() {
		return matchType;
	}

	public void setMatchType(String matchType) {
		this.matchType = matchType;
	}

	public Double getMatchDistanceKm() {
		return matchDistanceKm;
	}

	public void setMatchDistanceKm(Double matchDistanceKm) {
		this.matchDistanceKm = matchDistanceKm;
	}

	public Integer getMatchScorePercent() {
		return matchScorePercent;
	}

	public Integer getVehicleMatchPercent() {
		return vehicleMatchPercent;
	}

	public void setVehicleMatchPercent(Integer vehicleMatchPercent) {
		this.vehicleMatchPercent = vehicleMatchPercent;
	}

	public void setMatchScorePercent(Integer matchScorePercent) {
		this.matchScorePercent = matchScorePercent;
	}


	@Column(name="ride_start_time")
	 @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	 private LocalDateTime ridestartTime;
	 
	 @Column(name="ride_end_time")
	 @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
	 private LocalDateTime rideendTime;
	 
	 @Column(name="destination_latitude")
	 private String destinationLatitude;
	
	 @Column(name="destination_longitude")
	 private String destinationLongitude;
	 
	 @Column(name="user_type")
	 private String userType;
	 
	 @Column(name="destination")
	 private String destination;
	 
	 @Column(name="source_latitude")
	 private String sourceLatitude;
	 
	 @Column(name="source_longitude")
	 private String sourceLongitude;
	 
	 @Column(name="source")
	 private String source;

	 // Assigned once, the first time PaymentController#generateInvoice is called for this ride —
	 // stays fixed on every re-download after that. Not derived from the ride's own id: GST
	 // invoice numbers must be a clean sequential series per supplier (vendor), so this is built
	 // from TransferVendor's own per-vendor/per-financial-year counter instead.
	 @Column(name="invoice_number")
	 private String invoiceNumber;

	 @Column(name="dimension_unit")
	 private DimensionUnit dimensionUnit;
	 
	 @Column(name="service_type")
	 private serviceTypeEnum serviceType;
	 
	 @Column(name="vendor_pickup_vehicle")
	 private VendorPickupVehicleEnum VendorPickupVehicle;
	 

	 @OneToOne(cascade = CascadeType.MERGE)
	 @JoinColumn(name = "user_id", referencedColumnName = "id")
	// @JsonIgnore
	 private UserDetails userDetails;

	 @OneToOne(cascade = CascadeType.ALL)
	 @JoinColumn(name = "parcel_details_id", referencedColumnName = "id")
	 private ParcelDetails parcelDetails;

	 @OneToOne(cascade = CascadeType.MERGE)
	 @JoinColumn(name = "driver_id", referencedColumnName = "id")
	// @JsonIgnore
	 private Driver driver;
	 
	 
	 
	 @OneToMany(
		        mappedBy = "transferRequestDetail",
		        cascade = CascadeType.ALL,
		        orphanRemoval = true
		)
		@JsonIgnore
		private List<WalletTransaction> walletTransactions;
	 
	 public List<WalletTransaction> getWalletTransactions() {
		return walletTransactions;
	}

	public void setWalletTransactions(List<WalletTransaction> walletTransactions) {
		this.walletTransactions = walletTransactions;
	}

	@ManyToOne(cascade = CascadeType.MERGE)
	 @JoinColumn(name = "transfer_id", referencedColumnName = "id")
	 @JsonIgnoreProperties({ "transferRequests","drivers", "vehicles",
		    "vendorPassword"})
	 private TransferVendor transferVendor;
	 
	 @Column(name="vehicle_type")
	 private VehicleTypeEnum VehicleType;
	 
	 @Column(name="parcel_type")
	 private ParcelTypeEnum ParcelType;
	 
	 @Column(name="ride_cost")
	 private double rideCost;

	 @Column(name="pickup_date")
	 private LocalDate pickupDate;
	 
	 @Column(name="pickup_time")
	 private LocalTime pickupTime;
	 
	 @Column(name="pickup_schedule")
	 private String pickupSchedule;
	 
	 @Column(name="transfer_status")
	 private rideStatusEnum transferStatus;
	 
	 @Column(name="otp")
	 private Integer otp;
	 
	 @Column(name="closure_otp")
	 private Integer  closureotp;

	 @Column(name="start_otp")
	 private Integer startOtp;
	 
	 @OneToOne(cascade = CascadeType.MERGE)
	 @JoinColumn(name = "vehicle_id", referencedColumnName = "id")
	 private Vehicle vehicleId;
	 
//	 @Column(name="vehicle_id")
//	 private Integer vehicleId;
	 
	 @Column(name="request_created_date")
	 private LocalDateTime requestCreatedDate;
	 
	 @Column(name="request_approval_date")
	 private LocalDateTime RequestApprovalDate;
	 
	 @Column(name="driver_assigned_date")
	 private LocalDateTime DriverAssignDateTime;
	 
	 @Column(name="handovered_date")
	 private LocalDateTime HandoveredDateTime;
	 
	 @Column(name="vehicle_assign_date")
	 private LocalDateTime VehicleAssignDateTime;
	 
	 @Column(name = "distance_km")
	 private Double distanceKm;
	 
	 @Column(name = "ride_without_tax")
	 private Double rideWithoutTaxCalculation;
	 
	 @Column(name = "gst_cost")
	 private Double gstCost;
	 
	 @Column(name = "loading_Unloading_cost")
	 private Double loadingUnloading;
	 
	 @Column(name = "packaging_cost")
	 private Double packagingCost;
	 
	 @Column(name = "helper_required")
	 private Boolean helperRequired = false;

	 @Column(name = "helper_count")
	 private Integer helperCount = 0;

	 @Column(name = "vehicle_category")
	 private VehicleCategoryEnum vehicleCategory;

	 @Column(name = "instant_booking")
	 private Boolean instantBooking = false;

	 // Set once by OverduePickupScheduler the first time it re-notifies nearby vehicles about this
	 // request still being PENDING/unassigned past its pickup time — prevents notifying repeatedly
	 // on every scheduler run for the same stuck request. Null means "not yet flagged overdue".
	 @Column(name = "overdue_notified_at")
	 private LocalDateTime overdueNotifiedAt;

	 public LocalDateTime getOverdueNotifiedAt() {
		 return overdueNotifiedAt;
	 }

	 public void setOverdueNotifiedAt(LocalDateTime overdueNotifiedAt) {
		 this.overdueNotifiedAt = overdueNotifiedAt;
	 }

	 // Set once by OverduePickupScheduler's proactive reminder, sent PICKUP_REMINDER_LEAD_MINUTES
	 // before a still-pending scheduled booking's pickup window starts (e.g. 2:30 PM for a
	 // "3 PM - 6 PM" slot) — a nudge before the window opens, distinct from overdueNotifiedAt
	 // (which only fires after the window has already fully passed).
	 @Column(name = "pickup_reminder_sent_at")
	 private LocalDateTime pickupReminderSentAt;

	 public LocalDateTime getPickupReminderSentAt() {
		 return pickupReminderSentAt;
	 }

	 public void setPickupReminderSentAt(LocalDateTime pickupReminderSentAt) {
		 this.pickupReminderSentAt = pickupReminderSentAt;
	 }

	 // Soft-delete flag set by requestTransferDelete — keeps the row (and its wallet_transaction/
	 // cancelled_request history) intact instead of hard-deleting, while every vendor/vehicle/
	 // user/driver-facing feed query excludes is_deleted=1 rows so it disappears from view.
	 @Column(name = "is_deleted")
	 private Boolean isDeleted = false;

	 public Boolean getIsDeleted() {
		 return isDeleted;
	 }

	 public void setIsDeleted(Boolean isDeleted) {
		 this.isDeleted = isDeleted;
	 }

	 // Set once at creation when this was the placing user's very first order (see
	 // TransferRequestRepository#countActiveRequestsByUserId). The 10% discount is already baked
	 // into ride_cost itself (discountAmount kept here only for display/audit) — what makes this a
	 // platform-funded promo rather than a vendor-funded one is that calculateAcceptanceFee/
	 // calculateCompletioneFee both return 0 whenever this flag is true, instead of a fee
	 // proportional to the (already-discounted) ride_cost.
	 @Column(name = "first_order_discount_applied")
	 private Boolean firstOrderDiscountApplied = false;

	 @Column(name = "first_order_discount_amount")
	 private Double firstOrderDiscountAmount;

	 public Boolean getFirstOrderDiscountApplied() {
		 return firstOrderDiscountApplied;
	 }

	 public void setFirstOrderDiscountApplied(Boolean firstOrderDiscountApplied) {
		 this.firstOrderDiscountApplied = firstOrderDiscountApplied;
	 }

	 public Double getFirstOrderDiscountAmount() {
		 return firstOrderDiscountAmount;
	 }

	 public void setFirstOrderDiscountAmount(Double firstOrderDiscountAmount) {
		 this.firstOrderDiscountAmount = firstOrderDiscountAmount;
	 }

	 @Column(name = "goods_type")
	 private String goodsType;
	 
	 @Column(name = "home_type")
	 private String HomeType;
	 
	 @Column(name = "packaging_type")
	 private String PackingType;
	 
	 @Column(name="from_floor")
	 private Integer fromFloor;
	 
	 @Column(name="lift_available")
	 private Boolean liftAvailable;
	 
	 @Column(name="receiver_name")
	 private String receiverName;
	 
	 @Column(name="receiver_number")
	 private String receiverNumber;

	 // "#TR" + this ride's own id + the first 2 digits of the customer's contact number + the
	 // 2-digit month and 2-digit year it was created, e.g. "#TR340721026" (id 340, contact
	 // starting "72", created Oct(10) '26) — a vendor-facing label less bare than the raw
	 // numeric id. Set once, right after creation, and never recomputed — same "assigned once"
	 // convention as invoiceNumber above.
	 @Column(name="display_request_id")
	 private String displayRequestId;

	 public String getDisplayRequestId() {
		return displayRequestId;
	 }

	 public void setDisplayRequestId(String displayRequestId) {
		this.displayRequestId = displayRequestId;
	 }

	 // Snapshot of Vehicle.currentLocation taken at ride completion, so a completed ride keeps
	 // showing where it ended even after the vehicle moves on to its next job.
	 @Column(name="vehicle_last_location")
	 private String vehicleLastLocation;

	 public String getVehicleLastLocation() {
		return vehicleLastLocation;
	 }

	 public void setVehicleLastLocation(String vehicleLastLocation) {
		this.vehicleLastLocation = vehicleLastLocation;
	 }

	 // Customer's post-ride rating — 1 to 5, set once via POST /transfer/rateRide after this ride
	 // reaches COMPLETED. ratedAt null means not yet rated, which is what the user app's "has this
	 // ride already been rated" check (whether to still show the popup) is keyed on.
	 @Column(name="rating")
	 private Integer rating;

	 @Column(name="rating_comment")
	 private String ratingComment;

	 @Column(name="rated_at")
	 private LocalDateTime ratedAt;

	 public Integer getRating() {
		return rating;
	 }

	 public void setRating(Integer rating) {
		this.rating = rating;
	 }

	 public String getRatingComment() {
		return ratingComment;
	 }

	 public void setRatingComment(String ratingComment) {
		this.ratingComment = ratingComment;
	 }

	 public LocalDateTime getRatedAt() {
		return ratedAt;
	 }

	 public void setRatedAt(LocalDateTime ratedAt) {
		this.ratedAt = ratedAt;
	 }

	public Integer getFromFloor() {
		return fromFloor;
	}

	public void setFromFloor(Integer fromFloor) {
		this.fromFloor = fromFloor;
	}

	public Boolean getLiftAvailable() {
		return liftAvailable;
	}

	public void setLiftAvailable(Boolean liftAvailable) {
		this.liftAvailable = liftAvailable;
	}

	public Boolean getHelperRequired() {
		return helperRequired;
	}

	public void setHelperRequired(Boolean helperRequired) {
		this.helperRequired = helperRequired;
	}

	public Integer getHelperCount() {
		return helperCount;
	}

	public void setHelperCount(Integer helperCount) {
		this.helperCount = helperCount;
	}

	public VehicleCategoryEnum getVehicleCategory() {
		return vehicleCategory;
	}

	public void setVehicleCategory(VehicleCategoryEnum vehicleCategory) {
		this.vehicleCategory = vehicleCategory;
	}

	public Boolean getInstantBooking() {
		return instantBooking;
	}

	public void setInstantBooking(Boolean instantBooking) {
		this.instantBooking = instantBooking;
	}

	public Long getId() {
		return id;
	}

	public rideStatusEnum getTransferStatus() {
		return transferStatus;
	}

	public void setTransferStatus(rideStatusEnum transferStatus) {
		this.transferStatus = transferStatus;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public LocalDateTime getRidestartTime() {
		return ridestartTime;
	}

	public void setRidestartTime(LocalDateTime ridestartTime) {
		this.ridestartTime = ridestartTime;
	}

	public LocalDateTime getRideendTime() {
		return rideendTime;
	}

	public void setRideendTime(LocalDateTime rideendTime) {
		this.rideendTime = rideendTime;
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

	public String getInvoiceNumber() {
		return invoiceNumber;
	}

	public void setInvoiceNumber(String invoiceNumber) {
		this.invoiceNumber = invoiceNumber;
	}

	public UserDetails getUserDetails() {
		return userDetails;
	}

	public void setUserDetails(UserDetails userDetails) {
		this.userDetails = userDetails;
	}

	public VehicleTypeEnum getVehicleType() {
		return VehicleType;
	}

	public void setVehicleType(VehicleTypeEnum vehicleType) {
		VehicleType = vehicleType;
	}

	public double getRideCost() {
		return rideCost;
	}

	public void setRideCost(double rideCost) {
		this.rideCost = rideCost;
	}

	public LocalDate getPickupDate() {
		return pickupDate;
	}

	public void setPickupDate(LocalDate pickupDate) {
		this.pickupDate = pickupDate;
	}

	public LocalTime getPickupTime() {
		return pickupTime;
	}

	public void setPickupTime(LocalTime pickupTime) {
		this.pickupTime = pickupTime;
	}

	public String getPickupSchedule() {
		return pickupSchedule;
	}

	public void setPickupSchedule(String pickupSchedule) {
		this.pickupSchedule = pickupSchedule;
	}

	public Driver getDriver() {
		return driver;
	}

	public void setDriver(Driver driver) {
		this.driver = driver;
	}

	public String getDestination() {
		return destination;
	}

	public void setDestination(String destination) {
		this.destination = destination;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public Integer getOtp() {
		return otp;
	}

	public void setOtp(Integer otp) {
		this.otp = otp;
	}

	public Integer getStartOtp() {
		return startOtp;
	}

	public void setStartOtp(Integer startOtp) {
		this.startOtp = startOtp;
	}

//	public Integer getVehicleId() {
//		return vehicleId;
//	}
//
//	public void setVehicleId(Integer vehicleId) {
//		this.vehicleId = vehicleId;
//	}

	public LocalDateTime getRequestApprovalDate() {
		return RequestApprovalDate;
	}

	public Vehicle getVehicleId() {
		return vehicleId;
	}

	public void setVehicleId(Vehicle vehicleId) {
		this.vehicleId = vehicleId;
	}

	public void setRequestApprovalDate(LocalDateTime requestApprovalDate) {
		RequestApprovalDate = requestApprovalDate;
	}

	public LocalDateTime getDriverAssignDateTime() {
		return DriverAssignDateTime;
	}

	public void setDriverAssignDateTime(LocalDateTime driverAssignDateTime) {
		DriverAssignDateTime = driverAssignDateTime;
	}

	public LocalDateTime getHandoveredDateTime() {
		return HandoveredDateTime;
	}

	public void setHandoveredDateTime(LocalDateTime handoveredDateTime) {
		HandoveredDateTime = handoveredDateTime;
	}

	public TransferVendor getTransferVendor() {
		return transferVendor;
	}

	public void setTransferVendor(TransferVendor transferVendor) {
		this.transferVendor = transferVendor;
	}

	public Integer getClosureotp() {
		return closureotp;
	}

	public void setClosureotp(Integer closureotp) {
		this.closureotp = closureotp;
	}

	public LocalDateTime getVehicleAssignDateTime() {
		return VehicleAssignDateTime;
	}

	public void setVehicleAssignDateTime(LocalDateTime vehicleAssignDateTime) {
		VehicleAssignDateTime = vehicleAssignDateTime;
	}

//	public TransferVendor gettransferVendor() {
//		return transferVendor;
//	}
//
//	public void settransferVendor(TransferVendor transferVendor) {
//		this.transferVendor = transferVendor;
//	}


	public Double getDistanceKm() {
		return distanceKm;
	}

	public void setDistanceKm(Double distanceKm) {
		this.distanceKm = distanceKm;
	}

	// True when this ride needs an agent to consolidate it into a shared vehicle route instead
	// of the vendor assigning one of their own vehicles directly — long-haul (>100km) Car/Bike/
	// Package transfers only. Whole-vehicle bookings (BOOKVEHICLE) and anything ≤100km are
	// always direct, existing-flow assignment. A real persisted column (see migration 026) rather
	// than a computed-only getter, kept in sync by computeAgentInvolved() below on every
	// insert/update — purely additive, no existing field or endpoint changes.
	@Column(name = "agent_involved")
	private Boolean agentInvolved;

	public Boolean getAgentInvolved() {
		return agentInvolved;
	}

	public void setAgentInvolved(Boolean agentInvolved) {
		this.agentInvolved = agentInvolved;
	}

	// Runs automatically before every save (regardless of which code path — creation, distance
	// getting set/updated later, status changes, etc.) so agent_involved can never drift out of
	// sync with the ride's own distance/service/parcel type.
	//
	// Reads parcel type from parcelDetails.getParcelType(), NOT this class's own ParcelType field
	// above — confirmed against production data that this entity's own parcel_type column is
	// always null (dead/legacy column, never written by any code path); the real value lives on
	// the related parcel_details row instead.
	@PrePersist
	@PreUpdate
	private void computeAgentInvolved() {
		ParcelTypeEnum actualParcelType = parcelDetails != null ? parcelDetails.getParcelType() : null;
		if (serviceType != serviceTypeEnum.TRANSFERSERVICE || actualParcelType == null || distanceKm == null) {
			agentInvolved = false;
			return;
		}
		boolean isParcelEligible = actualParcelType == ParcelTypeEnum.Car
				|| actualParcelType == ParcelTypeEnum.Bike
				|| actualParcelType == ParcelTypeEnum.Package;
		agentInvolved = isParcelEligible && distanceKm > 100;
	}

	public LocalDateTime getRequestCreatedDate() {
		return requestCreatedDate;
	}

	public void setRequestCreatedDate(LocalDateTime requestCreatedDate) {
		this.requestCreatedDate = requestCreatedDate;
	}

	public ParcelTypeEnum getParcelType() {
		return ParcelType;
	}

	public void setParcelType(ParcelTypeEnum parcelType) {
		ParcelType = parcelType;
	}

	public ParcelDetails getParcelDetails() {
		return parcelDetails;
	}

	public void setParcelDetails(ParcelDetails parcelDetails) {
		this.parcelDetails = parcelDetails;
	}

	public String getUserType() {
		return userType;
	}

	public void setUserType(String userType) {
		this.userType = userType;
	}

	public Double getRideWithoutTaxCalculation() {
		return rideWithoutTaxCalculation;
	}

	public void setRideWithoutTaxCalculation(Double rideWithoutTaxCalculation) {
		this.rideWithoutTaxCalculation = rideWithoutTaxCalculation;
	}

	public Double getGstCost() {
		return gstCost;
	}

	public void setGstCost(Double gstCost) {
		this.gstCost = gstCost;
	}

	public Double getLoadingUnloading() {
		return loadingUnloading;
	}

	public void setLoadingUnloading(Double loadingUnloading) {
		this.loadingUnloading = loadingUnloading;
	}

	public Double getPackagingCost() {
		return packagingCost;
	}

	public void setPackagingCost(Double packagingCost) {
		this.packagingCost = packagingCost;
	}

	public serviceTypeEnum getServiceType() {
		return serviceType;
	}

	public void setServiceType(serviceTypeEnum serviceType) {
		this.serviceType = serviceType;
	}

	public VendorPickupVehicleEnum getVendorPickupVehicle() {
		return VendorPickupVehicle;
	}

	public void setVendorPickupVehicle(VendorPickupVehicleEnum vendorPickupVehicle) {
		VendorPickupVehicle = vendorPickupVehicle;
	}

	public String getGoodsType() {
		return goodsType;
	}

	public void setGoodsType(String goodsType) {
		this.goodsType = goodsType;
	}

	public String getHomeType() {
		return HomeType;
	}

	public void setHomeType(String homeType) {
		HomeType = homeType;
	}

	public String getPackingType() {
		return PackingType;
	}

	public void setPackingType(String packingType) {
		PackingType = packingType;
	}

	public String getReceiverName() {
		return receiverName;
	}

	public void setReceiverName(String receiverName) {
		this.receiverName = receiverName;
	}

	public String getReceiverNumber() {
		return receiverNumber;
	}

	public void setReceiverNumber(String receiverNumber) {
		this.receiverNumber = receiverNumber;
	}


	 
}
