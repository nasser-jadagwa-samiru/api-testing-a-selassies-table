# Test note: what the suite covers, and what it does not

The suite has 64 test cases, which run as 158 checks because many cases try several inputs. All of them pass on the current API. [TESTPLAN.md](TESTPLAN.md) describes each case.

## What is covered

- **All 13 operations** in the contract, across tables, reservations and booking requests.
- **Successes:** status and body, and for everything created, its `Location` and the shape of the full reply.
- **Refusals:** invalid and missing fields, unreadable bodies, unknown records, ids that are not numbers, parties too large, taken tables, and bad or reused retry keys. Each one checks the error body. When a create or a change is refused, the test also looks at what is stored, unless the id matches no record and there is nothing to compare.
- **Limits:** the values at each limit and just outside it, such as a party of 4 and a party of 5 at a table for 4.

### The two results that matter most

| Promise to the diner | Tests | Result |
| --- | --- | --- |
| Sending the same booking twice makes only one | B-03, R-20 | Pass |
| A taken table is refused, and the first booking is left alone | B-04, R-14 | Pass |

Each test looks at the list of reservations afterwards, and does not rely on the reply alone.

## Proof that the tests can fail

The full suite was run against copies of the API that were broken on purpose:

| What was broken | Tests that failed |
| --- | --- |
| The API forgets retry keys | **B-03**, **R-20**, B-07, B-18, R-22, R-23 |
| The API answers a retry correctly but stores a second booking | **B-03**, **R-20**, B-18, R-23 |
| The API stops checking for overlapping bookings | **B-04**, **R-14**, R-15, R-17, R-21 |
| A taken table is refused, but no other table is suggested | **B-04**, **R-14** |
| `Location` is missing when a reservation is made with a key | **R-14**, **R-20**, R-16, R-18, R-22, R-23 |
| A cancelled reservation can be changed, which brings it back | R-28 |
| An unreadable change gets a server error (500) | T-16, R-29 |
| A past booking stops a table from being removed | T-17 |

In the second case the reply to the retry was perfect. Only the check on the stored reservations found the problem.

The pipeline was proved the same way. On the branch `proof/failing-test`, R-14 was changed to expect the wrong answer. **[The pipeline went red](https://github.com/nasser-jadagwa-samiru/api-testing-a-selassies-table/actions/runs/51422565197)**, and still published the report. That branch is never merged.

## Defects and differences found

Nothing in `api/` was changed. These are for the API's developers:

| Found | Kind | Tested? |
| --- | --- | --- |
| The contract says `partySize` and `seats` are whole numbers, but `2.7` is accepted and stored as 2. A number sent as text, such as `"2"`, is accepted too. | **Defect** | No. A test that expects a refusal would keep the pipeline red until this is fixed, and a test that expects 2 would approve the defect. |
| `partySize` and `seats` are not marked as required, but leaving either out gives 400. | Contract is incomplete | Yes: T-04, R-06 and B-13 expect the 400 |
| `before` is `null` on the first event in a reservation's history, and the contract does not say so. | Contract is incomplete | Yes: R-26 expects the `null` |
| Wrong methods, wrong content types and unknown addresses (405, 415, 404) get a different error body from every other error. An unsupported `Accept` header (406) gets no body. | Not in the contract | No |

## What is not covered

Left out on purpose, with reasons in section 3 of the test plan: speed and load, security, requests at the same instant, retry keys expiring after 24 hours, and data surviving a restart.

Gaps to know about:

- **The contract file is not compared automatically.** The expected shapes were written by hand from `openapi.json`. If that file changes, someone must update the tests.
- **Suggested alternatives are only partly checked.** B-04 and R-14 check that another time and another table are offered, and that the taken table is not among them. They do not book each suggestion to prove it is free.
- **Opening hours are only tested on booking requests.** No test tries a reservation outside opening hours at `/api/reservations`.
- **One key used on both addresses is not tested.** Each test uses its key on one address only.

## Before running it

- **Use a test API, never the restaurant's live one.** The suite adds tables and bookings, and leaves many of them behind.
- **Nobody else should add records during a run.** Some tests check that nothing was saved by comparing the full list before and after.

## What the second run taught us

Passing once does not show that tests are independent. On a second run, everything the first run saved is still there.

- **Retry keys must be new every time.** The API remembers them for 24 hours, so a fixed key would work once and be refused on the next run. This matters even for B-06, which needs a key of exactly 255 characters, so the test builds a new one each time.
- **Each test must make its own table.** While exploring in Postman, a booking request failed because the request that adds the table had not been run first. In the suite, every test that needs a table adds one.
- The finished suite was run twice in a row against the same API, and passed all 158 checks both times.

The pipeline taught a similar lesson. Its first run passed every test and still went red, because the results could not be uploaded: the container had saved them so that only its own user could read them. The pipeline now makes the files readable first.
