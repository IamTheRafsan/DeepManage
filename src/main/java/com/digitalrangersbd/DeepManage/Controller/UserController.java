package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.ChangePasswordDto;
import com.digitalrangersbd.DeepManage.Dto.ResetPasswordDto;
import com.digitalrangersbd.DeepManage.Dto.UserDataResponseDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Dto.UserUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@RestController()
@RequestMapping("/user")
public class UserController {

    @Autowired
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }


    //Create a new user
    /**
     * Deliberately without a try/catch: {@code GlobalExceptionHandler} maps
     * SecurityException to 403 and BusinessValidationException to 400 *with the
     * message*, and logs anything unexpected. The catch-all this replaced turned
     * every failure — "email already exists" included — into a 500 with an empty
     * body and no log line, which is how the missing sign-in provisioning below
     * went unnoticed for as long as it did.
     */
    @PostMapping("/add")
    public ResponseEntity<?> createUser(@Valid @RequestBody UserDto dto){
        User createUser = userService.createUser(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createUser);
    }

    //Get all users
    @GetMapping("/view")
    public ResponseEntity<Page<UserDataResponseDto>> getAllUser(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String searchQuery,
            @RequestParam(defaultValue = "false") boolean showDeleted) {
        try {
            Pageable pageable = PageRequest.of(page, size);
            return ResponseEntity.ok(userService.getAllUser(searchQuery, showDeleted, pageable));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }


    //Get users by id
    @GetMapping("/view/{id}")
    public ResponseEntity<UserDataResponseDto> getUserById(@PathVariable String id){
        try {
            return ResponseEntity.of(userService.getUserById(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update User
    @PutMapping("/update/{id}")
    public ResponseEntity<User> updateUser(@PathVariable String id, @Valid @RequestBody UserUpdateDto dto){

        try{
            User updatedUser = userService.updateUser(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updatedUser);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }


    //Delete User
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id){

        try{
            User deletedUser = userService.deleteUser(id);

            if (deletedUser != null) {
                return ResponseEntity.noContent().build();
            } else {
                return ResponseEntity.notFound().build();
            }
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (BusinessValidationException e) {
            // Must precede the RuntimeException catch below, which would
            // otherwise report a refusal to delete ("you cannot delete your own
            // user") as if the user did not exist.
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }

    /**
     * Sets another user's password, for an administrator who has been told
     * someone cannot get in.
     *
     * <p>Without a try/catch on purpose, like {@code /add} above:
     * {@code GlobalExceptionHandler} turns SecurityException into 403,
     * BusinessValidationException into 400 *carrying the message*, and a failed
     * {@code @Valid} into 400 naming the field. The password rules are the
     * interesting failure here — "must contain at least 8 characters, one
     * uppercase…" is the whole feedback the person retyping needs, and a
     * catch-all would replace it with an empty 400.
     */
    @PutMapping("/reset-password/{id}")
    public ResponseEntity<?> resetPassword(@PathVariable String id,
                                           @Valid @RequestBody ResetPasswordDto dto) {
        userService.resetPassword(id, dto);
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }

    //Change Password for logged in user
    @PutMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody ChangePasswordDto dto) {
        try {
            String userId = UserContext.getUserId();
            userService.changePassword(userId, dto);
            return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}