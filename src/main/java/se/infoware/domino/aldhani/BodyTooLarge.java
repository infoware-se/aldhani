package se.infoware.domino.aldhani;

import java.io.IOException;

/** Request body exceeded the servlet cap. Callers map this to HTTP 413. */
final class BodyTooLarge extends IOException {
    BodyTooLarge(String message) {
        super(message);
    }
}
