package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Represents a single biller entry from the catalogue endpoints.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BillerData {

    @JsonProperty("billerId")
    private String billerId;

    @JsonProperty("billerName")
    private String billerName;

    @JsonProperty("categoryCode")
    private String categoryCode;

    @JsonProperty("categoryName")
    private String categoryName;

    /** Input fields required to look up a customer account. */
    @JsonProperty("customerParams")
    private List<Map<String, Object>> customerParams;

    /** Whether the biller supports exact-amount-only payments. */
    @JsonProperty("exactness")
    private String exactness;

    /** Whether paying more than the due amount is allowed. */
    @JsonProperty("isPayMoreAllowed")
    private Boolean isPayMoreAllowed;

    /** Logo URL. */
    @JsonProperty("logoUrl")
    private String logoUrl;
}
