package com.selassies.table.apitests.reservations;

import java.time.LocalDate;
import java.util.Map;

// The date is a number of days from today, so the test data never goes out of date.
public record Booking(int daysFromToday, String time, int partySize, String guestName,
        String phone) {

    public Map<String, Object> requestFor(int tableId) {
        return Map.of(
                "tableId", tableId,
                "date", LocalDate.now().plusDays(daysFromToday).toString(),
                "time", time,
                "partySize", partySize,
                "guestName", guestName,
                "phone", phone);
    }
}
