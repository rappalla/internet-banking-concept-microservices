---
name: testing-user-service-gradle
description: How to build, unit-test and verify JaCoCo coverage for the standalone Gradle services in internet-banking-concept-microservices (e.g. internet-banking-user-service), including the Maven Central 429 workaround and how to prove tests need no DB/Keycloak/network.
---

# Testing the standalone Gradle services (e.g. `internet-banking-user-service`)

## Layout
- There is **no aggregating root Gradle build**. Every service directory (`internet-banking-user-service`,
  `core-banking-service`, …) is its own project with its own wrapper and `settings.gradle`.
  Always run gradle from **inside** the service directory: `cd internet-banking-user-service && ./gradlew ...`.
- Java 21 is required (`sudo apt-get install -y openjdk-21-jdk-headless`,
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`).

## Maven Central may return HTTP 429 from Devin boxes
If dependency resolution fails with `429 Too Many Requests`, point Gradle at the Google-hosted Maven Central
mirror with an init script (init scripts are outside the repo, so nothing gets committed):

```groovy
// ~/.gradle/init.d/central-mirror.gradle
def mirror = 'https://maven-central.storage-download.googleapis.com/maven2/'
settingsEvaluated { settings ->
    settings.pluginManagement { repositories { maven { url mirror }; gradlePluginPortal() } }
}
allprojects {
    buildscript { repositories { maven { url mirror } } }
    repositories { maven { url mirror } }
}
```
Keep this file; do not add it to the repo.

## Running tests and reading coverage
```bash
cd internet-banking-user-service
./gradlew clean test jacocoTestReport
```
- Reports: `build/reports/jacoco/test/jacocoTestReport.xml` and `build/reports/jacoco/test/html/index.html`.
- Machine-readable test counts come from `build/test-results/test/TEST-*.xml` (`tests`/`failures`/`errors`/`skipped`
  attributes on the root element) — more reliable than scraping console output.
- Re-derive coverage yourself instead of trusting a PR table: parse the JaCoCo XML and sum
  `<counter type="INSTRUCTION">` / `type="LINE"` `covered`/`missed` per `<class>`.
- Caveat: because `test` is `finalizedBy jacocoTestReport`, a filtered run (`--tests Foo`) **overwrites** the
  coverage report with partial data. Always do a full `clean test jacocoTestReport` before reading coverage.

## Proving unit tests need no DB / Keycloak / network
Run them in a network namespace with only loopback. Gradle aborts with
`Could not determine a usable wildcard IP for this machine` unless loopback is brought up first:
```bash
sudo unshare -n -- bash -c 'ip link set lo up; \
  sudo -u ubuntu env HOME=/home/ubuntu ./gradlew --offline test --tests "com.javatodev.finance.service.*"'
```
(Dependencies must already be in the Gradle cache for `--offline` to work — do a normal run first.)
The `@SpringBootTest` `contextLoads` test also passes in this isolated namespace (it uses the H2 datasource from
`src/test/resources/application.yml`). It only breaks if a config-server answers on `localhost:8090`, which makes
`bootstrap.yml` override the H2 datasource with MySQL — in that case set `SPRING_CLOUD_CONFIG_ENABLED=false`.

## Mutation sanity-check for coverage PRs
100% coverage does not mean the assertions are meaningful. Temporarily flip a condition in the class under test
(e.g. invert `if (userUpdateRequest.getStatus() == Status.APPROVED)` in `UserService`, or delete
`ApiRequestContextHolder.clearContext()` from the `finally` in `AppAuthUserFilter`), re-run only that test class
and confirm named tests fail, then restore the file and confirm `git status --porcelain` is empty.
Back up the file with `cp` before editing so the revert is exact; never commit a mutation.

## Devin Secrets Needed
None — this module's unit tests are fully mocked and need no credentials.
