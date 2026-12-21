package com.traveljournal.graphql;

import com.traveljournal.expense.ExpenseRepository;
import com.traveljournal.destination.Destination;
import com.traveljournal.destination.DestinationController;
import com.traveljournal.geography.VietnamScope;
import com.traveljournal.destination.DestinationFavorite;
import com.traveljournal.destination.DestinationFavoriteRepository;
import com.traveljournal.destination.DestinationRepository;
import com.traveljournal.search.SearchIndexService;
import com.traveljournal.itinerary.Activity;
import com.traveljournal.itinerary.ActivityRepository;
import com.traveljournal.itinerary.ItineraryDay;
import com.traveljournal.itinerary.ItineraryDayRepository;
import com.traveljournal.itinerary.LocationRepository;
import com.traveljournal.journal.JournalEntry;
import com.traveljournal.journal.JournalEntryRepository;
import com.traveljournal.journal.JournalMediaRepository;
import com.traveljournal.trip.Trip;
import com.traveljournal.trip.TripMember;
import com.traveljournal.trip.TripMemberRepository;
import com.traveljournal.trip.TripService;
import com.traveljournal.trip.TripRepository;
import com.traveljournal.user.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;

@Controller
public class DashboardGraphqlController {
    private final TripService trips; private final TripMemberRepository members; private final UserRepository users;
    private final ItineraryDayRepository days; private final ActivityRepository activities; private final LocationRepository locations;
    private final ExpenseRepository expenses; private final JournalEntryRepository journals; private final JournalMediaRepository journalMedia;
    private final TripRepository tripRepository;
    private final SearchIndexService search; private final DestinationRepository destinations; private final DestinationFavoriteRepository favorites;
    public DashboardGraphqlController(TripService trips,TripMemberRepository members,UserRepository users,ItineraryDayRepository days,
            ActivityRepository activities,LocationRepository locations,ExpenseRepository expenses,JournalEntryRepository journals,JournalMediaRepository journalMedia,TripRepository tripRepository,
            SearchIndexService search,DestinationRepository destinations,DestinationFavoriteRepository favorites){
        this.trips=trips;this.members=members;this.users=users;this.days=days;this.activities=activities;this.locations=locations;this.expenses=expenses;this.journals=journals;this.journalMedia=journalMedia;this.tripRepository=tripRepository;this.search=search;this.destinations=destinations;this.favorites=favorites;
    }
    public record TripSummary(String id,String name,String destination,String startDate,String endDate,String status,String currency,Double budget){}
    public record MemberSummary(String id,String displayName,String role){}
    public record ActivitySummary(String id,String title,String startTime,String endTime,String category,String locationName,Double latitude,Double longitude){}
    public record DaySummary(String date,List<ActivitySummary> activities){}
    public record ExpenseSummary(Double totalExpense,Double totalBudget,Double remainingBudget,String currency){}
    public record JournalSummary(String id,String title,String entryDate,String authorName,int photoCount){}
    public record Dashboard(TripSummary trip,List<MemberSummary> members,List<DaySummary> itinerary,ExpenseSummary expenseSummary,List<JournalSummary> recentJournalEntries){}
    public record YearTrip(String id,String name,String destination,String startDate,String endDate,String status,boolean completed,int destinationCount,double spent,String currency){}
    public record CurrencyTotal(String currency,double amount){}
    public record PersonalOverview(int year,int totalTrips,int completedTrips,int upcomingTrips,int destinationCount,int travelDays,List<CurrencyTotal> spent,int offset,int limit,boolean hasMore,List<YearTrip> trips){}
    public record DestinationPage(List<DestinationController.DestinationView> results,long total,int page,int size,List<SearchIndexService.FacetValue> categories,List<SearchIndexService.FacetValue> cities,List<SearchIndexService.FacetValue> countries,List<SearchIndexService.FacetValue> tags){}

    @QueryMapping @Transactional(readOnly=true)
    public DestinationPage destinationSearch(@Argument String q,@Argument String city,@Argument String country,@Argument String category,@Argument String tag,@Argument Integer page,@Argument Integer size){
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();UUID actor=(UUID)authentication.getPrincipal();int safePage=Math.max(0,Math.min(page==null?0:page,10000)),safeSize=Math.max(1,Math.min(size==null?20:size,100));
        var result=search.searchDestinations(clean(q),clean(city),VietnamScope.COUNTRY,clean(category),clean(tag),null,null,null,null,null,null,null,null,null,safePage,safeSize,"relevance");
        var ids=result.ids().stream().map(UUID::fromString).toList();var byId=destinations.findByIdInOrderByCountryAscCityAscNameAsc(ids).stream().collect(java.util.stream.Collectors.toMap(Destination::getId,d->d));
        var favoriteIds=favorites.findByUserId(actor).stream().map(DestinationFavorite::getDestinationId).collect(java.util.stream.Collectors.toSet());
        var rows=ids.stream().map(byId::get).filter(java.util.Objects::nonNull).map(d->new DestinationController.DestinationView(d.getId().toString(),d.getName(),d.getDescription(),d.getEditorialReview(),d.getRecommendedMenu(),d.getAddress(),d.getCity(),d.getWard(),d.getCountry(),d.getCategory(),d.getLatitude(),d.getLongitude(),d.getTags(),d.getImageUrl(),d.getSource(),favoriteIds.contains(d.getId()))).toList();
        return new DestinationPage(rows,result.total(),safePage,safeSize,result.categories(),result.cities(),result.countries(),result.tags());
    }
    private String clean(String value){return value==null||value.isBlank()?null:value.trim();}

    @QueryMapping @Transactional(readOnly=true)
    public PersonalOverview personalOverview(@Argument int year,@Argument Integer offset,@Argument Integer limit){
        if(year<1900||year>LocalDate.now().getYear()+20)throw new IllegalArgumentException("Year is outside the supported range");
        int pageOffset=Math.max(0,Math.min(offset==null?0:offset,10000)),pageLimit=Math.max(1,Math.min(limit==null?20:limit,100));
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();UUID actor=(UUID)authentication.getPrincipal();
        LocalDate from=LocalDate.of(year,1,1),to=from.plusYears(1),today=LocalDate.now();
        var visible=tripRepository.findVisibleTo(actor,TripMember.Status.ACTIVE).stream()
                .filter(t->t.getStartDate().isBefore(to)&&!t.getEndDate().isBefore(from))
                .sorted(java.util.Comparator.comparing(Trip::getStartDate)).toList();
        var tripIds=visible.stream().map(Trip::getId).toList();
        var counts=locations.findByTripIdInOrderByNameAsc(tripIds).stream().collect(java.util.stream.Collectors.groupingBy(com.traveljournal.itinerary.Location::getTripId,java.util.stream.Collectors.counting()));
        var spendRows=tripIds.isEmpty()?java.util.List.<com.traveljournal.expense.Expense>of():expenses.findByTripIdIn(tripIds);
        var spentByTrip=spendRows.stream().collect(java.util.stream.Collectors.groupingBy(com.traveljournal.expense.Expense::getTripId,java.util.stream.Collectors.reducing(java.math.BigDecimal.ZERO,com.traveljournal.expense.Expense::getAmount,java.math.BigDecimal::add)));
        var spent=spendRows.stream().collect(java.util.stream.Collectors.groupingBy(com.traveljournal.expense.Expense::getCurrency,java.util.stream.Collectors.reducing(java.math.BigDecimal.ZERO,com.traveljournal.expense.Expense::getAmount,java.math.BigDecimal::add))).entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).map(e->new CurrencyTotal(e.getKey(),e.getValue().doubleValue())).toList();
        var rows=visible.stream().map(t->new YearTrip(t.getId().toString(),t.getName(),t.getDestination(),t.getStartDate().toString(),t.getEndDate().toString(),t.getStatus().name(),t.getStatus()==Trip.Status.COMPLETED||t.getEndDate().isBefore(today),counts.getOrDefault(t.getId(),0L).intValue(),spentByTrip.getOrDefault(t.getId(),java.math.BigDecimal.ZERO).doubleValue(),t.getCurrency())).toList();
        int completed=(int)rows.stream().filter(YearTrip::completed).count();int destinationCount=rows.stream().mapToInt(YearTrip::destinationCount).sum();
        int travelDays=rows.stream().mapToInt(t->{LocalDate start=LocalDate.parse(t.startDate()).isBefore(from)?from:LocalDate.parse(t.startDate());LocalDate end=LocalDate.parse(t.endDate()).isAfter(to.minusDays(1))?to.minusDays(1):LocalDate.parse(t.endDate());return (int)(end.toEpochDay()-start.toEpochDay()+1);}).sum();
        var page=rows.stream().skip(pageOffset).limit(pageLimit).toList();
        return new PersonalOverview(year,rows.size(),completed,rows.size()-completed,destinationCount,travelDays,spent,pageOffset,pageLimit,pageOffset+page.size()<rows.size(),page);
    }

    @QueryMapping @Transactional(readOnly=true)
    public Dashboard tripDashboard(@Argument UUID tripId){
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();UUID actor=(UUID)authentication.getPrincipal();Trip trip=trips.requireTrip(tripId,actor);
        var memberRows=members.findByTripIdAndStatusOrderByJoinedAtAsc(tripId,TripMember.Status.ACTIVE);var memberUsers=users.findByIdIn(memberRows.stream().map(TripMember::getUserId).distinct().toList()).stream().collect(java.util.stream.Collectors.toMap(com.traveljournal.user.User::getId,u->u));
        var crew=memberRows.stream().map(member->new MemberSummary(member.getUserId().toString(),memberUsers.containsKey(member.getUserId())?memberUsers.get(member.getUserId()).getDisplayName():"Unknown",member.getRole().name())).toList();
        var tripDays=days.findByTripIdOrderByDateAscSortOrderAsc(tripId);var allActivities=activities.findByItineraryDayIdInOrderBySortOrderAscStartTimeAsc(tripDays.stream().map(ItineraryDay::getId).toList());
        var daysById=allActivities.stream().collect(java.util.stream.Collectors.groupingBy(Activity::getItineraryDayId));
        var placeIds=allActivities.stream().map(Activity::getLocationId).filter(java.util.Objects::nonNull).distinct().toList();var places=locations.findAllById(placeIds).stream().collect(java.util.stream.Collectors.toMap(com.traveljournal.itinerary.Location::getId,p->p));
        var itinerary=tripDays.stream().map(day->new DaySummary(day.getDate().toString(),daysById.getOrDefault(day.getId(),List.of()).stream().map(activity->activityView(activity,places)).toList())).toList();
        var costs=expenses.findByTripIdOrderByExpenseDateDescCreatedAtDesc(tripId);double total=costs.stream().mapToDouble(e->e.getAmount().doubleValue()).sum();Double budget=trip.getBudget()==null?null:trip.getBudget().doubleValue();
        var visibleEntries=journals.findByTripIdOrderByEntryDateDescCreatedAtDesc(tripId).stream().filter(entry->entry.getVisibility()!=JournalEntry.Visibility.PRIVATE||entry.getAuthorId().equals(actor)).limit(5).toList();
        var entryIds=visibleEntries.stream().map(JournalEntry::getId).toList();var authorIds=visibleEntries.stream().map(JournalEntry::getAuthorId).distinct().toList();
        var authorNames=users.findByIdIn(authorIds).stream().collect(java.util.stream.Collectors.toMap(com.traveljournal.user.User::getId,com.traveljournal.user.User::getDisplayName));
        var photoCounts=journalMedia.findByJournalEntryIdInOrderBySortOrderAsc(entryIds).stream().collect(java.util.stream.Collectors.groupingBy(com.traveljournal.journal.JournalMedia::getJournalEntryId,java.util.stream.Collectors.counting()));
        var recent=visibleEntries.stream().map(entry->new JournalSummary(entry.getId().toString(),entry.getTitle(),entry.getEntryDate().toString(),authorNames.getOrDefault(entry.getAuthorId(),"Unknown"),photoCounts.getOrDefault(entry.getId(),0L).intValue())).toList();
        return new Dashboard(new TripSummary(trip.getId().toString(),trip.getName(),trip.getDestination(),trip.getStartDate().toString(),trip.getEndDate().toString(),trip.getStatus().name(),trip.getCurrency(),budget),crew,itinerary,new ExpenseSummary(total,budget,budget==null?null:budget-total,trip.getCurrency()),recent);
    }
    private ActivitySummary activityView(Activity activity,java.util.Map<UUID,com.traveljournal.itinerary.Location> places){var place=places.get(activity.getLocationId());return new ActivitySummary(activity.getId().toString(),activity.getTitle(),activity.getStartTime()==null?null:activity.getStartTime().toString(),activity.getEndTime()==null?null:activity.getEndTime().toString(),activity.getCategory(),place==null?null:place.getName(),place==null?null:place.getLatitude(),place==null?null:place.getLongitude());}
}
