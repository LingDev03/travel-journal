package com.traveljournal.journal;

import com.traveljournal.trip.TripService;
import com.traveljournal.trip.TripActivityService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/v1")
public class MediaController {
    private static final long MAX_BYTES=10L*1024*1024;
    private static final Map<String,String> EXTENSIONS=Map.of("image/jpeg","jpg","image/png","png","image/webp","webp","image/gif","gif");
    private final TripService trips; private final MediaRepository media; private final JournalMediaRepository links;
    private final JournalEntryRepository entries; private final JournalController journal; private final Path root; private final TripActivityService activityFeed;
    public MediaController(TripService trips,MediaRepository media,JournalMediaRepository links,JournalEntryRepository entries,JournalController journal,TripActivityService activityFeed,@Value("${app.media-directory:./uploads}") String directory){this.trips=trips;this.media=media;this.links=links;this.entries=entries;this.journal=journal;this.activityFeed=activityFeed;this.root=Path.of(directory).toAbsolutePath().normalize();}
    public record UploadView(String id,String uploadedBy,String fileName,String mimeType,long fileSize,String contentUrl){}
    @PostMapping(value="/trips/{tripId}/media",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @ResponseStatus(HttpStatus.CREATED) @Transactional
    public UploadView upload(@PathVariable UUID tripId,@RequestParam("file") MultipartFile file,Authentication auth){
        trips.requireTrip(tripId,uid(auth));if(file.isEmpty()||file.getSize()>MAX_BYTES)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Photo must be between 1 byte and 10 MB");
        String mime=file.getContentType()==null?"":file.getContentType().toLowerCase();String extension=EXTENSIONS.get(mime);if(extension==null)throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Only JPEG, PNG, WebP, and GIF images are accepted");
        try(var stream=file.getInputStream()){if(!validImageHeader(stream.readNBytes(12),mime))throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,"Image content does not match its file type");}catch(IOException e){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Could not read image",e);}
        String key=UUID.randomUUID()+"."+extension;String name=file.getOriginalFilename()==null?"photo."+extension:Path.of(file.getOriginalFilename()).getFileName().toString();
        try{Files.createDirectories(root);Path destination=root.resolve(key).normalize();if(!destination.startsWith(root))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid file name");file.transferTo(destination);var record=media.save(new Media(tripId,uid(auth),key,name,mime,file.getSize()));activityFeed.record(tripId,uid(auth),"PHOTO_UPLOADED","media",record.getId(),Map.of("fileName",record.getFileName()));return new UploadView(record.getId().toString(),record.getUploadedBy().toString(),record.getFileName(),record.getMimeType(),record.getFileSize(),"/api/v1/media/"+record.getId()+"/content");}
        catch(IOException e){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Photo upload failed",e);}
    }
    @GetMapping("/media/{mediaId}/content") @Transactional(readOnly=true)
    public ResponseEntity<Resource> content(@PathVariable UUID mediaId,Authentication auth){
        var photo=media.findById(mediaId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Photo not found"));UUID actor=uid(auth);trips.requireTrip(photo.getTripId(),actor);
        for(var link:links.findByMediaId(mediaId)){var entry=entries.findById(link.getJournalEntryId()).orElse(null);if(entry!=null&&!journal.canView(entry,actor))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Photo not found");}
        Path path=root.resolve(photo.getStorageKey()).normalize();if(!path.startsWith(root)||!Files.isRegularFile(path))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Photo file not found");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.getMimeType())).header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.inline().filename(photo.getFileName(),StandardCharsets.UTF_8).build().toString()).body(new FileSystemResource(path));
    }
    @DeleteMapping("/media/{mediaId}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void delete(@PathVariable UUID mediaId,Authentication auth){var photo=media.findById(mediaId).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Photo not found"));trips.requireTrip(photo.getTripId(),uid(auth));if(!photo.getUploadedBy().equals(uid(auth)))trips.requireManager(trips.requireMember(photo.getTripId(),uid(auth)));try{Files.deleteIfExists(root.resolve(photo.getStorageKey()).normalize());}catch(IOException e){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Could not remove photo file",e);}activityFeed.record(photo.getTripId(),uid(auth),"PHOTO_DELETED","media",mediaId,Map.of("fileName",photo.getFileName()));media.delete(photo);}
    private UUID uid(Authentication auth){return(UUID)auth.getPrincipal();}
    private boolean validImageHeader(byte[] b,String mime){return switch(mime){case "image/png"->b.length>=8&&(b[0]&255)==0x89&&b[1]==0x50&&b[2]==0x4e&&b[3]==0x47;case "image/jpeg"->b.length>=3&&(b[0]&255)==0xff&&(b[1]&255)==0xd8&&(b[2]&255)==0xff;case "image/gif"->b.length>=6&&b[0]=='G'&&b[1]=='I'&&b[2]=='F'&&b[3]=='8';case "image/webp"->b.length>=12&&b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P';default->false;};}
}
