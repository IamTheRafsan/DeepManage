package com.digitalrangersbd.DeepManage.JWT;

import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Enum.TokenType;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Establishes who is calling and, critically, <em>which business they are
 * calling as</em>.
 *
 * <p>Binding the tenant here is what makes the rest of the application safe by
 * default: {@code @TenantId} on {@code BaseEntity} filters every query against
 * whatever {@link TenantContext} holds, so if this filter gets it wrong, every
 * downstream query is wrong in the same direction.
 *
 * <p>Ordering inside this filter is load-bearing. The tenant must be bound
 * <em>before</em> the membership's roles are read, because {@code Role} is
 * itself tenant-scoped — read them first and the filter would see none.
 *
 * <p>Membership is re-checked on every request rather than trusted from the
 * token. The token is signed and therefore not forgeable, but it is still a
 * snapshot: without this check, removing someone from a business would not take
 * effect until their access token expired.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final MembershipRepository membershipRepository;

    public JwtAuthFilter(JwtService jwtService, MembershipRepository membershipRepository) {
        this.jwtService = jwtService;
        this.membershipRepository = membershipRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {
        try {
            authenticate(request);
            filterChain.doFilter(request, response);
        } finally {
            // Cleared together, in a finally, because these are ThreadLocals on a
            // pooled thread. Leaking either one would hand the next request on
            // this thread the previous caller's identity and business.
            UserContext.clear();
            TenantContext.clear();
        }
    }

    private void authenticate(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return;
        }
        String token = authHeader.substring(7);

        // Only ACCESS tokens reach the API. A refresh token, or the short-lived
        // token issued before a business has been chosen, must not authenticate
        // a business request.
        if (!jwtService.isTokenOfType(token, TokenType.ACCESS)) {
            return;
        }

        String accountId = jwtService.extractAccountId(token);
        String tenantId = jwtService.extractTenantId(token);
        if (isBlank(accountId) || isBlank(tenantId)) {
            return;
        }

        // Bind the tenant first: the membership lookup below fetches Role, which
        // is tenant-scoped and would come back empty otherwise.
        TenantContext.setTenantId(tenantId);

        Optional<Membership> membership =
                membershipRepository.findForAccountAndTenant(accountId, tenantId);

        // Covers a revoked membership, a disabled account's business, and a
        // suspended or closed tenant. Leaving the SecurityContext unauthenticated
        // makes Spring Security reject the request.
        if (membership.isEmpty() || !membership.get().isUsable()) {
            TenantContext.clear();
            return;
        }

        Membership active = membership.get();

        // Audit columns across the application read this, and every existing
        // foreign key points at User, so attribution stays on the tenant-local
        // User row rather than the platform-level Account.
        UserContext.setUserId(active.getUserId());

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                        jwtService.extractUsername(token),
                        null,
                        authoritiesOf(active));
        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    /** Permissions granted by this membership's roles, within this business only. */
    private List<SimpleGrantedAuthority> authoritiesOf(Membership membership) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        membership.getRoles().forEach(role -> {
            if (role.getPermission() != null) {
                role.getPermission().forEach(permission ->
                        authorities.add(new SimpleGrantedAuthority(permission.name())));
            }
        });
        return authorities;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
