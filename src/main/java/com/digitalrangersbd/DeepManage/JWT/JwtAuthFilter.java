package com.digitalrangersbd.DeepManage.JWT;

import com.digitalrangersbd.DeepManage.Controller.UserController;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Entity.User;
import java.util.stream.Collectors;
import java.util.List;
import java.util.ArrayList;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        try{
            String authHeader =  request.getHeader("Authorization");
            if(authHeader != null && authHeader.startsWith("Bearer ")){
                String token = authHeader.substring(7);

                if(jwtService.isTokenValid(token)){
                    String username = jwtService.extractUsername(token);
                    String userId = jwtService.extractUserId(token);


                    //Storing user id here from jwt token
                    UserContext.setUserId(userId);

                    List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                    userRepository.findByIdWithPermissions(userId).ifPresent(user -> {
                        if (user.getRole() != null) {
                            user.getRole().forEach(role -> {
                                if (role.getPermission() != null) {
                                    role.getPermission().forEach(permission -> 
                                        authorities.add(new SimpleGrantedAuthority(permission.name()))
                                    );
                                }
                            });
                        }
                    });

                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(username, null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }

            filterChain.doFilter(request, response);

        } finally {
            UserContext.clear();
        }
    }
}

