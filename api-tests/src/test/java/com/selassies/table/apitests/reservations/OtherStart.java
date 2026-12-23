package com.selassies.table.apitests.reservations;

record OtherStart(String scenario, int minutesLater) {

    // Shown in the report as the name of the case.
    @Override
    public String toString() {
        return scenario;
    }
}
