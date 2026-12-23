# Test plan: Selassie's Table reservation API

## 1. Introduction

Selassie's Table takes bookings through a REST API. This plan describes the automated tests that check the API does what its contract, [api/docs/openapi.json](api/docs/openapi.json), says it does.

Two failures would hurt the restaurant most, so they get the closest attention:

- **A diner is booked twice** because their app timed out and sent the same booking again.
- **Two diners are given the same table** at the same time.

## 2. Objectives

1. Check every endpoint in the contract: status code, headers and body, for errors as well as successes.
2. Prove that a repeated booking creates only one reservation.
3. Prove that a taken table is refused and the first booking is left alone.
4. Run on every push, and fail the pipeline if any test fails.
5. Produce a report the restaurant owner can read.

### The tests that matter most

| What it proves | Test cases | How |
| --- | --- | --- |
| **Retry safety** | **B-03**, **R-20** | Send the same booking twice with the same `Idempotency-Key`. The second answer must be 200 with the same id and `Idempotency-Replayed: true`, **and** the reservation list must hold exactly one booking for that table. |
| **A conflict is refused** | **B-04**, **R-14** | A different diner, with a different key, asks for the same table and time. The answer must be 409 `TABLE_TAKEN`, the first booking must be unchanged, and the list must still hold exactly one booking for that table. |

Neither test relies on the response alone. The response is what the API claims; the reservation list is what it did.

## 3. Scope

### In scope

All 13 operations in the contract:

| Endpoint | Methods | Test cases |
| --- | --- | --- |
| `/api/tables` | GET, POST | T-01 to T-05 |
| `/api/tables/{id}` | GET, PUT, DELETE | T-06 to T-17 |
| `/api/reservations` | GET, POST | R-01, R-03, R-06 to R-09, R-12 to R-16, R-18, R-20 to R-25 |
| `/api/reservations/{id}` | GET, PUT, DELETE | R-02, R-04 to R-06, R-09 to R-11, R-13, R-17, R-19, R-27 to R-29 |
| `/api/reservations/{id}/history` | GET | R-10, R-11, R-26 |
| `/api/booking-requests` | POST | B-01, B-03 to B-15, B-18 |
| `/api/booking-requests/{id}` | GET | B-02, B-16, B-17 |

### Out of scope

| Not tested | Why |
| --- | --- |
| Performance and load | This suite checks correctness, not speed. |
| Security and login | The API has no authentication. |
| Many requests at the same instant | The API's own tests in `api/` cover this. |
| A retry key expiring after 24 hours | It needs control of the API's clock, which is not possible from outside. |
| Data surviving a restart | The API keeps its data in memory by design. |
| Wrong HTTP method, content type or `Accept` header (405, 415, 406) | The contract does not describe these answers. |

## 4. Approach

- **Black box.** The tests send real HTTP requests to a running API and never use its code.
- **Choosing values.** Equivalence partitioning picks a few values from each valid and invalid group. Boundary value analysis picks values at each limit and just outside it: a table for 4 is tried with parties of 4 and 5.
- **Independent tests.** The API cannot be reset, so each test creates the tables and bookings it needs. Tests run in any order and do not rely on the data the API starts with.
- **Dates never go stale.** Test data holds a number of days from today, not a fixed date.
- **No values in test code.** Names, sizes, times and limits come from JSON files. The API's address comes from configuration.
- **One test, many inputs.** Where the same check applies to many inputs, one parameterized test runs them all.
- **Structure.** Each resource has its own folder of tests. Clashes and retries have their own classes inside it. Each test reads as given, when, then.

### Checking responses

Every response is checked for its status code. Beyond that:

- **Every create** must have a `Location` and a body that matches the JSON schema. The main case for each endpoint (T-02, R-01, B-01) also follows the `Location` to the new record.
- **Every retry** must have `Idempotency-Replayed: true`. B-03 and R-20 also check its `Location` and schema.
- **Every error** must match the error schema.
- **Reading and changing one record** is checked against the schema in the main case of each endpoint (T-06, T-07, R-02, R-04, R-26, B-02). Other cases check the values they are about.
- **Lists** are checked by finding the test's own records in them.

The contract does not mark any response field as required, so an empty body would satisfy it. The schemas used here are stricter and require each field.

An unexpected **new** field never fails a test, so the coming waitlist can add some.

Every error listed in section 7 must have `timestamp`, `status`, `error`, `message` and `fields`. A `code` must be present where section 7 names one, and absent otherwise.

### Proving the key tests can fail

A test that cannot fail proves nothing. On a throwaway copy of the API, each protection is broken on purpose and the tests must go red:

| What is broken | What must fail |
| --- | --- |
| The API forgets retry keys | B-03, R-20 (the retry is refused with 409) |
| The API answers a retry correctly but stores a second booking | B-03, R-20 (the list holds two bookings) |
| The API stops checking for overlapping bookings | B-04, R-14 (the second diner gets 201) |
| A taken table is refused, but no other table is suggested | B-04, R-14 (the list of other tables is empty) |

The pipeline is proved the same way: a failing test is pushed on a branch, and the pipeline must go red.

## 5. Tools

| Tool | What it is for |
| --- | --- |
| Java 21 and Maven | Build and run the tests |
| REST Assured | Send requests and check responses |
| REST Assured JSON schema validator | Check the shape of response bodies |
| JUnit 5 | Organise, parameterize and run the tests |
| Allure | Turn results into a readable report |
| Postman | Explore the endpoints by hand |
| Docker | Run the suite the same way on any machine |
| GitHub Actions | Run the suite on every push |

Exact versions are pinned in `api-tests/pom.xml`, `api-tests/Dockerfile` and `.github/workflows/api-tests.yml`.

## 6. Environment and how to run

**Needs:** JDK 21, Maven, and port 8080 free.

1. Start the API and leave it running:

   ```bash
   cd api
   mvn spring-boot:run
   ```

   It is ready when `http://localhost:8080/api/tables` shows a list of tables.

2. In a second terminal, run the suite:

   ```bash
   cd api-tests
   mvn test
   ```

To test an API at another address, set `API_BASE_URL` first:

```bash
export API_BASE_URL=http://localhost:9090      # macOS, Linux, Git Bash
$env:API_BASE_URL = "http://localhost:9090"    # PowerShell
```

No test data needs preparing or cleaning up. Restarting the API clears everything the tests created.

### With Postman

To try the endpoints by hand, import [postman/selassies-table.postman_collection.json](postman/selassies-table.postman_collection.json) into Postman. Start the API as in step 1, then send the requests in order, from the first folder to the last: each one saves the ids that later ones need. For an API at another address, change the collection's `baseUrl` variable.

### With Docker

The suite itself then needs only Docker. Start the API as in step 1, and run these from the root of the repository:

```bash
docker build -t selassies-api-tests api-tests
docker run --rm -e API_BASE_URL=http://host.docker.internal:8080 selassies-api-tests
```

- `host.docker.internal` is how a container reaches the computer it runs on. On Linux, add `--add-host=host.docker.internal:host-gateway` before the image name.
- The exit code is 0 only when every test passes.
- To run one class, add for example `-Dtest=ReservationRetryTest` at the end.
- Build the image again after changing a test.

### The Allure report

Building the report also needs Node 22.18 or later. After running the suite with Maven, still in `api-tests`:

```bash
npx --yes allure@3.33.0 generate target/allure-results
```

Then open `api-tests/target/allure-report/index.html` in a browser. The first run downloads Allure, so it needs the internet.

- Results from earlier runs stay in `target/allure-results` and appear in the report as retries. To report on one run alone, run the suite with `mvn clean test`.
- On every push, the pipeline publishes the report as `allure-report.html`, even when tests fail. It is under **Artifacts** on the run's page in GitHub Actions.
- The latest report from `main` is always at **<https://nasser-jadagwa-samiru.github.io/api-testing-a-selassies-table/>**, which needs no GitHub account. It is replaced after every push to `main`, even when tests fail. If a run produces no report, for example because the API did not start, the page keeps the previous one, so check the date at the top.
- `sample-report/allure-report.html` is a sample from a run where every test passed.

## 7. Test cases

In every case, "a table" means a new table made for that test, and "a booking" is made for a future date. An "unknown id" is one that no record has. **Bold** marks the key tests.

### Tables

| ID | Endpoint | Scenario | Precondition / test data | Expected result |
| --- | --- | --- | --- | --- |
| T-01 | GET `/api/tables` | List the tables | A table | 200; the list contains it |
| T-02 | POST `/api/tables` | Add a table | Valid label, seats, area | 201; `Location` leads to the new table; body matches what was sent |
| T-03 | POST `/api/tables` | Values at the limits | Seats 1 and 20; label of 1 and 50 characters; area of 1 and 50 characters | 201; body matches what was sent |
| T-04 | POST `/api/tables` | Invalid fields | Seats 0, 21 or missing; label or area blank, missing or 51 characters | 400; `fields` names the bad field; nothing is stored |
| T-05 | POST `/api/tables` | Unreadable body | Not JSON; no body | 400; `fields` is empty; nothing is stored |
| T-06 | GET `/api/tables/{id}` | Fetch one table | A table | 200; its details |
| T-07 | PUT `/api/tables/{id}` | Change a table | A table; new label, seats, area | 200; reading it back shows the new details |
| T-08 | PUT `/api/tables/{id}` | Invalid change | A table; the data from T-04 | 400; `fields` names the bad field; the table is unchanged |
| T-09 | DELETE `/api/tables/{id}` | Remove an unused table | A table with no bookings | 204, no body; reading it back gives 404 |
| T-10 | GET, PUT, DELETE `/api/tables/{id}` | Unknown table | Unknown id | 404 |
| T-11 | GET, PUT, DELETE `/api/tables/{id}` | Id is not a number | Text as the id | 400; `fields` names `id` |
| T-12 | DELETE `/api/tables/{id}` | Remove a table with an upcoming booking | A table with a booking | 409 `TABLE_HAS_BOOKINGS`; the table and the booking are unchanged |
| T-13 | PUT `/api/tables/{id}` | Fewer seats than a booked party | A table with a booking; seats one below the party | 409 `SEATS_BELOW_BOOKED_PARTY`; the table is unchanged |
| T-14 | PUT `/api/tables/{id}` | Exactly as many seats as the booked party | A table with a booking; seats equal to the party | 200; the new seats are saved |
| T-15 | DELETE `/api/tables/{id}` | Remove a table after its booking is cancelled | A table whose only booking was cancelled | 204; reading it back gives 404 |
| T-16 | PUT `/api/tables/{id}` | Unreadable change | A table; not JSON; no body | 400; `fields` is empty; the table is unchanged |
| T-17 | DELETE `/api/tables/{id}` | Remove a table whose only booking is in the past | A table with a booking for yesterday | 204; reading it back gives 404 |

### Reservations

| ID | Endpoint | Scenario | Precondition / test data | Expected result |
| --- | --- | --- | --- | --- |
| R-01 | POST `/api/reservations` | Make a reservation | A table; valid details | 201; `Location` leads to the reservation; body matches what was sent |
| R-02 | GET `/api/reservations/{id}` | Fetch one reservation | A booking | 200; its details |
| R-03 | GET `/api/reservations` | List reservations, with and without a date | Bookings on two dates | 200; without a date, both are listed; with a date, only that date's |
| R-04 | PUT `/api/reservations/{id}` | Change a reservation | A booking; new table, date, time, party and guest | 200; reading it back shows the new details |
| R-05 | DELETE `/api/reservations/{id}` | Cancel a reservation | A booking | 204, no body; reading it back gives 404; it leaves the list |
| R-06 | POST `/api/reservations`, PUT `/api/reservations/{id}` | Invalid fields | Each field missing; name or phone blank; party of 0; name of 101 characters; phone of 21; unreadable date or time | 400; `fields` names the bad field; nothing is stored or changed |
| R-07 | POST `/api/reservations` | Values at the limits | Party of 1; party equal to the seats; name of 1 and 100 characters; phone of 1 and 20 | 201; the value at its limit comes back unchanged |
| R-08 | POST `/api/reservations` | Unreadable body | Not JSON; no body | 400; `fields` is empty; nothing is stored |
| R-09 | POST `/api/reservations`, PUT `/api/reservations/{id}` | Unknown table | Unknown table id | 404; nothing is stored or changed |
| R-10 | GET, PUT, DELETE `/api/reservations/{id}`, GET `/api/reservations/{id}/history` | Unknown reservation | Unknown id | 404 |
| R-11 | GET, PUT, DELETE `/api/reservations/{id}`, GET `/api/reservations/{id}/history` | Id is not a number | Text as the id | 400; `fields` names `id` |
| R-12 | GET `/api/reservations` | Date filter is not a date | Text as the date; a day that does not exist | 400; `fields` names `date` |
| R-13 | POST `/api/reservations`, PUT `/api/reservations/{id}` | Party too large | One more guest than the table seats | 422 `PARTY_TOO_LARGE`; nothing is stored or changed |
| **R-14** | POST `/api/reservations` | **Conflict: another diner wants a taken table** | A booking; a second, free table; a different guest and key, same table and time | 409 `TABLE_TAKEN`; `alternatives` offers another time and another table; the first booking is unchanged; exactly one booking for the table |
| R-15 | POST `/api/reservations` | Overlapping times | A booking; starts 1 h 59 min before and after it | 409 `TABLE_TAKEN`; exactly one booking for the table |
| R-16 | POST `/api/reservations` | Back-to-back times | A booking; starts exactly 2 h before and after it | 201 |
| R-17 | PUT `/api/reservations/{id}` | Move onto a taken time | Two bookings on one table | 409 `TABLE_TAKEN` with `alternatives`; the moved booking stays where it was |
| R-18 | POST `/api/reservations` | Cancelling frees the table | A cancelled booking; same table and time | 201 |
| R-19 | DELETE `/api/reservations/{id}` | Cancel twice | A cancelled booking | 404 |
| **R-20** | POST `/api/reservations` | **Retry safety: the same request twice** | A table; the same body and key both times | First 201, then 200 with the same id, `Location` and `Idempotency-Replayed: true`; exactly one booking for the table |
| R-21 | POST `/api/reservations` | The same request twice, without a key | A table; the same body both times | First 201, then 409 `TABLE_TAKEN`; exactly one booking for the table |
| R-22 | POST `/api/reservations` | Key reused for a different booking | A booking made with a key; same key, different time | 422 `IDEMPOTENCY_KEY_REUSED`; the first booking is unchanged; exactly one booking for the table |
| R-23 | POST `/api/reservations` | Late retry after a cancel | A booking made with a key, then cancelled | 410 `RESERVATION_CANCELLED`; no booking for the table |
| R-24 | POST `/api/reservations` | Bad key | Blank key; key of 256 characters | 400 `IDEMPOTENCY_KEY_MISSING`; 400 `IDEMPOTENCY_KEY_TOO_LONG`; nothing is stored |
| R-25 | POST `/api/reservations` | Date in the past | A table; yesterday | 201: this endpoint has no past-date rule |
| R-26 | GET `/api/reservations/{id}/history` | History outlives a cancel | A booking, changed and then cancelled | 200; `CREATED`, `UPDATED`, `CANCELLED` in that order, with the details before and after each |
| R-27 | PUT `/api/reservations/{id}` | Change a reservation in place | A booking; same table and time, one guest fewer | 200, not a clash with itself; reading it back shows the new party |
| R-28 | PUT `/api/reservations/{id}` | Change a cancelled reservation | A cancelled booking; valid new details | 404; the table has no booking |
| R-29 | PUT `/api/reservations/{id}` | Unreadable change | A booking; not JSON; no body | 400; `fields` is empty; the booking is unchanged |

### Booking requests

| ID | Endpoint | Scenario | Precondition / test data | Expected result |
| --- | --- | --- | --- | --- |
| B-01 | POST `/api/booking-requests` | Reserve a table | A table; valid details; a new key | 201; `Location` leads to the booking request; status `CONFIRMED`; `endsAt` is 2 h after `time`; the reservation can be read at `/api/reservations/{id}` |
| B-02 | GET `/api/booking-requests/{id}` | Fetch one booking request | A booking request | 200; its details |
| **B-03** | POST `/api/booking-requests` | **Retry safety: the same request twice** | A table; the same body and key both times | First 201, then 200 with the same id, `Location` and `Idempotency-Replayed: true`; exactly one booking for the table |
| **B-04** | POST `/api/booking-requests` | **Conflict: another diner wants a taken table** | A booking request; a second, free table; a different guest and key, same table and time | 409 `TABLE_TAKEN`; `alternatives` offers another time and another table; the first booking is unchanged; exactly one booking for the table |
| B-05 | POST `/api/booking-requests` | Bad key | No key; blank key; key of 256 characters | 400 `IDEMPOTENCY_KEY_MISSING` for the first two; 400 `IDEMPOTENCY_KEY_TOO_LONG` for the last; nothing is stored |
| B-06 | POST `/api/booking-requests` | Longest key | Key of 255 characters | 201 |
| B-07 | POST `/api/booking-requests` | Key reused for a different booking | A booking request; same key, different time | 422 `IDEMPOTENCY_KEY_REUSED`; the first booking is unchanged; exactly one booking for the table |
| B-08 | POST `/api/booking-requests` | Date in the past | A table; yesterday, within opening hours | 422 `BOOKING_IN_PAST`; nothing is stored |
| B-09 | POST `/api/booking-requests` | First and last start times | 12:00; 20:00 | 201 |
| B-10 | POST `/api/booking-requests` | Outside opening hours | 11:59; 20:01 | 422 `OUTSIDE_OPENING_HOURS`; nothing is stored |
| B-11 | POST `/api/booking-requests` | Party too large | One more guest than the table seats | 422 `PARTY_TOO_LARGE`; nothing is stored |
| B-12 | POST `/api/booking-requests` | Values at the limits | The data from R-07 | 201; the value at its limit comes back unchanged |
| B-13 | POST `/api/booking-requests` | Invalid fields | The data from R-06 | 400; `fields` names the bad field; nothing is stored |
| B-14 | POST `/api/booking-requests` | Unreadable body | Not JSON; no body | 400; `fields` is empty; nothing is stored |
| B-15 | POST `/api/booking-requests` | Unknown table | Unknown table id | 404; nothing is stored |
| B-16 | GET `/api/booking-requests/{id}` | Unknown booking request | Unknown id | 404 |
| B-17 | GET `/api/booking-requests/{id}` | Id is not a number | Text as the id | 400; `fields` names `id` |
| B-18 | POST `/api/booking-requests` | Late retry after a cancel | A booking request whose reservation was cancelled | 200 with status `CANCELLED`; no booking for the table |

## 8. Known differences between the contract and the API

Found while preparing this plan, and reported in the test note rather than hidden by a test:

- `partySize` and `seats` are not marked as required, but leaving either out gives 400. T-04, R-06 and B-13 expect the 400.
- The contract says `partySize` and `seats` are whole numbers, but the API accepts `2.7` and stores 2. It also accepts a number sent as text, such as `"2"`. This is a defect. It has no test, because one that expects a refusal would keep the pipeline red until the API is fixed, and one that expects 2 would approve the defect.
- The contract does not say that `before` is `null` on the first history event. R-26 expects the `null`.

## 9. Pass criteria

- Every test case in section 7 is automated and passes.
- No test is skipped or weakened to get a pass. If a test exposes a defect, the defect is recorded in the test note.
- Each key test has been seen to fail when the API is broken on purpose.
- The pipeline has been seen to go red when a test fails.

## 10. Deliverables

- This test plan
- The REST Assured suite, in `api-tests/`
- A [Postman collection](postman/selassies-table.postman_collection.json) covering the same endpoints
- A Dockerfile that runs the suite
- A GitHub Actions workflow that publishes the results even when tests fail
- An Allure report on every run, with a sample in the repository and the latest one at a public link
- A test note, [TEST-NOTE.md](TEST-NOTE.md): what is and is not covered, and the defects found
- A rationale, [RATIONALE.md](RATIONALE.md): why these scenarios and checks, and how the suite takes on the waitlist
