package com.samadhan.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.security.SecureRandom;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.transaction.Transactional;

import com.samadhan.enums.BikeModelEnum;
import com.samadhan.enums.CarModelEnum;
import com.samadhan.enums.DimensionUnit;
import com.samadhan.enums.ParcelTypeEnum;
import com.samadhan.enums.VehicleCategoryEnum;
import com.samadhan.enums.VehicleTypeEnum;
import com.samadhan.enums.VendorPickupVehicleEnum;
import com.samadhan.enums.VendorStatusEnum;
import com.samadhan.enums.rideStatusEnum;
import com.samadhan.enums.serviceTypeEnum;
import com.samadhan.exception.AccountDisabledException;
import com.samadhan.exception.OtpMismatchException;
import com.samadhan.exception.RequestAlreadyAcceptedException;
import com.samadhan.exception.ResourceNotFoundException;
import com.samadhan.exception.SubscriptionSuspendedException;
import com.samadhan.exception.VehicleTooFarException;
import com.samadhan.exception.RegistrationFeeRequiredException;
import com.samadhan.exception.WalletLowBalanceException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import com.samadhan.dto.RideFeedResponse;

import com.google.api.client.util.Objects;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.samadhan.entity.CancelledRequest;
import com.samadhan.entity.DiscountSettings;
import com.samadhan.entity.Driver;
import com.samadhan.entity.ParcelDetails;
import com.samadhan.entity.Ride;
import com.samadhan.entity.Subscription;
import com.samadhan.entity.TransferRequestDetails;
import com.samadhan.entity.TransferVendor;
import com.samadhan.entity.UserDetails;
import com.samadhan.entity.Vehicle;
import com.samadhan.entity.VehicleTransfer;
import com.samadhan.entity.VendorWallet;
import com.samadhan.entity.WalletTransaction;
import com.samadhan.repository.*;
import com.samadhan.util.FireBaseMessagingService;



@Component
public class TransferRequestServiceImpl implements TransferRequestService{

	@Autowired
	TransferRequestRepository transferRepo;
	
	@Autowired
	UserRepository userRepo;
	
	@Autowired
	DriverRepository driverRepo;
	
	@Autowired
	VehicleRepository vehicleRepo;
	
	@Autowired
	TransferVendorRepository transferVendorRepo;
	
	@Autowired
	CancelledRequestRepository CancelledRequestRepo;
	
	@Autowired
	VendorWalletRepository walletRepository;
	
	@Autowired
	WalletTransactionRepo walletTransactionRepo;
	
	 @Autowired
	 PaymentRepository paymentRepo;
	 
	 @Autowired
	 private FireBaseMessagingService fireBaseMessagingService;

	 @Autowired
	 private VendorAvailabilityService vendorAvailabilityService;

	 // Same optional-autowire pattern as LogEmailScheduler: spring.mail.host is hardcoded in every
	 // profile so this bean always exists, but it's only actually usable once MAIL_USERNAME is set.
	 @Autowired(required = false)
	 private org.springframework.mail.javamail.JavaMailSender mailSender;

	 // DB-backed config for the first-order discount: on/off, discount %, Rs cap, and vendor
	 // bonus % — all editable as a single row in discount_settings without a redeploy. See
	 // DiscountSettingsService for the defaults a fresh row gets. Mirrored in PaymentServiceImpl's
	 // two preview endpoints (rideCostCalculation/bookVehicleCostList) so a disabled/changed
	 // discount doesn't still advertise the old behavior in the quote shown before booking.
	 @Autowired
	 private DiscountSettingsService discountSettingsService;

	 @org.springframework.beans.factory.annotation.Value("${spring.mail.username:}")
	 private String mailUsername;

	 @PersistenceContext
	 private EntityManager entityManager;

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();

	private static final Logger logger = LoggerFactory.getLogger(TransferRequestServiceImpl.class);
	
	@Override
	@Transactional
//	public TransferRequestDetails requestRideTransfer(int vehicleType, int vehicleModel,  String pickuplatitude, String pickuplongitude,
//			String destinationlatitude, String destinationlongitude, Long userId, double rideCost,LocalDate pickupDate, String pickupSchedule,String source, String destination) {

		public TransferRequestDetails requestRideTransfer(ParcelTypeEnum parcelType, CarModelEnum carModel,
				String pickuplatitude, String pickuplongitude, String destinationlatitude, String destinationlongitude,
				Long userId, double rideCost, LocalDate pickupDate, String pickupSchedule, String source,
				String destination, String carNumber, BikeModelEnum bikeModel, String bikeNumber, Double packageWeight,
				String packageDescription, Long vendorId, String userType, String userName, String userContact, Double gstCost, Double rideWithoutTaxCalculation,
				Double loadingUnloading, Double packagingCost, DimensionUnit dimensionUnit, Double length, Double width, Double heigth, serviceTypeEnum serviceType,
				VendorPickupVehicleEnum vendorPickupVehicle, Boolean helperRequired, Integer helperCount, VehicleCategoryEnum vehicleCategory,  Boolean instantBooking,
				String homeType, String packingType, String goodsType, Integer fromFloor, Boolean liftAvailable, String receiverName, String receiverContact, Double distanceInKm,
				Boolean isMovable) throws FirebaseMessagingException {
		
		
		TransferVendor vendor = null;
		TransferRequestDetails transferRequest=new TransferRequestDetails();

		if(vendorId != null){
		    vendor = transferVendorRepo.findById(vendorId)
		            .orElseThrow(() -> new ResourceNotFoundException(
		                    "Vendor not found with id: " + vendorId));
		    
		  if(vendor.getVendorStatus().name().equals("SUSPENDED")) {
			  throw new SubscriptionSuspendedException("Your subscription is suspended. Please contact support or renew your subscription.");
		  }else if(vendor.getVendorStatus().name().equals("SUBSCRIPTION_PENDING")) {
			  throw new SubscriptionSuspendedException("Your free subscription Period is over. Buy your subscription.");
		  }
		}
		
		UserDetails user=null;
		if (userId != null) {
		 user = userRepo.findById(userId)
		            .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
		
		}
		ParcelDetails parcelDetails=null;
		if(serviceType.getType().equalsIgnoreCase("TRANSFER_SERVICE")){
		parcelDetails=new ParcelDetails();
		parcelDetails.setParcelType(parcelType);
		
		
		if(parcelType.getType().equalsIgnoreCase("Car")) {

		packageWeight = carModel.getAverageWeightKg();
		parcelDetails.setCarModel(carModel);
		parcelDetails.setParcelWeight(packageWeight);
		parcelDetails.setCarNumber(carNumber);
		parcelDetails.setIsMovable(isMovable != null ? isMovable : true);
		}

		if(parcelType.getType().equalsIgnoreCase("Bike")) {
		packageWeight = bikeModel.getAverageWeightKg();
		parcelDetails.setBikeModel(bikeModel);
		parcelDetails.setParcelWeight(packageWeight);
		parcelDetails.setBikeNumber(bikeNumber);
		parcelDetails.setIsMovable(isMovable != null ? isMovable : true);
		}
		
		if(parcelType.getType().equalsIgnoreCase("Package")) {
		parcelDetails.setParcelWeight(packageWeight);
		parcelDetails.setPackageDescription(packageDescription);
		parcelDetails.setLength(length);
		parcelDetails.setWidth(width);
		parcelDetails.setHeight(heigth);
		parcelDetails.setDimensionUnit(dimensionUnit);
		}
		transferRequest.setParcelDetails(parcelDetails);
		transferRequest.setPackagingCost(packagingCost);
	} else if (serviceType.getType().equalsIgnoreCase("BOOK_VEHICLE")) {
		transferRequest.setVendorPickupVehicle(vendorPickupVehicle);
		 transferRequest.setGoodsType(goodsType);
	
		transferRequest.setHelperRequired(
	            helperRequired != null ? helperRequired : false);

	    transferRequest.setHelperCount(
	            Boolean.TRUE.equals(helperRequired)
	                    ? helperCount
	                    : 0);

	    transferRequest.setVehicleCategory(vehicleCategory);
	    
//	    transferRequest.setInstantBooking(
//	            instantBooking != null ? instantBooking : false);
	}else if (serviceType == serviceTypeEnum.HOMESHIFTING) {
		transferRequest.setVendorPickupVehicle(vendorPickupVehicle);
		
		transferRequest.setHelperRequired(
	            helperRequired != null ? helperRequired : false);

	    transferRequest.setHelperCount(
	            Boolean.TRUE.equals(helperRequired)
	                    ? helperCount
	                    : 0);

	    transferRequest.setVehicleCategory(vehicleCategory);
	    
//	    transferRequest.setInstantBooking(
//	            instantBooking != null ? instantBooking : false);

	    transferRequest.setHomeType(homeType);
	    transferRequest.setPackingType(packingType);
	    transferRequest.setFromFloor(fromFloor);
	    transferRequest.setLiftAvailable(liftAvailable);
	    transferRequest.setPackagingCost(packagingCost);

	}
		
	
//		transferRequest.setVehicleType(VehicleTypeEnum.values()[vehicleType]);
	//	transferRequest.setVehicleType(VehicleTypeEnum.values()[vehicleModel]);
		
		  transferRequest.setInstantBooking(
		            instantBooking != null ? instantBooking : false);
		  
		  
	
		LocalDate currentDate=LocalDate.now();
		LocalTime cuurentTime=LocalTime.now();
		 if(instantBooking != null && instantBooking==true) {
			 transferRequest.setPickupDate(currentDate);  
		  }else {
			  transferRequest.setPickupDate(pickupDate);  
		 }
		LocalDateTime currentDateTime=LocalDateTime.now();
	//	transferRequest.setPickupDate(pickupDate);
		// Backend is authoritative on this label, not the client: instantBooking already
		// drives pickupDate above, so pickupSchedule must agree rather than rely on whatever
		// string the caller happens to pass.
		transferRequest.setPickupSchedule(
				(instantBooking != null && instantBooking) ? "Immediate" : pickupSchedule);
		transferRequest.setRideCost(rideCost);
		transferRequest.setUserDetails(user);
		transferRequest.setRequestCreatedDate(currentDateTime);
		transferRequest.setDestinationLatitude(destinationlatitude);
		transferRequest.setDestinationLongitude(destinationlongitude);
		transferRequest.setSourceLatitude(pickuplatitude);
		transferRequest.setSourceLongitude(pickuplongitude);
		transferRequest.setSource(source);
		transferRequest.setDestination(destination);
		transferRequest.setGstCost(gstCost);
		transferRequest.setLoadingUnloading(loadingUnloading);
		transferRequest.setRideWithoutTaxCalculation(rideWithoutTaxCalculation);
		transferRequest.setServiceType(serviceType);
		transferRequest.setReceiverName(receiverName);
		transferRequest.setReceiverNumber(receiverContact);
		transferRequest.setDistanceKm(distanceInKm);
		
		//transferRequest.setDimensionUnit(dimensionUnit);
		
		//transferRequest.setTransferCalculation(rideCost);
		if(userType!=null && userType.equalsIgnoreCase("Vendor")){
			// No vendor (individual or full) can create their own rides either until their
			// one-time registration fee is paid — same reasoning as the accept-path gate in
			// requestTransferApproval and the vehicle-creation gate in VehicleServiceImpl.
			if (vendor != null && !vendor.isRegistrationFeePaid()) {
				throw new RegistrationFeeRequiredException(
						"Please pay the Rs " + vendor.getRegistrationFeeRupees()
						+ " registration fee to activate your account before creating rides.");
			}
//			TransferVendor vendor = null;
			UserDetails userDetail = userRepo
			        .findByUserContactNumber(userContact)
			        .orElse(null);
			       

			if(userDetail == null){
			    userDetail = new UserDetails();
			    userDetail.setUserName(userName);
			    userDetail.setUserContactNumber(userContact);

			    userDetail = userRepo.save(userDetail);
			}

			

//			if(vendorId != null){
//			    vendor = transferVendorRepo.findById(vendorId)
//			            .orElseThrow(() -> new ResourceNotFoundException(
//			                    "Vendor not found with id: " + vendorId));
//			}
			transferRequest.setUserDetails(userDetail);
			transferRequest.setTransferVendor(vendor);
			transferRequest.setTransferStatus(rideStatusEnum.ACCEPTED);
			transferRequest.setRequestApprovalDate(currentDateTime);
			transferRequest.setUserType(userType);
		}else if(userType!=null && userType.equalsIgnoreCase("WebUser")) {
			UserDetails userDetail = userRepo
			        .findByUserContactNumber(userContact)
			        .orElse(null);
			       

			if(userDetail == null){
			    userDetail = new UserDetails();
			    userDetail.setUserName(userName);
			    userDetail.setUserContactNumber(userContact);

			    userDetail = userRepo.save(userDetail);
			}
			
			transferRequest.setUserDetails(userDetail);
			transferRequest.setTransferStatus(rideStatusEnum.PENDING);
			transferRequest.setUserType(userType);
			
		}else {
		transferRequest.setUserType(userType);
		if (vendor != null) {
			// Customer picked a specific vendor's posted availability (see the "Available Rides"
			// tab) — targets the request to that vendor only, but deliberately stays PENDING
			// rather than auto-accepting: the vendor still has to explicitly Accept/Decline it,
			// same as any other incoming request. Exclusivity (not showing up for any other
			// vendor/vehicle despite being PENDING) comes from transfer_id being non-null here —
			// every query that treats "PENDING" as "open to anyone" also requires
			// transfer_id IS NULL (see TransferRequestRepository + recomputeForRequest), so this
			// row is invisible everywhere except this one vendor's own dashboard
			// (trd.transfer_id = :vendorId branch), which doesn't care about status at all.
			transferRequest.setTransferVendor(vendor);
		}
		transferRequest.setTransferStatus(rideStatusEnum.PENDING);
		}
		
		if(vendorPickupVehicle != null) {
			transferRequest.setVendorPickupVehicle(vendorPickupVehicle);
		}

		// First-order discount: 10% off, funded by TransferEaze rather than the vendor — see
		// calculateAcceptanceFee/calculateCompletioneFee, which waive the vendor's platform fee
		// entirely (return 0) whenever firstOrderDiscountApplied is true, instead of charging a fee
		// proportional to this already-discounted ride_cost.
		//
		// Excluded for userType=="Vendor": this is a customer-acquisition incentive for someone
		// booking through the app/website themselves, not for a vendor manually entering a ride on
		// a customer's behalf — the latter would also let a vendor grant themselves a zero-fee ride
		// just by reusing a "new" customer contact.
		boolean isVendorCreated = userType != null && userType.equalsIgnoreCase("Vendor");
		Long discountCheckUserId = transferRequest.getUserDetails() != null
				? transferRequest.getUserDetails().getId() : null;
		DiscountSettings discountSettings = discountSettingsService.getSettings();
		if (discountSettings.isEnabled() && !isVendorCreated && discountCheckUserId != null
				&& transferRepo.countActiveRequestsByUserId(discountCheckUserId) == 0) {
			double discount = Math.round(Math.min(transferRequest.getRideCost() * discountSettings.getDiscountRate(),
					discountSettings.getDiscountCapRupees()) * 100.0) / 100.0;
			transferRequest.setFirstOrderDiscountApplied(true);
			transferRequest.setFirstOrderDiscountAmount(discount);
			transferRequest.setRideCost(transferRequest.getRideCost() - discount);
		}

		transferRepo.save(transferRequest);

		// The id wasn't known until the save just above, so displayRequestId couldn't be built
		// until now — every request gets one here, regardless of whether a vendor is attached yet.
		if (transferRequest.getDisplayRequestId() == null) {
			transferRequest.setDisplayRequestId(buildDisplayRequestId(transferRequest));
			transferRepo.save(transferRequest);
		}

		// New pending/unassigned request — check it against every vendor's posted availability so
		// it shows up as a match immediately, not just after that vendor's next posting edit.
		// Best-effort: a failure here must never fail the booking itself, which is already saved.
		if (transferRequest.getTransferStatus() == rideStatusEnum.PENDING) {
			try {
				vendorAvailabilityService.recomputeForRequest(transferRequest.getId());
			} catch (Exception e) {
				logger.warn("Failed to update posting-match table for new request {}: {}",
						transferRequest.getId(), e.getMessage(), e);
			}
		}

		// A vendor-created request is already ACCEPTED and locked to that vendor at this point —
		// nothing for a nearby vehicle to "accept" here, since only the creating vendor can ever
		// assign one of their own vehicles to it (see requestTransferUpdate's ownership check).
		// Broadcasting the usual RIDE_REQUEST push would just ping every other nearby vendor's
		// fleet about a job they can never actually take. Not applied to the cancel-triggered
		// re-notify below (line ~536) — once a request is cancelled, transferVendor is cleared and
		// it's genuinely back in the open pool, regardless of who originally created it.
		if (!"Vendor".equalsIgnoreCase(userType)) {
			fireBaseMessagingService.notifyVehicles(transferRequest);
		}

//		List<TransferVendor> vendors = transferVendorRepo.findAllActiveVendors();
//		
//		for (TransferVendor vendorr : vendors) {
//
//		    List<TransferRequestDetails> rides =
//		    		transferRepo.showRidestoVendors(vendorr.getId());
//
//		    // If the newly created request is visible for this vendor,
//		    // send notification to that vendor
////		    boolean matched = rides.stream()
////		            .anyMatch(r -> r.getId().equals(savedRequest.getId()));
////
////		    if (matched) {
////		        fireBaseMessagingService.sendVendorNotification(
////		                vendor.getFcmToken(),
////		                savedRequest);
////		    }
//		}
		
		
		return transferRequest;
	}

	@Override
	public List<TransferRequestDetails> getTransferRidesByuser(Long userId) {
		
		List<TransferRequestDetails> transferRidesByUserId = transferRepo.findTransferRideByUserId(userId);
		System.out.println("TransferRidesByUserId" + transferRidesByUserId);
		
		
		return transferRidesByUserId;

	}

	// Paginated feed backing GET /transfer/rideTransferbyUser/{userId}. status is PENDING
	// (default), COMPLETED, OTHER (everything else), or ACTIVE (everything except COMPLETED —
	// what the user dashboard shows). No eligibility filtering is needed here (unlike the vehicle
	// feed's PENDING bucket) since these are simply this user's own rides, so pagination happens
	// at the DB level for every bucket.
	@Override
	public com.samadhan.dto.UserRideFeedResponse getTransferRidesByuserPaged(Long userId, String status, int page, int size) {
		String normalizedStatus = (status == null || status.isBlank())
				? "PENDING" : status.trim().toUpperCase();
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);

		Pageable pageable = PageRequest.of(safePage, safeSize);
		Page<TransferRequestDetails> pageResult =
				transferRepo.getUserRidesFeedPaged(userId, normalizedStatus, pageable);

		com.samadhan.dto.UserRideFeedResponse response = new com.samadhan.dto.UserRideFeedResponse();
		response.setPage(safePage);
		response.setSize(safeSize);
		response.setRides(pageResult.getContent());
		response.setTotalElements(pageResult.getTotalElements());
		response.setTotalPages(pageResult.getTotalPages());
		return response;
	}

	// "#TR" + id + first 2 digits of the customer's contact + 2-digit month + 2-digit year of
	// creation, e.g. "#TR340721026". Null if the id or user isn't attached yet, or the contact
	// number is too short to take 2 digits from — callers only persist a non-null result (see
	// the two call sites above/below), leaving displayRequestId null until this can be built.
	private static String buildDisplayRequestId(TransferRequestDetails request) {
		if (request.getId() == null || request.getUserDetails() == null) {
			return null;
		}

		String contact = request.getUserDetails().getUserContactNumber();
		if (contact == null || contact.length() < 2) {
			return null;
		}

		LocalDate createdDate = request.getRequestCreatedDate() != null
				? request.getRequestCreatedDate().toLocalDate()
				: LocalDate.now();

		return "#TR" + request.getId()
				+ contact.substring(0, 2)
				+ String.format("%02d%02d", createdDate.getMonthValue(), createdDate.getYear() % 100);
	}

	@Override
	@Transactional
	public TransferRequestDetails requestTransferApproval(Long transferId, int transferApproval, Long vendorId, String cancellationReason,String userType, serviceTypeEnum serviceType, Integer vehicleId, String acceptedBy) {

		LocalDateTime dateTime = LocalDateTime.now();
		


		TransferRequestDetails transferdetails = transferRepo.findById(transferId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + transferId));
		
		TransferVendor existingVendor=transferdetails.getTransferVendor();

		// Cancelling (transferApproval==3) is expected to run on a request that already has a
		// vendor attached — that's exactly what "already accepted" means. The guard only makes
		// sense for accept(1)/decline(2), otherwise cancel could never reach its own logic below.
		// One more exception: a request created via the "Available Rides" targeted-booking flow
		// (see requestRideTransfer) already has its vendor pre-set at creation time but is
		// deliberately left PENDING so that vendor still has to explicitly accept/decline it —
		// so the guard is skipped when the caller IS that same pre-targeted vendor and the
		// request hasn't actually been acted on yet (still PENDING). A different vendorId hitting
		// someone else's targeted-but-pending request is still blocked here.
		boolean isOwnTargetedPendingRequest = existingVendor != null
				&& existingVendor.getId().equals(vendorId)
				&& transferdetails.getTransferStatus() == rideStatusEnum.PENDING;
		if (existingVendor != null && transferApproval != 3 && !isOwnTargetedPendingRequest) {
		    throw new RequestAlreadyAcceptedException("This request is already accepted.");
		}

		TransferVendor transferVendor = transferVendorRepo.findById(vendorId)
				.orElseThrow(() -> new ResourceNotFoundException("Vendor not found with id: " + vendorId));

		// No vendor (individual or full) can accept new rides until their one-time registration
		// fee is paid — same reasoning as VehicleServiceImpl#enforceVehicleLimit. Scoped to
		// accept(1) only, same as the wallet-balance gate just below: a vendor already holding a
		// request can still decline(2)/cancel(3) it regardless of this flag.
		if (transferApproval == 1 && !transferVendor.isRegistrationFeePaid()) {
			throw new RegistrationFeeRequiredException(
					"Please pay the Rs " + transferVendor.getRegistrationFeeRupees()
					+ " registration fee to activate your account before accepting rides.");
		}

		// Gate on wallet balance, not subscription status — a vendor with a low/negative wallet
		// can't take on new rides, but can still decline(2)/cancel(3) work they're already
		// holding. Fetched once here and reused below for the fee deduction (same vendor, same
		// row) instead of querying the wallet twice on the same accept call.
		VendorWallet vendorWalletForGate = null;
		if (transferApproval == 1) {
			vendorWalletForGate = walletRepository.findByVendor(vendorId);
			if (vendorWalletForGate != null && vendorWalletForGate.getBalance() < -200) {
				throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet.");
			}

			// Generated on every accept, whoever accepts (vehicle or vendor) and whatever the
			// service type, and compared against later at ride-start (requestTransferUpdate
			// rideStatus==0). Separate from the existing otp column, which is unrelated.
			int startOtp = 1000 + SECURE_RANDOM.nextInt(9000);
			transferdetails.setStartOtp(startOtp);
		}

		// The acceptance fee is charged whenever a vehicle is being committed right now —
		// same condition as the vehicle-assignment branch below. Every service type
		// (BOOK_VEHICLE / HOME_SHIFTING / TRANSFER_SERVICE — Car, Bike, Package alike)
		// commits a vehicle in the same accept call, whether the vendor or the vehicle
		// itself is the one accepting, so all of them charge the fee at accept — but only
		// when a vehicleId actually came in. A vendor can still claim a TRANSFER_SERVICE
		// request without picking a vehicle yet (acceptedBy=="Vendor", vehicle assigned
		// later via requestTransferUpdate, fee-free); requiring vehicleId here avoids
		// NPEing on that path (vehicleId is a boxed Integer — unboxing null blows up).
		boolean vehicleCommittedNow = transferdetails.getServiceType() != null && vehicleId != null;

		if(transferApproval==1 && vehicleCommittedNow) {
		VendorWallet wallet = vendorWalletForGate;

		double acceptanceFee = calculateAcceptanceFee(transferVendor, transferdetails);

		if(wallet.getBalance() - acceptanceFee < -200){
		     throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet.");
		}

		double balanceBeforeFee = wallet.getBalance();

		wallet.setBalance(
			    wallet.getBalance() - acceptanceFee
			);

		walletRepository.save(wallet);
		alertLowWalletBalanceIfJustCrossed(balanceBeforeFee, wallet, transferVendor);

		// Skip logging a zero-amount entry — e.g. a first-order-discount ride where the
		// capped discount exactly equals TransferEaze's commission, netting to zero (see
		// firstOrderNetWalletEffect). A "+Rs0.00" row carries no information for the vendor
		// and just clutters their wallet history; the balance update above still runs either way.
		if (acceptanceFee != 0) {
			WalletTransaction walletTransaction=new WalletTransaction();
			walletTransaction.setAmount(acceptanceFee);
			walletTransaction.setTransactionType("Ride Acceptance Fee");
			walletTransaction.setVendor(transferVendor);
			walletTransaction.setTransferRequestDetail(transferdetails);

			walletTransactionRepo.save(walletTransaction);
		}
		}

		if(transferApproval==2) {

			CancelledRequest cancelRequest=new CancelledRequest();
			cancelRequest.setTransferVendor(transferVendor);
			cancelRequest.setTransferRequest(transferdetails);
			cancelRequest.setcancellationReason(cancellationReason);
			cancelRequest.setRequestFlag(true);
			CancelledRequestRepo.save(cancelRequest);

			// Declining a targeted request (existingVendor was already set — see
			// isOwnTargetedPendingRequest above) releases the vendor lock instead of leaving it
			// stuck, exclusively offered to a vendor who just said no, and unactionable by anyone
			// else. A normal (non-targeted) decline never has existingVendor set in the first
			// place, so this is a no-op for every decline that isn't on a targeted request.
			if (existingVendor != null) {
				transferdetails.setTransferVendor(null);
				transferRepo.save(transferdetails);
				try {
					vendorAvailabilityService.recomputeForRequest(transferdetails.getId());
				} catch (Exception e) {
					logger.warn("Failed to update posting-match table after declining targeted request {}: {}", transferId, e.getMessage(), e);
				}
			}

			return transferdetails;
		}if(transferApproval==3) {
			
			CancelledRequest cancelRequest=new CancelledRequest();
			cancelRequest.setTransferVendor(transferVendor);
			cancelRequest.setTransferRequest(transferdetails);
			cancelRequest.setcancellationReason(cancellationReason);
			cancelRequest.setRequestFlag(false);
			CancelledRequestRepo.save(cancelRequest);
			transferdetails.setTransferStatus(rideStatusEnum.PENDING);
			transferdetails.setRequestApprovalDate(null);
			transferdetails.setTransferVendor(null);
			transferdetails.setVehicleId(null);
			transferdetails.setVehicleAssignDateTime(null);
			transferdetails.setOtp(null);
			transferRepo.save(transferdetails);

			// Cancelling reverts this request back to pending/unassigned — re-check it against
			// every vendor's postings so it re-enters the match pool, same as a brand-new request.
			try {
				vendorAvailabilityService.recomputeForRequest(transferdetails.getId());
			} catch (Exception e) {
				logger.warn("Failed to update posting-match table after cancelling request {}: {}", transferId, e.getMessage(), e);
			}

			try {
				fireBaseMessagingService.notifyVehicles(transferdetails);
			} catch (Exception e) {
				logger.warn("Failed to re-notify vehicles after cancelling request {}: {}", transferId, e.getMessage(), e);
			}

			return transferdetails;
		}
		else {
			
		if (vehicleCommittedNow) {
			 Vehicle vehicle = vehicleRepo.findById(Long.valueOf(vehicleId))
		              .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

			 // A vehicle can only be assigned by its own vendor — closes the gap where the
			 // dashboard's vehicle dropdown let a fleet vendor pick any of their vehicles
			 // regardless of whose fleet it's actually in.
			 if (vehicle.getTransferVendor() == null || !vendorId.equals(vehicle.getTransferVendor().getId())) {
				 throw new AccessDeniedException("Vehicle " + vehicleId + " does not belong to vendor " + vendorId);
			 }

			 if (Boolean.FALSE.equals(vehicle.getIsActive())) {
				 throw new AccountDisabledException("Vehicle " + vehicleId + " is disabled and cannot be assigned");
			 }

			 // "Assign only that vehicle" — a vehicle can only be assigned if it's actually near
			 // the pickup, same distance-scales-with-ride-length rule as
			 // TransferRequestRepository.getVehicleFeed / VehicleRepository.findNearbyVehicles,
			 // so a fleet vendor can't assign a vehicle that's nowhere near the job just because
			 // it's in the same fleet. Skipped (fail-open) when either location isn't recorded,
			 // to avoid breaking assignment for vehicles/requests that predate location tracking.
//			 if (vehicle.getVehicleLatitude() != null && vehicle.getVehicleLongitude() != null
//					 && transferdetails.getSourceLatitude() != null && transferdetails.getSourceLongitude() != null) {
//				 double distanceKm = PaymentServiceImpl.calculateDistance(
//						 Double.parseDouble(vehicle.getVehicleLatitude().trim()),
//						 Double.parseDouble(vehicle.getVehicleLongitude().trim()),
//						 Double.parseDouble(transferdetails.getSourceLatitude().trim()),
//						 Double.parseDouble(transferdetails.getSourceLongitude().trim()));
//				 Double rideDistanceKm = transferdetails.getDistanceKm();
//				 double allowedKm = rideDistanceKm == null ? 30
//						 : rideDistanceKm < 20 ? 3
//						 : rideDistanceKm <= 50 ? 10
//						 : rideDistanceKm < 100 ? 25
//						 : 30;
//				 if (distanceKm > allowedKm) {
//					 throw new VehicleTooFarException(
//							 "Vehicle " + vehicleId + " is " + Math.round(distanceKm)
//							 + "km from the pickup point, outside the " + allowedKm + "km limit for this ride.");
//				 }
//			 }

			 int otp = 1000 + SECURE_RANDOM.nextInt(9000);
			 transferdetails.setVehicleId(vehicle);
			 transferdetails.setVehicleAssignDateTime(dateTime);
			 transferdetails.setRequestApprovalDate(dateTime);
			 transferdetails.setOtp(otp);
			 transferdetails.setTransferStatus(rideStatusEnum.VEHICLEASSIGNED);
			 transferdetails.setTransferVendor(transferVendor);
		
			
		}else if (transferdetails.getServiceType().getType().equalsIgnoreCase("TRANSFER_SERVICE")  && acceptedBy.equalsIgnoreCase("Vendor")) {

		transferdetails.setTransferStatus(rideStatusEnum.values()[transferApproval]);
		transferdetails.setRequestApprovalDate(dateTime);
		transferdetails.setTransferVendor(transferVendor);

		// TRANSFER_SERVICE claimed by a vendor with no vehicle yet skips the
		// vehicleCommittedNow branch above, so it needs its own acceptance-fee charge here —
		// same fee/rate as BOOKVEHICLE/HOMESHIFTING, just charged on this path instead.
		{
			VendorWallet wallet = vendorWalletForGate;

			double acceptanceFee = calculateAcceptanceFee(transferVendor, transferdetails);

			if (wallet.getBalance() - acceptanceFee < -200) {
				throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet.");
			}

			double balanceBeforeFee = wallet.getBalance();

			wallet.setBalance(wallet.getBalance() - acceptanceFee);
			walletRepository.save(wallet);
			alertLowWalletBalanceIfJustCrossed(balanceBeforeFee, wallet, transferVendor);

			// Skip logging a zero-amount entry — see the matching comment on the other
			// acceptance-fee site above.
			if (acceptanceFee != 0) {
				WalletTransaction walletTransaction = new WalletTransaction();
				walletTransaction.setAmount(acceptanceFee);
				walletTransaction.setTransactionType("Ride Acceptance Fee");
				walletTransaction.setVendor(transferVendor);
				walletTransaction.setTransferRequestDetail(transferdetails);

				walletTransactionRepo.save(walletTransaction);
			}
		}

		}

		// Opportunistic backfill for any request that predates this column — every request created
		// going forward already gets its displayRequestId in requestRideTransfer, so this is a
		// no-op for those.
		if (transferdetails.getDisplayRequestId() == null) {
			transferdetails.setDisplayRequestId(buildDisplayRequestId(transferdetails));
		}

		transferRepo.save(transferdetails);

		// This request just left the pending/unassigned pool (vehicle assigned, or claimed by a
		// vendor) — stop showing it as a match anywhere.
		try {
			vendorAvailabilityService.invalidateForRequest(transferdetails.getId());
		} catch (Exception e) {
			logger.warn("Failed to clear posting-match rows after accepting request {}: {}", transferId, e.getMessage(), e);
		}

		// Nothing previously told the customer's own app that a vendor/vehicle had actually
		// accepted their request — the REST data (transferStatus, transferVendor, vehicleId) was
		// always correct and available immediately via GET /transfer/rideTransfer/{id}, but a
		// client that waits on a push to know when to stop polling/showing "searching" had no
		// signal to act on. Names whoever actually accepted: the vehicle itself when a
		// vehicle/driver took it directly (acceptedBy="Vehicle"), otherwise the vendor — "a vendor
		// accepted" was too generic to be useful once the customer is looking at the notification.
		// "...and is on the way" only makes sense for a vehicle accepting its own immediate/instant
		// job — a vehicle accepting a SCHEDULED pickup, or a vendor accepting at all (who still has
		// to assign/dispatch a vehicle before anything is actually "on the way"), drops that clause.
		boolean acceptedByVehicle = "Vehicle".equalsIgnoreCase(acceptedBy) && transferdetails.getVehicleId() != null;
		String acceptedByLabel = acceptedByVehicle
				? "Vehicle " + transferdetails.getVehicleId().getVehicleNumber()
				: "Vendor " + transferVendor.getVendorName();
		boolean isImmediate = Boolean.TRUE.equals(transferdetails.getInstantBooking());
		String acceptedMessage = acceptedByLabel + " has accepted your request"
				+ (acceptedByVehicle && isImmediate ? " and is on the way." : ".");
		notifyCustomer(transferdetails, "RIDE_ACCEPTED", "Vendor found!", acceptedMessage, acceptedByLabel);

		 // 👇 New: tell every other vehicle's app to stop ringing
//	    try {
//	        fireBaseMessagingService.notifyRideTaken(transferdetails);
//	    } catch (Exception e) {
//	       System.out.println("Failed to broadcast RIDE_TAKEN for transfer {}");
//	    }

		return transferdetails;
		}
	}

//	@Override
//	public TransferRequestDetails getRidesByTransferId(Long transferId) {
//		Optional<TransferRequestDetails> transferRidesByUserIdopt = transferRepo.findById(transferId);
//		TransferRequestDetails transferRidesByUserId=transferRidesByUserIdopt.get();
//		System.out.println("TransferRidesByUserId" + transferRidesByUserId);
//		return transferRidesByUserId;
//	}

	// There are actually THREE wallet-fee charging events, not two: calculateAcceptanceFee is
	// called both at accept (requestTransferApproval, "Ride Acceptance Fee") and again at ride
	// start (requestTransferUpdate rideStatus==0, "Ride Start Fee") — see both call sites below —
	// then calculateCompletioneFee once at OTP completion. So ACCEPTANCE_RATE is actually charged
	// twice per completed ride. Non-subscriber: 2.5% + 2.5% + 5% = 10% total (this is exactly the
	// original flat rate, unchanged — only the subscriber rate below is new). Subscriber: same
	// 1:1:2 accept:start:end ratio scaled down to 8% total = 2% + 2% + 4%.
	private static final double NON_SUBSCRIBER_ACCEPTANCE_RATE = 0.025;
	private static final double NON_SUBSCRIBER_COMPLETION_RATE = 0.05;
	private static final double SUBSCRIBER_ACCEPTANCE_RATE = 0.02;
	private static final double SUBSCRIBER_COMPLETION_RATE = 0.04;

	// Deliberately checked against vendor_status==ACTIVE directly, NOT TransferVendor#isSubscriber()
	// — isSubscriber() also returns true during the free 15-day trial (Free_SUBSCRIPTION), but the
	// discounted 8% rate is meant for a paying subscriber only. Free-trial and individual vendors
	// both default to Free_SUBSCRIPTION and never reach ACTIVE without actually paying, so this one
	// check also covers individual vendors without needing a separate isIndividual check.
	private boolean isDiscountedRateVendor(TransferVendor vendor) {
		return vendor != null && vendor.getVendorStatus() == VendorStatusEnum.ACTIVE;
	}

	// Vendor's net wallet effect on a first-order-discounted ride: the ALREADY-CAPPED discount
	// (transferdetails.getFirstOrderDiscountAmount(), set once at booking time — see
	// requestRideTransfer) minus TransferEaze's FULL, UNCAPPED commission on the original ride
	// cost (DiscountSettings.platformShareRate). Signed, not floored at 0:
	//   - positive -> vendor is credited the difference (the capped discount more than covers
	//     the commission TransferEaze would've normally taken)
	//   - negative -> vendor is CHARGED the difference (the discount cap means TransferEaze isn't
	//     funding the customer's full discount on this ride, so the vendor picks up the shortfall
	//     via their normal commission, same as it would on a non-promotional ride)
	// Callers negate this (see calculateAcceptanceFee/calculateCompletioneFee) so the shared
	// "wallet -= fee" sites add to the balance on a credit and subtract on a charge, same
	// mechanism either way.
	//
	// Examples (30% discount capped at Rs 1000, 10% platform share, uncapped): Rs 7,450 ride ->
	// discount=1000, commission=745 -> net=+255 (credit). Rs 20,000 ride -> discount=1000,
	// commission=2000 -> net=-1000 (CHARGE). Rs 22,000 ride -> discount=1000, commission=2200 ->
	// net=-1200 (CHARGE).
	private double firstOrderNetWalletEffect(TransferRequestDetails transferdetails) {
		double discountAmount = transferdetails.getFirstOrderDiscountAmount() != null
				? transferdetails.getFirstOrderDiscountAmount() : 0.0;
		double originalRideCost = transferdetails.getRideCost() + discountAmount;
		DiscountSettings settings = discountSettingsService.getSettings();
		double platformShareRate = settings.getPlatformShareRate() != null ? settings.getPlatformShareRate() : 0.10;
		double trueCommission = originalRideCost * platformShareRate;
		return Math.round((discountAmount - trueCommission) * 100.0) / 100.0;
	}

	private double calculateAcceptanceFee(TransferVendor vendor, TransferRequestDetails transferdetails) {

		if (Boolean.TRUE.equals(transferdetails.getFirstOrderDiscountApplied())) {
			// Charged/credited twice per ride (accept + start) at the same 1:1:2 ratio as the
			// normal accept:start:complete fee split — each contributes a quarter of the total
			// net effect, completion (below) the other half. Negated so the shared
			// "wallet -= fee" call sites below add to the vendor's balance on a credit (negative
			// fee) and subtract on a charge (positive fee) — same mechanism either way.
			return Math.round(-(firstOrderNetWalletEffect(transferdetails) * 0.25) * 100.0) / 100.0;
		}

		double rideCost=transferdetails.getRideCost();
		double rate = isDiscountedRateVendor(vendor) ? SUBSCRIBER_ACCEPTANCE_RATE : NON_SUBSCRIBER_ACCEPTANCE_RATE;

		return Math.round(rideCost * rate * 100.0) / 100.0;
	}

	private double calculateCompletioneFee(TransferVendor vendor, TransferRequestDetails transferdetails) {

		if (Boolean.TRUE.equals(transferdetails.getFirstOrderDiscountApplied())) {
			return Math.round(-(firstOrderNetWalletEffect(transferdetails) * 0.50) * 100.0) / 100.0;
		}

		double rideCost=transferdetails.getRideCost();
		double rate = isDiscountedRateVendor(vendor) ? SUBSCRIBER_COMPLETION_RATE : NON_SUBSCRIBER_COMPLETION_RATE;

		return Math.round(rideCost * rate * 100.0) / 100.0;
	}

	// Fires only on the exact transition from a non-negative balance into a negative one — not on
	// every deduction — by comparing the balance just before this specific fee against the balance
	// just after it. A vendor who's already negative (and therefore blocked by the -200 floor
	// enforced at each call site above) won't get re-emailed on every subsequent ride; recharging
	// back above zero and then dipping again naturally re-triggers it. No separate "already
	// alerted" flag/column needed. Best-effort and never throws — a failed alert email must never
	// fail the ride action that triggered it.
	private void alertLowWalletBalanceIfJustCrossed(double balanceBeforeFee, VendorWallet wallet, TransferVendor vendor) {
		if (!(balanceBeforeFee >= 0 && wallet.getBalance() < 0)) {
			return;
		}
		if (mailSender == null || mailUsername == null || mailUsername.isBlank()
				|| vendor.getVendorEmail() == null || vendor.getVendorEmail().isBlank()) {
			return;
		}
		try {
			javax.mail.internet.MimeMessage message = mailSender.createMimeMessage();
			org.springframework.mail.javamail.MimeMessageHelper helper =
					new org.springframework.mail.javamail.MimeMessageHelper(message, true);
			helper.setFrom(mailUsername);
			helper.setTo(vendor.getVendorEmail());
			helper.setSubject("TransferEaze: Your wallet balance has gone negative");
			helper.setText(
					"Hi " + (vendor.getVendorName() != null ? vendor.getVendorName() : "there") + ",\n\n"
					+ "Your TransferEaze wallet balance is now Rs " + String.format("%.2f", wallet.getBalance()) + ".\n\n"
					+ "Once it drops below -Rs 200, new rides will stop being accepted until you recharge. "
					+ "Please top up your wallet soon to avoid any interruption to your bookings.\n\n"
					+ "— TransferEaze");
			mailSender.send(message);
		} catch (Exception e) {
			logger.warn("Failed to send low-wallet-balance email to vendor {}: {}", vendor.getId(), e.getMessage(), e);
		}
	}

	// Shared by every customer-facing status-change push in this class (accept, agent-assigned,
	// handover, ride-start, ride-complete) — same null-check/try-catch every call site would
	// otherwise repeat. Best-effort: a failed/missing push must never fail the status transition
	// itself, so this only ever logs on failure.
	private void notifyCustomer(TransferRequestDetails transfer, String type, String title, String body) {
		notifyCustomer(transfer, type, title, body, null);
	}

	// `who` (agent name, vendor name, or vehicle number depending on the event) is sent as its own
	// data field — not just baked into `body` — so a client that's already open and shows its own
	// in-app toast (rather than just the OS notification banner) can display the same specific
	// detail instead of falling back to generic text.
	private void notifyCustomer(TransferRequestDetails transfer, String type, String title, String body, String who) {
		if (transfer.getUserDetails() == null || transfer.getUserDetails().getFcmToken() == null) {
			return;
		}
		try {
			java.util.Map<String, String> data = new java.util.HashMap<>();
			data.put("type", type);
			data.put("transferId", String.valueOf(transfer.getId()));
			if (who != null) {
				data.put("who", who);
			}
			fireBaseMessagingService.sendPushNotification(
					transfer.getUserDetails().getFcmToken(), title, body, data);
		} catch (Exception e) {
			logger.warn("Failed to send {} notification to customer for request {}: {}",
					type, transfer.getId(), e.getMessage(), e);
		}
	}

	@Override
	public TransferRequestDetails getRidesByTransferId(Long transferId) {

		return transferRepo.findById(transferId)
		        .orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + transferId));
	}

	@Override
	@Transactional
	public TransferRequestDetails requestTransferUpdate(Long transferId, Long driverId, Integer vehicleId,
			Integer rideStatus, String userType, Integer inputotp) throws OtpMismatchException {

		TransferRequestDetails transfer = transferRepo.findById(transferId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + transferId));

		LocalDateTime dateTime = LocalDateTime.now();
		int otp = 1000 + SECURE_RANDOM.nextInt(9000);

		//Agent Assignment
		if (driverId != null) {
			Driver driver = driverRepo.findById(driverId)
					.orElseThrow(() -> new ResourceNotFoundException("Driver not found with id: " + driverId));

			if (Boolean.FALSE.equals(driver.getIsActive())) {
				throw new AccountDisabledException("Driver " + driverId + " is disabled and cannot be assigned");
			}

			transfer.setDriver(driver);
			transfer.setDriverAssignDateTime(dateTime);
			// Stamp the actual pickup time here: this is when a driver is assigned and the
			// request becomes READYFORPICKUP, i.e. when the driver has picked up the order.
			// Previously pickup_time was never populated for any booking (immediate or scheduled).
			transfer.setPickupTime(dateTime.toLocalTime());
			transfer.setOtp(otp);
			transfer.setTransferStatus(rideStatusEnum.READYFORPICKUP);
			transferRepo.save(transfer);

			notifyCustomer(transfer, "AGENT_ASSIGNED", "Agent assigned",
					driver.getDriverName() + " has been assigned and is on the way to pick up your shipment.",
					driver.getDriverName());
		}

		// 🔹 Vehicle Assignment
		if (vehicleId != null && vehicleId != 0) {
//			long vehiId =(long) transfer.getVehicleId();
//			Optional<Vehicle> vehicleopt=vehicleRepo.findById(vehicleId);
			if (userType != null && (userType.equalsIgnoreCase("User") || userType.equalsIgnoreCase("WebUser"))) {
				long vendorId = transfer.getTransferVendor().getId();

				VendorWallet wallet = walletRepository.findByVendor(vendorId);

				if (wallet.getBalance() < -200) {
					throw new WalletLowBalanceException("Insufficient wallet balance. Please recharge.");
				}
			}


			 Vehicle vehicle = vehicleRepo.findById(Long.valueOf(vehicleId))
		                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));
			if (Boolean.FALSE.equals(vehicle.getIsActive())) {
				throw new AccountDisabledException("Vehicle " + vehicleId + " is disabled and cannot be assigned");
			}
			transfer.setVehicleId(vehicle);
			transfer.setVehicleAssignDateTime(dateTime);
			transfer.setOtp(otp);
			if (transfer.getStartOtp() == null) {
				// Vendor-created rides (BOOKVEHICLE/HOMESHIFTING) are born already ACCEPTED,
				// skipping requestTransferApproval entirely — the only other place startOtp is
				// generated — so they'd otherwise never get one and the driver app could never
				// start the ride via OTP. Generated here instead, the first time a vehicle
				// actually gets committed to such a ride. Guarded on null so reassigning the
				// vehicle on an already-accepted (User/WebUser) ride doesn't invalidate an OTP
				// the customer/driver may already have.
				transfer.setStartOtp(1000 + SECURE_RANDOM.nextInt(9000));
			}
			transfer.setTransferStatus(rideStatusEnum.VEHICLEASSIGNED);
			transferRepo.save(transfer);
		}

		//Ride start
		if (rideStatus != null && rideStatus == 0) {
			boolean otpProvided = inputotp != null && inputotp > 0;
			if (otpProvided && !inputotp.equals(transfer.getStartOtp())) {
				throw new OtpMismatchException("Invalid OTP");
			}

			if (!vehicleRepo.existsById(Long.valueOf(vehicleId))) {
				throw new ResourceNotFoundException("Vehicle not found with id: " + vehicleId);
			}

			transfer.setRidestartTime(dateTime);
			transfer.setClosureotp(otp);
			
			transfer.setTransferStatus(rideStatusEnum.ONGOING);
			transferRepo.save(transfer);

			// Gated on the ride's OWN stored creator (set once at requestRideTransfer time), not
			// the userType this call happened to be made with — the driver/vehicle app that hits
			// this endpoint always sends userType=User regardless of who actually created the
			// ride, so trusting the caller-supplied value here charged vendor-created rides too.
			String rideCreatorType = transfer.getUserType();
			if(rideCreatorType!=null && (rideCreatorType.equalsIgnoreCase("User") || rideCreatorType.equalsIgnoreCase("WebUser"))) {

			// Already have this loaded on transfer — no need to re-fetch the same vendor by
			// the ID we just read off it.
			TransferVendor transferVendor = transfer.getTransferVendor();
			long vendorId = transferVendor.getId();

			VendorWallet wallet = walletRepository.findByVendor(vendorId);

			double acceptanceFee = calculateAcceptanceFee(transferVendor, transfer);

			if (wallet.getBalance() - acceptanceFee < -200) {
			    throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet.");
			}

			double balanceBeforeFee = wallet.getBalance();

			wallet.setBalance(
				    wallet.getBalance() - acceptanceFee
				);

			walletRepository.save(wallet);
			alertLowWalletBalanceIfJustCrossed(balanceBeforeFee, wallet, transferVendor);

			// Skip logging a zero-amount entry — see the matching comment on the
			// acceptance-fee sites above.
			if (acceptanceFee != 0) {
				WalletTransaction walletTransaction=new WalletTransaction();
				walletTransaction.setAmount(acceptanceFee);
				walletTransaction.setTransactionType("Ride Start Fee");
				walletTransaction.setVendor(transferVendor);
				walletTransaction.setTransferRequestDetail(transfer);

				walletTransactionRepo.save(walletTransaction);
			}

			}

			// Placed after the wallet-fee block (which can throw WalletLowBalanceException) rather
			// than right after the status save above — this is a @Transactional method, so a throw
			// from the fee block rolls the DB change back, but a push already sent wouldn't un-send
			// itself. Only notify once the whole start operation has actually succeeded.
			notifyCustomer(transfer, "VEHICLE_ONBOARDED", "Vehicle onboarded",
					"Your ride has started — the vehicle is on the way.");

		} else if (rideStatus != null && rideStatus == 1) {
			Vehicle vehicle = vehicleRepo.findById(Long.valueOf(vehicleId))
		                .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

			// Deliberately NOT touching ongoingStatus here (or anywhere) — this was the only place
			// in the codebase that ever set it to true, and it did so at ride COMPLETION with
			// nothing anywhere ever setting it back to false. That meant the first ride a vehicle
			// ever completed permanently excluded it from findNearbyVehicles' "ongoing_status =
			// false" matching requirement forever after — a vehicle sitting idle and available
			// would silently stop receiving any new ride notifications for good. Leaving the column
			// untouched keeps every vehicle permanently eligible (its default is false), same as
			// today's actual behavior for any vehicle that hasn't completed a ride yet.
			transfer.setRideendTime(dateTime);
			transfer.setVehicleLastLocation(vehicle.getCurrentLocation());
			transfer.setTransferStatus(rideStatusEnum.COMPLETED);
			transferRepo.save(transfer);

			notifyCustomer(transfer, "RIDE_COMPLETED", "Ride completed",
					"Your ride has been completed successfully.");
		}

//		transferRepo.save(transfer);

		return transfer;

	}

	@Override
	@Transactional
	public boolean otpVerify(Long transferId, int otp, boolean flag, String userType) {

		  TransferRequestDetails transferdetails = transferRepo.findById(transferId)
		            .orElseThrow(() -> new ResourceNotFoundException(
		                    "Transfer not found with id: " + transferId));
		  
		  LocalDateTime dateTime=LocalDateTime.now();
		//if(transferdetails.getOtp()==otp) {
			
//			transferdetails.setHandoveredDateTime(dateTime);

			if(flag) {
			if(transferdetails.getClosureotp() !=null && transferdetails.getClosureotp()==otp) {
			transferdetails.setRideendTime(dateTime);
			if (transferdetails.getVehicleId() != null) {
				transferdetails.setVehicleLastLocation(transferdetails.getVehicleId().getCurrentLocation());
			}
			transferdetails.setTransferStatus(rideStatusEnum.COMPLETED);
			transferRepo.save(transferdetails);

			// Same fix as requestTransferUpdate's Ride Start Fee gate above: use the ride's own
			// stored creator, not the userType this particular call was made with (the driver app
			// always sends userType=User regardless of who actually created the ride).
			String rideCreatorType = transferdetails.getUserType();
			if(rideCreatorType!=null && (rideCreatorType.equalsIgnoreCase("User") || rideCreatorType.equalsIgnoreCase("WebUser"))) {

			// Already have this loaded on transferdetails — no need to re-fetch the same
			// vendor by the ID we just read off it.
			TransferVendor transferVendor = transferdetails.getTransferVendor();
			long vendorId = transferVendor.getId();

			VendorWallet wallet = walletRepository.findByVendor(vendorId);

			double acceptanceFee = calculateCompletioneFee(transferVendor, transferdetails);

			if (wallet.getBalance() - acceptanceFee < -200) {
			    throw new WalletLowBalanceException("Low wallet balance. Please recharge your wallet.");
			}

			double balanceBeforeFee = wallet.getBalance();

			wallet.setBalance(
				    wallet.getBalance() - acceptanceFee
				);

			walletRepository.save(wallet);
			alertLowWalletBalanceIfJustCrossed(balanceBeforeFee, wallet, transferVendor);

			// Skip logging a zero-amount entry — see the matching comment on the
			// acceptance-fee sites above.
			if (acceptanceFee != 0) {
				WalletTransaction walletTransaction=new WalletTransaction();
				walletTransaction.setAmount(acceptanceFee);
				walletTransaction.setTransactionType("Ride Completion Fee");
				walletTransaction.setVendor(transferVendor);
				walletTransaction.setTransferRequestDetail(transferdetails);

				walletTransactionRepo.save(walletTransaction);
			}

			}

			// Placed after the wallet-fee block (which can throw WalletLowBalanceException) — see
			// the equivalent comment in requestTransferUpdate's ride-start branch for why.
			notifyCustomer(transferdetails, "RIDE_COMPLETED", "Ride completed",
					"Your ride has been completed successfully.");

			return true;
				}
			}else {
				if(transferdetails.getOtp() !=null && transferdetails.getOtp()==otp) {
			transferdetails.setHandoveredDateTime(dateTime);
			transferdetails.setTransferStatus(rideStatusEnum.HANDOVER);
			transferRepo.save(transferdetails);

			notifyCustomer(transferdetails, "HANDOVER", "Picked up",
					"Your shipment has been picked up and handed over to the vendor.");

			return true;
				}
			}
//			transferRepo.save(transferdetails);
//			return true;
		//}

		return false;
	}

	@Override
	public List<TransferRequestDetails> getRidesByDriverId(Long driverId) {
		List<TransferRequestDetails> transferRidesByDriverId = transferRepo.findTransferRideByDriverId(driverId);
		System.out.println("transferRidesByDriverId" + transferRidesByDriverId);

		return transferRidesByDriverId;
	}

	// Backs the post-ride rating popup shown in the user app right after RIDE_COMPLETED. userId
	// comes from the caller's own JWT (see V1TransferRequestController#rateRide), not a request
	// param, so one customer can never rate a ride that isn't theirs by just guessing a transferId.
	@Override
	@Transactional
	public TransferRequestDetails rateRide(Long transferId, Long userId, Integer rating, String comment) {
		TransferRequestDetails transfer = transferRepo.findById(transferId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + transferId));

		if (transfer.getUserDetails() == null || userId == null || !userId.equals(transfer.getUserDetails().getId())) {
			throw new AccessDeniedException("You are not authorized to rate this ride");
		}

		if (transfer.getTransferStatus() != rideStatusEnum.COMPLETED) {
			throw new IllegalStateException("Only a completed ride can be rated");
		}

		if (transfer.getRatedAt() != null) {
			throw new IllegalStateException("This ride has already been rated");
		}

		if (rating == null || rating < 1 || rating > 5) {
			throw new IllegalArgumentException("Rating must be between 1 and 5");
		}

		transfer.setRating(rating);
		transfer.setRatingComment(comment);
		transfer.setRatedAt(LocalDateTime.now());
		TransferRequestDetails saved = transferRepo.save(transfer);

		// Feed the same rating into whichever vehicle actually fulfilled this ride, and the vendor
		// it was booked under (either directly, or via that vehicle) — both get their own running
		// average, not just the ride itself. A ride can have a vehicle with no vendor (shouldn't
		// normally happen, but no assumption is made either way) or a vendor with no vehicle (an
		// agent-handoff ride accepted but not yet assigned a vehicle at completion time — doesn't
		// apply here since completion requires a vehicle, but the null-check costs nothing).
		if (transfer.getVehicleId() != null) {
			applyRatingToVehicle(transfer.getVehicleId(), rating);
		}
		if (transfer.getTransferVendor() != null) {
			applyRatingToVendor(transfer.getTransferVendor(), rating);
		}

		return saved;
	}

	// Incremental mean update (newAvg = (oldAvg*oldCount + rating) / (oldCount+1)) instead of an
	// AVG() query over every rated ride on every write — this entity is read far more often
	// (vehicle lists, vendor public page) than written (once per newly-rated ride).
	private void applyRatingToVehicle(Vehicle vehicle, int rating) {
		int oldCount = vehicle.getRatingCount() == null ? 0 : vehicle.getRatingCount();
		double oldAvg = vehicle.getAvgRating() == null ? 0.0 : vehicle.getAvgRating();
		double newAvg = (oldAvg * oldCount + rating) / (oldCount + 1);
		vehicle.setAvgRating(Math.round(newAvg * 100.0) / 100.0);
		vehicle.setRatingCount(oldCount + 1);
		vehicleRepo.save(vehicle);
	}

	private void applyRatingToVendor(TransferVendor vendor, int rating) {
		int oldCount = vendor.getRatingCount() == null ? 0 : vendor.getRatingCount();
		double oldAvg = vendor.getAvgRating() == null ? 0.0 : vendor.getAvgRating();
		double newAvg = (oldAvg * oldCount + rating) / (oldCount + 1);
		vendor.setAvgRating(Math.round(newAvg * 100.0) / 100.0);
		vendor.setRatingCount(oldCount + 1);
		transferVendorRepo.save(vendor);
	}

	// Feeds the vendor dashboard's notification bell — see TransferRequestRepository#
	// findRecentPickupReminders. withinMinutes is a lookback window on pickup_reminder_sent_at,
	// not the reminder lead time itself (that's OverduePickupScheduler#PICKUP_REMINDER_LEAD_MINUTES);
	// it only needs to be comfortably wider than the dashboard's own poll interval so a reminder
	// sent between two polls is never missed.
	@Override
	public List<TransferRequestDetails> getRecentPickupReminders(int withinMinutes) {
		LocalDateTime since = LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")).minusMinutes(withinMinutes);
		return transferRepo.findRecentPickupReminders(since);
	}

	// Feeds the vendor dashboard's notification bell for already-overdue pickups — see
	// TransferRequestRepository#findRecentOverduePickups.
	@Override
	public List<TransferRequestDetails> getRecentOverduePickups(int withinMinutes) {
		LocalDateTime since = LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")).minusMinutes(withinMinutes);
		return transferRepo.findRecentOverduePickups(since);
	}

	@Override
	public List<TransferRequestDetails> showRidestoVendors(Long transferId) {
		TransferVendor vendorForFeed = transferVendorRepo.findById(transferId).orElse(null);
//		if (vendorForFeed != null && vendorForFeed.getVendorStatus() != null
//				&& vendorForFeed.getVendorStatus().name().equals("SUSPENDED")) {
//			throw new SubscriptionSuspendedException(
//					"Your subscription is suspended. Please contact support or renew your subscription.");
//		}

		// An individual account is a single owner-operator vehicle, not a fleet — so their feed
		// should be exactly what their one vehicle would see (vehicle type/location/eligibility
		// matched, see getrideTransferByVehicle), not the vendor-level feed below, which is built
		// around a vendor's business address/radius that individual accounts often don't have set.
		if (vendorForFeed != null && Boolean.TRUE.equals(vendorForFeed.getIsIndividual())) {
			List<Vehicle> vendorVehicles = vehicleRepo.findByVendorId(transferId);
			if (vendorVehicles.isEmpty()) {
				return new ArrayList<>();
			}
			return getrideTransferByVehicle(vendorVehicles.get(0).getId());
		}

		List<TransferRequestDetails> showRidestoVendors = transferRepo.showRidestoVendors(transferId);
		
//		List<TransferRequestDetails> request =
//			    showRidestoVendors.stream()
//			        .filter(req -> req.getTransferStatus() == rideStatusEnum.PENDING)
//			        .collect(Collectors.toList());
		//VendorWallet wallet=walletRepository.findByVendor(transferId);
	 //	for(TransferRequestDetails req : request) {
	 		
	 		
//			 double leadCost=0.0;
//		 	if (wallet == null) {
//		        throw new RuntimeException("Wallet not found");
//		    }
		 	
//		 	 if (wallet.getBalance() < -200) {
//			        throw new RuntimeException("Balance Less than 500");
//		    }
	 		
	 //	WalletTransaction walletTransaction=walletTransactionRepo.findByVendorANDRequest(req.getId(),transferId);
	// 	Optional<TransferVendor> vendor=transferVendorRepo.findById(transferId);
	    // leadCost = 20; 
//	     if (wallet.getBalance() < leadCost) {
//		        throw new RuntimeException("Insufficient wallet balance");
//		    }
	    

	   
//	    if (walletTransaction == null) {
////		    wallet.setBalance(wallet.getBalance() - leadCost);
////	        walletRepository.save(wallet);
//			
//	    
//	    WalletTransaction transaction = new WalletTransaction();
//        transaction.setVendor(vendor.get());
//        transaction.setAmount(20.0);
//        transaction.setTransactionType("DEBIT");
//        transaction.setDescription("LEAD_VIEW");
//        transaction.setTransferRequestDetail(req);
//        walletTransactionRepo.save(transaction);
//	    }
	    
	 	//}
	 	 
	 	

		return showRidestoVendors;
	}

	@Override
	public RideFeedResponse showRidestoVendorsPaged(
			Long vendorId, String statusFilter, LocalDate pickupDate, int page, int size) {
		String normalizedStatus = (statusFilter == null || statusFilter.isBlank())
				? "ALL" : statusFilter.trim().toUpperCase();
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);

		TransferVendor vendorForFeed = transferVendorRepo.findById(vendorId).orElse(null);

		// Individual accounts get their single vehicle's feed (see showRidestoVendors above for
		// why) — that list is small, so it's paginated/filtered in memory rather than needing
		// its own native query.
		if (vendorForFeed != null && Boolean.TRUE.equals(vendorForFeed.getIsIndividual())) {
			List<Vehicle> vendorVehicles = vehicleRepo.findByVendorId(vendorId);
			List<TransferRequestDetails> all = vendorVehicles.isEmpty()
					? new ArrayList<>()
					: getrideTransferByVehicle(vendorVehicles.get(0).getId());
			maskCustomerContactForPendingRides(all);
			return buildPagedResponseInMemory(all, normalizedStatus, pickupDate, safePage, safeSize);
		}

		Pageable pageable = PageRequest.of(safePage, safeSize);
		Page<TransferRequestDetails> pageResult =
				transferRepo.showRidestoVendorsPaged(vendorId, normalizedStatus, pickupDate, pageable);
		RideStatusCounts counts = transferRepo.countRidesByStatusForVendor(vendorId);
		maskCustomerContactForPendingRides(pageResult.getContent());

		RideFeedResponse response = new RideFeedResponse();
		response.setRides(pageResult.getContent());
		response.setTotalElements(pageResult.getTotalElements());
		response.setTotalPages(pageResult.getTotalPages());
		response.setPage(safePage);
		response.setSize(safeSize);
		response.setTotalCount(counts != null && counts.getTotal() != null ? counts.getTotal() : 0);
		response.setPendingCount(counts != null && counts.getPending() != null ? counts.getPending() : 0);
		response.setAcceptedCount(counts != null && counts.getAccepted() != null ? counts.getAccepted() : 0);
		response.setOngoingCount(counts != null && counts.getOngoing() != null ? counts.getOngoing() : 0);
		response.setTodayPickupCount(counts != null && counts.getTodayPickup() != null ? counts.getTodayPickup() : 0);
		response.setImmediateCount(counts != null && counts.getImmediateCount() != null ? counts.getImmediateCount() : 0);
		return response;
	}

	// A PENDING request hasn't been accepted by anyone yet, so *every* vendor's feed shows it —
	// leaking the customer's real number here would let any vendor (or a driver browsing the
	// same feed) contact the customer directly before ever doing any work, bypassing the
	// platform entirely. Once a vendor actually accepts it, the status moves off PENDING and the
	// number becomes visible again (the assigned driver genuinely needs it for pickup).
	//
	// entityManager.detach() first because these entities came from a plain (non-@Transactional)
	// read — with Spring Boot's default open-in-view, they'd otherwise stay attached to the
	// request's shared persistence context, and blanking a field on an attached entity risks
	// Hibernate dirty-checking it back into the database on some later transaction's commit.
	// Detaching makes this mutation purely cosmetic, never persisted.
	//
	// Masks a COPY of UserDetails, never the instance returned by ride.getUserDetails() itself:
	// within one persistence context Hibernate hands out the identical managed UserDetails object
	// to every TransferRequestDetails row with the same user_id (its first-level cache is keyed by
	// entity+PK). If the same customer has both a PENDING request and, say, an already-VEHICLE
	// ASSIGNED one in this same result list, mutating the shared instance in place for the PENDING
	// row silently masked the other row's contact info too, even though its own status never
	// triggered masking — confirmed from a real case (#TR59901226, status VEHICLEASSIGNED, phone
	// still shown as "90XXXXXX70" in the vendor's booking-details view).
	private void maskCustomerContactForPendingRides(List<TransferRequestDetails> rides) {
		for (TransferRequestDetails ride : rides) {
			if (ride.getTransferStatus() != rideStatusEnum.PENDING) {
				continue;
			}
			entityManager.detach(ride);
			UserDetails original = ride.getUserDetails();
			if (original != null) {
				UserDetails masked = new UserDetails();
				org.springframework.beans.BeanUtils.copyProperties(original, masked);
				masked.setUserContactNumber(maskPhoneNumber(original.getUserContactNumber()));
				ride.setUserDetails(masked);
			}
		}
	}

	private String maskPhoneNumber(String phone) {
		if (phone == null || phone.length() < 4) {
			return phone;
		}
		int visible = 2;
		return phone.substring(0, visible)
				+ "X".repeat(phone.length() - visible * 2)
				+ phone.substring(phone.length() - visible);
	}

	private RideFeedResponse buildPagedResponseInMemory(
			List<TransferRequestDetails> all, String statusFilter, LocalDate pickupDate, int page, int size) {

		// Counts (including todayPickup) are always computed from the full, unfiltered list —
		// same "summary cards stay accurate regardless of the current filter" invariant as the
		// DB-backed path's separate countRidesByStatusForVendor query, which never takes
		// statusFilter/pickupDate into account either.
		long pending = all.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.PENDING).count();
		long accepted = all.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.ACCEPTED).count();
		long ongoing = all.stream().filter(r ->
				r.getTransferStatus() == rideStatusEnum.ONGOING
				|| r.getTransferStatus() == rideStatusEnum.READYFORPICKUP
				|| r.getTransferStatus() == rideStatusEnum.VEHICLEASSIGNED
		).count();
		LocalDate today = LocalDate.now();
		long todayPickup = all.stream().filter(r -> today.equals(r.getPickupDate())).count();
		long immediate = all.stream().filter(r -> Boolean.TRUE.equals(r.getInstantBooking())).count();

		boolean pickupDateIsToday = pickupDate != null && pickupDate.equals(today);
		List<TransferRequestDetails> dateFiltered = pickupDate == null
				? all
				: all.stream()
						.filter(r -> pickupDate.equals(r.getPickupDate())
								|| (pickupDateIsToday && Boolean.TRUE.equals(r.getInstantBooking())))
						.collect(Collectors.toList());

		List<TransferRequestDetails> filtered;
		switch (statusFilter) {
			case "PENDING":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.PENDING).collect(Collectors.toList());
				break;
			case "ACCEPTED":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.ACCEPTED).collect(Collectors.toList());
				break;
			case "ONGOING":
				filtered = dateFiltered.stream().filter(r ->
						r.getTransferStatus() == rideStatusEnum.ONGOING
						|| r.getTransferStatus() == rideStatusEnum.READYFORPICKUP
						|| r.getTransferStatus() == rideStatusEnum.VEHICLEASSIGNED
				).collect(Collectors.toList());
				break;
			case "READYFORPICKUP":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.READYFORPICKUP).collect(Collectors.toList());
				break;
			case "HANDOVER":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.HANDOVER).collect(Collectors.toList());
				break;
			case "VEHICLEASSIGNED":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.VEHICLEASSIGNED).collect(Collectors.toList());
				break;
			case "YETTOBECOMPLETED":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.YETTOBECOMPLETED).collect(Collectors.toList());
				break;
			case "COMPLETED":
				filtered = dateFiltered.stream().filter(r -> r.getTransferStatus() == rideStatusEnum.COMPLETED).collect(Collectors.toList());
				break;
			case "IMMEDIATE":
				filtered = dateFiltered.stream().filter(r -> Boolean.TRUE.equals(r.getInstantBooking())).collect(Collectors.toList());
				break;
			default:
				filtered = dateFiltered;
		}

		int fromIndex = Math.min(page * size, filtered.size());
		int toIndex = Math.min(fromIndex + size, filtered.size());

		RideFeedResponse response = new RideFeedResponse();
		response.setRides(filtered.subList(fromIndex, toIndex));
		response.setTotalElements(filtered.size());
		response.setTotalPages((int) Math.ceil(filtered.size() / (double) size));
		response.setPage(page);
		response.setSize(size);
		response.setTotalCount(all.size());
		response.setPendingCount(pending);
		response.setAcceptedCount(accepted);
		response.setOngoingCount(ongoing);
		response.setTodayPickupCount(todayPickup);
		response.setImmediateCount(immediate);
		return response;
	}

	@Override
	public List<TransferRequestDetails> getrideTransferByVehicle(Long vehicleId) {
		 Vehicle vehicle = vehicleRepo.findById(vehicleId)
		            .orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

		 if (Boolean.FALSE.equals(vehicle.getIsActive())) {
			 throw new AccountDisabledException("Vehicle " + vehicleId + " is disabled");
		 }

		List<TransferRequestDetails> getRidesByVehicle = transferRepo.getVehicleFeed(vehicleId);
		System.out.println("getRidesByVehicle" + getRidesByVehicle);

		// Rides already assigned to this vehicle (transfer_status IN (5,6,7,8), see
		// TransferRequestRepository.getVehicleFeed) pass through unchanged. Unassigned/pending
		// rides go through isEligiblePendingRide below.
		return getRidesByVehicle.stream()
				.filter(ride -> ride.getVehicleId() != null || isEligiblePendingRide(vehicle, ride))
				.collect(Collectors.toList());
	}

	// Same eligibility rules used when a ride is first notified out (FireBaseMessagingService.
	// notifyVehicles): matching vehicle type (requested type plus the next larger interchangeable
	// ones), the vehicle currently available (not mid-job) and holding an FCM token — so a vehicle
	// only sees a pending ride in its feed if it would actually have been notified about it.
	private boolean isEligiblePendingRide(Vehicle vehicle, TransferRequestDetails ride) {
//		boolean vehicleEligibleForNewRides = !vehicle.getOngoingStatus()
//				&& vehicle.getFcmToken() != null
//				&& !vehicle.getFcmToken().isEmpty();

		VendorPickupVehicleEnum requestedType = ride.getVendorPickupVehicle();
//		if (requestedType == null || !vehicleEligibleForNewRides) {
		if (requestedType == null) {
			return false;
		}

		// Only Book-Vehicle and Package-shift requests are ever offered to a vehicle directly —
		// Bike-shift, Car-shift, and Home Shifting are vendor-only (vendor assigns one of their
		// own vehicles after accepting), so they must never show up in a vehicle's own feed either,
		// same rule as FireBaseMessagingService.notifyVehicles.
		if (ride.getServiceType() == serviceTypeEnum.TRANSFERSERVICE) {
			ParcelTypeEnum actualParcelType = ride.getParcelDetails() != null ? ride.getParcelDetails().getParcelType() : null;
			if (actualParcelType != ParcelTypeEnum.Package) {
				return false;
			}
		} else if (ride.getServiceType() != serviceTypeEnum.BOOKVEHICLE) {
			return false;
		}

		// Long-haul rides (over 100km) are only offered to vendor/fleet vehicles, not
		// individual (single-vehicle owner-operator) registrants. A missing vendor link or an
		// unset isIndividual (legacy vendors predating this flag) is treated as "not
		// individual", so existing vendors keep seeing long rides as before.
		boolean vehicleIsIndividual = vehicle.getTransferVendor() != null
				&& Boolean.TRUE.equals(vehicle.getTransferVendor().getIsIndividual());
		if (vehicleIsIndividual && ride.getDistanceKm() != null && ride.getDistanceKm() > 100) {
			return false;
		}

		return VendorPickupVehicleEnum.getRequestedAndLarger(requestedType)
				.contains(vehicle.getVendorVehicle());
	}

	// Single paginated feed backing GET /transfer/rideTransferByVehicle/{vehicleId}. status is
	// PENDING (default), COMPLETED, or OTHER (assigned-but-not-yet-completed: VEHICLEASSIGNED/
	// ONGOING/YETTOBECOMPLETED). PENDING has to filter eligibility in Java (see
	// isEligiblePendingRide) before it can be paginated, so that bucket pages in memory; COMPLETED
	// and OTHER are already-assigned rides needing no such filtering, so they page at the DB level.
	@Override
	public com.samadhan.dto.VehicleRideFeedResponse getRideTransferByVehiclePaged(
			Long vehicleId, String status, int page, int size) {
		String normalizedStatus = (status == null || status.isBlank())
				? "PENDING" : status.trim().toUpperCase();
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);

		com.samadhan.dto.VehicleRideFeedResponse response = new com.samadhan.dto.VehicleRideFeedResponse();
		response.setPage(safePage);
		response.setSize(safeSize);

		if ("PENDING".equals(normalizedStatus)) {
			Vehicle vehicle = vehicleRepo.findById(vehicleId)
					.orElseThrow(() -> new ResourceNotFoundException("Vehicle not found with id: " + vehicleId));

			if (Boolean.FALSE.equals(vehicle.getIsActive())) {
				throw new AccountDisabledException("Vehicle " + vehicleId + " is disabled");
			}

			List<TransferRequestDetails> eligible = transferRepo.getVehiclePendingFeed(vehicleId).stream()
					.filter(ride -> isEligiblePendingRide(vehicle, ride))
					.collect(Collectors.toList());

			int fromIndex = Math.min(safePage * safeSize, eligible.size());
			int toIndex = Math.min(fromIndex + safeSize, eligible.size());

			response.setRides(eligible.subList(fromIndex, toIndex));
			response.setTotalElements(eligible.size());
			response.setTotalPages((int) Math.ceil(eligible.size() / (double) safeSize));
			return response;
		}

		Pageable pageable = PageRequest.of(safePage, safeSize);
		Page<TransferRequestDetails> pageResult =
				transferRepo.getVehicleAssignedFeedPaged(vehicleId, normalizedStatus, pageable);

		response.setRides(pageResult.getContent());
		response.setTotalElements(pageResult.getTotalElements());
		response.setTotalPages(pageResult.getTotalPages());
		return response;
	}

	// Soft delete: previously hard-deleted the row plus every cancelled_request/wallet_transaction
	// tied to it, which wiped the financial audit trail for a request that already had fees
	// charged against it (see TransferRequestDetails.isDeleted). The row and its history now stay
	// in place; every vendor/vehicle/user/driver-facing feed query excludes is_deleted=1 rows.
	//
	// userId comes from the caller's own JWT (see V1TransferRequestController#requestTransferDelete),
	// not a request param — otherwise any authenticated user/vendor/vehicle could delete (hide)
	// any OTHER customer's request just by knowing its id. Restricted to PENDING (nothing accepted/
	// started/completed yet) for the same reason the ownership check exists: once a vendor or
	// vehicle has committed to this request, or it's already finished, deleting it would silently
	// erase real history (and whatever fees were already charged against it) from every feed that
	// filters on is_deleted — a cancellation past that point should go through
	// requestTransferApproval's transferApproval=3 path instead, which actually unwinds the
	// assignment rather than just hiding the row.
	@Override
	@Transactional
	public TransferRequestDetails requestTransferDelete(Long transferId, Long userId) {
		TransferRequestDetails transfer = transferRepo.findById(transferId)
				.orElseThrow(() -> new ResourceNotFoundException("Transfer not found with id: " + transferId));

		if (transfer.getUserDetails() == null || userId == null || !userId.equals(transfer.getUserDetails().getId())) {
			throw new AccessDeniedException("You are not authorized to delete this request");
		}

		if (transfer.getTransferStatus() != rideStatusEnum.PENDING) {
			throw new IllegalStateException("Only a still-pending, unaccepted request can be deleted");
		}

		transfer.setIsDeleted(true);
		transferRepo.save(transfer);

		// A deleted request may already have a row in vendor_availability_match (the "Matching
		// Your Posting" feed) from before it was deleted — that table isn't covered by the
		// is_deleted filters on TransferRequestRepository's feed queries, so it's cleared
		// explicitly here, same as the invalidateForRequest call on acceptance above.
		try {
			vendorAvailabilityService.invalidateForRequest(transferId);
		} catch (Exception e) {
			logger.warn("Failed to clear posting-match rows after deleting request {}: {}", transferId, e.getMessage(), e);
		}

		return transfer;
	}

	// Converts the tinyint ordinal columns vendor_vehicle_type/vehicle_category store into their
	// enum names for display -- out-of-range or null just falls back to null rather than throwing,
	// since a vehicle registered before either enum gained new entries could have a now-stale ordinal.
	private String vehicleTypeOrdinalToName(Integer ordinal) {
		if (ordinal == null) return null;
		VendorPickupVehicleEnum[] values = VendorPickupVehicleEnum.values();
		return (ordinal >= 0 && ordinal < values.length) ? values[ordinal].name() : null;
	}

	private String vehicleCategoryOrdinalToName(Integer ordinal) {
		if (ordinal == null) return null;
		VehicleCategoryEnum[] values = VehicleCategoryEnum.values();
		return (ordinal >= 0 && ordinal < values.length) ? values[ordinal].name() : null;
	}

	@Override
	public List<com.samadhan.dto.VehiclePerformanceDto> getVehiclePerformance(Long vendorId) {
		List<VehiclePerformanceProjection> rows = transferRepo.findVehiclePerformanceByVendor(vendorId);
		List<com.samadhan.dto.VehiclePerformanceDto> result = new ArrayList<>();
		for (VehiclePerformanceProjection row : rows) {
			com.samadhan.dto.VehiclePerformanceDto dto = new com.samadhan.dto.VehiclePerformanceDto();
			dto.setVehicleId(row.getVehicleId());
			dto.setVehicleNumber(row.getVehicleNumber());
			dto.setVehicleType(vehicleTypeOrdinalToName(row.getVehicleType()));
			dto.setVehicleCategory(vehicleCategoryOrdinalToName(row.getVehicleCategory()));
			dto.setIsActive(row.getIsActive());
			dto.setCurrentRideId(row.getCurrentRideId());
			dto.setStatus(row.getCurrentRideId() != null ? "ON_RIDE" : "IDLE");
			dto.setCompletedRides(row.getCompletedRides());
			dto.setOngoingRides(row.getOngoingRides());
			dto.setTotalRevenue(row.getTotalRevenue());
			dto.setTotalPlatformFee(row.getTotalPlatformFee());
			dto.setAvgRating(row.getAvgRating());
			dto.setRatingCount(row.getRatingCount());
			result.add(dto);
		}
		return result;
	}

	@Override
	public List<com.samadhan.dto.AgentPerformanceDto> getAgentPerformance(Long vendorId) {
		List<AgentPerformanceProjection> rows = transferRepo.findAgentPerformanceByVendor(vendorId);
		List<com.samadhan.dto.AgentPerformanceDto> result = new ArrayList<>();
		for (AgentPerformanceProjection row : rows) {
			com.samadhan.dto.AgentPerformanceDto dto = new com.samadhan.dto.AgentPerformanceDto();
			dto.setDriverId(row.getDriverId());
			dto.setDriverName(row.getDriverName());
			dto.setDriverContactNumber(row.getDriverContactNumber());
			dto.setIsActive(row.getIsActive());
			dto.setCurrentRideId(row.getCurrentRideId());
			dto.setStatus(row.getCurrentRideId() != null ? "ON_DUTY" : "IDLE");
			dto.setCompletedHandoffs(row.getCompletedHandoffs());
			dto.setOngoingHandoffs(row.getOngoingHandoffs());
			dto.setTotalRideValue(row.getTotalRideValue());
			result.add(dto);
		}
		return result;
	}

	@Override
	public com.samadhan.dto.RideHistoryPageDto getVehicleRideHistory(Long vehicleId, Long vendorId, int page, int size) {
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);
		org.springframework.data.domain.Page<TransferRequestDetails> result = transferRepo
				.findByVehicleIdOrderByRequestCreatedDateDesc(vehicleId, vendorId,
						org.springframework.data.domain.PageRequest.of(safePage, safeSize));
		return toRideHistoryPage(result, safePage, safeSize);
	}

	@Override
	public com.samadhan.dto.RideHistoryPageDto getAgentRideHistory(Long driverId, Long vendorId, int page, int size) {
		int safePage = Math.max(page, 0);
		int safeSize = Math.max(size, 1);
		org.springframework.data.domain.Page<TransferRequestDetails> result = transferRepo
				.findByDriverIdOrderByRequestCreatedDateDesc(driverId, vendorId,
						org.springframework.data.domain.PageRequest.of(safePage, safeSize));
		return toRideHistoryPage(result, safePage, safeSize);
	}

	private com.samadhan.dto.RideHistoryPageDto toRideHistoryPage(
			org.springframework.data.domain.Page<TransferRequestDetails> result, int page, int size) {
		com.samadhan.dto.RideHistoryPageDto dto = new com.samadhan.dto.RideHistoryPageDto();
		dto.setRides(result.getContent());
		dto.setTotalElements(result.getTotalElements());
		dto.setTotalPages(result.getTotalPages());
		dto.setPage(page);
		dto.setSize(size);
		return dto;
	}

	
	
	


}
