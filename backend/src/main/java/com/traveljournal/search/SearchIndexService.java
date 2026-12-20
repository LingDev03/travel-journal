package com.traveljournal.search;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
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
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SearchIndexService {
    private static final Logger log=LoggerFactory.getLogger(SearchIndexService.class);
    private static final List<String> INDICES=List.of("trips_v1","locations_v1","activities_v1","journal_entries_v1");
    private final ElasticsearchClient client; private final String prefix;
    private final TripRepository trips; private final ItineraryDayRepository days; private final ActivityRepository activities;
    private final LocationRepository locations; private final JournalEntryRepository journals;
    public record Result(String id,String tripId,String type,String title,String text,String destination,String category,String date){}
    public record Page(List<Result> results,long total,int page,int size){}
    public SearchIndexService(ElasticsearchClient client,@Value("${app.search-index:travel-content-v1}") String prefix,TripRepository trips,ItineraryDayRepository days,ActivityRepository activities,LocationRepository locations,JournalEntryRepository journals){this.client=client;this.prefix=prefix;this.trips=trips;this.days=days;this.activities=activities;this.locations=locations;this.journals=journals;}
    @EventListener(ApplicationReadyEvent.class)
    public void reindexOnStart(){try{for(String index:INDICES)ensureIndex(index);for(String index:INDICES)client.deleteByQuery(d->d.index(indexName(index)).query(q->q.matchAll(m->m)));for(Trip trip:trips.findAll())indexTrip(trip);for(Location location:locations.findAll())indexLocation(location);for(Activity activity:activities.findAll()){days.findById(activity.getItineraryDayId()).ifPresent(day->indexActivity(activity,day));}for(JournalEntry entry:journals.findAll())indexJournal(entry);log.info("Rebuilt Elasticsearch search documents from PostgreSQL");}catch(Exception e){log.warn("Elasticsearch reindex skipped; search will be unavailable until Elasticsearch is reachable",e);}}
    public void indexTrip(Trip trip){write(new SearchDocument(trip.getId().toString(),trip.getId().toString(),"trip",trip.getName(),trip.getDescription(),trip.getDestination(),"TRIP",trip.getStartDate().toString(),null));}
    public void deleteTrip(UUID tripId){for(String index:INDICES)try{client.deleteByQuery(d->d.index(indexName(index)).query(q->q.term(t->t.field("tripId").value(tripId.toString()))));}catch(Exception e){log.warn("Could not remove trip {} from search index",tripId,e);}}
    public void indexLocation(Location location){write(new SearchDocument(location.getId().toString(),location.getTripId().toString(),"location",location.getName(),location.getAddress(),null,location.getCategory(),null,null));}
    public void indexActivity(Activity activity,ItineraryDay day){Location place=activity.getLocationId()==null?null:locations.findById(activity.getLocationId()).orElse(null);String text=String.join(" ",List.of(activity.getDescription()==null?"":activity.getDescription(),activity.getNotes()==null?"":activity.getNotes(),place==null?"":place.getName()));write(new SearchDocument(activity.getId().toString(),day.getTripId().toString(),"activity",activity.getTitle(),text,null,activity.getCategory(),day.getDate().toString(),null));}
    public void deleteActivity(UUID id){delete("activities_v1",id);}
    public void indexJournal(JournalEntry entry){write(new SearchDocument(entry.getId().toString(),entry.getTripId().toString(),"journal",entry.getTitle(),entry.getContent(),null,"JOURNAL",entry.getEntryDate().toString(),entry.getVisibility()==JournalEntry.Visibility.PRIVATE?entry.getAuthorId().toString():null));}
    public void deleteJournal(UUID id){delete("journal_entries_v1",id);}
    public Page search(String query,List<UUID> tripIds,UUID userId,List<String> types,int page,int size,String sort){
        if(tripIds.isEmpty())return new Page(List.of(),0,page,size);
        try{
            Query.Builder bool=new Query.Builder();
            bool.bool(b->{b.must(m->m.multiMatch(mm->mm.query(query).fields("title^3","text","destination","category")));b.filter(f->f.terms(t->t.field("tripId").terms(tv->tv.value(tripIds.stream().map(id->FieldValue.of(id.toString())).toList()))));
                if(types!=null&&!types.isEmpty())b.filter(f->f.terms(t->t.field("type").terms(tv->tv.value(types.stream().map(String::toLowerCase).map(FieldValue::of).toList()))));
                b.filter(f->f.bool(privacy->privacy.should(s->s.bool(inner->inner.mustNot(mn->mn.exists(ex->ex.field("privateOwnerId"))))).should(s->s.term(t->t.field("privateOwnerId").value(userId.toString()))).minimumShouldMatch("1")));
                return b;});
            var builder=new co.elastic.clients.elasticsearch.core.SearchRequest.Builder().index(indexNames()).query(bool.build()).from(page*size).size(size);
            if("date".equalsIgnoreCase(sort))builder.sort(s->s.field(f->f.field("date").order(SortOrder.Desc)));
            if("name".equalsIgnoreCase(sort))builder.sort(s->s.field(f->f.field("title.keyword").order(SortOrder.Asc)));
            SearchResponse<SearchDocument> response=client.search(builder.build(),SearchDocument.class);List<Result> hits=new ArrayList<>();
            for(var hit:response.hits().hits()){var doc=hit.source();if(doc!=null)hits.add(new Result(doc.id(),doc.tripId(),doc.type(),doc.title(),doc.text(),doc.destination(),doc.category(),doc.date()));}
            long total=response.hits().total()==null?hits.size():response.hits().total().value();return new Page(hits,total,page,size);
        }catch(IOException|RuntimeException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Search is temporarily unavailable",e);}
    }
    private void write(SearchDocument doc){try{String index=switch(doc.type()){case "trip"->"trips_v1";case "location"->"locations_v1";case "activity"->"activities_v1";default->"journal_entries_v1";};ensureIndex(index);client.index(i->i.index(indexName(index)).id(doc.id()).document(doc).refresh(Refresh.WaitFor));}catch(Exception e){log.warn("Could not update {} search document {}",doc.type(),doc.id(),e);}}
    private void delete(String index,UUID id){try{ensureIndex(index);client.delete(d->d.index(indexName(index)).id(id.toString()).refresh(Refresh.WaitFor));}catch(Exception e){log.warn("Could not remove search document {}",id,e);}}
    private String indexName(String index){return prefix.equals("travel-content-v1")?index:prefix+"-"+index;}
    private List<String> indexNames(){return INDICES.stream().map(this::indexName).toList();}
    private void ensureIndex(String index)throws IOException{String name=indexName(index);if(!client.indices().exists(e->e.index(name)).value())client.indices().create(c->c.index(name).mappings(m->m.properties("tripId",p->p.keyword(k->k)).properties("type",p->p.keyword(k->k)).properties("title",p->p.text(t->t.fields("keyword",f->f.keyword(k->k)))).properties("text",p->p.text(t->t)).properties("destination",p->p.text(t->t)).properties("category",p->p.text(t->t)).properties("date",p->p.date(d->d)).properties("privateOwnerId",p->p.keyword(k->k))));}
}
