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

    /**
     * Every permission this person holds, flattened across all their roles.
     *
     * <p>Sent so the app can stop offering what the server will refuse. Until
     * this existed the client knew only role <em>names</em> — which say nothing
     * about what a role can do, since roles are created per business — so every
     * screen was shown to everybody and the limits were discovered as 403s
     * after the fact.
     *
     * <p>This is for the interface, not for security. It is the same list the
     * server checks against, but the check that matters is the one on the server:
     * a client that ignores this sees exactly the same refusals as before.
     */
    private List<String> permissions;

}