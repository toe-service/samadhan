package com.samadhan.service;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.samadhan.dto.PublicVendorProfileDto;
import com.samadhan.dto.StoredImageResponse;
import com.samadhan.dto.WalletTransactionDto;
import com.samadhan.entity.TransferVendor;
import com.samadhan.entity.VendorWallet;
import com.samadhan.exception.ConflictException;
import com.samadhan.exception.NotFoundException;
import com.samadhan.request.VendorProfileContentRequest;

public interface TransferVendorService {

	//TransferVendor registerVendor(TransferVendor transferVendor);

	VendorWallet walletByVendor(Long vendorId);

	List<WalletTransactionDto> getWalletTransactions(Long vendorId);

	TransferVendor registerVendor(String vendorName, String vendorEmail, String vendorContactNumber, String vendorCity,
			String vendorAddress, String vendorLatitude, String vendorLongitude, MultipartFile aadhaarFile,
			MultipartFile panFile, MultipartFile signatureFile, String gst, String services, Boolean isIndividual,
			Boolean termsAccepted, String termsVersion, String termsText, String referralCode) throws ConflictException;

	void deductLeadCost(Long vendorId, Long requestId, String userType);

	PublicVendorProfileDto getPublicVendorProfile(String vendorSlug) throws NotFoundException;

	TransferVendor updateProfileContent(Long vendorId, VendorProfileContentRequest request);

	TransferVendor uploadProfileImage(Long vendorId, String type, MultipartFile file);

	StoredImageResponse getPublicProfileImage(String vendorSlug, String type) throws NotFoundException;

}
