# API tests for Selassie's Table

[![API tests](https://github.com/nasser-jadagwa-samiru/api-testing-a-selassies-table/actions/workflows/api-tests.yml/badge.svg?branch=main)](https://github.com/nasser-jadagwa-samiru/api-testing-a-selassies-table/actions/workflows/api-tests.yml)

Selassie's Table is a restaurant that takes bookings through a REST API. This repository holds automated tests that check the API keeps its promises. The two that matter most: sending the same booking twice makes only one, and a table that is taken is never given to someone else.

**[See the latest test report](https://nasser-jadagwa-samiru.github.io/api-testing-a-selassies-table/)**

## Run the tests

You need JDK 21 and Maven, with port 8080 free. Start the API and leave it running:

```bash
cd api
mvn spring-boot:run
```

Then, in a second terminal:

```bash
cd api-tests
mvn test
```

[TESTPLAN.md](TESTPLAN.md) explains how to use Docker, test an API at another address, and build the report.

## What is here

| Path | What it is |
| --- | --- |
| [TESTPLAN.md](TESTPLAN.md) | What is tested, how to run it, and every test case |
| [TEST-NOTE.md](TEST-NOTE.md) | What is and is not covered, and the defects found |
| [RATIONALE.md](RATIONALE.md) | Why these tests, and how they take on the coming waitlist |
| `api/` | The API under test, unchanged |
| `api-tests/` | The tests, with their data and Dockerfile |
| `postman/` | A Postman collection for trying the API by hand |
| `sample-report/` | A saved copy of the report, to open in a browser |
| `.github/workflows/` | The pipeline that runs the tests on every push |
