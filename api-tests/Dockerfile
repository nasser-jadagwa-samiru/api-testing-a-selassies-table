# Runs the API tests against the API at API_BASE_URL. The container's exit code is the result:
# 0 when every test passes, anything else when one fails.
FROM maven:3.10.3-eclipse-temurin-21-noble

WORKDIR /suite

# Libraries are downloaded before the tests are copied in, so changing a test does not download
# them again.
COPY pom.xml .
RUN mvn -B test-compile

COPY src src

# No test carries this tag, so none runs: there is no API during a build. Maven still compiles the
# tests and fetches its JUnit runner, which it only downloads once it has found tests.
RUN mvn -B test -Dgroups=none-during-build -DfailIfNoTests=false

# Offline, so a run never depends on a download. Extra arguments go to Maven, for example
# -Dtest=ReservationRetryTest.
ENTRYPOINT ["mvn", "-B", "-o", "test"]
