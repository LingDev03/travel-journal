package com.traveljournal.expense;

import com.traveljournal.trip.Trip;
import com.traveljournal.trip.TripMember;
import com.traveljournal.trip.TripMemberRepository;
import com.traveljournal.trip.TripService;
import com.traveljournal.trip.TripActivityService;
import com.traveljournal.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1")
public class ExpenseController {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private final TripService trips; private final TripMemberRepository members; private final ExpenseRepository expenses;
    private final ExpenseShareRepository shares; private final UserRepository users; private final TripActivityService activityFeed;
    public ExpenseController(TripService trips, TripMemberRepository members, ExpenseRepository expenses, ExpenseShareRepository shares, UserRepository users, TripActivityService activityFeed) {
        this.trips = trips; this.members = members; this.expenses = expenses; this.shares = shares; this.users = users; this.activityFeed = activityFeed;
    }
    public record ShareRequest(@NotNull UUID userId, @DecimalMin("0.00") BigDecimal amount, @DecimalMin("0.00") BigDecimal percentage) {}
    public record ExpenseRequest(@NotBlank @Size(max=160) String title, @NotNull @DecimalMin(value="0.01") BigDecimal amount,
            @NotBlank @Size(min=3,max=3) String currency, @NotBlank @Size(max=40) String category,
            @NotNull UUID paidBy, @NotNull LocalDate expenseDate, @Size(max=1000) String description,
            @NotNull Expense.SplitType splitType, @NotNull @Size(min=1) List<@Valid ShareRequest> shares) {}
    public record ShareView(String userId, String displayName, BigDecimal owedAmount, BigDecimal percentage) {}
    public record ExpenseView(String id, String title, BigDecimal amount, String currency, String category, String paidBy,
            String paidByName, LocalDate expenseDate, String description, Expense.SplitType splitType, String createdBy,
            List<ShareView> shares) {}
    public record MemberAmount(String userId, String displayName, BigDecimal amount) {}
    public record ExpenseSummary(String currency, BigDecimal totalExpenses, BigDecimal totalBudget, BigDecimal remainingBudget,
            long expenseCount, Map<String, BigDecimal> byCategory, List<MemberAmount> byMember) {}
    public record Settlement(String fromUserId, String fromName, String toUserId, String toName, BigDecimal amount, String currency) {}

    @GetMapping("/trips/{tripId}/expenses") @Transactional(readOnly=true)
    public List<ExpenseView> list(@PathVariable UUID tripId, Authentication auth) {
        trips.requireTrip(tripId, uid(auth)); return expenses.findByTripIdOrderByExpenseDateDescCreatedAtDesc(tripId).stream().map(this::view).toList();
    }
    @PostMapping("/trips/{tripId}/expenses") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public ExpenseView create(@PathVariable UUID tripId, @Valid @RequestBody ExpenseRequest request, Authentication auth) {
        Trip trip = trips.requireTrip(tripId, uid(auth)); validate(trip, request);
        var expense = expenses.save(new Expense(tripId, request.title().trim(), money(request.amount()), trip.getCurrency(), request.category().trim().toUpperCase(), request.paidBy(), request.expenseDate(), clean(request.description()), request.splitType(), uid(auth)));
        saveShares(expense, request); activityFeed.record(tripId, uid(auth), "EXPENSE_ADDED", "expense", expense.getId(), Map.of("title", expense.getTitle(), "amount", expense.getAmount(), "currency", expense.getCurrency())); return view(expense);
    }
    @PutMapping("/expenses/{expenseId}") @Transactional
    public ExpenseView update(@PathVariable UUID expenseId, @Valid @RequestBody ExpenseRequest request, Authentication auth) {
        Expense expense = expenses.findById(expenseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
        Trip trip = trips.requireTrip(expense.getTripId(), uid(auth)); requireCanEdit(expense, uid(auth)); validate(trip, request);
        expense.update(request.title().trim(), money(request.amount()), request.category().trim().toUpperCase(), request.paidBy(), request.expenseDate(), clean(request.description()), request.splitType());
        expenses.save(expense); shares.deleteByExpenseId(expenseId); saveShares(expense, request); activityFeed.record(expense.getTripId(), uid(auth), "EXPENSE_UPDATED", "expense", expenseId, Map.of("title", expense.getTitle(), "amount", expense.getAmount(), "currency", expense.getCurrency())); return view(expense);
    }
    @DeleteMapping("/expenses/{expenseId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void delete(@PathVariable UUID expenseId, Authentication auth) {
        Expense expense = expenses.findById(expenseId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
        trips.requireTrip(expense.getTripId(), uid(auth)); requireCanEdit(expense, uid(auth)); activityFeed.record(expense.getTripId(), uid(auth), "EXPENSE_DELETED", "expense", expenseId, Map.of("title", expense.getTitle())); expenses.delete(expense);
    }
    @GetMapping("/trips/{tripId}/expenses/summary") @Transactional(readOnly=true)
    public ExpenseSummary summary(@PathVariable UUID tripId, Authentication auth) {
        Trip trip = trips.requireTrip(tripId, uid(auth)); var list = expenses.findByTripIdOrderByExpenseDateDescCreatedAtDesc(tripId);
        BigDecimal total = list.stream().map(Expense::getAmount).reduce(ZERO, BigDecimal::add); Map<String,BigDecimal> categories = new java.util.TreeMap<>();
        var sharesForTrip = shares.findByExpenseIdIn(list.stream().map(Expense::getId).toList()); Map<UUID,BigDecimal> paid = new HashMap<>(); Map<UUID,BigDecimal> owed = new HashMap<>();
        for (Expense e : list) { categories.merge(e.getCategory(), e.getAmount(), BigDecimal::add); paid.merge(e.getPaidBy(),e.getAmount(),BigDecimal::add); }
        for (ExpenseShare share : sharesForTrip) owed.merge(share.getUserId(),share.getOwedAmount(),BigDecimal::add);
        var byMember = members.findByTripIdAndStatusOrderByJoinedAtAsc(tripId, TripMember.Status.ACTIVE).stream().map(m -> {
            String name = userName(m.getUserId()); return new MemberAmount(m.getUserId().toString(), name, paid.getOrDefault(m.getUserId(),ZERO).subtract(owed.getOrDefault(m.getUserId(),ZERO)).setScale(2,RoundingMode.HALF_UP));
        }).toList();
        return new ExpenseSummary(trip.getCurrency(), total, trip.getBudget(), trip.getBudget() == null ? null : trip.getBudget().subtract(total), list.size(), categories, byMember);
    }
    @GetMapping("/trips/{tripId}/expenses/settlement") @Transactional(readOnly=true)
    public List<Settlement> settlement(@PathVariable UUID tripId, Authentication auth) {
        Trip trip = trips.requireTrip(tripId, uid(auth)); var list = expenses.findByTripIdOrderByExpenseDateDescCreatedAtDesc(tripId);
        Map<UUID,BigDecimal> net = new HashMap<>(); for (var member : members.findByTripIdAndStatusOrderByJoinedAtAsc(tripId,TripMember.Status.ACTIVE)) net.put(member.getUserId(),ZERO);
        for (Expense e : list) net.merge(e.getPaidBy(),e.getAmount(),BigDecimal::add);
        for (ExpenseShare share : shares.findByExpenseIdIn(list.stream().map(Expense::getId).toList())) net.merge(share.getUserId(),share.getOwedAmount().negate(),BigDecimal::add);
        var debtors = new ArrayList<>(net.entrySet().stream().filter(e -> e.getValue().signum()<0).map(e -> new MutableAmount(e.getKey(),e.getValue().abs().setScale(2,RoundingMode.HALF_UP))).sorted(Comparator.comparing(MutableAmount::amount).reversed()).toList());
        var creditors = new ArrayList<>(net.entrySet().stream().filter(e -> e.getValue().signum()>0).map(e -> new MutableAmount(e.getKey(),e.getValue().setScale(2,RoundingMode.HALF_UP))).sorted(Comparator.comparing(MutableAmount::amount).reversed()).toList());
        List<Settlement> result = new ArrayList<>(); int d=0,c=0;
        while (d<debtors.size() && c<creditors.size()) { var debtor=debtors.get(d); var creditor=creditors.get(c); BigDecimal amount=debtor.amount().min(creditor.amount()).setScale(2,RoundingMode.HALF_UP); if (amount.signum()>0) result.add(new Settlement(debtor.userId().toString(),userName(debtor.userId()),creditor.userId().toString(),userName(creditor.userId()),amount,trip.getCurrency())); debtors.set(d,new MutableAmount(debtor.userId(),debtor.amount().subtract(amount))); creditors.set(c,new MutableAmount(creditor.userId(),creditor.amount().subtract(amount))); if (debtors.get(d).amount().signum()==0)d++; if (creditors.get(c).amount().signum()==0)c++; }
        return result;
    }
    private record MutableAmount(UUID userId, BigDecimal amount) {}
    private void validate(Trip trip, ExpenseRequest request) {
        if (money(request.amount()).signum() <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expense amount must be at least 0.01");
        if (!trip.getCurrency().equalsIgnoreCase(request.currency())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expense currency must match trip currency");
        if (request.expenseDate().isBefore(trip.getStartDate()) || request.expenseDate().isAfter(trip.getEndDate())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Expense date must be within trip dates");
        requireTripUser(trip.getId(),request.paidBy()); if (request.shares().isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"At least one participant is required");
        var unique = new HashSet<UUID>(); for(var share:request.shares()) { requireTripUser(trip.getId(),share.userId()); if(!unique.add(share.userId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Participants must be unique"); }
        if (request.splitType()==Expense.SplitType.CUSTOM) { if(request.shares().stream().anyMatch(s->s.amount()==null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Custom split requires each owed amount"); BigDecimal total=request.shares().stream().map(s->money(s.amount())).reduce(ZERO,BigDecimal::add); if(total.compareTo(money(request.amount()))!=0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Custom amounts must equal expense amount"); }
        if (request.splitType()==Expense.SplitType.PERCENTAGE) { if(request.shares().stream().anyMatch(s->s.percentage()==null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Percentage split requires each percentage"); BigDecimal total=request.shares().stream().map(ShareRequest::percentage).reduce(BigDecimal.ZERO,BigDecimal::add); if(total.compareTo(new BigDecimal("100"))!=0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Percentages must total 100"); }
    }
    private void requireTripUser(UUID tripId, UUID userId) { trips.requireMember(tripId,userId); }
    private void saveShares(Expense expense, ExpenseRequest request) {
        List<ShareRequest> participants=request.shares(); BigDecimal total=money(expense.getAmount()); BigDecimal assigned=ZERO;
        for(int i=0;i<participants.size();i++) { var participant=participants.get(i); BigDecimal amount; BigDecimal pct=null;
            if(request.splitType()==Expense.SplitType.CUSTOM) amount=money(participant.amount());
            else if(request.splitType()==Expense.SplitType.PERCENTAGE) { pct=participant.percentage(); amount=i==participants.size()-1?total.subtract(assigned):total.multiply(pct).divide(new BigDecimal("100"),2,RoundingMode.HALF_UP); }
            else amount=i==participants.size()-1?total.subtract(assigned):total.divide(BigDecimal.valueOf(participants.size()),2,RoundingMode.DOWN);
            assigned=assigned.add(amount); shares.save(new ExpenseShare(expense.getId(),participant.userId(),amount,pct));
        }
    }
    private ExpenseView view(Expense expense) {
        List<ShareView> shareViews=shares.findByExpenseIdOrderByUserId(expense.getId()).stream().map(s->new ShareView(s.getUserId().toString(),userName(s.getUserId()),s.getOwedAmount(),s.getPercentage())).toList();
        return new ExpenseView(expense.getId().toString(),expense.getTitle(),expense.getAmount(),expense.getCurrency(),expense.getCategory(),expense.getPaidBy().toString(),userName(expense.getPaidBy()),expense.getExpenseDate(),expense.getDescription(),expense.getSplitType(),expense.getCreatedBy().toString(),shareViews);
    }
    private String userName(UUID id) { return users.findById(id).map(u->u.getDisplayName()).orElse("Unknown"); }
    private void requireCanEdit(Expense expense, UUID actorId) { if(!expense.getCreatedBy().equals(actorId)) trips.requireManager(trips.requireMember(expense.getTripId(),actorId)); }
    private BigDecimal money(BigDecimal value) { return value.setScale(2,RoundingMode.HALF_UP); }
    private String clean(String value) { return value==null||value.isBlank()?null:value.trim(); }
    private UUID uid(Authentication auth) { return (UUID)auth.getPrincipal(); }
}
