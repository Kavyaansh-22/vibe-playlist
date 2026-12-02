package dev.vibeplaylist.room;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** A room request we refuse, with the reason to show the person. */
public class RoomException extends ErrorResponseException {

    private RoomException(HttpStatus status, String detail) {
        super(status, ProblemDetail.forStatusAndDetail(status, detail), null);
    }

    static RoomException notFound() {
        return new RoomException(HttpStatus.NOT_FOUND, "This room doesn't exist or has expired");
    }

    static RoomException notHost() {
        return new RoomException(HttpStatus.FORBIDDEN, "Only the person who made the room can do that");
    }

    /** 409: the request is fine, but not in the room's current state. */
    static RoomException conflict(String detail) {
        return new RoomException(HttpStatus.CONFLICT, detail);
    }
}
