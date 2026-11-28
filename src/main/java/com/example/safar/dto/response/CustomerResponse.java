package com.example.safar.dto.response;

import com.example.safar.enums.Gender;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class CustomerResponse {
    private int customerId;
    private String name;
    private int age;
    private String emailId;
    private Gender gender;
}
