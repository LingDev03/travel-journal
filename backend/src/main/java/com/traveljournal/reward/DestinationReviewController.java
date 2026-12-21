package com.traveljournal.reward;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/v1")
public class DestinationReviewController {
    private final RewardService rewards;
    public DestinationReviewController(RewardService rewards) { this.rewards = rewards; }

    @PostMapping(value = "/destinations/{destinationId}/reviews", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public RewardService.RewardResult submit(@PathVariable UUID destinationId, @RequestParam String content,
                                             @RequestParam(value = "file", required = false) List<MultipartFile> files, Authentication auth) {
        return rewards.submitReview(uid(auth), destinationId, content, files);
    }

    @GetMapping("/destinations/{destinationId}/reviews/me")
    public RewardService.ReviewView mine(@PathVariable UUID destinationId, Authentication auth) {
        return rewards.myReview(uid(auth), destinationId);
    }

    @GetMapping("/discovery/destinations/{destinationId}/reviews")
    public RewardService.PublicReviewPage list(@PathVariable UUID destinationId,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "5") int size) {
        return rewards.listPublicReviews(destinationId, page, size);
    }

    @GetMapping("/destination-review-media/{mediaId}/content")
    public ResponseEntity<Resource> content(@PathVariable UUID mediaId) {
        return photo(rewards.requirePhoto(mediaId));
    }

    @GetMapping("/discovery/destination-review-media/{mediaId}/content")
    public ResponseEntity<Resource> publicContent(@PathVariable UUID mediaId) {
        return photo(rewards.requirePhoto(mediaId));
    }

    private ResponseEntity<Resource> photo(DestinationReviewMedia photo) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(photo.getFileName(), StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(rewards.photoPath(photo)));
    }

    private UUID uid(Authentication auth) { return (UUID) auth.getPrincipal(); }
}
