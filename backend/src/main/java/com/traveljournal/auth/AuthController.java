package com.traveljournal.auth;

import com.traveljournal.security.JwtService;
import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final UserRepository users; private final PasswordEncoder passwordEncoder; private final JwtService jwtService;
    public AuthController(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users; this.passwordEncoder = passwordEncoder; this.jwtService = jwtService;
    }
    public record RegisterRequest(@Email @NotBlank String email, @NotBlank @Size(min=10, max=72) String password, @NotBlank @Size(max=100) String displayName) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record AuthResponse(String token, String tokenType, UserResponse user) {}
    public record UserResponse(String id, String email, String displayName, String country, String bio, String phone, String equippedAvatar, String equippedTheme, String equippedBadge, String equippedFrame) {
        static UserResponse from(User u) { return new UserResponse(u.getId().toString(), u.getEmail(), u.getDisplayName(), u.getCountry(), u.getBio(), u.getPhone(), u.getEquippedAvatar(), u.getEquippedTheme(), u.getEquippedBadge(), u.getEquippedFrame()); }
    }
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmail(email)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
        User user = users.save(new User(email, passwordEncoder.encode(request.password()), request.displayName().trim()));
        return response(user);
    }
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        User user = users.findByEmail(request.email().trim().toLowerCase()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (user.isPlaceholder() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        return response(user);
    }
    private AuthResponse response(User user) { return new AuthResponse(jwtService.issue(user.getId(), user.getEmail()), "Bearer", UserResponse.from(user)); }
}
