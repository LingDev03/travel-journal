package com.traveljournal.trip;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import com.traveljournal.search.SearchIndexService;
import org.springframework.security.crypto.password.PasswordEncoder;

@RestController @RequestMapping("/api/v1")
public class TripController {
    private final TripRepository trips; private final TripMemberRepository members; private final TripService service; private final UserRepository users; private final SearchIndexService search; private final TripActivityService activityFeed; private final TripDuplicator duplicator; private final PasswordEncoder passwordEncoder;
    public TripController(TripRepository trips, TripMemberRepository members, TripService service, UserRepository users, SearchIndexService search, TripActivityService activityFeed, TripDuplicator duplicator, PasswordEncoder passwordEncoder) { this.trips = trips; this.members = members; this.service = service; this.users = users; this.search = search; this.activityFeed = activityFeed; this.duplicator = duplicator; this.passwordEncoder = passwordEncoder; }
    public record TripRequest(@NotBlank @Size(max=120) String name, @Size(max=2000) String description,
            @NotBlank @Size(max=200) String destination, @NotNull LocalDate startDate, @NotNull LocalDate endDate,
            @NotNull Trip.Type tripType, Trip.Visibility visibility, @DecimalMin("0.00") BigDecimal budget,
            @NotBlank @Pattern(regexp="[A-Za-z]{3}") String currency) {}
    public record TripResponse(String id, String ownerId, String name, String description, String destination,
            LocalDate startDate, LocalDate endDate, Trip.Type tripType, Trip.Visibility visibility, Trip.Status status,
            BigDecimal budget, String currency) {
        static TripResponse from(Trip t) { return new TripResponse(t.getId().toString(), t.getOwnerId().toString(), t.getName(), t.getDescription(), t.getDestination(), t.getStartDate(), t.getEndDate(), t.getTripType(), t.getVisibility(), t.getStatus(), t.getBudget(), t.getCurrency()); }
    }
    public record MemberResponse(String id, String userId, String email, String displayName, String phone, boolean placeholder, String equippedAvatar, String equippedBadge, String equippedFrame, TripMember.Role role, TripMember.Status status) {}
    public record GuestMemberRequest(@NotBlank @Size(max=100) String displayName, @NotBlank @Size(max=30) String phone) {}
    public record InvitationRequest(@Email @NotBlank String email, TripMember.Role role) {}
    public record InvitationResponse(String tripId, String email, TripMember.Role role, String token, String acceptUrl, java.time.Instant expiresAt) {}
    @GetMapping("/trips") public List<TripResponse> list(Authentication auth) {
        return trips.findVisibleTo(userId(auth), TripMember.Status.ACTIVE).stream().map(TripResponse::from).toList();
    }
    @PostMapping("/trips") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public TripResponse create(@Valid @RequestBody TripRequest request, Authentication auth) {
        validateDates(request.startDate(), request.endDate());
        Trip trip = trips.save(new Trip(userId(auth), request.name().trim(), clean(request.description()), request.destination().trim(), request.startDate(), request.endDate(), request.tripType(), request.visibility() == null ? Trip.Visibility.PRIVATE : request.visibility(), request.budget(), request.currency().toUpperCase()));
        members.save(new TripMember(trip.getId(), userId(auth), TripMember.Role.OWNER));
        activityFeed.record(trip.getId(), userId(auth), "TRIP_CREATED", "trip", trip.getId(), java.util.Map.of("name", trip.getName(), "tripType", trip.getTripType().name()));
        search.indexTrip(trip); return TripResponse.from(trip);
    }
    @GetMapping("/trips/{tripId}") public TripResponse get(@PathVariable UUID tripId, Authentication auth) { return TripResponse.from(service.requireTrip(tripId, userId(auth))); }
    @PutMapping("/trips/{tripId}") @Transactional public TripResponse update(@PathVariable UUID tripId, @Valid @RequestBody TripRequest request, Authentication auth) {
        Trip trip = service.requireTrip(tripId, userId(auth)); TripMember actor = service.requireMember(tripId, userId(auth)); service.requireManager(actor);
        if (request.tripType() != trip.getTripType()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip type cannot be changed after creation");
        validateDates(request.startDate(), request.endDate());
        trip.update(request.name().trim(), clean(request.description()), request.destination().trim(), request.startDate(), request.endDate(), request.visibility() == null ? trip.getVisibility() : request.visibility(), request.budget(), request.currency().toUpperCase());
        trips.save(trip); search.indexTrip(trip); activityFeed.record(tripId, userId(auth), "TRIP_UPDATED", "trip", tripId, java.util.Map.of("name", trip.getName())); return TripResponse.from(trip);
    }
    @DeleteMapping("/trips/{tripId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional public void delete(@PathVariable UUID tripId, Authentication auth) {
        Trip trip = service.requireTrip(tripId, userId(auth)); service.requireOwner(service.requireMember(tripId, userId(auth))); trips.delete(trip); search.deleteTrip(tripId);
    }
    @PostMapping("/trips/{tripId}/archive") @Transactional public TripResponse archive(@PathVariable UUID tripId, Authentication auth) {
        Trip trip = service.requireTrip(tripId, userId(auth)); service.requireOwner(service.requireMember(tripId, userId(auth))); trip.archive(); trips.save(trip); search.indexTrip(trip); activityFeed.record(tripId, userId(auth), "TRIP_ARCHIVED", "trip", tripId, java.util.Map.of("name", trip.getName())); return TripResponse.from(trip);
    }
    @PostMapping("/trips/{tripId}/duplicate") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public TripResponse duplicate(@PathVariable UUID tripId, Authentication auth) {
        Trip source = service.requireTrip(tripId, userId(auth));
        Trip copy = duplicator.duplicate(source, userId(auth));
        search.indexTrip(copy);
        return TripResponse.from(copy);
    }
    @GetMapping("/trips/{tripId}/members") public List<MemberResponse> members(@PathVariable UUID tripId, Authentication auth) {
        service.requireTrip(tripId, userId(auth));
        return members.findByTripIdAndStatusOrderByJoinedAtAsc(tripId, TripMember.Status.ACTIVE).stream().map(m -> {
            var user = serviceUser(m.getUserId()); return memberResponse(m, user);
        }).toList();
    }
    @PostMapping("/trips/{tripId}/invitations") @ResponseStatus(HttpStatus.CREATED)
    public InvitationResponse invite(@PathVariable UUID tripId, @Valid @RequestBody InvitationRequest request, Authentication auth) {
        Trip trip = service.requireTrip(tripId, userId(auth)); service.requireManager(service.requireMember(tripId, userId(auth)));
        if (trip.getTripType() != Trip.Type.GROUP) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only group trips can invite members");
        TripMember.Role role = request.role() == null ? TripMember.Role.MEMBER : request.role();
        if (role == TripMember.Role.OWNER) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot invite someone as Owner");
        if (service.requireMember(tripId, userId(auth)).getRole() == TripMember.Role.ADMIN && role == TripMember.Role.ADMIN) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admins cannot invite another admin");
        var result = service.createInvitation(trip, userId(auth), request.email(), role); String path = "/invitations/accept?token=" + result.token();
        activityFeed.record(tripId, userId(auth), "MEMBER_INVITED", "invitation", result.invitation().getId(), java.util.Map.of("email", result.invitation().getEmail(), "role", role.name()));
        return new InvitationResponse(tripId.toString(), result.invitation().getEmail(), role, result.token(), path, result.invitation().getExpiresAt());
    }
    @PostMapping("/trips/{tripId}/members") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public MemberResponse addGuest(@PathVariable UUID tripId, @Valid @RequestBody GuestMemberRequest request, Authentication auth) {
        Trip trip = service.requireTrip(tripId, userId(auth)); service.requireManager(service.requireMember(tripId, userId(auth)));
        if (trip.getTripType() != Trip.Type.GROUP) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only group trips can add members");
        String phone;
        try { phone = User.normalizePhone(request.phone()); }
        catch (IllegalArgumentException invalid) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, invalid.getMessage()); }
        User guest = users.save(User.placeholder(request.displayName().trim(), phone, passwordEncoder.encode(UUID.randomUUID().toString())));
        TripMember member = members.save(new TripMember(tripId, guest.getId(), TripMember.Role.MEMBER));
        activityFeed.record(tripId, userId(auth), "MEMBER_ADDED", "member", guest.getId(), java.util.Map.of("displayName", guest.getDisplayName(), "placeholder", true));
        return memberResponse(member, serviceUser(guest.getId()));
    }
    @DeleteMapping("/trips/{tripId}/members/{memberUserId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID tripId, @PathVariable UUID memberUserId, Authentication auth) {
        TripMember actor = service.requireMember(tripId, userId(auth)); service.requireManager(actor);
        TripMember target = service.requireMember(tripId, memberUserId);
        if (target.getRole() == TripMember.Role.OWNER) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transfer ownership before removing the owner");
        if (actor.getRole() == TripMember.Role.ADMIN && target.getRole() == TripMember.Role.ADMIN) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admins cannot remove another admin");
        target.remove(); members.save(target); activityFeed.record(tripId, userId(auth), "MEMBER_REMOVED", "member", memberUserId, java.util.Map.of("role", target.getRole().name()));
    }
    @PatchMapping("/trips/{tripId}/members/{memberUserId}/role")
    public MemberResponse changeRole(@PathVariable UUID tripId, @PathVariable UUID memberUserId, @Valid @RequestBody RoleRequest request, Authentication auth) {
        TripMember actor = service.requireMember(tripId, userId(auth)); service.requireOwner(actor);
        TripMember target = service.requireMember(tripId, memberUserId);
        if (target.getRole() == TripMember.Role.OWNER || request.role() == TripMember.Role.OWNER) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner role cannot be changed here");
        target.setRole(request.role()); members.save(target); activityFeed.record(tripId, userId(auth), "MEMBER_ROLE_CHANGED", "member", memberUserId, java.util.Map.of("role", request.role().name())); var user = serviceUser(memberUserId);
        return memberResponse(target, user);
    }
    @PostMapping("/trips/{tripId}/leave") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID tripId, Authentication auth) {
        TripMember member = service.requireMember(tripId, userId(auth));
        if (member.getRole() == TripMember.Role.OWNER) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner must transfer ownership before leaving");
        member.leave(); members.save(member); activityFeed.record(tripId, userId(auth), "MEMBER_LEFT", "member", userId(auth), java.util.Map.of());
    }
    public record RoleRequest(@NotNull TripMember.Role role) {}
    @PostMapping("/invitations/{token}/accept") public TripResponse accept(@PathVariable String token, Authentication auth) { return TripResponse.from(service.accept(token, userId(auth))); }
    @PostMapping("/invitations/{token}/decline") @ResponseStatus(HttpStatus.NO_CONTENT) public void decline(@PathVariable String token, Authentication auth) { service.decline(token, userId(auth)); }
    private record SimpleUser(UUID id, String email, String displayName, String phone, boolean placeholder, String equippedAvatar, String equippedBadge, String equippedFrame) {}
    private SimpleUser serviceUser(UUID userId) { var user = users.findById(userId).orElseThrow(); return new SimpleUser(user.getId(), user.getEmail(), user.getDisplayName(), user.getPhone(), user.isPlaceholder(), user.getEquippedAvatar(), user.getEquippedBadge(), user.getEquippedFrame()); }
    private MemberResponse memberResponse(TripMember member, SimpleUser user) { return new MemberResponse(member.getId().toString(), user.id().toString(), user.placeholder() ? "" : user.email(), user.displayName(), user.phone(), user.placeholder(), user.equippedAvatar(), user.equippedBadge(), user.equippedFrame(), member.getRole(), member.getStatus()); }
    private UUID userId(Authentication auth) { return (UUID) auth.getPrincipal(); }
    private void validateDates(LocalDate start, LocalDate end) { if (end.isBefore(start)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date must be on or after start date"); }
    private String clean(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
