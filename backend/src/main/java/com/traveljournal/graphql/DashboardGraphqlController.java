package com.traveljournal.graphql;

import com.traveljournal.expense.ExpenseRepository;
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
import graphql.GraphQLContext;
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
    public DashboardGraphqlController(TripService trips,TripMemberRepository members,UserRepository users,ItineraryDayRepository days,
            ActivityRepository activities,LocationRepository locations,ExpenseRepository expenses,JournalEntryRepository journals,JournalMediaRepository journalMedia,TripRepository tripRepository){
        this.trips=trips;this.members=members;this.users=users;this.days=days;this.activities=activities;this.locations=locations;this.expenses=expenses;this.journals=journals;this.journalMedia=journalMedia;this.tripRepository=tripRepository;
    }
    public record TripSummary(String id,String name,String destination,String startDate,String endDate,String status,String currency,Double budget){}
    public record MemberSummary(String id,String displayName,String role){}
    public record ActivitySummary(String id,String title,String startTime,String endTime,String category,String locationName,Double latitude,Double longitude){}
    public record DaySummary(String date,List<ActivitySummary> activities){}
    public record ExpenseSummary(Double totalExpense,Double totalBudget,Double remainingBudget,String currency){}
    public record JournalSummary(String id,String title,String entryDate,String authorName,int photoCount){}
    public record Dashboard(TripSummary trip,List<MemberSummary> members,List<DaySummary> itinerary,ExpenseSummary expenseSummary,List<JournalSummary> recentJournalEntries){}
    public record YearTrip(String id,String name,String destination,String startDate,String endDate,String status,boolean completed,int destinationCount){}
    public record PersonalOverview(int year,int totalTrips,int completedTrips,int upcomingTrips,int destinationCount,int travelDays,List<YearTrip> trips){}

    @QueryMapping @Transactional(readOnly=true)
    public PersonalOverview personalOverview(@Argument int year){
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();UUID actor=(UUID)authentication.getPrincipal();
        LocalDate from=LocalDate.of(year,1,1),to=from.plusYears(1),today=LocalDate.now();
        var rows=tripRepository.findVisibleTo(actor,TripMember.Status.ACTIVE).stream()
                .filter(t->t.getStartDate().isBefore(to)&&!t.getEndDate().isBefore(from))
                .map(t->{boolean completed=t.getStatus()==Trip.Status.COMPLETED||t.getEndDate().isBefore(today);int count=locations.findByTripIdOrderByNameAsc(t.getId()).size();return new YearTrip(t.getId().toString(),t.getName(),t.getDestination(),t.getStartDate().toString(),t.getEndDate().toString(),t.getStatus().name(),completed,count);})
                .sorted(java.util.Comparator.comparing(YearTrip::startDate)).toList();
        int completed=(int)rows.stream().filter(YearTrip::completed).count();int destinationCount=rows.stream().mapToInt(YearTrip::destinationCount).sum();
        int travelDays=rows.stream().mapToInt(t->{LocalDate start=LocalDate.parse(t.startDate()).isBefore(from)?from:LocalDate.parse(t.startDate());LocalDate end=LocalDate.parse(t.endDate()).isAfter(to.minusDays(1))?to.minusDays(1):LocalDate.parse(t.endDate());return (int)(end.toEpochDay()-start.toEpochDay()+1);}).sum();
        return new PersonalOverview(year,rows.size(),completed,rows.size()-completed,destinationCount,travelDays,rows);
    }

    @QueryMapping @Transactional(readOnly=true)
    public Dashboard tripDashboard(@Argument UUID tripId){
        Authentication authentication=SecurityContextHolder.getContext().getAuthentication();UUID actor=(UUID)authentication.getPrincipal();Trip trip=trips.requireTrip(tripId,actor);
        var crew=members.findByTripIdAndStatusOrderByJoinedAtAsc(tripId,TripMember.Status.ACTIVE).stream().map(member->new MemberSummary(member.getUserId().toString(),users.findById(member.getUserId()).map(u->u.getDisplayName()).orElse("Unknown"),member.getRole().name())).toList();
        var tripDays=days.findByTripIdOrderByDateAscSortOrderAsc(tripId);var daysById=activities.findByItineraryDayIdInOrderBySortOrderAscStartTimeAsc(tripDays.stream().map(ItineraryDay::getId).toList()).stream().collect(java.util.stream.Collectors.groupingBy(Activity::getItineraryDayId));
        var itinerary=tripDays.stream().map(day->new DaySummary(day.getDate().toString(),daysById.getOrDefault(day.getId(),List.of()).stream().map(activity->activityView(activity)).toList())).toList();
        var costs=expenses.findByTripIdOrderByExpenseDateDescCreatedAtDesc(tripId);double total=costs.stream().mapToDouble(e->e.getAmount().doubleValue()).sum();Double budget=trip.getBudget()==null?null:trip.getBudget().doubleValue();
        var recent=journals.findByTripIdOrderByEntryDateDescCreatedAtDesc(tripId).stream().filter(entry->entry.getVisibility()!=JournalEntry.Visibility.PRIVATE||entry.getAuthorId().equals(actor)).limit(5).map(entry->new JournalSummary(entry.getId().toString(),entry.getTitle(),entry.getEntryDate().toString(),users.findById(entry.getAuthorId()).map(u->u.getDisplayName()).orElse("Unknown"),journalMedia.findByJournalEntryIdOrderBySortOrderAsc(entry.getId()).size())).toList();
        return new Dashboard(new TripSummary(trip.getId().toString(),trip.getName(),trip.getDestination(),trip.getStartDate().toString(),trip.getEndDate().toString(),trip.getStatus().name(),trip.getCurrency(),budget),crew,itinerary,new ExpenseSummary(total,budget,budget==null?null:budget-total,trip.getCurrency()),recent);
    }
    private ActivitySummary activityView(Activity activity){var place=activity.getLocationId()==null?null:locations.findById(activity.getLocationId()).orElse(null);return new ActivitySummary(activity.getId().toString(),activity.getTitle(),activity.getStartTime()==null?null:activity.getStartTime().toString(),activity.getEndTime()==null?null:activity.getEndTime().toString(),activity.getCategory(),place==null?null:place.getName(),place==null?null:place.getLatitude(),place==null?null:place.getLongitude());}
}
