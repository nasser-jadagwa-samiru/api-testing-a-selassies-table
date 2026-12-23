package com.selassies.table.apitests.reservations;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.hasEntry;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import com.selassies.table.apitests.support.TestFiles;
import org.hamcrest.Matcher;

// The date is a number of days from today, so the test data never goes out of date.
public record Booking(int daysFromToday, String time, int partySize, String guestName,
        String phone) {

    // The API's clock is on UTC, which is also Accra time. Read once, so a run that passes
    // midnight still uses one date throughout.
    private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

    public String date() {
        return TODAY.plusDays(daysFromToday).toString();
    }

    public static Booking read(String file) {
        return TestFiles.read("reservations/" + file, Booking.class);
    }

    public Booking withPartySize(int newPartySize) {
        return new Booking(daysFromToday, time, newPartySize, guestName, phone);
    }

    public Booking startingLater(int minutes) {
        String newTime = LocalTime.parse(time).plusMinutes(minutes).toString();
        return new Booking(daysFromToday, newTime, partySize, guestName, phone);
    }

    public Map<String, Object> requestFor(int tableId) {
        return Map.of(
                "tableId", tableId,
                "date", date(),
                "time", time,
                "partySize", partySize,
                "guestName", guestName,
                "phone", phone);
    }

    // Matches a reply that shows this booking on that table. Other fields are ignored.
    public Matcher<Map<String, Object>> shownOn(int tableId) {
        return allOf(
                hasEntry("tableId", (Object) tableId),
                hasEntry("date", (Object) date()),
                hasEntry("time", (Object) timeWithSeconds()),
                hasEntry("partySize", (Object) partySize),
                hasEntry("guestName", (Object) guestName),
                hasEntry("phone", (Object) phone));
    }

    // The API is sent 13:00 and answers 13:00:00.
    private String timeWithSeconds() {
        return LocalTime.parse(time).format(DateTimeFormatter.ISO_LOCAL_TIME);
    }
}
