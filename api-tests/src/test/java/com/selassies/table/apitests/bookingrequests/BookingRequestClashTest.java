package com.selassies.table.apitests.bookingrequests;

import static com.selassies.table.apitests.support.ApiSpecs.tableTaken;
import static com.selassies.table.apitests.support.RetryKeys.newKey;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.selassies.table.apitests.reservations.Booking;
import com.selassies.table.apitests.reservations.ReservationsApi;
import com.selassies.table.apitests.support.TestFiles;
import com.selassies.table.apitests.tables.Table;
import com.selassies.table.apitests.tables.TablesApi;
import io.qameta.allure.Description;
import io.restassured.response.Response;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Booking requests: one table, one party at a time")
class BookingRequestClashTest {

    private final TablesApi tables = new TablesApi();
    private final ReservationsApi reservations = new ReservationsApi();
    private final BookingRequestsApi bookingRequests = new BookingRequestsApi();
    private final Table table = TestFiles.read("tables/valid-table.json", Table.class);
    private final Booking booking = Booking.read("valid-booking.json");
    private final Booking otherDiner = Booking.read("other-diner-same-time.json");

    @Test
    @DisplayName("B-04: A table that is already taken cannot be booked by another diner")
    @Description("Two diners ask for the same table at the same time. The second must be refused "
            + "and offered alternatives. The first booking must not change, and must be the only "
            + "one for the table.")
    void refusesTakenTable() {
        int tableId = tables.add(table);
        // A second table that is free at that time, so there is one to suggest.
        tables.add(table);
        Response first = bookingRequests.add(booking.requestFor(tableId), newKey());
        int firstId = first.path("id");
        int firstReservationId = first.path("reservationId");
        Map<String, Object> firstBefore = bookingRequests.fetch(firstId);

        bookingRequests.post(otherDiner.requestFor(tableId), newKey()).then()
                .spec(tableTaken())
                .body("alternatives.sameTable", not(empty()))
                .body("alternatives.sameTime", not(empty()))
                .body("alternatives.sameTime.tableId", not(hasItem(tableId)));

        assertEquals(firstBefore, bookingRequests.fetch(firstId),
                "The first booking must stay as it was");
        assertEquals(List.of(firstReservationId), reservations.idsForTable(tableId),
                "The first booking must be the only one for the table");
    }
}
