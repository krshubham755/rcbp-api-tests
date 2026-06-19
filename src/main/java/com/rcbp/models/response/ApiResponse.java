package com.rcbp.models.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Standard RCBP API response envelope (Format 1).
 *
 * <pre>{@code
 * {"is_success": true, "message": "success", "data": {...}}
 * }</pre>
 *
 * <p>Used by simpler endpoints (catalogue, user, transaction history, etc.).
 * For bill/payment endpoints, see {@link ApiResponseV2}.
 *
 * @param <T> the type of the {@code data} payload
 */
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApiResponse<T> {

    @JsonProperty("is_success")
    private Boolean isSuccess;

    @JsonProperty("message")
    private String message;

    @JsonProperty("data")
    private T data;

    /** Convenience: returns {@code true} if {@code is_success} is non-null and {@code true}. */
    public boolean succeeded() {
        return Boolean.TRUE.equals(isSuccess);
    }
}
