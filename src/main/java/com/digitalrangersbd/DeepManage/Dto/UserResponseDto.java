package com.digitalrangersbd.DeepManage.Dto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor

public class UserResponseDto {
    private String userId;
    private String firstName;
    private String lastName;
    private String email;
    private String gender;
    private String mobile;
    private String country;
    private String city;
    private String address;
    private List<String> roles;
    private List<Map<String, String>> roleDetails;

}