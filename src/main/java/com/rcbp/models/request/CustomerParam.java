package com.rcbp.models.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a single customer parameter submitted during bill fetch.
 *
 * <p>Customer parameters are biller-specific identifiers used to look up the account.
 * For example:
 * <ul>
 *   <li>Electricity: {@code {name:"CA Number", value:"1234567890"}}</li>
 *   <li>Mobile postpaid: {@code {name:"mobile", value:"9876543210"}}</li>
 *   <li>Credit card: {@code {name:"mobile", value:"9876543210"}}</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerParam {

    @JsonProperty("name")
    private String name;

    @JsonProperty("value")
    private String value;

    /** Factory: creates a mobile customer param (used for prepaid/postpaid/credit card). */
    public static CustomerParam mobile(String mobileNumber) {
        return new CustomerParam("mobile", mobileNumber);
    }

    /** Factory: creates a consumer account number param. */
    public static CustomerParam consumerAccount(String accountNumber) {
        return new CustomerParam("CA Number", accountNumber);
    }

    /** Factory: creates a custom param by name and value. */
    public static CustomerParam of(String name, String value) {
        return new CustomerParam(name, value);
    }
}
