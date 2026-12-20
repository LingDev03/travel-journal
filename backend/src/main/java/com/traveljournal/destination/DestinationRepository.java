package com.traveljournal.destination;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DestinationRepository extends JpaRepository<Destination, UUID> {
    @Query("select d from Destination d where (:q is null or lower(concat(d.name, ' ', d.description, ' ', d.address, ' ', d.city, ' ', d.country, ' ', d.tags)) like lower(concat('%', :q, '%'))) and (:city is null or lower(d.city) = lower(:city)) and (:country is null or lower(d.country) = lower(:country)) and (:category is null or lower(d.category) = lower(:category)) order by d.country, d.city, d.name")
    List<Destination> discover(@Param("q") String query, @Param("city") String city,
                               @Param("country") String country, @Param("category") String category);
    List<Destination> findByIdInOrderByCountryAscCityAscNameAsc(List<UUID> ids);
}
