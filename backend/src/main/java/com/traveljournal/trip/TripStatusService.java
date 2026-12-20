package com.traveljournal.trip;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripStatusService {
    private final TripRepository trips;
    private final ZoneId statusZone;
    public TripStatusService(TripRepository trips, @Value("${app.trip-status-zone:Asia/Ho_Chi_Minh}") String zone) { this.trips = trips; this.statusZone = ZoneId.of(zone); }

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 0 0 * * *", zone = "${app.trip-status-zone:Asia/Ho_Chi_Minh}")
    @Transactional
    public void refreshStatuses() {
        var changed = trips.findAll().stream().filter(trip -> trip.refreshStatus(LocalDate.now(statusZone))).toList();
        trips.saveAll(changed);
    }

}
