package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.AdminStatsDto;
import com.digitalrangersbd.DeepManage.Dto.AdminSubscriptionRequestViewDto;
import com.digitalrangersbd.DeepManage.Dto.AdminTenantViewDto;
import com.digitalrangersbd.DeepManage.Dto.AdminUpdateTenantDto;
import com.digitalrangersbd.DeepManage.Entity.SubscriptionRequest;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Repository.SubscriptionRequestRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Service.SubscriptionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminPlatformController {

    private final SubscriptionRequestRepository subscriptionRequestRepository;
    private final TenantRepository tenantRepository;
    private final SubscriptionService subscriptionService;

    @Value("${deepmanage.admin.secret-key:ShopAideAdminSecret2026!}")
    private String adminSecretKey;

    public AdminPlatformController(
            SubscriptionRequestRepository subscriptionRequestRepository,
            TenantRepository tenantRepository,
            SubscriptionService subscriptionService) {
        this.subscriptionRequestRepository = subscriptionRequestRepository;
        this.tenantRepository = tenantRepository;
        this.subscriptionService = subscriptionService;
    }

    private void verifyAdminAuth(String secretHeader) {
        if (secretHeader == null || !secretHeader.equals(adminSecretKey)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid admin credentials");
        }
    }

    /** Login / Verify Admin PIN/Key */
    @PostMapping("/auth/verify")
    public ResponseEntity<Map<String, Object>> verifyKey(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);
        return ResponseEntity.ok(Map.of("status", "SUCCESS", "message", "Admin authenticated"));
    }

    /** Platform Statistics */
    @GetMapping("/stats")
    public ResponseEntity<AdminStatsDto> getStats(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);

        long totalTenants = tenantRepository.count();
        long activePro = tenantRepository.countBySubscriptionTierAndSubscriptionStatus(
                SubscriptionTier.PROFESSIONAL, SubscriptionStatus.ACTIVE);
        long pendingReq = subscriptionRequestRepository.countByStatus(SubscriptionStatus.PENDING);

        BigDecimal revenue = BigDecimal.valueOf(activePro * 299);

        return ResponseEntity.ok(new AdminStatsDto(totalTenants, activePro, pendingReq, revenue));
    }

    /** List Subscription Requests */
    @GetMapping("/subscription/requests")
    public ResponseEntity<List<AdminSubscriptionRequestViewDto>> getSubscriptionRequests(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @RequestParam(required = false) SubscriptionStatus status) {
        verifyAdminAuth(secret);

        List<SubscriptionRequest> requests;
        if (status != null) {
            requests = subscriptionRequestRepository.findByStatusOrderByRequestedAtAsc(status);
        } else {
            requests = subscriptionRequestRepository.findAllByOrderByRequestedAtDesc();
        }

        List<AdminSubscriptionRequestViewDto> dtoList = new ArrayList<>();
        for (SubscriptionRequest req : requests) {
            String shopName = "Unknown";
            String shopSlug = "";
            Tenant tenant = tenantRepository.findById(req.getTenantId()).orElse(null);
            if (tenant != null) {
                shopName = tenant.getName();
                shopSlug = tenant.getSlug();
            }

            dtoList.add(new AdminSubscriptionRequestViewDto(
                    req.getRequestId(),
                    req.getTenantId(),
                    shopName,
                    shopSlug,
                    req.getBkashSenderNumber(),
                    req.getBkashTransactionRef(),
                    req.getAmount(),
                    req.getMonths(),
                    req.getStatus(),
                    req.getAdminNote(),
                    req.getRequestedAt(),
                    req.getReviewedAt()
            ));
        }

        return ResponseEntity.ok(dtoList);
    }

    /** Approve Subscription */
    @PostMapping("/subscription/approve/{requestId}")
    public ResponseEntity<Void> approveSubscription(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @PathVariable String requestId) {
        verifyAdminAuth(secret);
        subscriptionService.approveRequest(requestId);
        return ResponseEntity.ok().build();
    }

    /** Reject Subscription */
    @PostMapping("/subscription/reject/{requestId}")
    public ResponseEntity<Void> rejectSubscription(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @PathVariable String requestId,
            @RequestParam(required = false) String note) {
        verifyAdminAuth(secret);
        subscriptionService.rejectRequest(requestId, note);
        return ResponseEntity.ok().build();
    }

    /** List All Tenants */
    @GetMapping("/tenants")
    public ResponseEntity<List<AdminTenantViewDto>> getAllTenants(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);

        List<Tenant> tenants = tenantRepository.findAllByOrderByCreatedAtDesc();
        List<AdminTenantViewDto> dtoList = new ArrayList<>();
        for (Tenant t : tenants) {
            dtoList.add(new AdminTenantViewDto(
                    t.getTenantId(),
                    t.getName(),
                    t.getSlug(),
                    t.getStatus(),
                    t.getSubscriptionTier(),
                    t.getSubscriptionStatus(),
                    t.getSubscriptionExpiresAt(),
                    t.isProfessional(),
                    t.getCreatedAt()
            ));
        }
        return ResponseEntity.ok(dtoList);
    }

    /** Update Tenant Info or Override Subscription */
    @PutMapping("/tenants/{tenantId}")
    public ResponseEntity<AdminTenantViewDto> updateTenant(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @PathVariable String tenantId,
            @RequestBody AdminUpdateTenantDto dto) {
        verifyAdminAuth(secret);

        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Tenant not found: " + tenantId));

        if (dto.getName() != null && !dto.getName().isBlank()) {
            tenant.setName(dto.getName());
        }
        if (dto.getStatus() != null) {
            tenant.setStatus(dto.getStatus());
        }
        if (dto.getSubscriptionTier() != null) {
            tenant.setSubscriptionTier(dto.getSubscriptionTier());
            if (dto.getSubscriptionTier() == SubscriptionTier.PROFESSIONAL) {
                tenant.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
                int days = dto.getExtendDays() != null && dto.getExtendDays() > 0 ? dto.getExtendDays() : 30;
                tenant.setSubscriptionExpiresAt(Instant.now().plus(days, ChronoUnit.DAYS));
            } else {
                tenant.setSubscriptionStatus(SubscriptionStatus.NONE);
                tenant.setSubscriptionExpiresAt(null);
            }
        } else if (dto.getExtendDays() != null && dto.getExtendDays() > 0) {
            Instant base = tenant.getSubscriptionExpiresAt() != null && tenant.getSubscriptionExpiresAt().isAfter(Instant.now())
                    ? tenant.getSubscriptionExpiresAt()
                    : Instant.now();
            tenant.setSubscriptionExpiresAt(base.plus(dto.getExtendDays(), ChronoUnit.DAYS));
            tenant.setSubscriptionTier(SubscriptionTier.PROFESSIONAL);
            tenant.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        }

        tenant.setUpdatedAt(Instant.now());
        tenantRepository.save(tenant);

        return ResponseEntity.ok(new AdminTenantViewDto(
                tenant.getTenantId(),
                tenant.getName(),
                tenant.getSlug(),
                tenant.getStatus(),
                tenant.getSubscriptionTier(),
                tenant.getSubscriptionStatus(),
                tenant.getSubscriptionExpiresAt(),
                tenant.isProfessional(),
                tenant.getCreatedAt()
        ));
    }
}
