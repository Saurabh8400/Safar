package com.example.safar.transformer;

import com.example.safar.dto.response.CustomerResponse;
import com.example.safar.model.Customer;

public class CustomerTransformer {

    public static CustomerResponse customerToCustomerResponse(Customer customer) {
        return CustomerResponse.builder()
                .customerId(customer.getCustomerId())
                .name(customer.getName())
                .age(customer.getAge())
                .emailId(customer.getEmailId())
                .gender(customer.getGender())
                .build();
    }
}
