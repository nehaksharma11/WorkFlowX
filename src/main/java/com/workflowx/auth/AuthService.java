package com.workflowx.auth;

import com.workflowx.common.exception.DuplicateResourceException;
import com.workflowx.common.exception.ResourceNotFoundException;
import com.workflowx.department.Department;
import com.workflowx.department.DepartmentRepository;
import com.workflowx.employee.Employee;
import com.workflowx.employee.EmployeeRepository;
import com.workflowx.employee.EmployeeStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {
    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final long tokenTtlSeconds;

    public AuthService(UserAccountRepository users,
                       RoleRepository roles,
                       EmployeeRepository employees,
                       DepartmentRepository departments,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtEncoder jwtEncoder,
                       @Value("${security.jwt.ttl-seconds:900}") long tokenTtlSeconds) {
        this.users = users;
        this.roles = roles;
        this.employees = employees;
        this.departments = departments;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        if (tokenTtlSeconds <= 0) {
            throw new IllegalArgumentException("JWT access-token TTL must be positive");
        }
        this.tokenTtlSeconds = tokenTtlSeconds;
    }

    @Transactional
    public AuthResponse register(AuthRegisterRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException();
        }
        String email = request.email().trim().toLowerCase();
        String employeeNumber = request.employeeNumber().trim();

        if (users.existsByEmailIgnoreCase(email) || employees.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email already exists");
        }
        if (employees.existsByEmployeeNumberIgnoreCase(employeeNumber)) {
            throw new DuplicateResourceException("Employee number already exists");
        }

        Department department = departments.findById(request.departmentId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Department not found: " + request.departmentId()));
        Role employeeRole = roles.findByName(RoleName.EMPLOYEE)
                .orElseThrow(() -> new IllegalStateException("EMPLOYEE role is not configured"));
        Employee employee = employees.save(new Employee(
                employeeNumber,
                request.firstName().trim(),
                request.lastName().trim(),
                email,
                EmployeeStatus.ACTIVE,
                department,
                null
        ));
        UserAccount account = users.save(new UserAccount(
                email, passwordEncoder.encode(request.password()), employee, employeeRole
        ));

        return tokenResponse(account);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthLoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException();
        }
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.email().trim().toLowerCase(), request.password()));
        } catch (AuthenticationException ex) {
            throw new InvalidCredentialsException();
        }
        return tokenResponse(authentication);
    }

    private AuthResponse tokenResponse(UserAccount account) {
        Set<String> roleNames = account.getRoles().stream()
                .map(role -> role.getName().name())
                .collect(Collectors.toUnmodifiableSet());
        return tokenResponse(account.getEmail(), roleNames);
    }

    private AuthResponse tokenResponse(Authentication authentication) {
        Set<String> roleNames = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .collect(Collectors.toUnmodifiableSet());
        return tokenResponse(authentication.getName(), roleNames);
    }

    private AuthResponse tokenResponse(String email, Set<String> roleNames) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(tokenTtlSeconds);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("workflowx")
                .subject(email)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", roleNames)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims))
                .getTokenValue();
        return new AuthResponse(token, "Bearer", tokenTtlSeconds, email, roleNames);
    }
}
