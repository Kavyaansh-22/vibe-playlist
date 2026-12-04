package dev.vibeplaylist.room;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.vibeplaylist.guest.GuestIdFilter;
import dev.vibeplaylist.playlist.Device;
import jakarta.validation.Valid;

/** Group Vibe. Phones poll GET /api/rooms/{code} to see who joined and when the playlist is ready. */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService rooms;

    public RoomController(RoomService rooms) {
        this.rooms = rooms;
    }

    @PostMapping
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody CreateRoomRequest request,
                                               @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId) {
        RoomResponse room = rooms.create(request.languages(), guestId);
        return ResponseEntity.created(URI.create("/api/rooms/" + room.code())).body(room);
    }

    @GetMapping("/{code}")
    public RoomResponse view(@PathVariable String code, @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId) {
        return rooms.view(code, guestId);
    }

    @PostMapping("/{code}/moods")
    public RoomResponse submit(@PathVariable String code, @Valid @RequestBody SubmitMoodRequest request,
                               @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId) {
        return rooms.submit(code, guestId, request.name(), request.mood());
    }

    @PostMapping("/{code}/generate")
    public RoomResponse generate(@PathVariable String code, @RequestAttribute(GuestIdFilter.ATTRIBUTE) String guestId,
                                 @RequestHeader(value = "Sec-CH-UA-Mobile", required = false) String mobileHint,
                                 @RequestHeader(value = "User-Agent", required = false) String userAgent) {
        return rooms.generate(code, guestId, Device.of(mobileHint, userAgent));
    }
}
