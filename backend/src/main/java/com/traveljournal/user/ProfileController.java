package com.traveljournal.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users/me")
public class ProfileController {
    private final UserRepository users;
    public ProfileController(UserRepository users) { this.users = users; }
    public record ProfileRequest(@NotBlank @Size(max=100) String displayName, @Size(max=100) String country, @Size(max=500) String bio) {}
    public record ProfileResponse(String id, String email, String displayName, String country, String bio) {
        static ProfileResponse from(User u) { return new ProfileResponse(u.getId().toString(), u.getEmail(), u.getDisplayName(), u.getCountry(), u.getBio()); }
    }
    @GetMapping public ProfileResponse get(Authentication auth) { return ProfileResponse.from(current(auth)); }
    @PatchMapping public ProfileResponse update(@Valid @RequestBody ProfileRequest request, Authentication auth) {
        User user = current(auth); user.updateProfile(request.displayName().trim(), clean(request.country()), clean(request.bio()));
        return ProfileResponse.from(users.save(user));
    }
    private User current(Authentication auth) { return users.findById((UUID) auth.getPrincipal()).orElseThrow(); }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
