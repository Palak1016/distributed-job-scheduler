package com.example.scheduler.service;

import com.example.scheduler.api.dto.AuthDtos;
import com.example.scheduler.api.error.ApiException;
import com.example.scheduler.config.JwtService;
import com.example.scheduler.config.UserPrincipal;
import com.example.scheduler.domain.Organization;
import com.example.scheduler.domain.OrganizationMember;
import com.example.scheduler.domain.UserEntity;
import com.example.scheduler.domain.enums.MemberRole;
import com.example.scheduler.repository.OrganizationMemberRepository;
import com.example.scheduler.repository.OrganizationRepository;
import com.example.scheduler.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       OrganizationRepository organizationRepository,
                       OrganizationMemberRepository memberRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Email is already registered");
        }

        UserEntity user = new UserEntity();
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user = userRepository.save(user);

        String organizationName = request.organizationName() == null || request.organizationName().isBlank()
                ? user.getDisplayName() + " Workspace"
                : request.organizationName().trim();
        Organization organization = new Organization();
        organization.setName(organizationName);
        organization.setSlug(uniqueSlug(organizationName));
        organization.setCreatedBy(user);
        organization = organizationRepository.save(organization);

        OrganizationMember member = new OrganizationMember();
        member.setOrganization(organization);
        member.setUser(user);
        member.setRole(MemberRole.OWNER);
        memberRepository.save(member);

        return toAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        UserEntity user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        return toAuthResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse me(UserEntity user) {
        return toAuthResponse(user);
    }

    private AuthDtos.AuthResponse toAuthResponse(UserEntity user) {
        UserPrincipal principal = new UserPrincipal(user);
        List<AuthDtos.OrganizationResponse> organizations = memberRepository.findByUserId(user.getId()).stream()
                .map(member -> new AuthDtos.OrganizationResponse(
                        member.getOrganization().getId(),
                        member.getOrganization().getName(),
                        member.getOrganization().getSlug(),
                        member.getRole().name()
                ))
                .toList();
        return new AuthDtos.AuthResponse(
                jwtService.generateToken(principal),
                new AuthDtos.UserResponse(user.getId(), user.getEmail(), user.getDisplayName()),
                organizations
        );
    }

    private String uniqueSlug(String value) {
        String base = value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (base.isBlank()) {
            base = "organization";
        }
        String candidate = base;
        int suffix = 2;
        while (organizationRepository.existsBySlug(candidate)) {
            candidate = base + "-" + suffix;
            suffix++;
        }
        return candidate;
    }
}
