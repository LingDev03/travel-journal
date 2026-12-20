package com.traveljournal.journal;

import com.traveljournal.trip.Trip;
import com.traveljournal.trip.TripService;
import com.traveljournal.trip.TripActivityService;
import com.traveljournal.search.SearchIndexService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1")
public class JournalController {
    private final TripService trips; private final JournalEntryRepository entries; private final JournalMediaRepository links; private final MediaRepository media; private final SearchIndexService search; private final TripActivityService activityFeed;
    public JournalController(TripService trips,JournalEntryRepository entries,JournalMediaRepository links,MediaRepository media,SearchIndexService search,TripActivityService activityFeed){this.trips=trips;this.entries=entries;this.links=links;this.media=media;this.search=search;this.activityFeed=activityFeed;}
    public record JournalRequest(@NotBlank @Size(max=160) String title,@NotBlank @Size(max=30000) String content,@NotNull LocalDate entryDate,JournalEntry.Visibility visibility){}
    public record MediaView(String id,String uploadedBy,String fileName,String mimeType,long fileSize,String contentUrl){}
    public record JournalView(String id,String tripId,String authorId,String title,String content,LocalDate entryDate,JournalEntry.Visibility visibility,List<MediaView> photos){}
    @GetMapping("/trips/{tripId}/journal") @Transactional(readOnly=true)
    public List<JournalView> list(@PathVariable UUID tripId,Authentication auth){trips.requireTrip(tripId,uid(auth));return entries.findByTripIdOrderByEntryDateDescCreatedAtDesc(tripId).stream().filter(e->canView(e,uid(auth))).map(this::view).toList();}
    @PostMapping("/trips/{tripId}/journal") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public JournalView create(@PathVariable UUID tripId,@Valid @RequestBody JournalRequest request,Authentication auth){Trip trip=trips.requireTrip(tripId,uid(auth));validDate(trip,request.entryDate());var entry=entries.save(new JournalEntry(tripId,uid(auth),request.title().trim(),request.content().trim(),request.entryDate(),request.visibility()==null?JournalEntry.Visibility.TRIP:request.visibility()));search.indexJournal(entry);if(entry.getVisibility()!=JournalEntry.Visibility.PRIVATE)activityFeed.record(tripId,uid(auth),"JOURNAL_ADDED","journal_entry",entry.getId(),java.util.Map.of("title",entry.getTitle(),"date",entry.getEntryDate().toString()));return view(entry);}
    @GetMapping("/journal/{entryId}") @Transactional(readOnly=true)
    public JournalView get(@PathVariable UUID entryId,Authentication auth){return view(requireVisible(entryId,uid(auth)));}
    @PutMapping("/journal/{entryId}") @Transactional
    public JournalView update(@PathVariable UUID entryId,@Valid @RequestBody JournalRequest request,Authentication auth){var entry=requireVisible(entryId,uid(auth));Trip trip=trips.requireTrip(entry.getTripId(),uid(auth));requireCanEdit(entry,uid(auth));validDate(trip,request.entryDate());entry.update(request.title().trim(),request.content().trim(),request.entryDate(),request.visibility()==null?entry.getVisibility():request.visibility());entries.save(entry);search.indexJournal(entry);if(entry.getVisibility()!=JournalEntry.Visibility.PRIVATE)activityFeed.record(entry.getTripId(),uid(auth),"JOURNAL_UPDATED","journal_entry",entryId,java.util.Map.of("title",entry.getTitle(),"date",entry.getEntryDate().toString()));return view(entry);}
    @DeleteMapping("/journal/{entryId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void delete(@PathVariable UUID entryId,Authentication auth){var entry=requireVisible(entryId,uid(auth));requireCanEdit(entry,uid(auth));if(entry.getVisibility()!=JournalEntry.Visibility.PRIVATE)activityFeed.record(entry.getTripId(),uid(auth),"JOURNAL_DELETED","journal_entry",entryId,java.util.Map.of("title",entry.getTitle()));entries.delete(entry);search.deleteJournal(entryId);}
    @PostMapping("/journal/{entryId}/media/{mediaId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void attach(@PathVariable UUID entryId,@PathVariable UUID mediaId,Authentication auth){var entry=requireVisible(entryId,uid(auth));requireCanEdit(entry,uid(auth));var photo=media.findByIdAndTripId(mediaId,entry.getTripId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Photo not found"));if(!links.existsByJournalEntryIdAndMediaId(entryId,mediaId)){links.save(new JournalMedia(entryId,photo.getId(),links.findByJournalEntryIdOrderBySortOrderAsc(entryId).size()));if(entry.getVisibility()!=JournalEntry.Visibility.PRIVATE)activityFeed.record(entry.getTripId(),uid(auth),"PHOTO_ATTACHED","journal_entry",entryId,java.util.Map.of("fileName",photo.getFileName()));}}
    @DeleteMapping("/journal/{entryId}/media/{mediaId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void detach(@PathVariable UUID entryId,@PathVariable UUID mediaId,Authentication auth){var entry=requireVisible(entryId,uid(auth));requireCanEdit(entry,uid(auth));links.deleteByJournalEntryIdAndMediaId(entryId,mediaId);if(entry.getVisibility()!=JournalEntry.Visibility.PRIVATE)activityFeed.record(entry.getTripId(),uid(auth),"PHOTO_DETACHED","journal_entry",entryId,java.util.Map.of("mediaId",mediaId.toString()));}
    JournalEntry requireVisible(UUID id,UUID actor){var entry=entries.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Journal entry not found"));trips.requireTrip(entry.getTripId(),actor);if(!canView(entry,actor))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Journal entry not found");return entry;}
    boolean canView(JournalEntry entry,UUID actor){return entry.getVisibility()!=JournalEntry.Visibility.PRIVATE||entry.getAuthorId().equals(actor);}
    void requireCanEdit(JournalEntry entry,UUID actor){if(!entry.getAuthorId().equals(actor))trips.requireManager(trips.requireMember(entry.getTripId(),actor));}
    private JournalView view(JournalEntry entry){var photos=links.findByJournalEntryIdOrderBySortOrderAsc(entry.getId()).stream().map(link->media.findById(link.getMediaId()).map(m->new MediaView(m.getId().toString(),m.getUploadedBy().toString(),m.getFileName(),m.getMimeType(),m.getFileSize(),"/api/v1/media/"+m.getId()+"/content")).orElse(null)).filter(java.util.Objects::nonNull).toList();return new JournalView(entry.getId().toString(),entry.getTripId().toString(),entry.getAuthorId().toString(),entry.getTitle(),entry.getContent(),entry.getEntryDate(),entry.getVisibility(),photos);}
    private void validDate(Trip trip,LocalDate date){if(date.isBefore(trip.getStartDate())||date.isAfter(trip.getEndDate()))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Journal date must be within trip dates");}
    private UUID uid(Authentication auth){return(UUID)auth.getPrincipal();}
}
