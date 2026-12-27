package ma.smartenergy;

import java.time.LocalDate;

/** Période facultative : les bornes absentes sont ouvertes. */
record Period(LocalDate from, LocalDate to) {
    Period {
        from = from == null ? LocalDate.of(1900, 1, 1) : from;
        to = to == null ? LocalDate.of(9999, 12, 31) : to;
        if (from.isAfter(to)) {
            throw ApiException.invalid("La date de début est après la date de fin");
        }
    }
}
