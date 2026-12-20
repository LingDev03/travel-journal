package com.traveljournal.trip;

import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TripService {
    private final TripRepository trips; private final TripMemberRepository members;
    private final TripInvitationRepository invitations; private final UserRepository users;
    private final SecureRandom random = new SecureRandom();
    public TripService(TripRepository trips, TripMemberRepository members, TripInvitationRepository invitations, UserRepository users) {
        this.trips = trips; this.members = members; this.invitations = invitations; this.users = users;
    }
    public TripMember requireMember(UUID tripId, UUID userId) {
        return members.findByTripIdAndUserId(tripId, userId).filter(m -> m.getStatus() == TripMember.Status.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }
    public Trip requireTrip(UUID tripId, UUID userId) {
        return trips.findVisibleTrip(tripId, userId, TripMember.Status.ACTIVE).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip not found"));
    }
    public boolean canManage(TripMember member) { return member.getRole() == TripMember.Role.OWNER || member.getRole() == TripMember.Role.ADMIN; }
    public void requireManager(TripMember member) { if (!canManage(member)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Trip manager role required"); }
    public void requireOwner(TripMember member) { if (member.getRole() != TripMember.Role.OWNER) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Trip owner role required"); }
    @Transactional public CreatedInvitation createInvitation(Trip trip, UUID actorId, String email, TripMember.Role role) {
        String normalized = email.trim().toLowerCase();
        if (normalized.equals(users.findById(actorId).orElseThrow().getEmail())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner is already a trip member");
        users.findByEmail(normalized).ifPresent(user -> members.findByTripIdAndUserId(trip.getId(), user.getId())
                .filter(member -> member.getStatus() == TripMember.Status.ACTIVE)
                .ifPresent(member -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a trip member"); }));
        if (invitations.existsByTripIdAndEmailAndStatus(trip.getId(), normalized, TripInvitation.Status.PENDING)) throw new ResponseStatusException(HttpStatus.CONFLICT, "An active invitation already exists");
        byte[] bytes = new byte[32]; random.nextBytes(bytes); String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TripInvitation invitation = invitations.save(new TripInvitation(trip.getId(), normalized, hash(token), role, actorId));
        return new CreatedInvitation(invitation, token);
    }
    @Transactional public Trip accept(String rawToken, UUID userId) {
        TripInvitation invitation = invitation(rawToken);
        User user = users.findById(userId).orElseThrow();
        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invitation was issued to a different email address");
        invitation.accept(); invitations.save(invitation);
        members.findByTripIdAndUserId(invitation.getTripId(), userId)
                .ifPresentOrElse(member -> { member.reactivate(invitation.getRole()); members.save(member); },
                        () -> members.save(new TripMember(invitation.getTripId(), userId, invitation.getRole())));
        return trips.findById(invitation.getTripId()).orElseThrow();
    }
    @Transactional public void decline(String rawToken, UUID userId) {
        TripInvitation invitation = invitation(rawToken); User user = users.findById(userId).orElseThrow();
        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invitation was issued to a different email address");
        invitation.decline(); invitations.save(invitation);
    }
    private TripInvitation invitation(String rawToken) {
        if (rawToken == null || rawToken.length() < 32) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found");
        TripInvitation invite = invitations.findByTokenHash(hash(rawToken)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        if (!invite.isUsable()) throw new ResponseStatusException(HttpStatus.GONE, "Invitation expired or already used");
        return invite;
    }
    private String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException("SHA-256 unavailable", e); }
    }
    public record CreatedInvitation(TripInvitation invitation, String token) {}
}
