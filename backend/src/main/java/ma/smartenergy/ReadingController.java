package ma.smartenergy;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/readings")
public class ReadingController {

    record Reading(@NotNull Long buildingId,
                   @NotNull @PastOrPresent LocalDate date,
                   @NotNull @DecimalMin("0") @Digits(integer = 8, fraction = 2) BigDecimal kwh) {
    }

    private final JdbcClient jdbc;
    private final Access access;

    ReadingController(JdbcClient jdbc, Access access) {
        this.jdbc = jdbc;
        this.access = access;
    }

    @GetMapping
    List<Map<String, Object>> list(Authentication auth,
                                   @RequestParam(required = false) Long buildingId,
                                   @RequestParam(required = false) LocalDate from,
                                   @RequestParam(required = false) LocalDate to) {
        var period = new Period(from, to);
        return jdbc.sql("SELECT id, building_id AS \"buildingId\", to_char(date, 'YYYY-MM-DD') AS date, kwh "
                        + "FROM readings WHERE building_id IN (:ids) AND readings.date BETWEEN :from AND :to "
                        + "ORDER BY readings.date, building_id")
                .param("ids", access.scope(auth, buildingId))
                .param("from", period.from())
                .param("to", period.to())
                .query().listOfRows();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(Authentication auth, @Valid @RequestBody Reading r) {
        access.check(auth, r.buildingId());
        long id = jdbc.sql("INSERT INTO readings (building_id, date, kwh, saisi_par) "
                        + "VALUES (:building, :date, :kwh, :user) "
                        + "ON CONFLICT (building_id, date) DO NOTHING RETURNING id")
                .param("building", r.buildingId())
                .param("date", r.date())
                .param("kwh", r.kwh())
                .param("user", Access.userId(auth))
                .query(Long.class).optional()
                .orElseThrow(() -> ApiException.conflict("Un relevé existe déjà pour ce bâtiment à cette date"));
        return Map.of("id", id, "buildingId", r.buildingId(), "date", r.date().toString(), "kwh", r.kwh());
    }
}
