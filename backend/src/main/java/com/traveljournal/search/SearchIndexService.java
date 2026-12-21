package com.traveljournal.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.traveljournal.destination.Destination;
import com.traveljournal.destination.DestinationRepository;
import com.traveljournal.itinerary.Activity;
import com.traveljournal.itinerary.ActivityRepository;
import com.traveljournal.itinerary.ItineraryDay;
import com.traveljournal.itinerary.ItineraryDayRepository;
import com.traveljournal.itinerary.Location;
import com.traveljournal.itinerary.LocationRepository;
import com.traveljournal.journal.JournalEntry;
import com.traveljournal.journal.JournalEntryRepository;
import com.traveljournal.trip.Trip;
import com.traveljournal.trip.TripRepository;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SearchIndexService {
    private static final Logger log = LoggerFactory.getLogger(SearchIndexService.class);
    private static final List<String> INDICES = List.of("trips", "locations", "activities", "journal_entries", "destinations");
    private final ElasticsearchClient client;
    private final String prefix;
    private final SearchOutboxService outbox;
    private final TripRepository trips;
    private final ItineraryDayRepository days;
    private final ActivityRepository activities;
    private final LocationRepository locations;
    private final JournalEntryRepository journals;
    private final DestinationRepository destinations;

    public record Result(String id, String tripId, String type, String title, String text, String destination, String category, String date) {}
    public record Page(List<Result> results, long total, int page, int size) {}
    public record FacetValue(String value, long count) {}
    public record DestinationIndexPage(List<String> ids, long total, int page, int size, List<FacetValue> categories,
                                       List<FacetValue> cities, List<FacetValue> countries, List<FacetValue> tags,
                                       List<FacetValue> wards, List<FacetValue> dishes) {}
    public SearchIndexService(ElasticsearchClient client, @Value("${app.search-index:travel-content-v1}") String prefix,
                              SearchOutboxService outbox, TripRepository trips, ItineraryDayRepository days,
                              ActivityRepository activities, LocationRepository locations, JournalEntryRepository journals,
                              DestinationRepository destinations) {
        this.client = client; this.prefix = prefix; this.outbox = outbox; this.trips = trips; this.days = days;
        this.activities = activities; this.locations = locations; this.journals = journals; this.destinations = destinations;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void reindexOnStart() {
        try { rebuildIndexes(); log.info("Rebuilt Elasticsearch search aliases from PostgreSQL"); }
        catch (Exception failure) { log.warn("Elasticsearch rebuild skipped; outbox will retry changed documents", failure); }
    }

    public void indexTrip(Trip trip) { outbox.enqueue("trip", trip.getId(), "UPSERT"); }
    public void deleteTrip(UUID tripId) { outbox.enqueue("trip", tripId, "DELETE"); }
    public void indexLocation(Location location) { outbox.enqueue("location", location.getId(), "UPSERT"); }
    public void indexActivity(Activity activity, ItineraryDay day) { outbox.enqueue("activity", activity.getId(), "UPSERT"); }
    public void deleteActivity(UUID id) { outbox.enqueue("activity", id, "DELETE"); }
    public void indexJournal(JournalEntry entry) { outbox.enqueue("journal", entry.getId(), "UPSERT"); }
    public void deleteJournal(UUID id) { outbox.enqueue("journal", id, "DELETE"); }

    public void process(SearchOutboxEvent event) throws IOException {
        String type = event.getEntityType();
        if (event.getOperation().equals("DELETE")) {
            if (type.equals("trip")) {
                for (String index : List.of("trips", "locations", "activities", "journal_entries")) {
                    client.deleteByQuery(d -> d.index(aliasName(index)).query(q -> q.term(t -> t.field("tripId").value(event.getEntityId().toString()))).refresh(true));
                }
            } else client.delete(d -> d.index(aliasName(indexForType(type))).id(event.getEntityId().toString()).refresh(Refresh.WaitFor));
            return;
        }
        switch (type) {
            case "trip" -> trips.findById(event.getEntityId()).ifPresentOrElse(this::writeTrip, () -> {});
            case "location" -> locations.findById(event.getEntityId()).ifPresentOrElse(this::writeLocation, () -> {});
            case "activity" -> activities.findById(event.getEntityId()).ifPresent(activity ->
                    days.findById(activity.getItineraryDayId()).ifPresent(day -> writeActivity(activity, day)));
            case "journal" -> journals.findById(event.getEntityId()).ifPresent(this::writeJournal);
            default -> throw new IllegalArgumentException("Unsupported search outbox entity type: " + type);
        }
    }

    public Page search(String query, List<UUID> tripIds, UUID userId, List<String> types, int page, int size, String sort) {
        if (tripIds.isEmpty()) return new Page(List.of(), 0, page, size);
        try {
            Query.Builder bool = new Query.Builder();
            bool.bool(b -> {
                b.must(m -> m.bool(search -> search.should(s -> s.multiMatch(mm -> mm.query(query).fields("title^4", "text^2", "destination", "category", "city", "country", "tags").fuzziness("AUTO")))
                        .should(s -> s.matchPhrasePrefix(p -> p.field("title").query(query).boost(3.0f))).minimumShouldMatch("1")));
                b.filter(f -> f.terms(t -> t.field("tripId").terms(tv -> tv.value(tripIds.stream().map(id -> FieldValue.of(id.toString())).toList()))));
                if (types != null && !types.isEmpty()) b.filter(f -> f.terms(t -> t.field("type").terms(tv -> tv.value(types.stream().map(String::toLowerCase).map(FieldValue::of).toList()))));
                b.filter(f -> f.bool(privacy -> privacy.should(s -> s.bool(inner -> inner.mustNot(mn -> mn.exists(ex -> ex.field("privateOwnerId")))))
                        .should(s -> s.term(t -> t.field("privateOwnerId").value(userId.toString()))).minimumShouldMatch("1")));
                return b;
            });
            var builder = new co.elastic.clients.elasticsearch.core.SearchRequest.Builder().index(indexNames()).query(bool.build()).from(page * size).size(size);
            if ("date".equalsIgnoreCase(sort)) builder.sort(s -> s.field(f -> f.field("date").order(SortOrder.Desc).missing("_last"))).sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)));
            else if ("name".equalsIgnoreCase(sort)) builder.sort(s -> s.field(f -> f.field("title.keyword").order(SortOrder.Asc))).sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)));
            else builder.sort(s -> s.score(sc -> sc.order(SortOrder.Desc))).sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)));
            SearchResponse<SearchDocument> response = client.search(builder.build(), SearchDocument.class);
            List<Result> hits = new ArrayList<>();
            for (var hit : response.hits().hits()) {
                var doc = hit.source();
                if (doc != null) hits.add(new Result(doc.id(), doc.tripId(), doc.type(), doc.title(), doc.text(), doc.destination(), doc.category(), doc.date()));
            }
            long total = response.hits().total() == null ? hits.size() : response.hits().total().value();
            return new Page(hits, total, page, size);
        } catch (IOException | RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Search is temporarily unavailable", failure);
        }
    }

    public DestinationIndexPage searchDestinations(String query, String city, String country, String category, String tag, String ward, String dish,
                                                   Double latitude, Double longitude, Double radiusKm,
                                                   Double north, Double south, Double east, Double west,
                                                   int page, int size, String sort) {
        try {
            Query.Builder bool = new Query.Builder();
            bool.bool(b -> {
                if (query == null || query.isBlank()) b.must(m -> m.matchAll(a -> a));
                else b.must(m -> m.bool(search -> search.should(s -> s.multiMatch(mm -> mm.query(query).fields("title^4", "text^2", "city", "country", "tags").fuzziness("AUTO")))
                        .should(s -> s.matchPhrasePrefix(p -> p.field("title").query(query).boost(3.0f))).minimumShouldMatch("1")));
                if (city != null) b.filter(f -> f.term(t -> t.field("city.keyword").value(city)));
                if (country != null) b.filter(f -> f.term(t -> t.field("country.keyword").value(country)));
                if (category != null) b.filter(f -> f.term(t -> t.field("category").value(category)));
                if (tag != null) b.filter(f -> f.term(t -> t.field("tags.keyword").value(tag)));
                if (ward != null) b.filter(f -> f.term(t -> t.field("ward").value(ward)));
                if (dish != null) b.filter(f -> f.term(t -> t.field("dishes").value(dish)));
                if (radiusKm != null) b.filter(f -> f.geoDistance(g -> g.field("location").distance(radiusKm + "km").location(l -> l.latlon(ll -> ll.lat(latitude).lon(longitude)))));
                if (north != null) b.filter(f -> f.geoBoundingBox(g -> g.field("location").boundingBox(bb -> bb.tlbr(t -> {
                    t.topLeft(point -> point.latlon(ll -> ll.lat(north).lon(west)));
                    t.bottomRight(point -> point.latlon(ll -> ll.lat(south).lon(east)));
                    return t;
                }))));
                if (latitude != null && "relevance".equalsIgnoreCase(sort)) b.should(s -> s.distanceFeature(d -> d.geo(g -> g.field("location").origin(co.elastic.clients.elasticsearch._types.GeoLocation.of(o -> o.latlon(ll -> ll.lat(latitude).lon(longitude)))).pivot("150km").boost(1.2f))));
                return b;
            });
            var builder = new co.elastic.clients.elasticsearch.core.SearchRequest.Builder().index(aliasName("destinations"))
                    .query(bool.build()).from(page * size).size(size)
                    .aggregations("categories", a -> a.terms(t -> t.field("category").size(30)))
                    .aggregations("cities", a -> a.terms(t -> t.field("city.keyword").size(100)))
                    .aggregations("countries", a -> a.terms(t -> t.field("country.keyword").size(100)))
                    .aggregations("tags", a -> a.terms(t -> t.field("tags.keyword").size(100)))
                    .aggregations("wards", a -> a.terms(t -> t.field("ward").size(500)))
                    .aggregations("dishes", a -> a.terms(t -> t.field("dishes").size(200)));
            if ("name".equalsIgnoreCase(sort)) builder.sort(s -> s.field(f -> f.field("title.keyword").order(SortOrder.Asc))).sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)));
            else builder.sort(s -> s.score(sc -> sc.order(SortOrder.Desc))).sort(s -> s.field(f -> f.field("id").order(SortOrder.Asc)));
            SearchResponse<SearchDocument> response = client.search(builder.build(), SearchDocument.class);
            List<String> ids = response.hits().hits().stream().map(hit -> hit.source()).filter(java.util.Objects::nonNull).map(SearchDocument::destinationId).filter(java.util.Objects::nonNull).toList();
            long total = response.hits().total() == null ? ids.size() : response.hits().total().value();
            List<FacetValue> categoryFacets = response.aggregations().get("categories").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            List<FacetValue> cityFacets = response.aggregations().get("cities").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            List<FacetValue> countryFacets = response.aggregations().get("countries").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            List<FacetValue> tagFacets = response.aggregations().get("tags").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            List<FacetValue> wardFacets = response.aggregations().get("wards").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            List<FacetValue> dishFacets = response.aggregations().get("dishes").sterms().buckets().array().stream().map(bucket -> new FacetValue(bucket.key().stringValue(), bucket.docCount())).toList();
            return new DestinationIndexPage(ids, total, page, size, categoryFacets, cityFacets, countryFacets, tagFacets, wardFacets, dishFacets);
        } catch (IOException | RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Destination search is temporarily unavailable", failure);
        }
    }

    public List<String> suggestDestinations(String query, String country) {
        try {
            Query suggestions = Query.of(q -> q.bool(b -> b.should(s -> s.matchPhrasePrefix(m -> m.field("title").query(query).boost(3.0f)))
                    .should(s -> s.multiMatch(m -> m.query(query).fields("title^3", "city", "country", "tags").fuzziness("AUTO"))).minimumShouldMatch("1")
                    .filter(f -> f.term(t -> t.field("country.keyword").value(country)))));
            SearchResponse<SearchDocument> response = client.search(new co.elastic.clients.elasticsearch.core.SearchRequest.Builder()
                    .index(aliasName("destinations")).query(suggestions).size(8).build(), SearchDocument.class);
            return response.hits().hits().stream().map(hit -> hit.source()).filter(java.util.Objects::nonNull)
                    .map(SearchDocument::destinationId).filter(java.util.Objects::nonNull).toList();
        } catch (IOException | RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Destination suggestions are temporarily unavailable", failure);
        }
    }

    public void rebuildIndexes() throws IOException {
        for (String index : INDICES) ensureIndex(index);
        for (String index : INDICES) client.deleteByQuery(d -> d.index(aliasName(index)).query(q -> q.matchAll(m -> m)).refresh(true));
        for (Trip trip : trips.findAll()) writeTrip(trip);
        for (Location location : locations.findAll()) writeLocation(location);
        for (Activity activity : activities.findAll()) days.findById(activity.getItineraryDayId()).ifPresent(day -> writeActivity(activity, day));
        for (JournalEntry journal : journals.findAll()) writeJournal(journal);
        for (Destination destination : destinations.findAll()) writeDestination(destination);
        for (String index : INDICES) client.indices().refresh(r -> r.index(aliasName(index)));
    }

    private void writeTrip(Trip trip) {
        write(new SearchDocument(trip.getId().toString(), trip.getId().toString(), "trip", trip.getName(), trip.getDescription(), trip.getDestination(), "TRIP", trip.getStartDate().toString(), null, null, null, null, null, null, null, null, trip.getDescription(), null, null, null, null));
    }
    private void writeLocation(Location location) {
        write(new SearchDocument(location.getId().toString(), location.getTripId().toString(), "location", location.getName(), location.getAddress(), null, location.getCategory(), null, null, null, null, null, location.getLatitude(), location.getLongitude(), null, location.getAddress(), null, null, null, null, new SearchDocument.GeoPoint(location.getLatitude(), location.getLongitude())));
    }
    private void writeActivity(Activity activity, ItineraryDay day) {
        Location place = activity.getLocationId() == null ? null : locations.findById(activity.getLocationId()).orElse(null);
        String text = String.join(" ", List.of(activity.getDescription() == null ? "" : activity.getDescription(), activity.getNotes() == null ? "" : activity.getNotes(), place == null ? "" : place.getName()));
        write(new SearchDocument(activity.getId().toString(), day.getTripId().toString(), "activity", activity.getTitle(), text, null, activity.getCategory(), day.getDate().toString(), null, null, null, null, null, null, null, null, activity.getDescription(), null, null, null, null));
    }
    private void writeJournal(JournalEntry entry) {
        write(new SearchDocument(entry.getId().toString(), entry.getTripId().toString(), "journal", entry.getTitle(), entry.getContent(), null, "JOURNAL", entry.getEntryDate().toString(), entry.getVisibility() == JournalEntry.Visibility.PRIVATE ? entry.getAuthorId().toString() : null, null, null, null, null, null, null, null, entry.getContent(), null, null, null, null));
    }
    private void writeDestination(Destination destination) {
        var point = destination.getLatitude() == null || destination.getLongitude() == null ? null : new SearchDocument.GeoPoint(destination.getLatitude(), destination.getLongitude());
        String searchableText = String.join(" ", java.util.List.of(destination.getDescription() == null ? "" : destination.getDescription(), destination.getRecommendedMenu() == null ? "" : destination.getRecommendedMenu()));
        String ward = com.traveljournal.destination.DestinationPlaces.wardFromAddress(destination.getAddress());
        if (ward == null) ward = destination.getWard();
        write(new SearchDocument(destination.getId().toString(), null, "destination", destination.getName(), searchableText, null, destination.getCategory(), null, null, destination.getCity(), destination.getCountry(), destination.getTags(), destination.getLatitude(), destination.getLongitude(), destination.getId().toString(), destination.getAddress(), searchableText, destination.getImageUrl(), ward, com.traveljournal.destination.DestinationPlaces.dishes(destination), point));
    }
    private void write(SearchDocument document) {
        try { client.index(i -> i.index(aliasName(indexForType(document.type()))).id(document.id()).document(document)); }
        catch (IOException failure) { throw new IllegalStateException("Could not write search document " + document.id(), failure); }
    }
    private String indexForType(String type) {
        return switch (type) { case "trip" -> "trips"; case "location" -> "locations"; case "activity" -> "activities"; case "journal" -> "journal_entries"; case "destination" -> "destinations"; default -> throw new IllegalArgumentException("Unknown search document type: " + type); };
    }
    private String aliasName(String logical) { return prefix + "-" + logical; }
    private List<String> indexNames() { return INDICES.stream().map(this::aliasName).toList(); }
    private void ensureIndex(String logical) throws IOException {
        String alias = aliasName(logical);
        if (client.indices().existsAlias(e -> e.name(alias)).value()) { putExtendedMapping(alias); return; }
        String physical = alias + "-v2-000001";
        if (client.indices().exists(e -> e.index(physical)).value()) {
            client.indices().putAlias(a -> a.index(physical).name(alias).isWriteIndex(true));
            putExtendedMapping(alias);
            return;
        }
        client.indices().create(c -> c.index(physical).aliases(alias, a -> a.isWriteIndex(true)).mappings(m -> m
                .properties("id", p -> p.keyword(k -> k)).properties("tripId", p -> p.keyword(k -> k))
                .properties("type", p -> p.keyword(k -> k)).properties("title", p -> p.text(t -> t.analyzer("standard").fields("keyword", f -> f.keyword(k -> k))))
                .properties("text", p -> p.text(t -> t.analyzer("standard"))).properties("destination", p -> p.text(t -> t.analyzer("standard")))
                .properties("category", p -> p.keyword(k -> k)).properties("date", p -> p.date(d -> d))
                .properties("privateOwnerId", p -> p.keyword(k -> k)).properties("city", p -> p.text(t -> t.analyzer("standard").fields("keyword", f -> f.keyword(k -> k))))
                .properties("country", p -> p.text(t -> t.analyzer("standard").fields("keyword", f -> f.keyword(k -> k))))
                .properties("tags", p -> p.text(t -> t.analyzer("standard").fields("keyword", f -> f.keyword(k -> k)))).properties("latitude", p -> p.double_(n -> n))
                .properties("longitude", p -> p.double_(n -> n)).properties("destinationId", p -> p.keyword(k -> k))));
        putExtendedMapping(alias);
    }
    private void putExtendedMapping(String alias) throws IOException {
        client.indices().putMapping(p -> p.index(alias)
                .properties("address", field -> field.text(t -> t.analyzer("standard")))
                .properties("description", field -> field.text(t -> t.analyzer("standard")))
                .properties("imageUrl", field -> field.keyword(k -> k))
                .properties("tags", field -> field.text(t -> t.analyzer("standard").fields("keyword", f -> f.keyword(k -> k))))
                .properties("location", field -> field.geoPoint(g -> g))
                .properties("ward", field -> field.keyword(k -> k))
                .properties("dishes", field -> field.keyword(k -> k)));
    }
}
