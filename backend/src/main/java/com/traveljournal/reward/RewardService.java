package com.traveljournal.reward;

import com.traveljournal.destination.Destination;
import com.traveljournal.destination.DestinationRepository;
import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RewardService {
    static final int MIN_REVIEW = 20;
    static final int CHECKIN_PEARLS = 1;
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/webp", "webp", "image/gif", "gif");
    private final UserRepository users;
    private final DestinationRepository destinations;
    private final DestinationReviewRepository reviews;
    private final DestinationReviewMediaRepository media;
    private final DestinationCheckinRepository checkins;
    private final PearlLedgerRepository ledger;
    private final RewardItemRepository items;
    private final UserRewardRepository owned;
    private final Path root;

    public RewardService(UserRepository users, DestinationRepository destinations, DestinationReviewRepository reviews,
                         DestinationReviewMediaRepository media, DestinationCheckinRepository checkins, PearlLedgerRepository ledger,
                         RewardItemRepository items, UserRewardRepository owned, @Value("${app.media-directory:./uploads}") String directory) {
        this.users = users; this.destinations = destinations; this.reviews = reviews; this.media = media; this.checkins = checkins;
        this.ledger = ledger; this.items = items; this.owned = owned; this.root = Path.of(directory).toAbsolutePath().normalize();
    }

    public record PhotoView(String id, String fileName, String mimeType, long fileSize, String contentUrl) {}
    public record ReviewView(String id, String destinationId, String content, List<PhotoView> photos) {}
    public record PublicReviewView(String id, String destinationId, String authorName, String content, String createdAt, List<PhotoView> photos) {}
    public record PublicReviewPage(long total, int page, int size, List<PublicReviewView> reviews) {}
    public record RewardResult(int pearlsAwarded, int pearlBalance, List<String> newlyUnlocked, ReviewView review) {}
    public record CheckinView(String destinationId, String name, String city, String createdAt) {}
    public record ItemView(String id, String kind, String name, int cost, Integer unlockCheckins, String assetKey, boolean owned, boolean equipped) {}
    public record RewardsMe(int pearlBalance, long completedCount, List<CheckinView> checkins, List<ItemView> items,
                            String equippedAvatar, String equippedTheme, String equippedBadge, String equippedFrame) {}
    public record EquipRequest(String avatar, String theme, String badge, String frame) {}

    @Transactional
    public RewardResult submitReview(UUID userId, UUID destinationId, String content, List<MultipartFile> files) {
        User user = lockPlayer(userId);
        destinations.findById(destinationId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Destination not found"));
        var existing = reviews.findByUserIdAndDestinationId(userId, destinationId);
        if (existing.isPresent()) return existingResult(user, existing.get());
        String text = content == null ? "" : content.trim();
        if (text.length() < MIN_REVIEW) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review must be at least 20 characters");
        if (text.length() > 2000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review is too long");
        List<MultipartFile> photos = files == null ? List.of() : files.stream().filter(file -> file != null && !file.isEmpty()).toList();
        if (photos.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review must include at least one photo");
        if (photos.size() > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review can include at most 5 photos");
        DestinationReview review;
        try { review = reviews.save(new DestinationReview(userId, destinationId, text)); }
        catch (DataIntegrityViolationException duplicate) {
            return existingResult(user, reviews.findByUserIdAndDestinationId(userId, destinationId).orElseThrow());
        }
        List<Path> written = new ArrayList<>();
        try {
            Files.createDirectories(root);
            for (MultipartFile file : photos) written.add(storePhoto(review, userId, file));
        } catch (ResponseStatusException error) {
            written.forEach(this::deleteQuietly); throw error;
        } catch (IOException error) {
            written.forEach(this::deleteQuietly);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Photo upload failed", error);
        }
        if (!checkins.existsByUserIdAndDestinationId(userId, destinationId)) {
            checkins.save(new DestinationCheckin(userId, destinationId, review.getId()));
            user.addPearls(CHECKIN_PEARLS);
            ledger.save(new PearlLedger(userId, CHECKIN_PEARLS, "CHECKIN", destinationId.toString()));
            users.save(user);
            List<String> unlocked = grantMilestones(userId, checkins.countByUserId(userId));
            return new RewardResult(CHECKIN_PEARLS, user.getPearlBalance(), unlocked, view(review));
        }
        return new RewardResult(0, user.getPearlBalance(), List.of(), view(review));
    }

    @Transactional(readOnly = true)
    public ReviewView myReview(UUID userId, UUID destinationId) {
        requirePlayer(userId);
        DestinationReview review = reviews.findByUserIdAndDestinationId(userId, destinationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        return view(review);
    }

    @Transactional(readOnly = true)
    public PublicReviewPage listPublicReviews(UUID destinationId, int page, int size) {
        destinations.findById(destinationId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Destination not found"));
        if (page < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be zero or greater");
        if (size < 1 || size > 20) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Size must be between 1 and 20");
        var result = reviews.findByDestinationIdOrderByCreatedAtDesc(destinationId, PageRequest.of(page, size));
        List<DestinationReview> rows = result.getContent();
        if (rows.isEmpty()) return new PublicReviewPage(result.getTotalElements(), page, size, List.of());
        Map<UUID, User> authors = users.findByIdIn(rows.stream().map(DestinationReview::getUserId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, author -> author));
        Map<UUID, List<DestinationReviewMedia>> photos = media.findByReviewIdInOrderByCreatedAtAsc(rows.stream().map(DestinationReview::getId).toList())
                .stream().collect(Collectors.groupingBy(DestinationReviewMedia::getReviewId));
        List<PublicReviewView> views = rows.stream().map(review -> {
            User author = authors.get(review.getUserId());
            return new PublicReviewView(review.getId().toString(), review.getDestinationId().toString(),
                    author == null ? "Người dùng" : author.getDisplayName(), review.getContent(), review.getCreatedAt().toString(),
                    photos.getOrDefault(review.getId(), List.of()).stream().map(this::publicPhoto).toList());
        }).toList();
        return new PublicReviewPage(result.getTotalElements(), page, size, views);
    }

    @Transactional(readOnly = true)
    public DestinationReviewMedia requirePhoto(UUID mediaId) {
        return media.findById(mediaId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found"));
    }

    public Path photoPath(DestinationReviewMedia photo) {
        Path path = root.resolve(photo.getStorageKey()).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo file not found");
        return path;
    }

    @Transactional
    public RewardsMe me(UUID userId) {
        User user = requirePlayer(userId);
        grantMilestones(userId, checkins.countByUserId(userId));
        return snapshot(user);
    }

    @Transactional
    public RewardsMe purchase(UUID userId, String itemId) {
        User user = lockPlayer(userId);
        RewardItem item = items.findById(itemId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reward not found"));
        if (item.getCost() <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This reward is not for sale");
        if (owns(userId, item)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Reward already owned");
        try { user.spendPearls(item.getCost()); }
        catch (IllegalArgumentException poor) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not enough pearls"); }
        users.save(user);
        owned.save(new UserReward(userId, item.getId()));
        ledger.save(new PearlLedger(userId, -item.getCost(), "PURCHASE", item.getId()));
        return snapshot(user);
    }

    @Transactional
    public RewardsMe equip(UUID userId, EquipRequest request) {
        User user = lockPlayer(userId);
        String avatar = requiredEquip(request.avatar(), "letter");
        String theme = requiredEquip(request.theme(), "default");
        String badge = blankToNull(request.badge());
        String frame = blankToNull(request.frame());
        requireOwned(userId, avatar, "AVATAR");
        requireOwned(userId, theme, "THEME");
        if (badge != null) requireOwned(userId, badge, "BADGE");
        if (frame != null) requireOwned(userId, frame, "FRAME");
        user.equip(avatar, theme, badge, frame);
        users.save(user);
        return snapshot(user);
    }

    private RewardResult existingResult(User user, DestinationReview review) {
        return new RewardResult(0, user.getPearlBalance(), List.of(), view(review));
    }

    private Path storePhoto(DestinationReview review, UUID userId, MultipartFile file) throws IOException {
        if (file.getSize() > MAX_BYTES) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Photo must be between 1 byte and 10 MB");
        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        String extension = EXTENSIONS.get(mime);
        if (extension == null) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Only JPEG, PNG, WebP, and GIF images are accepted");
        try (var stream = file.getInputStream()) {
            if (!validImageHeader(stream.readNBytes(12), mime)) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Image content does not match its file type");
        }
        String key = UUID.randomUUID() + "." + extension;
        String name = file.getOriginalFilename() == null ? "photo." + extension : Path.of(file.getOriginalFilename()).getFileName().toString();
        Path destination = root.resolve(key).normalize();
        if (!destination.startsWith(root)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        file.transferTo(destination);
        media.save(new DestinationReviewMedia(review.getId(), userId, key, name, mime, file.getSize()));
        return destination;
    }

    private List<String> grantMilestones(UUID userId, long completed) {
        List<String> unlocked = new ArrayList<>();
        for (RewardItem item : items.findByUnlockCheckinsLessThanEqual((int) completed)) {
            if (item.getUnlockCheckins() != null && !owned.existsByUserIdAndItemId(userId, item.getId())) {
                owned.save(new UserReward(userId, item.getId()));
                unlocked.add(item.getId());
            }
        }
        return unlocked;
    }

    private RewardsMe snapshot(User user) {
        UUID userId = user.getId();
        Set<String> ownedIds = owned.findByUserId(userId).stream().map(UserReward::getItemId).collect(Collectors.toSet());
        List<DestinationCheckin> rows = checkins.findByUserIdOrderByCreatedAtDesc(userId);
        Map<UUID, Destination> places = destinations.findByIdInOrderByCountryAscCityAscNameAsc(rows.stream().map(DestinationCheckin::getDestinationId).toList())
                .stream().collect(Collectors.toMap(Destination::getId, place -> place));
        List<CheckinView> completed = rows.stream().map(row -> {
            Destination place = places.get(row.getDestinationId());
            return new CheckinView(row.getDestinationId().toString(), place == null ? "" : place.getName(), place == null ? "" : place.getCity(), row.getCreatedAt().toString());
        }).toList();
        List<ItemView> catalog = items.findAllByOrderByKindAscCostAscNameAsc().stream().map(item -> new ItemView(
                item.getId(), item.getKind(), item.getName(), item.getCost(), item.getUnlockCheckins(), item.getAssetKey(),
                item.starter() || ownedIds.contains(item.getId()), equipped(user, item))).toList();
        return new RewardsMe(user.getPearlBalance(), rows.size(), completed, catalog, user.getEquippedAvatar(), user.getEquippedTheme(), user.getEquippedBadge(), user.getEquippedFrame());
    }

    private boolean equipped(User user, RewardItem item) {
        return switch (item.getKind()) {
            case "AVATAR" -> item.getId().equals(user.getEquippedAvatar());
            case "THEME" -> item.getId().equals(user.getEquippedTheme());
            case "BADGE" -> item.getId().equals(user.getEquippedBadge());
            case "FRAME" -> item.getId().equals(user.getEquippedFrame());
            default -> false;
        };
    }

    private void requireOwned(UUID userId, String itemId, String kind) {
        RewardItem item = items.findById(itemId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reward not found"));
        if (!kind.equals(item.getKind())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reward kind does not match");
        if (!owns(userId, item)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Reward is not owned");
    }

    private boolean owns(UUID userId, RewardItem item) { return item.starter() || owned.existsByUserIdAndItemId(userId, item.getId()); }

    private ReviewView view(DestinationReview review) {
        List<PhotoView> photos = media.findByReviewIdOrderByCreatedAtAsc(review.getId()).stream()
                .map(this::publicPhoto)
                .toList();
        return new ReviewView(review.getId().toString(), review.getDestinationId().toString(), review.getContent(), photos);
    }

    private PhotoView publicPhoto(DestinationReviewMedia photo) {
        return new PhotoView(photo.getId().toString(), photo.getFileName(), photo.getMimeType(), photo.getFileSize(),
                "/api/v1/discovery/destination-review-media/" + photo.getId() + "/content");
    }

    private User lockPlayer(UUID userId) {
        User user = users.findByIdForUpdate(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
        if (user.isPlaceholder()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Placeholder accounts cannot earn rewards");
        return user;
    }

    private User requirePlayer(UUID userId) {
        User user = users.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
        if (user.isPlaceholder()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Placeholder accounts cannot earn rewards");
        return user;
    }

    private String requiredEquip(String value, String fallback) { return value == null || value.isBlank() ? fallback : value.trim(); }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private void deleteQuietly(Path path) { try { Files.deleteIfExists(path); } catch (IOException ignored) {} }
    static boolean validImageHeader(byte[] b, String mime) {
        return switch (mime) {
            case "image/png" -> b.length >= 8 && (b[0] & 255) == 0x89 && b[1] == 0x50 && b[2] == 0x4e && b[3] == 0x47;
            case "image/jpeg" -> b.length >= 3 && (b[0] & 255) == 0xff && (b[1] & 255) == 0xd8 && (b[2] & 255) == 0xff;
            case "image/gif" -> b.length >= 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8';
            case "image/webp" -> b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            default -> false;
        };
    }
}
