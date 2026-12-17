package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.SubscriptionRequestDto;
import com.digitalrangersbd.DeepManage.Dto.SubscriptionStatusDto;
import com.digitalrangersbd.DeepManage.Entity.SubscriptionRequest;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.SubscriptionRequestRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Handles the PROFESSIONAL subscription lifecycle:
 *
 * <ul>
 *   <li>Tenants submit a bKash payment request → status PENDING</li>
 *   <li>Admin approves → tenant upgraded to PROFESSIONAL for 30 days</li>
 *   <li>Admin rejects → tenant enters 5-day cooldown</li>
 *   <li>Nightly expiry check demotes PROFESSIONAL tenants whose window has closed</li>
 * </ul>
 *
 * <p>Base monthly price defaults to ৳249 (1 month ৳249, 6 months ৳219/mo, 12 months ৳199/mo).
 */
@Service
public class SubscriptionService {

    private static final int SUBSCRIPTION_DAYS = 30;
    private static final int COOLDOWN_DAYS = 5;

    /**
     * Monthly price in BDT, read from {@code deepmanage.subscription.price-per-month}.
     * Change the property (or set SUBSCRIPTION_PRICE_PER_MONTH env var) to update
     * the price without a code change.
     */
    @org.springframework.beans.factory.annotation.Value("${deepmanage.subscription.price-per-month:249}")
    private int pricePerMonth;

    /**
     * When true, every tenant is treated as PROFESSIONAL regardless of actual tier.
     * Flip this to true (via SUBSCRIPTION_FORCE_PROFESSIONAL=true env var) to
     * temporarily or permanently disable the free tier for all businesses.
     */
    @org.springframework.beans.factory.annotation.Value("${deepmanage.subscription.force-professional:false}")
    private boolean forceProfessional;

    private final TenantRepository tenantRepository;
    private final SubscriptionRequestRepository requestRepository;

    public SubscriptionService(TenantRepository tenantRepository,
                               SubscriptionRequestRepository requestRepository) {
        this.tenantRepository = tenantRepository;
        this.requestRepository = requestRepository;
    }

    // ── Tenant-facing ─────────────────────────────────────────────────────────

    /**
     * Returns the current subscription status for the calling tenant.
     * Also ticks expired subscriptions lazily — if the subscription window
     * has passed since the last check, it demotes the tenant before responding.
     */
    @Transactional
    public SubscriptionStatusDto getStatus() {
        String tenantId = TenantContext.requireTenantId();
        Tenant tenant = requireTenant(tenantId);
        tickExpiry(tenant);
        return toDto(tenant);
    }

    /**
     * Submits a bKash payment verification request for PROFESSIONAL subscription.
     *
     * <p>Business rules enforced here:
     * <ul>
     *   <li>Cannot submit while another PENDING request is outstanding.</li>
     *   <li>Cannot submit during a 5-day cooldown after rejection or expiry.</li>
     *   <li>Warning is noted in the app; this method trusts that the tenant
     *       has already sent money to the bKash number shown in the app.</li>
     * </ul>
     */
    @Transactional
    public SubscriptionStatusDto submitRequest(SubscriptionRequestDto dto) {
        String tenantId = TenantContext.requireTenantId();
        Tenant tenant = requireTenant(tenantId);
        tickExpiry(tenant);

        // Block if already pending
        if (tenant.getSubscriptionStatus() == SubscriptionStatus.PENDING) {
            throw new IllegalStateException(
                    "You already have a pending subscription request. Please wait for admin review.");
        }

        // Block if in cooldown
        if (tenant.getSubscriptionCooldownUntil() != null
                && tenant.getSubscriptionCooldownUntil().isAfter(Instant.now())) {
            long daysLeft = ChronoUnit.DAYS.between(Instant.now(), tenant.getSubscriptionCooldownUntil()) + 1;
            throw new IllegalStateException(
                    "You cannot submit a new request for " + daysLeft + " more day(s). "
                            + "Please wait for the cooldown period to end.");
        }

        // Create request
        SubscriptionRequest request = new SubscriptionRequest();
        request.setRequestId(UUID.randomUUID().toString());
        request.setTenantId(tenantId);
        request.setBkashSenderNumber(dto.getBkashSenderNumber().trim());
        request.setBkashTransactionRef(
                dto.getBkashTransactionRef() != null ? dto.getBkashTransactionRef().trim() : null);
        request.setAmount(dto.getAmount());
        request.setMonths(dto.getMonths() > 0 ? dto.getMonths() : 1);
        request.setStatus(SubscriptionStatus.PENDING);
        request.setRequestedAt(Instant.now());
        requestRepository.save(request);

        // Mark tenant as pending
        tenant.setSubscriptionStatus(SubscriptionStatus.PENDING);
        tenant.setUpdatedAt(Instant.now());
        tenantRepository.save(tenant);

        return toDto(tenant);
    }

    // ── Admin-facing ──────────────────────────────────────────────────────────

    /**
     * Admin approves a subscription request.
     * Upgrades (or extends, if already active) the tenant to PROFESSIONAL for
     * the requested number of months (12 months = 365 days; otherwise 30 * months).
     */
    @Transactional
    public void approveRequest(String requestId) {
        SubscriptionRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found: " + requestId));

        if (req.getStatus() != SubscriptionStatus.PENDING) {
            throw new IllegalStateException("Request is not in PENDING status.");
        }

        int months = req.getMonths() > 0 ? req.getMonths() : 1;
        long daysToAdd = months == 12 ? 365L : (long) SUBSCRIPTION_DAYS * months;

        Instant now = Instant.now();
        Tenant tenant = requireTenant(req.getTenantId());
        Instant base = (tenant.getSubscriptionTier() == SubscriptionTier.PROFESSIONAL
                && tenant.getSubscriptionExpiresAt() != null
                && tenant.getSubscriptionExpiresAt().isAfter(now))
                ? tenant.getSubscriptionExpiresAt()
                : now;
        Instant expiry = base.plus(daysToAdd, ChronoUnit.DAYS);

        req.setStatus(SubscriptionStatus.ACTIVE);
        req.setReviewedAt(now);
        requestRepository.save(req);

        tenant.setSubscriptionTier(SubscriptionTier.PROFESSIONAL);
        tenant.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        tenant.setSubscriptionExpiresAt(expiry);
        tenant.setSubscriptionReviewedAt(now);
        tenant.setSubscriptionCooldownUntil(null);
        tenant.setUpdatedAt(now);
        tenantRepository.save(tenant);
    }

    /**
     * Admin rejects a subscription request.
     * Starts a 5-day cooldown before the tenant can re-submit. If the tenant
     * still has paid active Pro time remaining from an earlier period, keeps
     * their status ACTIVE instead of revoking existing access.
     */
    @Transactional
    public void rejectRequest(String requestId, String adminNote) {
        SubscriptionRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found: " + requestId));

        if (req.getStatus() != SubscriptionStatus.PENDING) {
            throw new IllegalStateException("Request is not in PENDING status.");
        }

        Instant now = Instant.now();
        Instant cooldown = now.plus(COOLDOWN_DAYS, ChronoUnit.DAYS);

        req.setStatus(SubscriptionStatus.REJECTED);
        req.setAdminNote(adminNote);
        req.setReviewedAt(now);
        requestRepository.save(req);

        Tenant tenant = requireTenant(req.getTenantId());
        boolean stillHasPaidTime = tenant.getSubscriptionTier() == SubscriptionTier.PROFESSIONAL
                && tenant.getSubscriptionExpiresAt() != null
                && tenant.getSubscriptionExpiresAt().isAfter(now);
        tenant.setSubscriptionStatus(stillHasPaidTime ? SubscriptionStatus.ACTIVE : SubscriptionStatus.REJECTED);
        tenant.setSubscriptionReviewedAt(now);
        tenant.setSubscriptionCooldownUntil(cooldown);
        tenant.setUpdatedAt(now);
        tenantRepository.save(tenant);
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    /**
     * Lazily checks whether an ACTIVE subscription window has passed.
     * If so, demotes the tenant to BASIC/EXPIRED immediately.
     * This avoids needing a scheduled job for correctness (the job is still
     * useful to proactively send notifications, but not required for gating).
     */
    private void tickExpiry(Tenant tenant) {
        if (tenant.getSubscriptionStatus() == SubscriptionStatus.ACTIVE
                && tenant.getSubscriptionExpiresAt() != null
                && tenant.getSubscriptionExpiresAt().isBefore(Instant.now())) {

            Instant now = Instant.now();
            tenant.setSubscriptionTier(SubscriptionTier.BASIC);
            tenant.setSubscriptionStatus(SubscriptionStatus.EXPIRED);
            // Start 5-day cooldown so expired users cannot spam retry on the same day
            tenant.setSubscriptionCooldownUntil(now.plus(COOLDOWN_DAYS, ChronoUnit.DAYS));
            tenant.setUpdatedAt(now);
            tenantRepository.save(tenant);
        }
    }

    private Tenant requireTenant(String tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new AuthenticationFailedException("Tenant not found: " + tenantId));
    }

    private SubscriptionStatusDto toDto(Tenant tenant) {
        boolean isPro = forceProfessional || tenant.isProfessional();
        return new SubscriptionStatusDto(
                forceProfessional ? com.digitalrangersbd.DeepManage.Enum.SubscriptionTier.PROFESSIONAL : tenant.getSubscriptionTier(),
                tenant.getSubscriptionStatus(),
                tenant.getSubscriptionExpiresAt(),
                tenant.getSubscriptionCooldownUntil(),
                isPro,
                pricePerMonth
        );
    }
}
