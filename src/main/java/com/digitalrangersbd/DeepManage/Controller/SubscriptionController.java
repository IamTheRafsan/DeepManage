package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.SubscriptionRequestDto;
import com.digitalrangersbd.DeepManage.Dto.SubscriptionStatusDto;
import com.digitalrangersbd.DeepManage.Service.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tenant-facing subscription endpoints.
 *
 * <p>All routes under {@code /subscription} are authenticated (handled by
 * {@code JwtAuthFilter}). The tenant is resolved from the JWT, not a request
 * parameter, so tenants can only ever see and mutate their own subscription.
 *
 * <p>Admin endpoints (approve/reject) are under {@code /admin/subscription}
 * and will require an admin role check in a future iteration.
 */
@RestController
@RequestMapping("/subscription")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * Returns the current subscription status for the authenticated tenant.
     * Called on every app launch and when the profile/subscription screen opens.
     */
    @GetMapping("/status")
    public ResponseEntity<SubscriptionStatusDto> getStatus() {
        return ResponseEntity.ok(subscriptionService.getStatus());
    }

    /**
     * Submits a new bKash payment verification request.
     * The tenant must have already sent the payment before calling this.
     */
    @PostMapping("/request")
    public ResponseEntity<SubscriptionStatusDto> submitRequest(
            @Valid @RequestBody SubscriptionRequestDto dto) {
        return ResponseEntity.ok(subscriptionService.submitRequest(dto));
    }

    // ── Admin endpoints ───────────────────────────────────────────────────────

    /**
     * Admin: approve a pending subscription request.
     * Upgrades the tenant to PROFESSIONAL for 30 days from now.
     *
     * TODO: add @PreAuthorize("hasRole('PLATFORM_ADMIN')") when admin auth is wired up.
     */
    @PostMapping("/admin/approve/{requestId}")
    public ResponseEntity<Void> approve(@PathVariable String requestId) {
        subscriptionService.approveRequest(requestId);
        return ResponseEntity.ok().build();
    }

    /**
     * Admin: reject a pending subscription request.
     * Starts a 5-day cooldown on the tenant before re-submission is allowed.
     *
     * TODO: add @PreAuthorize("hasRole('PLATFORM_ADMIN')") when admin auth is wired up.
     */
    @PostMapping("/admin/reject/{requestId}")
    public ResponseEntity<Void> reject(
            @PathVariable String requestId,
            @RequestParam(required = false) String note) {
        subscriptionService.rejectRequest(requestId, note);
        return ResponseEntity.ok().build();
    }
}
