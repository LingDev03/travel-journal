package com.traveljournal.search;

import com.traveljournal.trip.TripMember;
import com.traveljournal.trip.TripMemberRepository;
import com.traveljournal.trip.TripService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController @RequestMapping("/api/v1/search")
public class SearchController {
    private final SearchIndexService search; private final TripMemberRepository members; private final TripService trips;
    public SearchController(SearchIndexService search,TripMemberRepository members,TripService trips){this.search=search;this.members=members;this.trips=trips;}
    @GetMapping public SearchIndexService.Page find(@RequestParam String q,@RequestParam(required=false) UUID tripId,
            @RequestParam(required=false) List<String> types,@RequestParam(defaultValue="0") @Min(0) @Max(10000) int page,
            @RequestParam(defaultValue="10") @Min(1) @Max(50) int size,@RequestParam(defaultValue="relevance") String sort,Authentication auth){
        if(!List.of("relevance","date","name").contains(sort.toLowerCase())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Sort must be relevance, date, or name");
        UUID userId=(UUID)auth.getPrincipal();List<UUID> tripIds;
        if(tripId!=null){trips.requireTrip(tripId,userId);tripIds=List.of(tripId);}else tripIds=members.findByUserIdAndStatus(userId,TripMember.Status.ACTIVE).stream().map(TripMember::getTripId).distinct().toList();
        if(q==null||q.isBlank())return new SearchIndexService.Page(List.of(),0,page,size);
        var cleaned=types==null?List.<String>of():types.stream().map(String::trim).filter(s->List.of("trip","location","activity","journal").contains(s.toLowerCase())).map(String::toLowerCase).distinct().toList();
        return search.search(q.trim(),tripIds,userId,cleaned,page,size,sort);
    }
}
