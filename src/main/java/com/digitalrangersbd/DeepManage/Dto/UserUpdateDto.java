package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.Gender;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Set;


@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class UserUpdateDto {

    //private String user_id;

    @Size(min=2, max=100, message = "Fist name must be minimum 2 words and maximum 100 words")
    private String firstName;

    @Size(min=2, max=100, message = "Fist name must be minimum 2 words and maximum 100 words")
    private String lastName;

    @Email
    private String email;

    /**
     * Rejected here on purpose — a password change is not part of editing a
     * profile. {@code PUT /user/reset-password/{id}} (an administrator setting
     * someone else's) and {@code PUT /user/change-password} (your own, with the
     * current one) are the two ways to change it, and both are a deliberate act
     * rather than a field that can ride along with a phone number edit.
     */
    @Null(message = "Use /user/reset-password to change a password")
    @Pattern(regexp = "^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$", message = "Password must contain at least 8 characters, one uppercase, one lowercase, and one number")
    private String password;

    private Gender gender;

    private String mobile;

    private String country;

    private String city;

    private String address;

    private Set<String> role_id = new HashSet<>();

    private Set<Long> warehouse = new HashSet<>();

    private Set<Long> outlet = new HashSet<>();

    private LocalDate created_date;

    private LocalTime created_time;

    private LocalDate updated_date;

    private LocalTime updated_time;


}
