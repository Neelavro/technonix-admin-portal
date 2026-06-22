package com.example.platform_admin.service;

import com.example.platform_admin.config.EntityNotFoundException;
import com.example.platform_admin.dto.LoginRequest;
import com.example.platform_admin.dto.LoginResponse;
import com.example.platform_admin.entity.PlatformAdmin;
import com.example.platform_admin.entity.PlatformAdminRole;
import com.example.platform_admin.repository.PlatformAdminRepository;
import com.example.platform_admin.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PlatformAdminAuthService implements UserDetailsService {

    private final PlatformAdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // 15 minutes in seconds
    private static final long EXPIRES_IN = 15 * 60L;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        PlatformAdmin admin = adminRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Admin not found: " + username));
        return User.withUsername(admin.getUsername())
                .password(admin.getPasswordHash())
                .roles(admin.getRole().name())
                .build();
    }

    public LoginResponse login(LoginRequest request, String ipAddress) {
        PlatformAdmin admin = adminRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new EntityNotFoundException("Invalid username or password"));

        if (!Boolean.TRUE.equals(admin.getIsActive())) {
            throw new RuntimeException("Account is disabled");
        }

        if (!passwordEncoder.matches(request.getPassword(), admin.getPasswordHash())) {
            throw new EntityNotFoundException("Invalid username or password");
        }

        admin.setLastLoginAt(LocalDateTime.now());
        admin.setLastLoginIp(ipAddress);
        adminRepository.save(admin);

        String token = jwtUtil.generateToken(admin);
        return new LoginResponse(token, admin.getUsername(), admin.getRole().name(), EXPIRES_IN);
    }

    public PlatformAdmin createAdmin(String username, String email, String password, PlatformAdminRole role) {
        if (adminRepository.existsByUsername(username)) {
            throw new RuntimeException("Username already exists: " + username);
        }
        if (adminRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }
        PlatformAdmin admin = new PlatformAdmin();
        admin.setUsername(username);
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setRole(role);
        admin.setIsActive(true);
        return adminRepository.save(admin);
    }
}
