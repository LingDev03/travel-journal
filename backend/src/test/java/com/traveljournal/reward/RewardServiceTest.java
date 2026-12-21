package com.traveljournal.reward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.traveljournal.destination.Destination;
import com.traveljournal.destination.DestinationRepository;
import com.traveljournal.user.User;
import com.traveljournal.user.UserRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class RewardServiceTest {
    @Mock UserRepository users;
    @Mock DestinationRepository destinations;
    @Mock DestinationReviewRepository reviews;
    @Mock DestinationReviewMediaRepository media;
    @Mock DestinationCheckinRepository checkins;
    @Mock PearlLedgerRepository ledger;
    @Mock RewardItemRepository items;
    @Mock UserRewardRepository owned;
    @TempDir Path uploads;
    RewardService rewards;
    User user;
    UUID destinationId = UUID.fromString("00000000-0000-4000-8000-000000000001");

    @BeforeEach
    void setUp() {
        rewards = new RewardService(users, destinations, reviews, media, checkins, ledger, items, owned, uploads.toString());
        user = new User("chart-check@example.test", "hash", "Chart Check");
    }

    @Test
    void reviewWithoutPhotoIsRejected() {
        stubPlayer();
        stubDestination();
        when(reviews.findByUserIdAndDestinationId(user.getId(), destinationId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> rewards.submitReview(user.getId(), destinationId, "Một buổi chiều đi bộ quanh Đại Nội.", List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        verify(checkins, never()).save(any());
        verify(ledger, never()).save(any());
    }

    @Test
    void shortReviewIsRejected() {
        stubPlayer();
        stubDestination();
        when(reviews.findByUserIdAndDestinationId(user.getId(), destinationId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> rewards.submitReview(user.getId(), destinationId, "Ngắn quá", List.of(png())))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getReason())
                .isEqualTo("Review must be at least 20 characters");
        verify(ledger, never()).save(any());
    }

    @Test
    void secondReviewDoesNotAwardMorePearls() {
        stubPlayer();
        stubDestination();
        DestinationReview existing = new DestinationReview(user.getId(), destinationId, "Một buổi chiều đi bộ quanh Đại Nội.");
        when(reviews.findByUserIdAndDestinationId(user.getId(), destinationId)).thenReturn(Optional.of(existing));
        when(media.findByReviewIdOrderByCreatedAtAsc(existing.getId())).thenReturn(List.of());
        var result = rewards.submitReview(user.getId(), destinationId, "Một buổi chiều đi bộ quanh Đại Nội.", List.of(png()));
        assertThat(result.pearlsAwarded()).isZero();
        verify(checkins, never()).save(any());
        verify(ledger, never()).save(any());
    }

    @Test
    void purchaseWithoutPearlsIsRejected() {
        stubPlayer();
        RewardItem lotus = mock(RewardItem.class);
        when(lotus.getId()).thenReturn("lotus");
        when(lotus.getCost()).thenReturn(8);
        when(items.findById("lotus")).thenReturn(Optional.of(lotus));
        when(owned.existsByUserIdAndItemId(user.getId(), "lotus")).thenReturn(false);
        assertThatThrownBy(() -> rewards.purchase(user.getId(), "lotus"))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getReason())
                .isEqualTo("Not enough pearls");
        verify(ledger, never()).save(any());
    }

    @Test
    void cannotEquipUnownedAvatar() {
        stubPlayer();
        RewardItem lotus = mock(RewardItem.class);
        when(lotus.getId()).thenReturn("lotus");
        when(lotus.getKind()).thenReturn("AVATAR");
        when(lotus.starter()).thenReturn(false);
        when(items.findById("lotus")).thenReturn(Optional.of(lotus));
        when(owned.existsByUserIdAndItemId(user.getId(), "lotus")).thenReturn(false);
        assertThatThrownBy(() -> rewards.equip(user.getId(), new RewardService.EquipRequest("lotus", "default", null, null)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(error -> ((ResponseStatusException) error).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void publicReviewPhotoCanBeRead() {
        DestinationReviewMedia photo = new DestinationReviewMedia(UUID.randomUUID(), UUID.randomUUID(), "a.png", "a.png", "image/png", 12);
        when(media.findById(photo.getId())).thenReturn(Optional.of(photo));
        assertThat(rewards.requirePhoto(photo.getId()).getId()).isEqualTo(photo.getId());
    }

    @Test
    void publicReviewsIncludeAuthorName() {
        Destination destination = mock(Destination.class);
        when(destinations.findById(destinationId)).thenReturn(Optional.of(destination));
        DestinationReview review = new DestinationReview(user.getId(), destinationId, "Một buổi chiều đi bộ quanh Đại Nội.");
        when(reviews.findByDestinationIdOrderByCreatedAtDesc(eq(destinationId), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(review)));
        when(users.findByIdIn(List.of(user.getId()))).thenReturn(List.of(user));
        when(media.findByReviewIdInOrderByCreatedAtAsc(List.of(review.getId()))).thenReturn(List.of());
        var page = rewards.listPublicReviews(destinationId, 0, 5);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(5);
        assertThat(page.reviews().get(0).authorName()).isEqualTo("Chart Check");
        assertThat(page.reviews().get(0).content()).isEqualTo("Một buổi chiều đi bộ quanh Đại Nội.");
    }

    private void stubPlayer() { when(users.findByIdForUpdate(user.getId())).thenReturn(Optional.of(user)); }
    private void stubDestination() {
        Destination destination = mock(Destination.class);
        when(destinations.findById(destinationId)).thenReturn(Optional.of(destination));
    }
    private MockMultipartFile png() {
        return new MockMultipartFile("file", "hue.png", "image/png", new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0});
    }
}
