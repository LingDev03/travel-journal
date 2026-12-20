package com.traveljournal.journal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity @Table(name="journal_media")
public class JournalMedia {
    @Id private UUID id;
    @Column(name="journal_entry_id",nullable=false) private UUID journalEntryId;
    @Column(name="media_id",nullable=false) private UUID mediaId;
    @Column(name="sort_order",nullable=false) private int sortOrder;
    protected JournalMedia(){}
    public JournalMedia(UUID journalEntryId,UUID mediaId,int sortOrder){this.id=UUID.randomUUID();this.journalEntryId=journalEntryId;this.mediaId=mediaId;this.sortOrder=sortOrder;}
    public UUID getId(){return id;} public UUID getJournalEntryId(){return journalEntryId;} public UUID getMediaId(){return mediaId;} public int getSortOrder(){return sortOrder;}
}
