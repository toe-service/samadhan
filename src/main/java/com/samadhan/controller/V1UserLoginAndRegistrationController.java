package com.samadhan.controller;

import com.samadhan.constant.AppConstant;
import com.samadhan.entity.Driver;
import com.samadhan.entity.TransferVendor;
import com.samadhan.entity.UserDetails;
import com.samadhan.entity.Vehicle;
import com.samadhan.enums.CarModelEnum;
import com.samadhan.enums.UserRole;
import com.samadhan.exception.AccountDisabledException;
import com.samadhan.exception.ConflictException;
import com.samadhan.exception.InvalidCredentialsException;
import com.samadhan.exception.OtpMismatchException;
import com.samadhan.repository.DriverRepository;
import com.samadhan.repository.TransferVendorRepository;
import com.samadhan.repository.UserRepository;
import com.samadhan.repository.VehicleRepository;
import com.samadhan.request.IdentifierForgotPasswordRequest;
import com.samadhan.request.IdentifierResetPasswordRequest;
import com.samadhan.request.RefreshTokenRequest;
import com.samadhan.request.UserLoginRequest;
import com.samadhan.request.UserOtpRequest;
import com.samadhan.request.UserOtpVerifyRequest;
import com.samadhan.request.UserRegisterRequest;
import com.samadhan.entity.RefreshToken;
import com.samadhan.response.AdminLoginResponse;
import com.samadhan.response.LoginResponse;
import com.samadhan.response.ResponseObject;
import com.samadhan.response.TokenRefreshResponse;
import com.samadhan.response.TransferVendorLoginResponse;
import com.samadhan.response.UserOtpVerifyResponse;
import com.samadhan.security.RefreshTokenService;
import com.samadhan.security.TokenApi;
import com.samadhan.service.LocationService;
import com.samadhan.service.LoginService;
import com.samadhan.service.UserService;
import com.samadhan.service.VehicleService;
import com.samadhan.service.driversService;
import com.samadhan.util.CityUtils;
import com.samadhan.util.ResponseUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.UUID;

@RestController
@RequestMapping("/v1")
public class V1UserLoginAndRegistrationController {

    private static final Logger logger = LoggerFactory.getLogger(V1UserLoginAndRegistrationController.class);

    @Autowired
    private LoginService loginService;

    @Autowired
    private driversService driverservice;

    @Autowired
    private UserService userService;

    @Autowired
    private VehicleService vehicleService;

    @Autowired
    private TokenApi tokenApi;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private DriverRepository driverRepository;

    @Autowired
    private VehicleRepository vehicleRepository;

    @Autowired
    private TransferVendorRepository transferVendorRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LocationService locationService;


    @PostMapping("/user-otp-verify")
    public ResponseEntity<ResponseObject<UserOtpVerifyResponse>> loginUser(@RequestBody UserOtpVerifyRequest userOtpVerifyRequest) throws OtpMismatchException {
        logger.info("User login request is {}", userOtpVerifyRequest.toString());
        UserDetails userDetails = loginService.isOtpValid(userOtpVerifyRequest);

        String userRole = userDetails.getUserRole() != null ? userDetails.getUserRole() : "USER";

        // Single-active-session: a fresh id each login, stored on the account and embedded as
        // this token's jti — see JwtAuthenticationFilter#isSessionInvalid. Overwriting the
        // previous value here is exactly what forces any session from an earlier login to fail
        // its very next request.
        String sessionId = UUID.randomUUID().toString();
        userDetails.setCurrentSessionId(sessionId);

        String jwtToken = tokenApi.generateToken(userDetails.getUserContactNumber(), userRole, userDetails.getId(), 15, sessionId);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(
                userDetails.getUserContactNumber(), userRole, userDetails.getId());

        userDetails.setLastLogin(System.currentTimeMillis());
        userRepository.save(userDetails);

        // Saves the device's push token (if the app sent one) for the "Available Rides" daily
        // notification — same fcmToken-at-login pattern as /v1/role-login for drivers/vehicles.
        // Best-effort: a failure here (e.g. a transient DB hiccup) must not fail an otherwise-
        // successful login — the token would just get saved on the next login instead.
        try {
            userService.updateFcmToken(userDetails.getId(), userOtpVerifyRequest.getFcmToken());
        } catch (Exception e) {
            logger.warn("Failed to save fcmToken for user {}: {}", userDetails.getId(), e.getMessage(), e);
        }

        UserOtpVerifyResponse otpVerifyResponse = new UserOtpVerifyResponse();
        otpVerifyResponse.setUserContactNumber(userDetails.getUserContactNumber());
        otpVerifyResponse.setOtp(userOtpVerifyRequest.getOtp());
        otpVerifyResponse.setUserId(userDetails.getId());
        otpVerifyResponse.setToken(jwtToken);
        otpVerifyResponse.setRefreshToken(refreshToken.getToken());
        otpVerifyResponse.setUserRole(userRole);
        otpVerifyResponse.setExpiresIn(900000L);

        ResponseObject<UserOtpVerifyResponse> response = ResponseUtil.populateResponseObject(
                otpVerifyResponse, AppConstant.USER_LOGIN_SUCCESSFUL, null);

        return ResponseEntity.ok(response);
    }

    /**
     * used in transfer service
     */
    @PostMapping("/user-register")
    public ResponseEntity<ResponseObject<?>> registerUser(
            @Valid @RequestBody UserRegisterRequest userRegisterRequest) throws ConflictException {
        logger.info("User Register request is {}", userRegisterRequest);
        loginService.registerUser(userRegisterRequest);
        ResponseObject<UserRegisterRequest> success = ResponseUtil.populateResponseObject(userRegisterRequest, "SUCCESS", null);
        return ResponseEntity.ok(success);

    }

    @PostMapping("/send-otp")
    public ResponseEntity<ResponseObject<?>> generateAndSendOtp(
            @Valid @RequestBody UserOtpRequest userOtpRequest) throws ConflictException {
        logger.info("User Register request is {}", userOtpRequest);
        loginService.sendOtp(userOtpRequest);
        ResponseObject<UserOtpRequest> success = ResponseUtil.populateResponseObject(userOtpRequest, "SUCCESS", null);
        return ResponseEntity.ok(success);

    }

    @PostMapping("/user-login")
    public ResponseEntity<ResponseObject<UserDetails>> loginUser(
    		@RequestParam String UserName, @RequestParam String password) throws ConflictException {
      //  logger.info("User Login request is {}", userLoginRequest);
//        loginService.registerUser(userRegisterRequest);
        UserDetails user =userService.loginUser(UserName, password);
        ResponseObject<UserDetails> success = ResponseUtil.populateResponseObject(user, "SUCCESS", null);
        return ResponseEntity.ok(success);

    }
    
    // lat/lng are optional so older app builds that don't send them yet still log in fine — see
    // VehicleServiceImpl#loginVehicle for what they're used for (refreshing the vehicle's live
    // position on every login instead of only once at registration).
    @PostMapping("/vehicle-login")
    public ResponseEntity<ResponseObject<Vehicle>> loginVehicle(
    		@RequestParam String UserName, @RequestParam String password,
    		@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng) throws ConflictException {
      //  logger.info("User Login request is {}", userLoginRequest);
//        loginService.registerUser(userRegisterRequest);
        Vehicle vehicle =vehicleService.loginVehicle(UserName, password, lat, lng);
        ResponseObject<Vehicle> success = ResponseUtil.populateResponseObject(vehicle, "SUCCESS", null);
        return ResponseEntity.ok(success);

    }
    
    @PostMapping("/driver-login")
    public ResponseEntity<ResponseObject<Driver>> loginDriver(@RequestParam String UserName, @RequestParam String password
	) throws ConflictException {

		Driver driver = driverservice.loginDriver(UserName, password);

		ResponseObject<Driver> success = ResponseUtil.populateResponseObject(driver, "SUCCESS", null);

		return ResponseEntity.ok(success);

	}

	// Public — same generic-response, non-enumerable pattern as
	// TransferVendorController#forgotPassword. identifier = user's registered email.
	@PostMapping("/user-password/forgot")
	public ResponseEntity<ResponseObject<?>> forgotUserPassword(@RequestBody IdentifierForgotPasswordRequest request) {
		loginService.requestUserPasswordReset(request.getIdentifier());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"If this email is registered, an OTP has been sent to the registered mobile number.",
				"SUCCESS", null);
		return ResponseEntity.ok(success);
	}

	@PostMapping("/user-password/reset")
	public ResponseEntity<ResponseObject<?>> resetUserPassword(@RequestBody IdentifierResetPasswordRequest request)
			throws OtpMismatchException {
		loginService.resetUserPassword(request.getIdentifier(), request.getOtp(), request.getNewPassword());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"Password reset successfully. You can now log in with your new password.", "SUCCESS", null);
		return ResponseEntity.ok(success);
	}

	// identifier = driver's registered contact number (also the OTP's destination).
	@PostMapping("/driver-password/forgot")
	public ResponseEntity<ResponseObject<?>> forgotDriverPassword(
			@RequestBody IdentifierForgotPasswordRequest request) {
		loginService.requestDriverPasswordReset(request.getIdentifier());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"If this contact number is registered, an OTP has been sent to it.", "SUCCESS", null);
		return ResponseEntity.ok(success);
	}

	@PostMapping("/driver-password/reset")
	public ResponseEntity<ResponseObject<?>> resetDriverPassword(@RequestBody IdentifierResetPasswordRequest request)
			throws OtpMismatchException {
		loginService.resetDriverPassword(request.getIdentifier(), request.getOtp(), request.getNewPassword());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"Password reset successfully. You can now log in with your new password.", "SUCCESS", null);
		return ResponseEntity.ok(success);
	}

	// identifier = vehicle's login username (OTP is sent to that vehicle's own registered
	// contact number, not to whatever the caller supplies).
	@PostMapping("/vehicle-password/forgot")
	public ResponseEntity<ResponseObject<?>> forgotVehiclePassword(
			@RequestBody IdentifierForgotPasswordRequest request) {
		loginService.requestVehiclePasswordReset(request.getIdentifier());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"If this username is registered, an OTP has been sent to the registered mobile number.",
				"SUCCESS", null);
		return ResponseEntity.ok(success);
	}

	@PostMapping("/vehicle-password/reset")
	public ResponseEntity<ResponseObject<?>> resetVehiclePassword(@RequestBody IdentifierResetPasswordRequest request)
			throws OtpMismatchException {
		loginService.resetVehiclePassword(request.getIdentifier(), request.getOtp(), request.getNewPassword());
		ResponseObject<String> success = ResponseUtil.populateResponseObject(
				"Password reset successfully. You can now log in with your new password.", "SUCCESS", null);
		return ResponseEntity.ok(success);
	}

    // lat/lng are optional — when this login resolves to a vehicle, refreshes its live position
    // (see driversServiceImpl#loginRole). This is the actual login the vehicle/driver app calls.
    @PostMapping("/role-login")
    public ResponseEntity<?> loginRole(@RequestParam String UserName, @RequestParam String password,@RequestParam(required = false) String fcmToken,
    		@RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng
	) throws ConflictException {

    	logger.info("fcmToken "+fcmToken);
    	LoginResponse data = driverservice.loginRole(UserName, password, fcmToken, lat, lng);
      
		ResponseObject<?> success = ResponseUtil.populateResponseObject(data, "SUCCESS", null);

		return ResponseEntity.ok(success);

	}

    @PostMapping("/transfervendor-login")
    public ResponseEntity<ResponseObject<TransferVendorLoginResponse>> loginTransfervendor(@RequestParam String UserName, @RequestParam String password
           ) throws ConflictException {

        TransferVendor transferv = loginService.loginTransfervendor(UserName, password);

        // Single-active-session — see the equivalent comment in /user-otp-verify above.
        String sessionId = UUID.randomUUID().toString();
        transferv.setCurrentSessionId(sessionId);
        transferVendorRepository.save(transferv);

        String jwtToken = tokenApi.generateToken(
                transferv.getVendorEmail(), UserRole.VENDOR.getValue(), transferv.getId(), 15, sessionId);
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(
                transferv.getVendorEmail(), UserRole.VENDOR.getValue(), transferv.getId());

        TransferVendorLoginResponse vendorLoginResponse = new TransferVendorLoginResponse();
        vendorLoginResponse.setVendorId(transferv.getId());
        vendorLoginResponse.setVendorName(transferv.getVendorName());
        vendorLoginResponse.setVendorEmail(transferv.getVendorEmail());
        vendorLoginResponse.setToken(jwtToken);
        vendorLoginResponse.setRefreshToken(refreshToken.getToken());
        vendorLoginResponse.setUserRole(UserRole.VENDOR.getValue());
        vendorLoginResponse.setExpiresIn(900000L);
        vendorLoginResponse.setIsIndividual(transferv.getIsIndividual());
        // Without this, the frontend's registrationFeePaid state always re-reads as undefined
        // (falsy) on a fresh login — the registration response (which returns the raw entity)
        // shows it correctly, but this hand-picked login DTO simply never carried it, so an
        // already-activated vendor was incorrectly shown the "pay to activate" gate again on
        // every subsequent login.
        vendorLoginResponse.setRegistrationFeePaid(transferv.isRegistrationFeePaid());
        vendorLoginResponse.setReferralCode(transferv.getReferralCode());

        ResponseObject<TransferVendorLoginResponse> response = ResponseUtil.populateResponseObject(
                vendorLoginResponse, AppConstant.USER_LOGIN_SUCCESSFUL, null);

        return ResponseEntity.ok(response);
    }

    // Single admin account, env-var credentials (see LoginService#loginAdmin) — no DB row, so no
    // currentSessionId/single-active-session bookkeeping here (unlike /transfervendor-login) and
    // no refresh-token flow: an expired admin token just means logging in again. The 8h TTL keeps
    // that reasonably infrequent without touching RefreshTokenService (which expects a real
    // vendor/user/vehicle row to validate isActive/currentSessionId against).
    @PostMapping("/admin-login")
    public ResponseEntity<ResponseObject<AdminLoginResponse>> loginAdmin(
            @RequestParam String UserName, @RequestParam String password) {

        loginService.loginAdmin(UserName, password);

        long tokenAliveMin = 480;
        String jwtToken = tokenApi.generateToken(UserName, UserRole.ADMIN.getValue(), 0L, (int) tokenAliveMin);

        AdminLoginResponse adminLoginResponse = new AdminLoginResponse();
        adminLoginResponse.setToken(jwtToken);
        adminLoginResponse.setUserRole(UserRole.ADMIN.getValue());
        adminLoginResponse.setExpiresIn(tokenAliveMin * 60 * 1000);

        ResponseObject<AdminLoginResponse> response = ResponseUtil.populateResponseObject(
                adminLoginResponse, AppConstant.USER_LOGIN_SUCCESSFUL, null);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<ResponseObject<TokenRefreshResponse>> refreshToken(
            @Valid @RequestBody RefreshTokenRequest refreshTokenRequest) {

        RefreshToken existingRefreshToken = refreshTokenService.findByToken(refreshTokenRequest.getRefreshToken());
        refreshTokenService.verifyExpiration(existingRefreshToken);

        // A driver/vehicle disabled after this refresh token was issued must not be able to mint
        // a fresh access token with it — closes the gap left by JwtAuthenticationFilter, which
        // only re-checks isActive on requests carrying an access token, not on this endpoint.
        String role = existingRefreshToken.getUserRole();
        Long userId = existingRefreshToken.getUserId();
        boolean disabled = false;
        if (UserRole.DRIVER.getValue().equalsIgnoreCase(role)) {
            Driver driver = driverRepository.findById(userId).orElse(null);
            disabled = driver != null && Boolean.FALSE.equals(driver.getIsActive());
        } else if (UserRole.VEHICLE.getValue().equalsIgnoreCase(role)) {
            Vehicle vehicle = vehicleRepository.findById(userId).orElse(null);
            disabled = vehicle != null && Boolean.FALSE.equals(vehicle.getIsActive());
        }
        if (disabled) {
            refreshTokenService.revokeToken(refreshTokenRequest.getRefreshToken());
            throw new AccountDisabledException("This account has been disabled");
        }

        // VENDOR/USER/VEHICLE tokens must carry the account's CURRENT currentSessionId as their
        // jti, not the old shared "admin" literal the 4-arg overload uses — otherwise a refreshed
        // token would immediately fail JwtAuthenticationFilter's session check on its very next
        // use. This only re-reads whatever is already stored; it doesn't change it, so a refresh
        // from the session that's actually still current keeps working exactly as before, while
        // an old session's refresh token was already deleted by whatever login superseded it (see
        // RefreshTokenService#createRefreshToken's deleteByUserIdAndUserRole) and never reaches
        // this far at all. DRIVER keeps the old 4-arg overload, unaffected.
        String currentSessionId = null;
        if (UserRole.VENDOR.getValue().equalsIgnoreCase(role)) {
            currentSessionId = transferVendorRepository.findById(userId)
                    .map(TransferVendor::getCurrentSessionId).orElse(null);
        } else if (UserRole.USER.getValue().equalsIgnoreCase(role)) {
            currentSessionId = userRepository.findById(userId)
                    .map(UserDetails::getCurrentSessionId).orElse(null);
        } else if (UserRole.VEHICLE.getValue().equalsIgnoreCase(role)) {
            currentSessionId = vehicleRepository.findById(userId)
                    .map(Vehicle::getCurrentSessionId).orElse(null);
        }

        String newAccessToken = currentSessionId != null
                ? tokenApi.generateToken(existingRefreshToken.getUserName(), existingRefreshToken.getUserRole(),
                        existingRefreshToken.getUserId(), 15, currentSessionId)
                : tokenApi.generateToken(existingRefreshToken.getUserName(), existingRefreshToken.getUserRole(),
                        existingRefreshToken.getUserId(), 15);
        RefreshToken newRefreshToken = refreshTokenService.createRefreshToken(
                existingRefreshToken.getUserName(), existingRefreshToken.getUserRole(),
                existingRefreshToken.getUserId());

        TokenRefreshResponse tokenRefreshResponse = new TokenRefreshResponse();
        tokenRefreshResponse.setToken(newAccessToken);
        tokenRefreshResponse.setRefreshToken(newRefreshToken.getToken());
        tokenRefreshResponse.setExpiresIn(900000L);

        ResponseObject<TokenRefreshResponse> response = ResponseUtil.populateResponseObject(
                tokenRefreshResponse, "SUCCESS", null);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<ResponseObject<?>> logout(@Valid @RequestBody RefreshTokenRequest refreshTokenRequest) {
        refreshTokenService.revokeToken(refreshTokenRequest.getRefreshToken());
        ResponseObject<?> response = ResponseUtil.populateResponseObject(null, "SUCCESS", null);
        return ResponseEntity.ok(response);
    }

    // Authenticated (default security rule — see SecurityConfig). Soft delete: marks the
    // account inactive instead of removing the row, same pattern as
    // TransferVendorController#changePassword — the JWT's own userId claim must match the
    // userId being deactivated, so one user's token can't deactivate another user's account.
    @DeleteMapping("/user/{userId}")
    public ResponseEntity<ResponseObject<?>> deleteUser(
            @PathVariable Long userId, HttpServletRequest httpRequest) {

        String authHeader = httpRequest.getHeader("Authorization");
        String jwt = (authHeader != null && authHeader.startsWith("Bearer ")) ? authHeader.substring(7) : null;
        Long tokenUserId = jwt != null ? tokenApi.extractUserId(jwt) : null;

        if (tokenUserId == null || !tokenUserId.equals(userId)) {
            throw new AccessDeniedException("You are not authorized to delete this user");
        }

        userService.deactivateUser(userId);
        ResponseObject<String> success = ResponseUtil.populateResponseObject(
                "User deactivated successfully.", "SUCCESS", null);
        return ResponseEntity.ok(success);
    }

    // Lets the customer app report the user's current city, resolved server-side the same way
    // VehicleController#updateRoleLocation resolves a vehicle's — reverse-geocode via
    // LocationService, then CityUtils.extractCity's "3rd segment from the end" heuristic — so
    // this ends up in the exact same format as VendorAvailability.fromCity, which is what
    // AvailableRidesNotificationScheduler actually matches deviceCity against. Call this whenever
    // the app has a fresh GPS fix (app open, location-permission grant, etc.) — same JWT
    // ownership check as #deleteUser above.
    @PatchMapping("/user/{userId}/device-city")
    public ResponseEntity<ResponseObject<?>> updateDeviceCity(
            @PathVariable Long userId, @RequestParam double lat, @RequestParam double lng,
            HttpServletRequest httpRequest) {

        String authHeader = httpRequest.getHeader("Authorization");
        String jwt = (authHeader != null && authHeader.startsWith("Bearer ")) ? authHeader.substring(7) : null;
        Long tokenUserId = jwt != null ? tokenApi.extractUserId(jwt) : null;

        if (tokenUserId == null || !tokenUserId.equals(userId)) {
            throw new AccessDeniedException("You are not authorized to update this user's location");
        }

        java.util.Map<String, Object> resp = locationService.getLocation(lat, lng);
        String address = (String) resp.get("address");
        String city = CityUtils.extractCity(address);

        userService.updateDeviceCity(userId, city);

        ResponseObject<String> success = ResponseUtil.populateResponseObject(
                "Device city updated successfully.", "SUCCESS", null);
        return ResponseEntity.ok(success);
    }

    // Authenticated (default security rule — see SecurityConfig). Soft delete: marks the
    // vehicle inactive instead of removing the row, same pattern as #deleteUser above — the
    // JWT's own userId claim (set from vehicle.getId() at vehicle-login/role-login) must match
    // the vehicleId being deactivated, so one vehicle's token can't deactivate another vehicle.
    // Deactivated vehicles keep showing up on the vendor's "All Vehicle" page — the response
    // now carries isActive so the frontend can flag them instead of silently dropping them.
    @DeleteMapping("/vehicle/{vehicleId}")
    public ResponseEntity<ResponseObject<?>> deleteVehicle(
            @PathVariable Long vehicleId, HttpServletRequest httpRequest) {

        String authHeader = httpRequest.getHeader("Authorization");
        String jwt = (authHeader != null && authHeader.startsWith("Bearer ")) ? authHeader.substring(7) : null;
        Long tokenVehicleId = jwt != null ? tokenApi.extractUserId(jwt) : null;

        if (tokenVehicleId == null || !tokenVehicleId.equals(vehicleId)) {
            throw new AccessDeniedException("You are not authorized to delete this vehicle");
        }

        vehicleService.deactivateVehicle(vehicleId);
        ResponseObject<String> success = ResponseUtil.populateResponseObject(
                "Vehicle deactivated successfully.", "SUCCESS", null);
        return ResponseEntity.ok(success);
    }

    // Public (see SecurityConfig — no JWT available here) — for the vendor website's "delete my
    // vehicle" page. Since there's no token to prove ownership, the vehicle's own login
    // username/password stand in as the credential, verified the same way vehicle-login does.
    // Soft delete, same as VehicleController#deleteVehicle: marks the vehicle inactive instead of
    // removing the row, so transfer/ride history stays intact.
    @PostMapping("/vehicle-delete")
    public ResponseEntity<ResponseObject<?>> deleteVehiclePublic(
            @RequestParam String UserName, @RequestParam String password) {

        Vehicle vehicle = vehicleService.loginVehicle(UserName, password, null, null);
        if (vehicle == null) {
            throw new InvalidCredentialsException("Invalid username or password");
        }

        vehicleService.deactivateVehicle(vehicle.getId());
        ResponseObject<String> success = ResponseUtil.populateResponseObject(
                "Vehicle deleted successfully.", "SUCCESS", null);
        return ResponseEntity.ok(success);
    }

}
