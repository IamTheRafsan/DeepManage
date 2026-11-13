package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.AdminCreateNotificationDto;
import com.digitalrangersbd.DeepManage.Dto.AdminStatsDto;
import com.digitalrangersbd.DeepManage.Dto.AdminSubscriptionRequestViewDto;
import com.digitalrangersbd.DeepManage.Dto.AdminTenantViewDto;
import com.digitalrangersbd.DeepManage.Dto.AdminUpdateTenantDto;
import com.digitalrangersbd.DeepManage.Dto.AdminUserViewDto;
import com.digitalrangersbd.DeepManage.Dto.ProductBulkImportResultDto;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Notification;
import com.digitalrangersbd.DeepManage.Entity.SubscriptionRequest;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.NotificationRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import com.digitalrangersbd.DeepManage.Repository.SubscriptionRequestRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Service.NotificationService;
import com.digitalrangersbd.DeepManage.Service.ProductBulkImportService;
import com.digitalrangersbd.DeepManage.Service.SubscriptionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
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
    private final AccountRepository accountRepository;
    private final MembershipRepository membershipRepository;
    private final ProductRepository productRepository;
    private final SaleRepository saleRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final ProductBulkImportService productBulkImportService;

    @Value("${deepmanage.admin.secret-key:ShopAideAdminSecret2026!}")
    private String adminSecretKey;

    public AdminPlatformController(
            SubscriptionRequestRepository subscriptionRequestRepository,
            TenantRepository tenantRepository,
            SubscriptionService subscriptionService,
            AccountRepository accountRepository,
            MembershipRepository membershipRepository,
            ProductRepository productRepository,
            SaleRepository saleRepository,
            NotificationRepository notificationRepository,
            NotificationService notificationService,
            ProductBulkImportService productBulkImportService) {
        this.subscriptionRequestRepository = subscriptionRequestRepository;
        this.tenantRepository = tenantRepository;
        this.subscriptionService = subscriptionService;
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.productRepository = productRepository;
        this.saleRepository = saleRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
        this.productBulkImportService = productBulkImportService;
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

    /** Comprehensive Platform Statistics */
    @GetMapping("/stats")
    public ResponseEntity<AdminStatsDto> getStats(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);

        long totalTenants = tenantRepository.count();
        long activePro = tenantRepository.countBySubscriptionTierAndSubscriptionStatus(
                SubscriptionTier.PROFESSIONAL, SubscriptionStatus.ACTIVE);
        long pendingReq = subscriptionRequestRepository.countByStatus(SubscriptionStatus.PENDING);
        BigDecimal monthlyRev = BigDecimal.valueOf(activePro * 299);

        long totalUsers = accountRepository.count();
        long active7Days = accountRepository.countActiveSince(Instant.now().minus(7, ChronoUnit.DAYS));

        long totalProducts = productRepository.count();
        long totalSales = saleRepository.count();

        // Total sales volume (all sales amount)
        BigDecimal totalSalesVolume = BigDecimal.ZERO;
        try {
            var sales = saleRepository.findByDeletedFalse();
            for (var s : sales) {
                if (s.getTotalAmount() != null) {
                    totalSalesVolume = totalSalesVolume.add(s.getTotalAmount());
                }
            }
        } catch (Exception ignored) {}

        return ResponseEntity.ok(new AdminStatsDto(
                totalTenants,
                activePro,
                pendingReq,
                monthlyRev,
                totalUsers,
                active7Days,
                totalProducts,
                totalSales,
                totalSalesVolume
        ));
    }

    /** List All Users and their Shop Activity */
    @GetMapping("/users")
    public ResponseEntity<List<AdminUserViewDto>> getAllUsers(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);

        List<Account> accounts = accountRepository.findAllByOrderByCreatedAtDesc();
        List<AdminUserViewDto> dtoList = new ArrayList<>();

        for (Account acc : accounts) {
            String tenantId = null;
            String shopName = null;
            String shopSlug = null;
            String roleName = null;

            List<Membership> memberships = membershipRepository.findAllForAccount(acc.getAccountId());
            if (!memberships.isEmpty()) {
                Membership primary = memberships.get(0);
                if (primary.getTenant() != null) {
                    tenantId = primary.getTenant().getTenantId();
                    shopName = primary.getTenant().getName();
                    shopSlug = primary.getTenant().getSlug();
                }
                if (primary.getRoles() != null && !primary.getRoles().isEmpty()) {
                    roleName = primary.getRoles().iterator().next().getName();
                }
            }

            dtoList.add(new AdminUserViewDto(
                    acc.getAccountId(),
                    acc.getEmail(),
                    acc.getDisplayName(),
                    acc.getPhoneNumber(),
                    acc.getStatus() != null ? acc.getStatus().name() : "ACTIVE",
                    acc.isEmailVerified(),
                    acc.getCreatedAt(),
                    acc.getLastLoginAt(),
                    tenantId,
                    shopName,
                    shopSlug,
                    roleName
            ));
        }

        return ResponseEntity.ok(dtoList);
    }

    /** Post Broadcast or Targeted Notification */
    @PostMapping("/notifications")
    public ResponseEntity<Notification> createNotification(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @RequestBody AdminCreateNotificationDto dto) {
        verifyAdminAuth(secret);

        Notification notification = new Notification();
        notification.setTitle(dto.getTitle());
        notification.setMessage(dto.getMessage());
        notification.setImageUrl(dto.getImageUrl());
        notification.setTargetAudience(dto.getTargetAudience() != null ? dto.getTargetAudience() : "ALL");
        notification.setTargetTenantIds(dto.getTargetTenantIds());
        notification.setCreated_date(LocalDate.now());
        notification.setCreated_time(LocalTime.now());
        notification.setCreated_by_name("Admin");

        Notification saved = notificationService.createNotification(notification);
        return ResponseEntity.ok(saved);
    }

    /** List All Notifications */
    @GetMapping("/notifications")
    public ResponseEntity<List<Notification>> getAllNotifications(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);
        return ResponseEntity.ok(notificationRepository.findAllByOrderByIdDesc());
    }

    /** Delete a Notification */
    @DeleteMapping("/notifications/{id}")
    public ResponseEntity<Void> deleteNotification(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @PathVariable Long id) {
        verifyAdminAuth(secret);
        notificationRepository.deleteById(id);
        return ResponseEntity.ok().build();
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

    /** List All Tenants with Activity & Progress Metrics */
    @GetMapping("/tenants")
    public ResponseEntity<List<AdminTenantViewDto>> getAllTenants(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret) {
        verifyAdminAuth(secret);

        List<Tenant> tenants = tenantRepository.findAllByOrderByCreatedAtDesc();
        List<AdminTenantViewDto> dtoList = new ArrayList<>();
        for (Tenant t : tenants) {
            long pCount = 0;
            long sCount = 0;
            BigDecimal sVolume = BigDecimal.ZERO;
            Instant lastAct = t.getCreatedAt();
            long uCount = 0;

            try {
                pCount = TenantContext.runAs(t.getTenantId(), () -> productRepository.countByDeletedFalse());
            } catch (Exception ignored) {
                try {
                    pCount = TenantContext.runAs(t.getTenantId(), () -> productRepository.count());
                } catch (Exception ignored2) {}
            }

            try {
                sCount = TenantContext.runAs(t.getTenantId(), () -> saleRepository.countByDeletedFalse());
            } catch (Exception ignored) {
                try {
                    sCount = TenantContext.runAs(t.getTenantId(), () -> saleRepository.count());
                } catch (Exception ignored2) {}
            }

            try {
                var sales = TenantContext.runAs(t.getTenantId(), () -> saleRepository.findByDeletedFalse());
                if (sales != null) {
                    for (var s : sales) {
                        if (s.getTotalAmount() != null) {
                            sVolume = sVolume.add(s.getTotalAmount());
                        }
                        if (s.getSaleDate() != null) {
                            Instant saleInst = s.getSaleDate().atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
                            if (lastAct == null || saleInst.isAfter(lastAct)) {
                                lastAct = saleInst;
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}

            try {
                uCount = membershipRepository.countByTenant_TenantId(t.getTenantId());
            } catch (Exception ignored) {}

            var dto = new AdminTenantViewDto(
                    t.getTenantId(),
                    t.getName(),
                    t.getSlug(),
                    t.getStatus(),
                    t.getSubscriptionTier(),
                    t.getSubscriptionStatus(),
                    t.getSubscriptionExpiresAt(),
                    t.isProfessional(),
                    t.getCreatedAt()
            );
            dto.setProductCount(pCount);
            dto.setSaleCount(sCount);
            dto.setTotalSalesVolume(sVolume);
            dto.setUserCount(uCount);
            dto.setLastActivityAt(lastAct);
            dtoList.add(dto);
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

    /**
     * Download Sample Product Excel (.xlsx) or CSV template with Bangla headings and sample products.
     */
    @GetMapping("/products/sample-template")
    public ResponseEntity<byte[]> downloadSampleTemplate(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @RequestParam(value = "format", defaultValue = "xlsx") String format) {
        verifyAdminAuth(secret);

        if ("csv".equalsIgnoreCase(format)) {
            byte[] csvBytes = productBulkImportService.generateSampleCsv();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"shopaide_sample_grocery_products.csv\"")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(csvBytes);
        } else {
            byte[] xlsxBytes = productBulkImportService.generateSampleExcel();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"shopaide_sample_grocery_products.xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(xlsxBytes);
        }
    }

    /**
     * Bulk Upload Products for a specific tenant from Excel (.xlsx/.xls) or CSV.
     */
    @PostMapping(value = "/tenants/{tenantId}/products/bulk-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductBulkImportResultDto> bulkUploadProductsForTenant(
            @RequestHeader(value = "X-Admin-Secret", required = false) String secret,
            @PathVariable String tenantId,
            @RequestParam("file") MultipartFile file) {
        verifyAdminAuth(secret);

        if (file == null || file.isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File is required and cannot be empty");
        }

        ProductBulkImportResultDto result = productBulkImportService.importProducts(tenantId, file);
        return ResponseEntity.ok(result);
    }
}
