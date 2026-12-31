package tn.markethub.shared;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Access to configurable platform settings (commission rates, service fees, review parameters).
 */
public interface PlatformSettings {

    String ORDER_COMMISSION_RATE = "order.commission.rate";
    String RENTAL_COMMISSION_RATE = "rental.commission.rate";
    String RENTAL_SERVICE_FEE_RATE = "rental.service_fee.rate";
    String REVIEW_BAYESIAN_C = "review.bayesian.c";
    String REVIEW_BAYESIAN_M = "review.bayesian.m";

    BigDecimal getDecimal(String key, BigDecimal fallback);

    int getInt(String key, int fallback);

    String get(String key, String fallback);

    void set(String key, String value);

    Map<String, String> all();
}

