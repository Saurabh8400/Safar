package com.example.safar.dto.response;

import com.example.safar.enums.Gender;
import com.example.safar.enums.Role;
import lombok.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class UserResponse {
    private int accountId;
    private String name;
    private String email;
    private Role role;
    private int age;
    private Gender gender;   // null for drivers
}
