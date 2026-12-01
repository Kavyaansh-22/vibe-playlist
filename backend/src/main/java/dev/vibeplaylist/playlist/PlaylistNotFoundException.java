package dev.vibeplaylist.playlist;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Spring turns ErrorResponseException into a problem+json response with this status. */
public class PlaylistNotFoundException extends ErrorResponseException {

    public PlaylistNotFoundException() {
        super(HttpStatus.NOT_FOUND,
                ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No playlist found for this link"),
                null);
    }
}
