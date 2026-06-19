package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Extended RCBP API response envelope (Format 2).
 *
 * <pre>{@code
 * {
 *   "is_success": false,
 *   "message": "...",
 *   "data": null,
 *   "error": {
 *     "code": "UNKNOWN", "display": "bottomDialog",
 *     "title": "...", "subTitle": "...",
 *     "recoverable": false, "cta": "Okay",
 *     "ctaAction": "dismiss", "isNoBillDue": false
 *   }
 * }
 * }</pre>
 *
 * <p>Used by bill fetch and payment endpoints. When {@code is_success=false}, the {@code error}
 * object is populated; when {@code is_success=true}, {@code data} is populated.
 *
 * @param <T> the type of the {@code data} payload
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApiResponseV2<T> {

    @JsonProperty("is_success")
    private Boolean isSuccess;

    @JsonProperty("message")
    private String message;

    @JsonProperty("data")
    private T data;

    @JsonProperty("error")
    private ErrorObject error;

    /** Convenience: returns {@code true} if {@code is_success} is non-null and {@code true}. */
    public boolean succeeded() {
        return Boolean.TRUE.equals(isSuccess);
    }

    /** Convenience: returns {@code true} if this is a business error response. */
    public boolean hasError() {
        return !succeeded() && error != null;
    }
}
