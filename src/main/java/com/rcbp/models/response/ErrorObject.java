package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The {@code error} object returned by RCBP in {@link ApiResponseV2} when
 * {@code is_success=false}.
 *
 * <p>All fields map to the documented RCBP error object structure.
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ErrorObject {

    /** Internal error code (e.g., {@code "UNKNOWN"}, {@code "BFR002"}). */
    @JsonProperty("code")
    private String code;

    /**
     * Display type that controls how the error is shown in the mobile app.
     * Usually {@code "bottomDialog"}.
     */
    @JsonProperty("display")
    private String display;

    /** Short error title shown to the user. */
    @JsonProperty("title")
    private String title;

    /** Longer error explanation shown below the title. */
    @JsonProperty("subTitle")
    private String subTitle;

    /**
     * Whether the user can retry the operation.
     * {@code true} = transient error (e.g., biller down, timeout).
     * {@code false} = permanent error (e.g., consumer not found, already paid).
     */
    @JsonProperty("recoverable")
    private Boolean recoverable;

    /** Label for the primary CTA button (e.g., {@code "Okay"}, {@code "Retry"}). */
    @JsonProperty("cta")
    private String cta;

    /** What happens when the CTA is tapped (e.g., {@code "dismiss"}, {@code "retry"}). */
    @JsonProperty("ctaAction")
    private String ctaAction;

    /**
     * {@code true} when the biller reports no bill is currently due.
     * Corresponds to Setu BFR012 (already paid) and similar zero-due scenarios.
     */
    @JsonProperty("isNoBillDue")
    private Boolean isNoBillDue;
}
