package UI.AIML.CSL.helperUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Shared date/time parsing used by OntologyDiscovery and SemanticJobDiscovery. */
public final class CslGridParser {

    /** The grid prints UTC; QA works in IST, and reports should match. */
    public static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    /** e.g. "Sep 24, 2026, 8:11 AM" (UTC suffix stripped before parsing) */
    public static final DateTimeFormatter GRID_STAMP =
            DateTimeFormatter.ofPattern("MMM d, yyyy, h:mm a", Locale.ENGLISH);

    public static final DateTimeFormatter IST_STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'IST'");

    private CslGridParser() {}

    /**
     * Parses a grid timestamp of the form "Sep 24, 2026, 8:11 AM UTC"
     * and returns the same instant expressed in IST, or null when the
     * text does not match that format.
     */
    public static ZonedDateTime parseGridStamp(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String cleaned = text.replace("UTC", "").replace(" ", " ").trim(); // narrow no-break space
        try {
            LocalDateTime utc = LocalDateTime.parse(cleaned, GRID_STAMP);
            return utc.atZone(ZoneId.of("UTC")).withZoneSameInstant(IST);
        } catch (Exception e) {
            return null;
        }
    }
}
