package com.traveljournal.journal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name="journal_entries")
public class JournalEntry {
    public enum Visibility { TRIP, PRIVATE }
    @Id private UUID id;
    @Column(name="trip_id",nullable=false) private UUID tripId;
    @Column(name="author_id",nullable=false) private UUID authorId;
    @Column(nullable=false,length=160) private String title;
    @Column(nullable=false,columnDefinition="TEXT") private String content;
    @Column(name="entry_date",nullable=false) private LocalDate entryDate;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private Visibility visibility;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="updated_at",nullable=false) private Instant updatedAt;
    protected JournalEntry() {}
    public JournalEntry(UUID tripId,UUID authorId,String title,String content,LocalDate entryDate,Visibility visibility) { this.id=UUID.randomUUID();this.tripId=tripId;this.authorId=authorId;this.title=title;this.content=content;this.entryDate=entryDate;this.visibility=visibility;this.createdAt=Instant.now();this.updatedAt=createdAt; }
    @PreUpdate void updateTime(){updatedAt=Instant.now();}
    public void update(String title,String content,LocalDate entryDate,Visibility visibility){this.title=title;this.content=content;this.entryDate=entryDate;this.visibility=visibility;}
    public UUID getId(){return id;} public UUID getTripId(){return tripId;} public UUID getAuthorId(){return authorId;} public String getTitle(){return title;}
    public String getContent(){return content;} public LocalDate getEntryDate(){return entryDate;} public Visibility getVisibility(){return visibility;}
    public Instant getCreatedAt(){return createdAt;}
}
