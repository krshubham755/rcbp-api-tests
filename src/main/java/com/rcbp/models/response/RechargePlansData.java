package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Recharge plan returned from {@code GET /api/v2/recharge/fetch/plans}.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class RechargePlansData {

    @JsonProperty("planId")
    private String planId;

    @JsonProperty("amount")
    private Double amount;

    @JsonProperty("validity")
    private String validity;

    @JsonProperty("description")
    private String description;

    @JsonProperty("operatorId")
    private String operatorId;

    @JsonProperty("stateId")
    private String stateId;

    @JsonProperty("talktime")
    private Double talktime;

    @JsonProperty("data")
    private String data;

    @JsonProperty("planType")
    private String planType;

    /** The list wrapper returned by the plans endpoint. */
    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PlansResponse {

        @JsonProperty("plans")
        private List<RechargePlansData> plans;

        @JsonProperty("operatorId")
        private String operatorId;

        @JsonProperty("stateName")
        private String stateName;
    }
}
