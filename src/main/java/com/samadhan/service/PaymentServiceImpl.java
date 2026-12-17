package com.samadhan.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.samadhan.dto.BookVehicleCostResponse;
import com.samadhan.dto.RideCostSummary;
import com.samadhan.entity.DiscountSettings;
import com.samadhan.entity.Subscription;
import com.samadhan.enums.BikeModelEnum;
import com.samadhan.enums.CarModelEnum;
import com.samadhan.enums.DimensionUnit;
import com.samadhan.enums.ParcelTypeEnum;
import com.samadhan.enums.SubscriptionPrice;
import com.samadhan.enums.VehicleCategoryEnum;
import com.samadhan.enums.VendorPickupVehicleEnum;
import com.samadhan.enums.serviceTypeEnum;
import com.samadhan.repository.PaymentRepository;
import com.samadhan.repository.TransferRequestRepository;
import com.samadhan.response.SubscriptionResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import javax.transaction.Transactional;

@Component
public class PaymentServiceImpl {

    private static final double EARTH_RADIUS_KM = 6371.0;

    @Value("${pay.key}")
    private String key;

    @Value("${pay.secret}")
    private String secret;

    // Separate from `secret` above — Razorpay issues a distinct secret specifically for webhook
    // payload signing, configured in the Razorpay dashboard's Webhooks section (not the API
    // key/secret pair used to call Razorpay's APIs). Used to verify that an incoming
    // /payment/webhook/razorpay POST genuinely came from Razorpay, not an arbitrary caller
    // claiming a payment succeeded.
    @Value("${pay.webhook.secret:}")
    private String webhookSecret;

    @Autowired
    PaymentRepository PaymentRepo;

    @Autowired
    TransferRequestRepository transferRequestRepo;

    // Same DB-backed config TransferRequestServiceImpl uses (discount_settings, via
    // DiscountSettingsService) — read fresh here too since this is a read-only preview (no order
    // exists yet to attach the real discount fields to) while that one is the authoritative
    // calculation applied at actual booking time. Keeping both reads hitting the same row (rather
    // than each caching its own copy) is what keeps preview and booking from ever disagreeing.
    @Autowired
    private DiscountSettingsService discountSettingsService;

    public RazorpayClient getPaymentClient() throws RazorpayException {
        return new RazorpayClient(key,secret);
    }

    // Exposed so PaymentController can HMAC-verify payment callbacks against the same
    // configured secret the client above is built from, instead of a hardcoded one — a live
    // key and a test secret would make every signature check fail.
    public String getSecret() {
        return secret;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }


//    public List<SubscriptionResponse> getAllSubscriptions() {
//        return Arrays.stream(SubscriptionPrice.values())
//                .map(obj -> new SubscriptionResponse(obj.getSubscriptionName(), obj.getPrice(), Collections.emptyList()))
//                .toList();
//    }
    
    public List<SubscriptionResponse> getAllSubscriptions() {
    	// Prices/plans kept in sync with PaymentController.amountForPlan — same 4 plans, same
    	// amounts, whether buying for the first time or renewing.
    	return List.of(
    			new SubscriptionResponse("MONTHLY", 499.0, Collections.singletonList("1 month")),
    			new SubscriptionResponse("THREE_MONTH", 1399.0, Collections.singletonList("3 months")),
    			new SubscriptionResponse("SIX_MONTH", 2599.0, Collections.singletonList("6 months")),
    			new SubscriptionResponse("TWELVE_MONTH", 4799.0, Collections.singletonList("12 months"))
    	);
    }

//	public RideCostSummary getrideCostCalculation(String pickuplatitude, String pickuplongitude,
//			String destinationlatitude, String destinationlongitude, ParcelTypeEnum parcelType, CarModelEnum carModel,
////			BikeModelEnum bikeModel, Double parcelWeight, String cc, Double length, Double width, Double heigth) throws JsonMappingException, JsonProcessingException {
//
//		String url = "https://maps.googleapis.com/maps/api/directions/json?origin=" + pickuplatitude + ","
//				+ pickuplongitude + "&destination=" + destinationlatitude + "," + destinationlongitude
//				+ "&key=AIzaSyBEPIJBBKO6Xg8sqvAByFrWcShWVNSdVyM";
//
//		RestTemplate restTemplate = new RestTemplate();
//		String response = restTemplate.getForObject(url, String.class);
//
//		RideCostSummary rideSummary = new RideCostSummary();
//
//	//	try {
//			ObjectMapper mapper = new ObjectMapper();
//			JsonNode root = mapper.readTree(response);
//
//			int distanceInMeters = root.path("routes").get(0).path("legs").get(0).path("distance").path("value")
//					.asInt();
//
//			double distanceInKm = distanceInMeters / 1000.0;
//			
////			if (distanceInKm < 50) {
////			    throw new RuntimeException(
////			        "Service is available only for distances greater than or equal to 50 KM"
////			    );
////			}
////			double volumeCubicInches = length * width * heigth;
////			
////			if(volumeCubicInches < 3000.0) {
////				throw new RuntimeException(
////				        "Service is available only for package size greater than or equal to 22 × 18 × 12 Inch"
////				    );
////			}
//			
//			double ccFactor = 1.0;
//
//			if (bikeModel != null && cc != null && !cc.isEmpty()) {
//
//				  int bikeCC = Integer.parseInt(cc);
//
//			    if (bikeCC <= 100) {
//			        ccFactor = 1.0;
//			    }else if (bikeCC <= 199) {
//			        ccFactor = 1.1;
//			    }
//			    else if (bikeCC <= 249) {
//			        ccFactor = 1.2;
//			    }
//			    else if (bikeCC <= 349) {
//			        ccFactor = 1.3;
//			    }
//			    else if (bikeCC <= 449) {
//			        ccFactor = 1.4;
//			    }
//			    else if (bikeCC <= 599) {
//			        ccFactor = 1.5;
//			    }else if (bikeCC <= 799) {
//			        ccFactor = 1.6;
//			    }else if (bikeCC <= 999) {
//			        ccFactor = 1.7;
//			    } else {
//			        ccFactor = 1.8;
//			    }
//			}
//			
//		
//
//			if (carModel != null && cc != null && !cc.isEmpty()) {
//
//			    int carCC = Integer.parseInt(cc);
//
//			    if (carCC <= 799) {
//			        ccFactor = 1.6;
//			    }
//			    else if (carCC <= 999) {
//			        ccFactor = 1.7;
//			    }
//			    else if (carCC <= 1199) {
//			        ccFactor = 1.8;
//			    }
//			    else if (carCC <= 1399) {
//			        ccFactor = 1.9;
//			    }
//			    else if (carCC <= 1599) {
//			        ccFactor = 2.0;
//			    }
//			    else if (carCC <= 1799) {
//			        ccFactor = 2.1;
//			    }
//			    else if (carCC <= 2199) {
//			        ccFactor = 2.2;
//			    }
//			    else if (carCC <= 2999) {
//			        ccFactor = 2.3;
//			    }
//			    else {
//			        ccFactor = 2.4;
//			    }
//			    
//			}
//			
//
//			// ✅ Step 1: Get weight
//			Double effectiveWeight = 0.0;
//
//			if (parcelType != null && parcelType.getType().equalsIgnoreCase("Package")) {
//				effectiveWeight = parcelWeight;
//			} else if (carModel != null) {
//				effectiveWeight = carModel.getAverageWeightKg();
//			} else if (bikeModel != null) {
//				effectiveWeight = bikeModel.getAverageWeightKg();
//			}
//			Double weightFactor = 1.0;
//			double sizeFactor = 1.0;
//			if (parcelType != null && parcelType.getType().equalsIgnoreCase("Package")) {
//				double volumeCubicInches = length * width * heigth;
//				
//				if(volumeCubicInches < 3000.0) {
//					throw new RuntimeException(
//					        "Service is available only for package size greater than or equal to 22 × 18 × 12 Inch"
//					    );
//				}
//				
//
//				if (volumeCubicInches <= 3000) {
//				    sizeFactor = 1.0;
//				} else if (volumeCubicInches <= 6000) {
//				    sizeFactor = 1.2;
//				} else if (volumeCubicInches <= 12000) {
//				    sizeFactor = 1.40;
//				} else if (volumeCubicInches <= 20000) {
//				    sizeFactor = 1.50;
//				} else {
//				    sizeFactor = 1.75;
//				}
//				
//				
//			// ✅ Step 2: Weight factor
//			
//			if (effectiveWeight <= 5) {
//				weightFactor = 1.0;
//			} else if (effectiveWeight <= 20) {
//				weightFactor = 1.1;
//			} else if (effectiveWeight <= 50) {
//				weightFactor = 1.2;
//			} else if (effectiveWeight <= 100) {
//				weightFactor = 1.3;
//			} else if (effectiveWeight <= 200) {
//				weightFactor = 1.4;
//			} else if (effectiveWeight <= 300) {
//				weightFactor = 1.5;
//			} else if (effectiveWeight <= 400) {
//				weightFactor = 1.6;
//			}
//			else if (effectiveWeight <= 500) {
//				weightFactor = 1.7;
//			}else if (effectiveWeight <= 600) {
//				weightFactor = 1.7;
//			}else if (effectiveWeight <= 800) {
//				weightFactor = 1.8;
//			}else if (effectiveWeight <= 1000) {
//				weightFactor = 1.9;
//			} else {
//
//			    // After 1000kg:
//			    // every extra 200kg adds +0.1
//
//			    double extraWeight = effectiveWeight - 1000.0;
//
//			    int slabs = (int) Math.ceil(extraWeight / 200.0);
//
//			    weightFactor = 2.1 + (slabs * 0.1);
//
//			    // Optional max limit till 3000kg
//			    if (effectiveWeight > 3000) {
//			        weightFactor = 3.1;
//			    }
//
//			    // Round to 1 decimal
//			    weightFactor = Math.round(weightFactor * 10.0) / 10.0;
//			}
//			}
//			// ✅ Step 3: Distance pricing
////			double perKmRate = (distanceInKm <= 75) ? 10 : 7;
//			double perKmRate;
//
//			if (distanceInKm <= 50) {
//			    perKmRate = 10;
//			}if (distanceInKm <= 120) {
//			    perKmRate = 7;
//			}if (distanceInKm <= 200) {
//			    perKmRate = 6;
//			}
//			else if (distanceInKm <= 300) {
//			    perKmRate = 5;
//			} else if (distanceInKm <= 700) {
//			    perKmRate = 4;
//			} else if (distanceInKm <= 1000) {
//			    perKmRate = 3;
//			} else {
//			    perKmRate = 2.5;
//			}
//
//			// ✅ Step 4: Final ride cost
//			double rideCalculation = distanceInKm * perKmRate * weightFactor * ccFactor * sizeFactor;
//			double loadingUnloading =0.0;
//			double packaging =0.0;
//			
//			if(distanceInKm >=100 && effectiveWeight>100) {
//
//			 loadingUnloading = 500.0 * ccFactor;
//			 packaging = 500.0 * ccFactor;
//			
//			}
//
//			double gst = rideCalculation * 0.18;
//
//			double totalCost = rideCalculation + gst + loadingUnloading + packaging;
//
//			rideSummary.setRideCost(rideCalculation);
//			rideSummary.setGst(gst);
//			rideSummary.setLoadingUnloading(loadingUnloading);
//			rideSummary.setPackaging(packaging);
//			rideSummary.setTotalCost(totalCost);
//
////		} catch (Exception e) {
////			e.printStackTrace();
////		}
//
//		return rideSummary;
//	}
    
    
    
	// Flat surcharge added when isMovable is false (Car/Bike only) — a vehicle that can't be
	// driven on/off under its own power needs a winch/crane/ramp to load, which is a real extra
	// cost. Kept as its own named constant rather than folded into the CC-tier tables below so
	// it stays visible and easy to tune independent of vehicle size.
	private static final double BIKE_NON_RUNNING_SURCHARGE = 800;
	private static final double CAR_NON_RUNNING_SURCHARGE = 2500;

	public RideCostSummary getrideCostCalculation(String pickuplatitude, String pickuplongitude,
			String destinationlatitude, String destinationlongitude, ParcelTypeEnum parcelType, CarModelEnum carModel,
			BikeModelEnum bikeModel, Double parcelWeight, String cc, Double length, Double width, Double heigth, DimensionUnit dimensionUnit,
			Boolean isMovable, Long userId)
					throws JsonMappingException, JsonProcessingException {

		String url = "https://maps.googleapis.com/maps/api/directions/json?origin=" + pickuplatitude + ","
				+ pickuplongitude + "&destination=" + destinationlatitude + "," + destinationlongitude
				+ "&key=AIzaSyBEPIJBBKO6Xg8sqvAByFrWcShWVNSdVyM";

		RestTemplate restTemplate = new RestTemplate();
		String response = restTemplate.getForObject(url, String.class);

		RideCostSummary rideSummary = new RideCostSummary();

	//	try {
			ObjectMapper mapper = new ObjectMapper();
			JsonNode root = mapper.readTree(response);

			int distanceInMeters = root.path("routes").get(0).path("legs").get(0).path("distance").path("value")
					.asInt();

			double distanceInKm = distanceInMeters / 1000.0;

			rideSummary.setDistanceInKm(distanceInKm);

//			if (distanceInKm < 50) {
//			    throw new RuntimeException(
//			        "Service is available only for distances greater than or equal to 50 KM"
//			    );
//			}
//			double volumeCubicInches = length * width * heigth;
//			
//			if(volumeCubicInches < 3000.0) {
//				throw new RuntimeException(
//				        "Service is available only for package size greater than or equal to 22 × 18 × 12 Inch"
//				    );
//			}
			
			//---------------------------------------------------------
		    // PER KM RATE
		    //---------------------------------------------------------

		    double perKmRate = 0;

		    if (parcelType == ParcelTypeEnum.Bike) {

		    if (distanceInKm <= 50) {

		        perKmRate = 10;

		    } else if (distanceInKm <= 200) {

		        perKmRate = 8;

		    } else if (distanceInKm <= 350) {

		        perKmRate = 6;

		    }
		    else if (distanceInKm <= 600) {

		        perKmRate = 4;

		    } else if (distanceInKm <= 1000) {

		        perKmRate = 4.5;

		    } else if (distanceInKm <= 5000) {

		        perKmRate = 3.5;

		    }
		    else {

		        perKmRate = 3;

		    }

		    } else if (parcelType == ParcelTypeEnum.Car) {

		    if (distanceInKm <= 50) {

		        perKmRate = 10;

		    } else if (distanceInKm <= 200) {

		        perKmRate = 8;

		    } else if (distanceInKm <= 350) {

		        perKmRate = 6;

		    }
		    else if (distanceInKm <= 600) {

		        perKmRate = 5;

		    } else if (distanceInKm <= 1000) {

		        perKmRate = 4.5;

		    } else if (distanceInKm <= 5000) {

		        perKmRate = 3.5;

		    }
		    else {

		        perKmRate = 3;

		    }

		    }

		    //---------------------------------------------------------
		    // COMMON VARIABLES
		    //---------------------------------------------------------

		    // Flat 10% pricing increase across every distance tier (Bike/Car parcel).
		    double distanceCharge = distanceInKm * perKmRate * 1.10;

		    double fixedCharge = 0;

		    double packaging = 0;

		    double loadingUnloading = 0;
		    
		    double weightCharge=0;

		    //---------------------------------------------------------
		    // PACKAGE PRICING
		    //---------------------------------------------------------
		    
		    
		  //---------------------------------------------------------
		 // PACKAGE PRICING
		 //---------------------------------------------------------

		 if (parcelType == ParcelTypeEnum.Package) {

//		     double volume = length * width * heigth;

		     //-------------------------------------------------
		     // Volumetric Weight (needed up front to pick a vehicle
		     // for short-distance pricing below)
		     //-------------------------------------------------

		     double lengthInch = length;
		     double widthInch = width;
		     double heightInch = heigth;

		     if (dimensionUnit == DimensionUnit.CM) {
		         lengthInch /= 2.54;
		         widthInch /= 2.54;
		         heightInch /= 2.54;
		     } else if (dimensionUnit == DimensionUnit.FT) {
		         lengthInch *= 12;
		         widthInch *= 12;
		         heightInch *= 12;
		     }

		     double volume = lengthInch * widthInch * heightInch;

		     double volumetricWeight = volume / 250.0;

		     double chargeableWeight =
		             Math.max(parcelWeight, volumetricWeight);

		     //-------------------------------------------------
		     // Distance Rate (Bulk Transportation)
		     //-------------------------------------------------

		     if (distanceInKm <= 100) {

		         // Mirror /bookVehicleCost: pick the smallest vehicle that can
		         // carry the chargeable weight and price it the same way
		         // calculateVehicleFare does, with no extra fixed/weight/
		         // packaging/loading charges stacked on top.
		         VendorPickupVehicleEnum vehicle = selectVehicleForWeight(chargeableWeight);
		         distanceCharge = calculateDistanceCost(distanceInKm, getRateConfig(vehicle));
		         rideSummary.setVendorVehicleType(vehicle.getDisplayName());

		         fixedCharge = 0;
		         weightCharge = 0;
		         packaging = 0;
		         loadingUnloading = 0;

//		     } else {
//
//		         if (distanceInKm <= 200) {
//		             perKmRate = 1.6;
//		             distanceCharge = distanceInKm * perKmRate;
//		         } else if (distanceInKm <= 500) {
//		             perKmRate = 1.1;
//		             distanceCharge = distanceInKm * perKmRate;
//		         } else if (distanceInKm <= 1000) {
//		             perKmRate = 0.75;
//		             distanceCharge = distanceInKm * perKmRate;
//		         } else {
//		             perKmRate = 0.55;
//		             distanceCharge = distanceInKm * perKmRate;
//		         }
//
//		         //-------------------------------------------------
//		         // Base Handling Charge
//		         //-------------------------------------------------
//
//		         fixedCharge = 150;
//
//		         //-------------------------------------------------
//		         // Weight Charge
//		         //-------------------------------------------------
//
//		         weightCharge = chargeableWeight * 15;
//
//		         //-------------------------------------------------
//		         // Packaging Charge
//		         //-------------------------------------------------
//
//		         packaging = 0;
//
//		         if (!(parcelWeight <= 5 && volume <= 1500)) {
//
//		             if (volume <= 4000) {
//		                 packaging = 60;
//		             }
//		             else if (volume <= 8000) {
//		                 packaging = 120;
//		             }
//		             else if (volume <= 15000) {
//		                 packaging = 220;
//		             }
//		             else if (volume <= 25000) {
//		                 packaging = 350;
//		             }
//		             else {
//		                 packaging = 500;
//		             }
//		         }
//
//		         //-------------------------------------------------
//		         // Loading / Unloading
//		         //-------------------------------------------------
//
//		         loadingUnloading = 0;
//
//		         if (chargeableWeight > 20) {
//
//		             loadingUnloading = chargeableWeight * 8;
//
//		             if (loadingUnloading > 500) {
//		                 loadingUnloading = 500;
//		             }
//		         }
//		     }
		         
		     } else {

		        	 //-------------------------------------------------
		        	 // Long-Distance Freight Rate (Distance > 50 KM)
		        	 //-------------------------------------------------
		        	 // Per-km rate tapers off as distance grows, same way
		        	 // logistics companies price long-haul freight cheaper
		        	 // per km on longer routes (economies of scale).

		        	 double perKmRatePackage;

		        	 if (distanceInKm <= 100) {
		        	     perKmRatePackage = 1.3;
		        	 } else if (distanceInKm <= 200) {
		        	     perKmRatePackage = 1;
		        	 } else if (distanceInKm <= 350) {
		        	     perKmRatePackage = 0.85;
		        	 } else if (distanceInKm <= 600) {
		        	     perKmRatePackage = 0.70;
		        	 } else if (distanceInKm <= 1000) {
		        	     perKmRatePackage = 0.65;
		        	 } else if (distanceInKm <= 2000) {
		        	     perKmRatePackage = 0.45;
		        	 } else {
		        	     perKmRatePackage = 0.40;
		        	 }

		        	 // Scale by chargeable weight (max of actual vs. volumetric
		        	 // weight, already computed above) so bulkier/heavier
		        	 // packages cost more to truck over distance, same as
		        	 // the <=50 KM branch pricing by vehicle capacity.

		        	 double weightMultiplier;

		        	 if (chargeableWeight <= 5) {
		        	     weightMultiplier = 1.0;
		        	 } else if (chargeableWeight <= 20) {
		        	     weightMultiplier = 1.3;
		        	 } else if (chargeableWeight <= 50) {
		        	     weightMultiplier = 1.6;
		        	 } else if (chargeableWeight <= 100) {
		        	     weightMultiplier = 2.0;
		        	 } else if (chargeableWeight <= 250) {
		        	     weightMultiplier = 2.1;
		        	 } else if (chargeableWeight <= 500) {
		        	     weightMultiplier = 3.0;
		        	 } else {
		        	     weightMultiplier = 3.5 + Math.ceil((chargeableWeight - 500) / 100.0) * 0.2;
		        	 }

		        	 // Flat 10% pricing increase across every distance tier (Package >100km).
		        	 distanceCharge = distanceInKm * perKmRatePackage * weightMultiplier * 1.10;

				        //-------------------------------------------------
				        // Small Package
				        //-------------------------------------------------

				        // Tier is picked by chargeableWeight (max of actual vs.
				        // volumetric weight, computed above), not raw weight/
				        // volume separately — a bulky-but-light box (e.g. 1 kg
				        // cotton in a 10x10x10 in carton -> 4 kg volumetric)
				        // must land in the same tier as an equally bulky box
				        // that actually weighs 4 kg, while a small dense box
				        // (e.g. 10 kg iron in 2x5x3 cm) stays priced by its
				        // real weight since its volumetric weight is negligible.

				        if (chargeableWeight <= 5) {

				            fixedCharge = 50;

				            packaging = 30;

				            loadingUnloading = 0;

				        }

				        else if (chargeableWeight <= 20) {
				        	 fixedCharge = 65;
				            packaging = 45;
				        }

				        //-------------------------------------------------
				        // Medium Package
				        //-------------------------------------------------

				        else if (chargeableWeight <= 32) {

				            fixedCharge = 100;

				            packaging = 65;

				            loadingUnloading = 30;

				        }

				        else if (chargeableWeight <= 48) {
				        	  fixedCharge = 130;

					          packaging = 80;

					          loadingUnloading = 30;
				        }

				        //-------------------------------------------------
				        // Large Package
				        //-------------------------------------------------

				        else if (chargeableWeight <= 60) {

				            fixedCharge = 160;

				            packaging = 100;

				            loadingUnloading = 65;

				        }

				        //-------------------------------------------------
				        // Heavy Package
				        //-------------------------------------------------

				        else if (chargeableWeight <= 100) {

				            fixedCharge = 320;

				            packaging = 165;

				            loadingUnloading = 100;

				        }

				        //-------------------------------------------------
				        // Commercial Package
				        //-------------------------------------------------

				        else if (chargeableWeight <= 250) {

				            fixedCharge = 390;

				            packaging = 200;

				            loadingUnloading = 130;

				        }

				        //-------------------------------------------------
				        // Industrial Package
				        //-------------------------------------------------

				        else if (chargeableWeight <= 500) {

				            fixedCharge = 950;

				            packaging = 450;

				            loadingUnloading = 260;

				        }

				        //-------------------------------------------------
				        // Above 500 KG
				        //-------------------------------------------------

				        else {

				            fixedCharge = 1300;

				            packaging = 580;

				            loadingUnloading = 330;

				            double extraWeight = chargeableWeight - 500;

				            int slabs = (int) Math.ceil(extraWeight / 100);

				            fixedCharge += slabs * 130;

				        }
		        	 
		        	 
		        	 
		        	 
		         
		        	 
		         }
		 }
		    
		    

//		    if (parcelType == ParcelTypeEnum.Package) {
//
//		        double volume = length * width * heigth;
//
////		        if (volume < 3000) {
////
////		            throw new RuntimeException(
////		                    "Minimum package size should be 22 × 18 × 12 Inch");
////
////		        }
//
//		        //-------------------------------------------------
//		        // Small Package
//		        //-------------------------------------------------
//
//		        if (parcelWeight <= 5 && volume <= 1000) {
//
//		            fixedCharge = 80;
//
//		            packaging = 0;
//
//		            loadingUnloading = 0;
//
//		        }
//		        
//		        else if (parcelWeight <= 5 && volume <= 5000) {
//		        	 fixedCharge = 100;
//		            packaging = 50;
//		        }
//
//		        //-------------------------------------------------
//		        // Medium Package
//		        //-------------------------------------------------
//
//		        else if (parcelWeight <= 20 && volume <= 8000) {
//
//		            fixedCharge = 150;
//
//		            packaging = 100;
//
//		            loadingUnloading = 50;
//
//		        }
//		        
//		        else if (parcelWeight <= 20 && volume <= 12000) {
//		        	  fixedCharge = 200;
//
//			          packaging = 120;
//
//			          loadingUnloading = 50;
//		        }
//
//		        //-------------------------------------------------
//		        // Large Package
//		        //-------------------------------------------------
//
//		        else if (parcelWeight <= 50 && volume <= 15000) {
//
//		            fixedCharge = 250;
//
//		            packaging = 150;
//
//		            loadingUnloading = 100;
//
//		        }
//
//		        //-------------------------------------------------
//		        // Heavy Package
//		        //-------------------------------------------------
//
//		        else if (parcelWeight <= 100) {
//
//		            fixedCharge = 500;
//
//		            packaging = 250;
//
//		            loadingUnloading = 150;
//
//		        }
//
//		        //-------------------------------------------------
//		        // Commercial Package
//		        //-------------------------------------------------
//
//		        else if (parcelWeight <= 250) {
//
//		            fixedCharge = 900;
//
//		            packaging = 400;
//
//		            loadingUnloading = 250;
//
//		        }
//
//		        //-------------------------------------------------
//		        // Industrial Package
//		        //-------------------------------------------------
//
//		        else if (parcelWeight <= 500) {
//
//		            fixedCharge = 1500;
//
//		            packaging = 700;
//
//		            loadingUnloading = 400;
//
//		        }
//
//		        //-------------------------------------------------
//		        // Above 500 KG
//		        //-------------------------------------------------
//
//		        else {
//
//		            fixedCharge = 2000;
//
//		            packaging = 900;
//
//		            loadingUnloading = 500;
//
//		            double extraWeight = parcelWeight - 500;
//
//		            int slabs = (int) Math.ceil(extraWeight / 100);
//
//		            fixedCharge += slabs * 200;
//
//		        }
//		    }
			
			
		    //---------------------------------------------------------
		    // BIKE PRICING
		    //---------------------------------------------------------

		    else if (parcelType == ParcelTypeEnum.Bike) {

		    	if (cc != null && !cc.isEmpty()) {
		    	
		        int bikeCC = Integer.parseInt(cc);

		        // Fixed transportation charge based on CC

		        if (bikeCC <= 100) {

		            fixedCharge = 400;
		            packaging = 400;
		            loadingUnloading = 300;

		        }
		        else if (bikeCC <= 125) {

		            fixedCharge = 400;
		            packaging = 450;
		            loadingUnloading = 300;

		        }
		        else if (bikeCC <= 150) {

		            fixedCharge = 500;
		            packaging = 500;
		            loadingUnloading = 300;

		        }
		        else if (bikeCC <= 200) {

		            fixedCharge = 800;
		            packaging = 600;
		            loadingUnloading = 400;

		        }
		        else if (bikeCC <= 350) {

		            // Royal Enfield / KTM

		            fixedCharge = 1000;
		            packaging = 750;
		            loadingUnloading = 500;

		        }
		        else if (bikeCC <= 500) {

		            fixedCharge = 1500;
		            packaging = 1000;
		            loadingUnloading = 600;

		        }
		        else if (bikeCC <= 800) {

		            fixedCharge = 1800;
		            packaging = 1200;
		            loadingUnloading = 600;

		        }
		        else if (bikeCC <= 1200) {

		            fixedCharge = 2000;
		            packaging = 1200;
		            loadingUnloading = 700;

		        }  else if (bikeCC <= 2000) {

		            fixedCharge = 2500;
		            packaging = 1200;
		            loadingUnloading = 900;

		        }
		        else {

		            // Hayabusa / BMW / ZX10R etc.

		            fixedCharge = 3000;
		            packaging = 1200;
		            loadingUnloading = 1000;

		        }

		        // Extra long-distance handling

//		        if (distanceInKm > 700) {
//
//		            fixedCharge += 00;
//
//		        }

//		        if (distanceInKm > 1200) {
//
//		            fixedCharge += 1000;
//
//		        }
		        
		      }else {
		    	  fixedCharge = 600;
		    	  packaging = 450;
		    	  loadingUnloading = 300;
		      }

		    }

		    //---------------------------------------------------------
		    // CAR PRICING
		    //---------------------------------------------------------

		    else if (parcelType == ParcelTypeEnum.Car) {
		    	
		    	if (cc != null && !cc.isEmpty()) {
		    	

		        int carCC = Integer.parseInt(cc);

		        if (carCC <= 1000) {

		            // Alto / Kwid

		            fixedCharge = 2500;
		            packaging = 0;
		            loadingUnloading = 900;

		        }
		        else if (carCC <= 1500) {

		            // Punch / Tiago / Baleno

		            fixedCharge = 3500;
		            packaging = 0;
		            loadingUnloading = 1000;

		        }
		        else if (carCC <= 2000) {

		            // Nexon / Brezza / Creta / City

		            fixedCharge = 5000;
		            packaging = 0;
		            loadingUnloading = 1200;

		        }
		        else if (carCC <= 3000) {

		            fixedCharge = 8000;
		            packaging = 0;
		            loadingUnloading = 1400;

		        }
		        else if (carCC <= 4000) {

		            // Harrier / XUV700

		            fixedCharge = 12000;
		            packaging = 0;
		            loadingUnloading = 2000;

		        }
		        else if (carCC <= 5000) {

		            // Fortuner

		            fixedCharge = 15000;
		            packaging = 0;
		            loadingUnloading = 2000;

		        }
		        else {

		            // BMW / Mercedes / Audi / Land Rover

		            fixedCharge = 18000;
		            packaging = 0;
		            loadingUnloading = 2500;

		        }

		        // Long-distance handling

		        if (distanceInKm > 700) {

		            fixedCharge += 1500;

		        }

		        if (distanceInKm > 1200) {

		            fixedCharge += 2500;

		        }
		        
		      }else {
		    	  
		    	   fixedCharge = 6000;
		    	   packaging = 0;
		    	   loadingUnloading = 900;
		    	  
		      }

		    }
		 
		  double rideCalculation=0.0;
		  double nonRunningCharge = 0.0;
		 if(parcelType == ParcelTypeEnum.Car || parcelType == ParcelTypeEnum.Bike) {
		    //---------------------------------------------------------
		    // FINAL PRICE CALCULATION
		    //---------------------------------------------------------

		     rideCalculation = fixedCharge + distanceCharge;

		    //---------------------------------------------------------
		    // NON-RUNNING SURCHARGE (vehicle can't be driven on/off unassisted)
		    //---------------------------------------------------------

		    if (Boolean.FALSE.equals(isMovable)) {
		        nonRunningCharge = (parcelType == ParcelTypeEnum.Car)
		                ? CAR_NON_RUNNING_SURCHARGE
		                : BIKE_NON_RUNNING_SURCHARGE;
		        rideCalculation += nonRunningCharge;
		    }

		    //---------------------------------------------------------
		    // LONG DISTANCE SURCHARGE
		    //---------------------------------------------------------

		    if (distanceInKm > 500 && distanceInKm <= 800) {

		        rideCalculation += 500;

		    } else if (distanceInKm > 800 && distanceInKm <= 1200) {

		        rideCalculation += 1000;

		    } else if (distanceInKm > 1200) {

		        rideCalculation += 1500;

		    }
		    
		 }else if(parcelType == ParcelTypeEnum.Package) {
			 
			  rideCalculation =
			             fixedCharge
			             + distanceCharge
			             + weightCharge;
		 }

		    //---------------------------------------------------------
		    // GST
		    //---------------------------------------------------------

		    double gst = rideCalculation * 0.18;

		    //---------------------------------------------------------
		    // TOTAL
		    //---------------------------------------------------------

		    double totalCost =
		            rideCalculation
		            + gst
		            + packaging
		            + loadingUnloading;

		    //---------------------------------------------------------
		    // ROUND VALUES
		    //---------------------------------------------------------

		    rideCalculation = Math.round(rideCalculation);
		    gst = Math.round(gst);
		    packaging = Math.round(packaging);
		    loadingUnloading = Math.round(loadingUnloading);
		    totalCost = Math.round(totalCost);
		    nonRunningCharge = Math.round(nonRunningCharge);

		    //---------------------------------------------------------
		    // RESPONSE
		    //---------------------------------------------------------

		  
		    rideSummary.setRideCost(rideCalculation);

		 
		    rideSummary.setPackaging(packaging);

		    rideSummary.setLoadingUnloading(loadingUnloading);

		    rideSummary.setGst(gst);

		    rideSummary.setTotalCost(totalCost);

		    rideSummary.setNonRunningCharge(nonRunningCharge);

		    // First-order discount preview — purely informational (no order exists yet). totalCost
		    // is deliberately left as the ORIGINAL, undiscounted figure: this is still what the
		    // client sends back as rideCost if they go on to book, and the real discount is applied
		    // exactly once, authoritatively, by TransferRequestServiceImpl#requestRideTransfer at
		    // that point — applying it here too would double-discount. finalEstimatedCost is the
		    // preview-only "what you'd actually pay" figure for display.
		    DiscountSettings discountSettings = discountSettingsService.getSettings();
		    if (discountSettings.isEnabled() && userId != null && transferRequestRepo.countActiveRequestsByUserId(userId) == 0) {
		    	double discount = Math.round(Math.min(totalCost * discountSettings.getDiscountRate(),
		    			discountSettings.getDiscountCapRupees()) * 100.0) / 100.0;
		    	rideSummary.setFirstOrderDiscountApplied(true);
		    	rideSummary.setFirstOrderDiscountAmount(discount);
		    	rideSummary.setFirstOrderDiscountRatePercent(discountSettings.getDiscountRate() * 100.0);
		    	rideSummary.setFinalEstimatedCost(Math.round((totalCost - discount) * 100.0) / 100.0);
		    }

		    return rideSummary;

		
		
	}   

    public static double calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        // Convert degrees to radians
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        lat1 = Math.toRadians(lat1);
        lat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(lat1) * Math.cos(lat2) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c; // Distance in kilometers
    }


	public Subscription getSubscriptionsByVendor(Long vendorId) {
		Subscription payment=PaymentRepo.findByVendorId(vendorId);
		return payment;
	}


	@Transactional
	public void renewSubscription(Long vendorId) {

		Subscription payment =
	    		PaymentRepo.findByVendorId(vendorId);

	    if (payment == null) {
	        throw new RuntimeException(
	                "Subscription not found");
	    }
	    LocalDate localdate=LocalDate.now();
	    payment.setStartDate(localdate);

	    Calendar cal = Calendar.getInstance();
	    cal.add(Calendar.MONTH, 1);

	    payment.setEndDate(localdate);

	    PaymentRepo.save(payment);
	}


//	public List<BookVehicleCostResponse> getVehicleCostList(Double pickupLat, Double pickupLng, Double destinationLat,
//			Double destinationLng, Boolean helperRequired, Integer helperCount, VehicleCategoryEnum vehicleCategory, Integer fromFloor, Boolean liftAvailable) throws JsonMappingException, JsonProcessingException {
//
//		List<BookVehicleCostResponse> list = new ArrayList<>();
//		
//		String url = "https://maps.googleapis.com/maps/api/directions/json?origin=" + pickupLat + ","
//				+ pickupLng + "&destination=" + destinationLat + "," + destinationLng
//				+ "&key=AIzaSyBEPIJBBKO6Xg8sqvAByFrWcShWVNSdVyM";
//
//		RestTemplate restTemplate = new RestTemplate();
//		String response = restTemplate.getForObject(url, String.class);
//
//		RideCostSummary rideSummary = new RideCostSummary();
//
//	//	try {
//			ObjectMapper mapper = new ObjectMapper();
//			JsonNode root = mapper.readTree(response);
//
//			int distanceInMeters = root.path("routes").get(0).path("legs").get(0).path("distance").path("value")
//					.asInt();
//
//			double distanceInKm = distanceInMeters / 1000.0;
//
//			  for (VendorPickupVehicleEnum vehicle : VendorPickupVehicleEnum.values()) {
//
//			        BookVehicleCostResponse cost = calculateVehicleFare(
//			                distanceInKm,
//			                vehicle,
//			                helperRequired,
//			                helperCount);
//
//			        list.add(cost);
//			    }
//
//		return list;
//	}

	
	public List<BookVehicleCostResponse> getVehicleCostList(
	        Double pickupLat, Double pickupLng, Double destinationLat, Double destinationLng,
	        Boolean helperRequired, Integer helperCount, VehicleCategoryEnum vehicleCategory,
	        serviceTypeEnum serviceType, String homeType, String packingType,
	        Integer fromFloor, Boolean liftAvailable, Long userId) throws JsonMappingException, JsonProcessingException {

	    List<BookVehicleCostResponse> list = new ArrayList<>();

	    String url = "https://maps.googleapis.com/maps/api/directions/json?origin=" + pickupLat + ","
	            + pickupLng + "&destination=" + destinationLat + "," + destinationLng
	            + "&key=AIzaSyBEPIJBBKO6Xg8sqvAByFrWcShWVNSdVyM";

	    RestTemplate restTemplate = new RestTemplate();
	    String response = restTemplate.getForObject(url, String.class);

	    ObjectMapper mapper = new ObjectMapper();
	    JsonNode root = mapper.readTree(response);
	    int distanceInMeters = root.path("routes").get(0).path("legs").get(0).path("distance").path("value").asInt();
	    double distanceInKm = distanceInMeters / 1000.0;

	    DiscountSettings discountSettings = discountSettingsService.getSettings();
	    boolean isFirstOrder = discountSettings.isEnabled() && userId != null
	            && transferRequestRepo.countActiveRequestsByUserId(userId) == 0;

	    for (VendorPickupVehicleEnum vehicle : VendorPickupVehicleEnum.values()) {
	        BookVehicleCostResponse cost = calculateVehicleFare(
	                distanceInKm,
	                vehicle,
	                helperRequired,
	                helperCount,
	                serviceType,     // NEW
	                homeType,        // NEW
	                packingType,     // NEW
	                fromFloor,       // NEW
	                liftAvailable);  // NEW

	        // Preview-only — same reasoning as getrideCostCalculation: totalCost stays the real/
	        // original figure (still sent back as rideCost at booking time), discount fields are
	        // purely informational for display.
	        if (isFirstOrder && cost.getTotalCost() != null) {
	        	double discount = Math.round(Math.min(cost.getTotalCost() * discountSettings.getDiscountRate(),
	        			discountSettings.getDiscountCapRupees()) * 100.0) / 100.0;
	        	cost.setFirstOrderDiscountApplied(true);
	        	cost.setFirstOrderDiscountAmount(discount);
	        	cost.setFirstOrderDiscountRatePercent(discountSettings.getDiscountRate() * 100.0);
	        	cost.setFinalEstimatedCost(Math.round((cost.getTotalCost() - discount) * 100.0) / 100.0);
	        }

	        list.add(cost);
	    }

	    return list;
	}

//	private BookVehicleCostResponse calculateVehicleFare(
//	        double distance,
//	        VendorPickupVehicleEnum vehicle,
//	        Boolean helperRequired,
//	        Integer helperCount) {
//
//	    BookVehicleCostResponse response = new BookVehicleCostResponse();
//
//	    double perKm = getPerKm(vehicle);
//
//	    double rideCost = distance * perKm;
//
//	    double helperCharge = Boolean.TRUE.equals(helperRequired)
//	            ? (helperCount == null ? 1 : helperCount) * 300
//	            : 0;
//
//	    double loading = 0;
//	    double packaging = 0;
//
//	    double subtotal = rideCost + helperCharge + loading + packaging;
//	    double gst = subtotal * 0.18;
//
//	    response.setVehicle(vehicle.getDisplayName());
//	   response.setRideCost(rideCost);
//	    response.setHelperCharge(helperCharge);
//	    response.setLoadingUnloading(loading);
//	    response.setPackaging(packaging);
//	    response.setGst(gst);
//	    response.setTotalCost(subtotal + gst);
//
//	    return response;
//	}


//	private double getPerKm(VendorPickupVehicleEnum vehicle) {
//
//	    switch (vehicle) {
//
//	        // ---------- Small Vehicle ----------
//	        case SCOOTER:
//	            return 13;
//
//	        case TWO_WHEELER:
//	            return 12;
//
//	        case E_LOADER:
//	            return 18;
//
//	        case THREE_WHEELER:
//	            return 22;
//
//	        case EECO:
//	            return 28;
//
//	        case TATA_ACE:
//	            return 30;
//
//	        // ---------- Open Body Truck ----------
//	        case PICKUP_8FT:
//	            return 35;
//
//	        case TRUCK_10FT:
//	            return 42;
//
//	        case TRUCK_14FT_OPEN:
//	            return 50;
//
//	        case TRUCK_15FT_OPEN:
//	            return 55;
//
//	        case TRUCK_17FT_OPEN:
//	            return 60;
//
//	        case TRUCK_19FT_OPEN:
//	            return 72;
//
//	        case TRUCK_20FT_OPEN:
//	            return 75;
//
//	        case TRUCK_22FT_OPEN:
//	            return 80;
//
//	        case TRUCK_22FT_10TYRE:
//	            return 90;
//
//	        case TRUCK_24FT_12TYRE:
//	            return 100;
//
//	        case TRUCK_28FT_14TYRE:
//	            return 115;
//
//	        case TRUCK_30FT_14TYRE:
//	            return 125;
//
//	        case HALF_BODY_TRUCK_32FT:
//	            return 130;
//
//	        // ---------- Closed Container Truck ----------
//	        case TRUCK_14FT:
//	        case TRUCK_14FT_CLOSED:
//	            return 52;
//
//	        case TRUCK_17FT:
//	        case TRUCK_17FT_CLOSED:
//	            return 62;
//
//	        case TRUCK_19FT:
//	            return 72;
//
//	        case CONTAINER_7FT:
//	            return 28;
//
//	        case CONTAINER_8FT:
//	            return 30;
//
//	        case CONTAINER_10FT:
//	            return 40;
//
//	        case CONTAINER_20FT:
//	            return 85;
//
//	        case CONTAINER_22FT:
//	            return 90;
//
//	        case CONTAINER_32FT_9TON:
//	            return 120;
//
//	        case CONTAINER_32FT_18TON:
//	            return 150;
//
//	        // ---------- Trailer ----------
//	        case FLATBED_TRAILER_20FT:
//	            return 110;
//
//	        case FLATBED_TRAILER_22FT:
//	            return 115;
//
//	        case FLATBED_TRAILER_24FT:
//	            return 120;
//
//	        case FLATBED_TRAILER_28FT_9TON:
//	            return 130;
//
//	        case FLATBED_TRAILER_28FT_14TON:
//	            return 140;
//
//	        case FLATBED_TRAILER_32FT_9TON:
//	            return 145;
//
//	        case FLATBED_TRAILER_32FT_14TON:
//	            return 155;
//
//	        case FLATBED_TRAILER_40FT_30TON:
//	            return 180;
//
//	        case FLATBED_TRAILER_40FT_32TON:
//	            return 190;
//
//	        case FLATBED_TRAILER_40FT_35TON:
//	            return 200;
//
//	        case FLATBED_TRAILER_40FT_42TON:
//	            return 220;
//
//	        case LOWBED_TRAILER_40FT_30TON:
//	            return 185;
//
//	        case LOWBED_TRAILER_40FT_32TON:
//	            return 195;
//
//	        case LOWBED_TRAILER_40FT_35TON:
//	            return 205;
//
//	        case LOWBED_TRAILER_40FT_42TON:
//	            return 225;
//
//	        case SEMIBED_TRAILER_40FT_30TON:
//	            return 185;
//
//	        case SEMIBED_TRAILER_40FT_32TON:
//	            return 195;
//
//	        case SEMIBED_TRAILER_40FT_35TON:
//	            return 205;
//
//	        case SEMIBED_TRAILER_40FT_42TON:
//	            return 225;
//
//	        default:
//	            throw new IllegalArgumentException("Rate not configured for vehicle: " + vehicle);
//	    }
//	}
	
	private BookVehicleCostResponse calculateVehicleFare(
	        double distance,
	        VendorPickupVehicleEnum vehicle,
	        Boolean helperRequired,
	        Integer helperCount,
	        serviceTypeEnum serviceType,
	        String homeType,
	        String packingType,
	        Integer fromFloor,
	        Boolean liftAvailable) {

	    BookVehicleCostResponse response = new BookVehicleCostResponse();

	    // ---- CHANGED: base fare + tiered per-km instead of flat perKm * distance ----
	    VehicleRateConfig rateConfig = getRateConfig(vehicle);
	  //  double rideCost = calculateDistanceCost(distance, rateConfig.baseFare, rateConfig.includedKm, rateConfig.perKmAfter);
	    double rideCost = calculateDistanceCost(distance, rateConfig);
	    
	    double helperCharge = Boolean.TRUE.equals(helperRequired)
	            ? (helperCount == null ? 1 : helperCount) * 350   // CHANGED: 300 -> 350
	            : 0;

	    double loading = 0;
	    double packaging = 0;
	    double laborCost = 0;
	    double floorCharge = 0;

	    // ---- NEW: home shifting now actually uses homeType / packingType / floor ----
	    boolean isHomeShifting = serviceType != null && serviceType.name().equalsIgnoreCase("HOMESHIFTING");

//	    if (isHomeShifting) {
//	        laborCost = getHomeTypeLaborCost(homeType) * getPackingMultiplier(packingType);
//
//	        boolean hasLift = Boolean.TRUE.equals(liftAvailable);
//	        int floors = (fromFloor == null) ? 0 : fromFloor;
//
//	        if (!hasLift && floors > 0) {
//	            floorCharge = floors * 300; // per-floor charge when no lift
//	        }
//	    }
//
//	    double subtotal = rideCost + helperCharge + loading + packaging + laborCost + floorCharge;
	    if (isHomeShifting) {
	        laborCost = getHomeTypeLaborCost(homeType);
	        packaging = getPackagingCost(homeType, packingType);  // CHANGED: no longer hardcoded 0

	        boolean hasLift = Boolean.TRUE.equals(liftAvailable);
	        int floors = (fromFloor == null) ? 0 : fromFloor;
	        if (!hasLift && floors > 0) {
	            floorCharge = floors * 100;
	        }
	    }

	    double subtotal = rideCost + helperCharge + loading + packaging + laborCost + floorCharge;
	    double gst = subtotal * 0.18;

	    response.setVehicle(vehicle.getDisplayName());
	    response.setRideCost(rideCost);
	    response.setHelperCharge(helperCharge);
	    response.setLoadingUnloading(loading);
	    response.setPackaging(packaging);
	    response.setLaborCost(laborCost);       // NEW — add this field to BookVehicleCostResponse
	    response.setFloorCharge(floorCharge);   // NEW — add this field to BookVehicleCostResponse
	    response.setDistanceInKm(distance);     // NEW — same distance used by /rideCostCalculation
	    response.setGst(gst);
	    response.setTotalCost(subtotal + gst);

	    return response;
	}

	// ---- NEW: base fare + reduced per-km-after-threshold, replaces flat rate ----
//	private double calculateDistanceCost(double distance, double baseFare, double includedKm, double perKmAfter) {
//	    if (distance <= includedKm) {
//	        return baseFare;
//	    }
//	    return baseFare + (distance - includedKm) * perKmAfter;
//	}
	
	// Picks the smallest vehicle (by maxWeightKg) able to carry the chargeable
	// weight, so /rideCostCalculation (Package) and /bookVehicleCostList price
	// a given distance identically for that vehicle.
	private VendorPickupVehicleEnum selectVehicleForWeight(double chargeableWeight) {
		return Arrays.stream(VendorPickupVehicleEnum.values())
				.filter(vehicle -> vehicle.getMaxWeightKg() >= chargeableWeight)
				.min(Comparator.comparing(VendorPickupVehicleEnum::getMaxWeightKg))
				.orElseGet(() -> Arrays.stream(VendorPickupVehicleEnum.values())
						.max(Comparator.comparing(VendorPickupVehicleEnum::getMaxWeightKg))
						.get());
	}

	private double calculateDistanceCost(double distance, VehicleRateConfig config) {

		double cost;
		if (distance <= config.includedKm) {
			cost = config.baseFare;
		} else {
			cost = config.baseFare;
			double remaining = distance - config.includedKm;

			// Included Km -> 20 Km
			double slab1 = Math.min(remaining, 20 - config.includedKm);
			cost += slab1 * config.rate0To20;
			remaining -= slab1;

			// 20 -> 50 Km
			if (remaining > 0) {
				double slab2 = Math.min(remaining, 30);
				cost += slab2 * config.rate20To50;
				remaining -= slab2;
			}

			// Above 50 Km
			if (remaining > 0) {
				cost += remaining * config.rateAbove50;
			}
		}

		// Flat 10% pricing increase across every distance tier (Book Vehicle + the
		// Package <=100km path, which shares this same rate-config pricing).
		return cost * 1.10;
	}

	// ---- NEW: home shifting labor cost by home size ----
//	private double getHomeTypeLaborCost(String homeType) {
//	    if (homeType == null) return 1500;
//	    switch (homeType.toUpperCase()) {
//	        case "1RK": return 800;
//	        case "1BHK": return 1500;
//	        case "2BHK": return 2800;
//	        case "3BHK": return 4000;
//	        case "4BHK_PLUS":
//	        case "4+BHK": return 5500;
//	        default: return 1500;
//	    }
//	}
	
	private double getHomeTypeLaborCost(String homeType) {
	    if (homeType == null) return 800;
	    switch (homeType.toUpperCase()) {
	        case "1RK": return 500;
	        case "1BHK": return 1000;
	        case "2BHK": return 1500;
	        case "3BHK": return 2000;
	        case "4BHK_PLUS":
	        case "4+BHK": return 2500;
	        default: return 800;
	    }
	}

	// ---- NEW: packing complexity multiplier ----
	private double getPackingMultiplier(String packingType) {
	    if (packingType == null) return 1.0;
	    switch (packingType.toUpperCase()) {
	        case "BASIC_MOVE": return 1.0;
	        case "STANDARD_HOME": return 1.35;
	        case "HEAVY_MOVE": return 1.75;
	        default: return 1.0;
	    }
	}
	
	private double getPackagingCost(String homeType, String packingType) {
	    double base;
	    if (homeType == null) base = 300;
	    else switch (homeType.toUpperCase()) {
	        case "1RK": base = 500; break;
	        case "1BHK": base = 600; break;
	        case "2BHK": base = 1000; break;
	        case "3BHK": base = 1500; break;
	        case "4BHK_PLUS":
	        case "4+BHK": base = 2200; break;
	        default: base = 300;
	    }

	    double multiplier;
	    if (packingType == null) multiplier = 1.0;
	    else switch (packingType.toUpperCase()) {
	        case "BASIC_MOVE": multiplier = 1.0; break;
	        case "STANDARD_HOME": multiplier = 1.3; break;
	        case "HEAVY_MOVE": multiplier = 1.6; break;
	        default: multiplier = 1.0;
	    }

	    return base * multiplier;
	}

	// ---- NEW: small config holder replacing the old single-number getPerKm ----
	private static class VehicleRateConfig {
	    double baseFare;
	    double includedKm;
	   // double perKmAfter;
	    double rate0To20;
	    double rate20To50;
	    double rateAbove50;

	    VehicleRateConfig(double baseFare, double includedKm,  double rate0To20, double rate20To50, double rateAbove50) {
	        this.baseFare = baseFare;
	        this.includedKm = includedKm;
	      //  this.perKmAfter = perKmAfter;
	        this.rate0To20 = rate0To20;
	        this.rate20To50 = rate20To50;
	        this.rateAbove50 = rateAbove50;
	    }
	}

	// ---- CHANGED: replaces old getPerKm — now returns base fare + per-km-after ----
//	private VehicleRateConfig getRateConfig(VendorPickupVehicleEnum vehicle) {
//
//	    switch (vehicle) {
//
//	        // ---------- Small Vehicle ----------
//	        case SCOOTER:
//	            return new VehicleRateConfig(80, 3, 10);
//	        case TWO_WHEELER:
//	            return new VehicleRateConfig(100, 3, 10);
//	        case E_LOADER:
//	            return new VehicleRateConfig(150, 1, 15);
//	        case THREE_WHEELER:
//	            return new VehicleRateConfig(180, 1, 18);
//	        case EECO:
//	            return new VehicleRateConfig(300, 2, 20);
//	        case TATA_ACE:
//	            return new VehicleRateConfig(400, 2, 22);
//
//	        // ---------- Open Body Truck ----------
//	        case PICKUP_8FT:
//	            return new VehicleRateConfig(450, 2, 32);
//	        case TRUCK_10FT:
//	            return new VehicleRateConfig(500, 2, 38);
//	        case TRUCK_14FT_OPEN:
//	            return new VehicleRateConfig(550, 2, 48);
//	        case TRUCK_15FT_OPEN:
//	            return new VehicleRateConfig(600, 2, 50);
//	        case TRUCK_17FT_OPEN:
//	            return new VehicleRateConfig(650, 2, 55);
//	        case TRUCK_19FT_OPEN:
//	            return new VehicleRateConfig(700, 2, 65);
//	        case TRUCK_20FT_OPEN:
//	            return new VehicleRateConfig(750, 2, 68);
//	        case TRUCK_22FT_OPEN:
//	            return new VehicleRateConfig(800, 2, 72);
//	        case TRUCK_22FT_10TYRE:
//	            return new VehicleRateConfig(850, 2, 82);
//	        case TRUCK_24FT_12TYRE:
//	            return new VehicleRateConfig(900, 2, 92);
//	        case TRUCK_28FT_14TYRE:
//	            return new VehicleRateConfig(950, 2, 105);
//	        case TRUCK_30FT_14TYRE:
//	            return new VehicleRateConfig(1000, 2, 115);
//	        case HALF_BODY_TRUCK_32FT:
//	            return new VehicleRateConfig(1100, 2, 120);
//
//	        // ---------- Closed Container Truck ----------
//	        case TRUCK_14FT:
//	        case TRUCK_14FT_CLOSED:
//	            return new VehicleRateConfig(550, 2, 50);
//	        case TRUCK_17FT:
//	        case TRUCK_17FT_CLOSED:
//	            return new VehicleRateConfig(650, 2, 58);
//	        case TRUCK_19FT:
//	            return new VehicleRateConfig(700, 2, 65);
//	        case CONTAINER_7FT:
//	            return new VehicleRateConfig(400, 2, 20);
//	        case CONTAINER_8FT:
//	            return new VehicleRateConfig(450, 2, 22);
//	        case CONTAINER_10FT:
//	            return new VehicleRateConfig(500, 2, 32);
//	        case CONTAINER_20FT:
//	            return new VehicleRateConfig(750, 2, 80);
//	        case CONTAINER_22FT:
//	            return new VehicleRateConfig(850, 2, 85);
//	        case CONTAINER_32FT_9TON:
//	            return new VehicleRateConfig(1000, 2, 110);
//	        case CONTAINER_32FT_18TON:
//	            return new VehicleRateConfig(1100, 2, 140);
//
//	        // ---------- Trailer (kept close to your original — already market-aligned) ----------
//	        case FLATBED_TRAILER_20FT:
//	            return new VehicleRateConfig(1000, 2, 110);
//	        case FLATBED_TRAILER_22FT:
//	            return new VehicleRateConfig(1100, 2, 115);
//	        case FLATBED_TRAILER_24FT:
//	            return new VehicleRateConfig(1150, 2, 120);
//	        case FLATBED_TRAILER_28FT_9TON:
//	            return new VehicleRateConfig(1200, 2, 130);
//	        case FLATBED_TRAILER_28FT_14TON:
//	            return new VehicleRateConfig(1250, 2, 140);
//	        case FLATBED_TRAILER_32FT_9TON:
//	            return new VehicleRateConfig(1300, 2, 145);
//	        case FLATBED_TRAILER_32FT_14TON:
//	            return new VehicleRateConfig(1350, 2, 155);
//	        case FLATBED_TRAILER_40FT_30TON:
//	            return new VehicleRateConfig(1400, 2, 180);
//	        case FLATBED_TRAILER_40FT_32TON:
//	            return new VehicleRateConfig(1450, 2, 190);
//	        case FLATBED_TRAILER_40FT_35TON:
//	            return new VehicleRateConfig(1500, 2, 200);
//	        case FLATBED_TRAILER_40FT_42TON:
//	            return new VehicleRateConfig(1600, 2, 220);
//	        case LOWBED_TRAILER_40FT_30TON:
//	            return new VehicleRateConfig(1450, 2, 185);
//	        case LOWBED_TRAILER_40FT_32TON:
//	            return new VehicleRateConfig(1500, 2, 195);
//	        case LOWBED_TRAILER_40FT_35TON:
//	            return new VehicleRateConfig(1500, 2, 205);
//	        case LOWBED_TRAILER_40FT_42TON:
//	            return new VehicleRateConfig(1600, 2, 225);
//	        case SEMIBED_TRAILER_40FT_30TON:
//	            return new VehicleRateConfig(1400, 2, 185);
//	        case SEMIBED_TRAILER_40FT_32TON:
//	            return new VehicleRateConfig(1450, 2, 195);
//	        case SEMIBED_TRAILER_40FT_35TON:
//	            return new VehicleRateConfig(1500, 2, 205);
//	        case SEMIBED_TRAILER_40FT_42TON:
//	            return new VehicleRateConfig(1600, 2, 225);
//
//	        default:
//	            throw new IllegalArgumentException("Rate not configured for vehicle: " + vehicle);
//	    }
//	}
	
	
	
	private VehicleRateConfig getRateConfig(VendorPickupVehicleEnum vehicle) {

	    switch (vehicle) {

	        // ---------- Small Vehicle ----------
	        // Repriced to be competitive with Uber/Porter-style parcel delivery for short in-city
	        // trips (previously ~Rs104 for a 6.5-7km scooter parcel vs. Uber's ~Rs60-70 for the same
	        // trip) while still leaving the vendor/driver a workable net after the wallet fee. Only
	        // this small-vehicle tier was repriced — Open Body Truck / Closed Container / Trailer
	        // below are B2B freight pricing with no comparable market reference to benchmark against.
	        case SCOOTER:
	        case TWO_WHEELER:
	            return new VehicleRateConfig(40, 1, 5, 4, 3.5);

	        case E_LOADER:
	            return new VehicleRateConfig(150, 1, 10, 9, 8);

	        case THREE_WHEELER:
	            return new VehicleRateConfig(180, 1, 13, 11, 10);

	        case EECO:
	            return new VehicleRateConfig(200, 1, 14, 12, 11);

	        case TATA_ACE:
	            return new VehicleRateConfig(250, 1, 15, 14, 12);

	        // ---------- Open Body Truck ----------
	        case PICKUP_8FT:
	            return new VehicleRateConfig(500, 2, 22, 20, 18);

	        case TRUCK_10FT:
	            return new VehicleRateConfig(500, 2, 30, 28, 26);

	        case TRUCK_14FT_OPEN:
	            return new VehicleRateConfig(550, 2, 42, 38, 36);

	        case TRUCK_15FT_OPEN:
	            return new VehicleRateConfig(550, 2, 46, 41, 37);

	        case TRUCK_17FT_OPEN:
	            return new VehicleRateConfig(700, 2, 48, 45, 40);

	        case TRUCK_19FT_OPEN:
	            return new VehicleRateConfig(700, 2, 48, 45, 42);

	        case TRUCK_20FT_OPEN:
	            return new VehicleRateConfig(800, 2, 53, 49, 44);

	        case TRUCK_22FT_OPEN:
	            return new VehicleRateConfig(850, 2, 53, 47, 41);

	        case TRUCK_22FT_10TYRE:
	            return new VehicleRateConfig(850, 2, 82, 72, 64);

	        case TRUCK_24FT_12TYRE:
	            return new VehicleRateConfig(900, 2, 92, 82, 72);

	        case TRUCK_28FT_14TYRE:
	            return new VehicleRateConfig(950, 2, 105, 92, 82);

	        case TRUCK_30FT_14TYRE:
	            return new VehicleRateConfig(1000, 2, 115, 100, 90);

	        case HALF_BODY_TRUCK_32FT:
	            return new VehicleRateConfig(1100, 2, 120, 105, 95);

	        // ---------- Closed Container ----------
	        case TRUCK_14FT:
	        case TRUCK_14FT_CLOSED:
	            return new VehicleRateConfig(550, 2, 40, 36, 32);

	        case TRUCK_17FT:
	        case TRUCK_17FT_CLOSED:
	            return new VehicleRateConfig(700, 2, 58, 50, 44);

	        case TRUCK_19FT:
	            return new VehicleRateConfig(700, 2, 62, 54, 48);

	        case CONTAINER_7FT:
	            return new VehicleRateConfig(400, 2, 20, 18, 16);

	        case CONTAINER_8FT:
	            return new VehicleRateConfig(500, 2, 22, 20, 18);

	        case CONTAINER_10FT:
	            return new VehicleRateConfig(500, 2, 32, 28, 24);

	        case CONTAINER_20FT:
	            return new VehicleRateConfig(800, 2, 80, 70, 60);

	        case CONTAINER_22FT:
	            return new VehicleRateConfig(850, 2, 85, 75, 65);

	        case CONTAINER_32FT_9TON:
	            return new VehicleRateConfig(1000, 2, 110, 95, 85);

	        case CONTAINER_32FT_18TON:
	            return new VehicleRateConfig(1100, 2, 140, 120, 100);

	        // ---------- Flatbed Trailer ----------
	        case FLATBED_TRAILER_20FT:
	            return new VehicleRateConfig(1000, 2, 110, 95, 85);

	        case FLATBED_TRAILER_22FT:
	            return new VehicleRateConfig(1100, 2, 115, 100, 90);

	        case FLATBED_TRAILER_24FT:
	            return new VehicleRateConfig(1150, 2, 120, 105, 95);

	        case FLATBED_TRAILER_28FT_9TON:
	            return new VehicleRateConfig(1200, 2, 130, 115, 100);

	        case FLATBED_TRAILER_28FT_14TON:
	            return new VehicleRateConfig(1250, 2, 140, 120, 105);

	        case FLATBED_TRAILER_32FT_9TON:
	            return new VehicleRateConfig(1300, 2, 145, 125, 110);

	        case FLATBED_TRAILER_32FT_14TON:
	            return new VehicleRateConfig(1350, 2, 155, 135, 120);

	        case FLATBED_TRAILER_40FT_30TON:
	            return new VehicleRateConfig(1400, 2, 180, 160, 140);

	        case FLATBED_TRAILER_40FT_32TON:
	            return new VehicleRateConfig(1450, 2, 190, 170, 150);

	        case FLATBED_TRAILER_40FT_35TON:
	            return new VehicleRateConfig(1500, 2, 200, 180, 160);

	        case FLATBED_TRAILER_40FT_42TON:
	            return new VehicleRateConfig(1600, 2, 220, 200, 180);

	        // ---------- Lowbed Trailer ----------
	        case LOWBED_TRAILER_40FT_30TON:
	            return new VehicleRateConfig(1450, 2, 185, 165, 145);

	        case LOWBED_TRAILER_40FT_32TON:
	            return new VehicleRateConfig(1500, 2, 195, 175, 155);

	        case LOWBED_TRAILER_40FT_35TON:
	            return new VehicleRateConfig(1500, 2, 205, 185, 165);

	        case LOWBED_TRAILER_40FT_42TON:
	            return new VehicleRateConfig(1600, 2, 225, 205, 185);

	        // ---------- Semi Bed Trailer ----------
	        case SEMIBED_TRAILER_40FT_30TON:
	            return new VehicleRateConfig(1400, 2, 185, 165, 145);

	        case SEMIBED_TRAILER_40FT_32TON:
	            return new VehicleRateConfig(1450, 2, 195, 175, 155);

	        case SEMIBED_TRAILER_40FT_35TON:
	            return new VehicleRateConfig(1500, 2, 205, 185, 165);

	        case SEMIBED_TRAILER_40FT_42TON:
	            return new VehicleRateConfig(1600, 2, 225, 205, 185);

	        default:
	            throw new IllegalArgumentException("Rate not configured for vehicle: " + vehicle);
	    }
	}
	
}