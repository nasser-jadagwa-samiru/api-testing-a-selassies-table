package com.selassies.table.apitests.tables;

public record Table(String label, int seats, String area) {

    Table withSeats(int newSeats) {
        return new Table(label, newSeats, area);
    }
}
