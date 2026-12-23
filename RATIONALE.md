# Rationale: why these tests, and what happens when the waitlist arrives

## Why these scenarios

The scenarios start from what would hurt the restaurant, not from a list of endpoints.

| Risk | What the diner or owner would see | Tests |
| --- | --- | --- |
| A retry books twice | A table held for nobody | B-03, R-20, and the other key cases |
| Two parties get one table | One of them is turned away at the door | B-04, R-14 to R-18 |
| A change to a table breaks a booking | A party arrives to a table that is gone or too small | T-12, T-13 |
| Bad details are saved | A booking nobody can honour or call about | T-04, R-06, B-13 |
| A refusal is unclear | The diner cannot tell what to fix | Every error case |

Values were chosen in two ways:

- **A few from each group.** One blank name stands for all blank names. Trying twenty would take longer and find nothing new.
- **At each limit and just outside it.** Mistakes such as `<` instead of `<=` only show there. That is why R-15 starts a booking one minute too early for the table to be free, and R-16 starts one at the exact minute it becomes free.

The past-date case shows why both ways of booking are tested. A booking request refuses yesterday (B-08), while the older reservations address accepts it (R-25), because the API keeps the older address as it was.

## Why these checks

- **Look at what is stored, not only at the reply.** An API can answer a retry perfectly and still save a second booking. When a copy of the API was made to do exactly that, only the check on the reservation list caught it.
- **Check that the first booking has not changed.** A 409 to the second diner means little if the first diner's booking was overwritten.
- **Check errors as closely as successes.** The booking app has to act on `code` and `fields`, so a refusal with the wrong code is as much a fault as a wrong booking.
- **Be stricter than the contract about missing fields.** The contract does not mark any response field as required, so an empty reply would satisfy it. The schemas here require each field.
- **Be relaxed about new fields.** An extra field breaks nothing. This was checked against a copy of the API that sends one.

## Why it is built this way

- **From the outside.** The suite sends real requests and never uses the API's code, so the API can be rewritten without changing a test.
- **Each test makes its own data.** A failure then points to one cause, and tests can run in any order.
- **Values live in data files.** To try another invalid value, add an entry to a JSON file.
- **Two guards on the pipeline.** Any failing test turns it red, and so does a run that finds no tests at all.

## How the suite takes on the waitlist

The API's own [design](api/docs/RATIONALE.md) plans the waitlist like this: a diner asks to join by sending `"joinWaitlist": true`, and the booking request comes back with the status `WAITLISTED`. The points below assume it is built that way.

**What stays the same.** A diner who does not ask to join still gets 409 for a taken table, so B-04 and R-14 keep passing unchanged. If they fail when the waitlist is added, it has broken a promise the API makes today.

**What could need a change.** A waitlisted request has no reservation yet, and the current schema requires a `reservationId`. It would get its own schema. The current one stays strict, so a confirmed booking can never lose its reservation unnoticed.

**What is added.** One new test class beside the other booking request tests, one schema, and one or two data files. The code that adds tables, makes bookings, creates keys and checks errors is reused. The first new cases would be:

| New case | Why it matters |
| --- | --- |
| Joining the waitlist for a taken table makes no reservation | The table must not be given out twice |
| Joining twice with the same key gives one place in the queue | The retry promise applies to the waitlist too |
| When a booking is cancelled, the diner who joined first is offered the table | The queue must be fair |
| Leaving the waitlist means no offer is made | A table must not be held for someone who has gone |

## The improvement: one link to the latest report

The latest report from `main` is always at **<https://nasser-jadagwa-samiru.github.io/api-testing-a-selassies-table/>**.

**Why it is worth having.** A report only helps the owner if they can reach it. Without this link they would need a GitHub account, would have to find the right run, and would have to download a file that GitHub deletes after a time. Now they can bookmark one page and open it on a phone. The team can send the same link when someone asks whether booking still works.

**What it shows.** The page is replaced after every push to `main`, including when tests fail, because an owner who only sees good news cannot trust the page. A trial on another branch never changes it.

**What was accepted in return:**

- The page is public. It holds only made-up test data, which is one more reason never to run the suite against the live restaurant.
- It shows only the latest report. Older ones stay with their runs on GitHub until they expire.
- If a run produces no report, the page keeps the previous one. The pipeline is still red, and the date at the top shows the report's age.
