package com.samadhan.service;

import com.samadhan.entity.Driver;
import com.samadhan.entity.TransferVendor;
import com.samadhan.entity.UserDetails;
import com.samadhan.entity.Vehicle;
import com.samadhan.exception.ConflictException;
import com.samadhan.exception.InvalidCredentialsException;
import com.samadhan.exception.OtpMismatchException;
import com.samadhan.repository.DriverRepository;
import com.samadhan.repository.TransferVendorRepository;
import com.samadhan.repository.UserRepository;
import com.samadhan.repository.VehicleRepository;
import com.samadhan.request.UserOtpRequest;
import com.samadhan.request.UserOtpVerifyRequest;
import com.samadhan.request.UserRegisterRequest;
import com.samadhan.util.PasswordUtil;
import org.json.simple.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Random;
import java.util.stream.IntStream;

@Service
public class LoginService {

    // Fixed-OTP test account for manual QA against non-prod backends, so login works without a
    // real SMS gateway. Gated on the active profile (checked at call time, not cached) so it's
    // physically impossible to trigger against production even if someone tries the number there.
    private static final String TEST_ACCOUNT_CONTACT_NUMBER = "914060test";
    private static final int TEST_ACCOUNT_OTP = 1234;

    // Same fixed-OTP bypass, but deliberately NOT profile-gated — works in prod too, per explicit
    // request, so the vendor site's "Get a Quote" form can be demoed/QA'd end-to-end against the
    // live backend without a real SMS. Unlike TEST_ACCOUNT_CONTACT_NUMBER above, this is a real
    // security trade-off: anyone who knows this number+OTP can "verify" as this account in
    // production. Scoped to customer OTP only (generateAndSendOtp/isOtpValid below), not
    // vendor/driver/vehicle login, which don't call this bypass check at all.
    private static final String PROD_BYPASS_CONTACT_NUMBER = "9000000000";

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    @Value("${sms.service.provider.url}")
    private String smsProviderUrl;

    @Value("${sms.client.token}")
    private String smsProviderKey;

    @Value("${fast2sms.sender-id}")
    private String fast2smsSenderId;

    @Value("${fast2sms.message-id}")
    private String fast2smsMessageId;

    @Value("${fast2sms.route}")
    private String fast2smsRoute;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransferVendorRepository transferVendorRepository;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Single admin account, no DB row — credentials live only as env-configured values (see
    // application-{dev,prod}.properties) so the admin panel needs no new entity/table/migration.
    @Value("${admin.login.username:}")
    private String adminUsername;

    @Value("${admin.login.password.hash:}")
    private String adminPasswordHash;

    public UserDetails isOtpValid(UserOtpVerifyRequest userOtpVerifyRequest) throws OtpMismatchException {
        UserDetails userDetails = userRepository.findByUserContactNumber(userOtpVerifyRequest.getUserContactNumber())
                .orElseThrow(() -> new OtpMismatchException("user details not found"));

        if (userDetails.getOtp() != userOtpVerifyRequest.getOtp()) {
            throw new OtpMismatchException("otp is invalid");
        }
        return userDetails;
    }

    public void registerUser(UserRegisterRequest userRegisterRequest) throws ConflictException {

        boolean isExist = userRepository
                .existsByMobileOrEmail(userRegisterRequest.getUserContactNumber(), userRegisterRequest.getUserEmail()) == 1;
        if(isExist) {
            throw new ConflictException("User Already exists with same mobile number or email");
        }
        UserDetails userDetails = new UserDetails();
        userDetails.setUserEmail(userRegisterRequest.getUserEmail());
        userDetails.setUserContactNumber(userRegisterRequest.getUserContactNumber());
        userDetails.setUserPassword(userRegisterRequest.getUserPassword());
        Integer otp = generateAndSendOtp(userRegisterRequest.getUserContactNumber());
        userDetails.setOtp(otp);
        userRepository.save(userDetails);
    }

    public void sendOtp(UserOtpRequest userOtpRequest) throws ConflictException {
        Integer otp = generateAndSendOtp(userOtpRequest.getContactNumber());
        UserDetails userDetails = userRepository.findByUserContactNumber(userOtpRequest.getContactNumber())
                .orElseGet(() -> {
                    UserDetails newUser = new UserDetails();
                    newUser.setUserContactNumber(userOtpRequest.getContactNumber());
                    return newUser;
                });

        userDetails.setOtp(otp);
        userRepository.save(userDetails);
    }

//    public void updateUserLatLong(Long userId, String latitude, String longitude) throws NotFoundException {
//        if(!userRepository.existsById(userId)) {
//            throw new NotFoundException("user with this userId[%s] not exists".formatted(userId));
//        }
//
//        Optional<UserDetails> optionalUser = userRepository.findById(userId);
//        UserDetails updatedUserDetails = optionalUser.map(user -> {
//            user.setUserLatitude(latitude);
//            user.setUserLongitude(longitude);
//            return user;
//        }).get();
//
//        userRepository.save(updatedUserDetails);
//
//    }

    public Integer generateAndSendOtp(String mobileNumber) {
        if (isTestAccountBypassActive(mobileNumber)) {
            // No real SMS gateway call — this isn't a real phone number.
            return TEST_ACCOUNT_OTP;
        }
        Integer otp = generateOtp();
        sendOtpSms(mobileNumber, otp);
        return otp;
    }

    private boolean isTestAccountBypassActive(String contactNumber) {
        if (PROD_BYPASS_CONTACT_NUMBER.equals(contactNumber)) {
            return true;
        }
        return TEST_ACCOUNT_CONTACT_NUMBER.equals(contactNumber)
                && !environment.acceptsProfiles(Profiles.of("prod"));
    }

    private void sendOtpSms(String mobileNumber, Integer otp) {
        JSONObject body = new JSONObject();
        body.put("route", fast2smsRoute);
        body.put("sender_id", fast2smsSenderId);
        body.put("message", fast2smsMessageId);
        body.put("variables_values", String.valueOf(otp));
        body.put("numbers", mobileNumber);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("authorization", smsProviderKey);
        HttpEntity<JSONObject> entity = new HttpEntity<>(body, headers);

        ResponseEntity<JSONObject> resp = restTemplate.exchange(smsProviderUrl, HttpMethod.POST, entity, JSONObject.class);
        log.info("Fast2SMS response: status={} body={}", resp.getStatusCode(), resp.getBody());
    }

    private Integer generateOtp() {
        Random random = new Random();

        return IntStream.generate(() -> 1000 + random.nextInt(9000))
                .findFirst()
                .getAsInt();

    }

	// Passwords used to be stored (and compared, via findByUserAndPassword's raw SQL "=") in
	// plaintext. This looks up by email only, then verifies in Java so a bcrypt hash can be
	// checked properly. Existing vendors still have their old plaintext password stored — the
	// legacy-plaintext branch below verifies against that once, then immediately re-hashes and
	// saves it, so every vendor is transparently migrated to a hashed password the next time
	// they log in, with no bulk migration and no forced password reset.
	public TransferVendor loginTransfervendor(String userName, String password) {

		TransferVendor transferv = transferVendorRepository.findByVendorEmail(userName);

		if (transferv == null || transferv.getVendorPassword() == null) {
			throw new InvalidCredentialsException("Invalid credentials");
		}

		String storedPassword = transferv.getVendorPassword();

		if (PasswordUtil.isBcryptHash(storedPassword)) {
			if (!passwordEncoder.matches(password, storedPassword)) {
				throw new InvalidCredentialsException("Invalid credentials");
			}
		} else {
			if (!storedPassword.equals(password)) {
				throw new InvalidCredentialsException("Invalid credentials");
			}
			transferv.setVendorPassword(passwordEncoder.encode(password));
			transferVendorRepository.save(transferv);
		}

		return transferv;
	}

	// Blank-until-deliberately-set, same reasoning as admin.reconcile.key in
	// application-prod.properties: if the env vars haven't been configured yet, this just rejects
	// every admin-login attempt instead of crashing the whole app on boot.
	public void loginAdmin(String userName, String password) {
		if (!StringUtils.hasText(adminUsername) || !StringUtils.hasText(adminPasswordHash)
				|| !adminUsername.equals(userName) || !passwordEncoder.matches(password, adminPasswordHash)) {
			throw new InvalidCredentialsException("Invalid credentials");
		}
	}

	private static final int RESET_OTP_VALID_MINUTES = 10;
	private static final int RESET_OTP_MAX_ATTEMPTS = 5;

	// Always succeeds silently for an unknown/incomplete vendor record — the controller returns
	// the same generic message either way, so a caller can't use this endpoint to discover which
	// emails are registered vendors.
	public void requestVendorPasswordReset(String vendorEmail) {
		if (vendorEmail == null || vendorEmail.isBlank()) {
			return;
		}

		TransferVendor vendor = transferVendorRepository.findByVendorEmail(vendorEmail);
		if (vendor == null || vendor.getVendorContactNumber() == null) {
			return;
		}

		Integer otp = generateOtp();
		vendor.setResetOtpHash(passwordEncoder.encode(String.valueOf(otp)));
		vendor.setResetOtpExpiry(LocalDateTime.now().plusMinutes(RESET_OTP_VALID_MINUTES));
		vendor.setResetOtpAttempts(0);
		transferVendorRepository.save(vendor);

		sendOtpSms(vendor.getVendorContactNumber(), otp);
	}

	public void resetVendorPassword(String vendorEmail, Integer otp, String newPassword) throws OtpMismatchException {
		if (newPassword == null || newPassword.length() < 6) {
			throw new IllegalArgumentException("New password must be at least 6 characters long");
		}

		TransferVendor vendor = transferVendorRepository.findByVendorEmail(vendorEmail);
		if (vendor == null || vendor.getResetOtpHash() == null || vendor.getResetOtpExpiry() == null) {
			throw new OtpMismatchException("Invalid or expired OTP");
		}

		if (vendor.getResetOtpExpiry().isBefore(LocalDateTime.now())) {
			vendor.setResetOtpHash(null);
			vendor.setResetOtpExpiry(null);
			vendor.setResetOtpAttempts(0);
			transferVendorRepository.save(vendor);
			throw new OtpMismatchException("OTP has expired. Please request a new one");
		}

		int attempts = vendor.getResetOtpAttempts() == null ? 0 : vendor.getResetOtpAttempts();
		if (attempts >= RESET_OTP_MAX_ATTEMPTS) {
			throw new OtpMismatchException("Too many incorrect attempts. Please request a new OTP");
		}

		if (otp == null || !passwordEncoder.matches(String.valueOf(otp), vendor.getResetOtpHash())) {
			vendor.setResetOtpAttempts(attempts + 1);
			transferVendorRepository.save(vendor);
			throw new OtpMismatchException("Invalid OTP");
		}

		vendor.setVendorPassword(passwordEncoder.encode(newPassword));
		vendor.setResetOtpHash(null);
		vendor.setResetOtpExpiry(null);
		vendor.setResetOtpAttempts(0);
		transferVendorRepository.save(vendor);
	}

	public void changeVendorPassword(Long vendorId, String currentPassword, String newPassword) {
		if (newPassword == null || newPassword.length() < 6) {
			throw new IllegalArgumentException("New password must be at least 6 characters long");
		}

		TransferVendor vendor = transferVendorRepository.findById(vendorId)
				.orElseThrow(() -> new InvalidCredentialsException("Vendor not found"));

		String storedPassword = vendor.getVendorPassword();
		boolean matches = PasswordUtil.isBcryptHash(storedPassword)
				? passwordEncoder.matches(currentPassword, storedPassword)
				: storedPassword != null && storedPassword.equals(currentPassword);

		if (!matches) {
			throw new InvalidCredentialsException("Current password is incorrect");
		}

		vendor.setVendorPassword(passwordEncoder.encode(newPassword));
		transferVendorRepository.save(vendor);
	}

	// ---------------------------------------------------------------------------------------
	// User / Driver / Vehicle forgot-password — same shape as the vendor flow above, just keyed
	// by whichever field that account type logs in with (user email, driver contact number,
	// vehicle username) instead of vendor email.
	// ---------------------------------------------------------------------------------------

	public void requestUserPasswordReset(String userEmail) {
		if (userEmail == null || userEmail.isBlank()) {
			return;
		}

		UserDetails user = userRepository.findByUserEmail(userEmail);
		if (user == null || user.getUserContactNumber() == null) {
			return;
		}

		Integer otp = generateOtp();
		user.setResetOtpHash(passwordEncoder.encode(String.valueOf(otp)));
		user.setResetOtpExpiry(LocalDateTime.now().plusMinutes(RESET_OTP_VALID_MINUTES));
		user.setResetOtpAttempts(0);
		userRepository.save(user);

		sendOtpSms(user.getUserContactNumber(), otp);
	}

	public void resetUserPassword(String userEmail, Integer otp, String newPassword) throws OtpMismatchException {
		if (newPassword == null || newPassword.length() < 6) {
			throw new IllegalArgumentException("New password must be at least 6 characters long");
		}

		UserDetails user = userRepository.findByUserEmail(userEmail);
		if (user == null || user.getResetOtpHash() == null || user.getResetOtpExpiry() == null) {
			throw new OtpMismatchException("Invalid or expired OTP");
		}

		if (user.getResetOtpExpiry().isBefore(LocalDateTime.now())) {
			user.setResetOtpHash(null);
			user.setResetOtpExpiry(null);
			user.setResetOtpAttempts(0);
			userRepository.save(user);
			throw new OtpMismatchException("OTP has expired. Please request a new one");
		}

		int attempts = user.getResetOtpAttempts() == null ? 0 : user.getResetOtpAttempts();
		if (attempts >= RESET_OTP_MAX_ATTEMPTS) {
			throw new OtpMismatchException("Too many incorrect attempts. Please request a new OTP");
		}

		if (otp == null || !passwordEncoder.matches(String.valueOf(otp), user.getResetOtpHash())) {
			user.setResetOtpAttempts(attempts + 1);
			userRepository.save(user);
			throw new OtpMismatchException("Invalid OTP");
		}

		user.setUserPassword(passwordEncoder.encode(newPassword));
		user.setResetOtpHash(null);
		user.setResetOtpExpiry(null);
		user.setResetOtpAttempts(0);
		userRepository.save(user);
	}

	public void requestDriverPasswordReset(String driverContactNumber) {
		if (driverContactNumber == null || driverContactNumber.isBlank()) {
			return;
		}

		Driver driver = driverRepository.findByDriverContactNumber(driverContactNumber);
		if (driver == null) {
			return;
		}

		Integer otp = generateOtp();
		driver.setResetOtpHash(passwordEncoder.encode(String.valueOf(otp)));
		driver.setResetOtpExpiry(LocalDateTime.now().plusMinutes(RESET_OTP_VALID_MINUTES));
		driver.setResetOtpAttempts(0);
		driverRepository.save(driver);

		sendOtpSms(driver.getDriverContactNumber(), otp);
	}

	public void resetDriverPassword(String driverContactNumber, Integer otp, String newPassword)
			throws OtpMismatchException {
		if (newPassword == null || newPassword.length() < 6) {
			throw new IllegalArgumentException("New password must be at least 6 characters long");
		}

		Driver driver = driverRepository.findByDriverContactNumber(driverContactNumber);
		if (driver == null || driver.getResetOtpHash() == null || driver.getResetOtpExpiry() == null) {
			throw new OtpMismatchException("Invalid or expired OTP");
		}

		if (driver.getResetOtpExpiry().isBefore(LocalDateTime.now())) {
			driver.setResetOtpHash(null);
			driver.setResetOtpExpiry(null);
			driver.setResetOtpAttempts(0);
			driverRepository.save(driver);
			throw new OtpMismatchException("OTP has expired. Please request a new one");
		}

		int attempts = driver.getResetOtpAttempts() == null ? 0 : driver.getResetOtpAttempts();
		if (attempts >= RESET_OTP_MAX_ATTEMPTS) {
			throw new OtpMismatchException("Too many incorrect attempts. Please request a new OTP");
		}

		if (otp == null || !passwordEncoder.matches(String.valueOf(otp), driver.getResetOtpHash())) {
			driver.setResetOtpAttempts(attempts + 1);
			driverRepository.save(driver);
			throw new OtpMismatchException("Invalid OTP");
		}

		driver.setPassword(passwordEncoder.encode(newPassword));
		driver.setResetOtpHash(null);
		driver.setResetOtpExpiry(null);
		driver.setResetOtpAttempts(0);
		driverRepository.save(driver);
	}

	public void requestVehiclePasswordReset(String userName) {
		if (userName == null || userName.isBlank()) {
			return;
		}

		Vehicle vehicle = vehicleRepository.findByUserName(userName);
		if (vehicle == null || vehicle.getVehicleContactNumber() == null) {
			return;
		}

		Integer otp = generateOtp();
		vehicle.setResetOtpHash(passwordEncoder.encode(String.valueOf(otp)));
		vehicle.setResetOtpExpiry(LocalDateTime.now().plusMinutes(RESET_OTP_VALID_MINUTES));
		vehicle.setResetOtpAttempts(0);
		vehicleRepository.save(vehicle);

		sendOtpSms(vehicle.getVehicleContactNumber(), otp);
	}

	public void resetVehiclePassword(String userName, Integer otp, String newPassword) throws OtpMismatchException {
		if (newPassword == null || newPassword.length() < 6) {
			throw new IllegalArgumentException("New password must be at least 6 characters long");
		}

		Vehicle vehicle = vehicleRepository.findByUserName(userName);
		if (vehicle == null || vehicle.getResetOtpHash() == null || vehicle.getResetOtpExpiry() == null) {
			throw new OtpMismatchException("Invalid or expired OTP");
		}

		if (vehicle.getResetOtpExpiry().isBefore(LocalDateTime.now())) {
			vehicle.setResetOtpHash(null);
			vehicle.setResetOtpExpiry(null);
			vehicle.setResetOtpAttempts(0);
			vehicleRepository.save(vehicle);
			throw new OtpMismatchException("OTP has expired. Please request a new one");
		}

		int attempts = vehicle.getResetOtpAttempts() == null ? 0 : vehicle.getResetOtpAttempts();
		if (attempts >= RESET_OTP_MAX_ATTEMPTS) {
			throw new OtpMismatchException("Too many incorrect attempts. Please request a new OTP");
		}

		if (otp == null || !passwordEncoder.matches(String.valueOf(otp), vehicle.getResetOtpHash())) {
			vehicle.setResetOtpAttempts(attempts + 1);
			vehicleRepository.save(vehicle);
			throw new OtpMismatchException("Invalid OTP");
		}

		vehicle.setPassword(passwordEncoder.encode(newPassword));
		vehicle.setResetOtpHash(null);
		vehicle.setResetOtpExpiry(null);
		vehicle.setResetOtpAttempts(0);
		vehicleRepository.save(vehicle);
	}

}
