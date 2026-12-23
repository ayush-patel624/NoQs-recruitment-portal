package com.noqs.hireflow.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** End-to-end check of register, login, refresh rotation and role rules against a real PostgreSQL. Skipped when Docker is not running. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.jwt.secret=test-secret-test-secret-test-secret-1234",
        "app.seed.admin-email=hr@test.local",
        "app.seed.admin-password=AdminPass12345",
        "app.rate-limit.per-minute=1000"
})
class AuthFlowTest {

    static final GenericContainer<?> PG = new GenericContainer<>("postgres:17")
            .withEnv("POSTGRES_DB", "hireflow")
            .withEnv("POSTGRES_USER", "hireflow")
            .withEnv("POSTGRES_PASSWORD", "test")
            .withExposedPorts(5432)
            .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2));

    @BeforeAll
    static void startDatabase() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "Docker is not available");
        PG.start();
    }

    @AfterAll
    static void stopDatabase() {
        if (PG.isRunning()) PG.stop();
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                () -> "jdbc:postgresql://" + PG.getHost() + ":" + PG.getMappedPort(5432) + "/hireflow");
        registry.add("spring.datasource.username", () -> "hireflow");
        registry.add("spring.datasource.password", () -> "test");
    }

    @Value("${local.server.port}")
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> call(String method, String path, String json, String bearer, String cookie) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (json != null) {
            b.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(json));
        } else {
            b.method(method, HttpRequest.BodyPublishers.noBody());
        }
        if (bearer != null) b.header("Authorization", "Bearer " + bearer);
        if (cookie != null) b.header("Cookie", cookie);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String accessToken(HttpResponse<String> r) {
        Matcher m = Pattern.compile("\"accessToken\":\"([^\"]+)\"").matcher(r.body());
        assertTrue(m.find(), r.body());
        return m.group(1);
    }

    private static String refreshCookie(HttpResponse<String> r) {
        String header = r.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(header.contains("HttpOnly"), header);
        return header.substring(0, header.indexOf(';'));
    }

    private HttpResponse<String> login(String email, String password) throws Exception {
        return call("POST", "/api/auth/login", "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}", null, null);
    }

    @Test
    void candidateJourney() throws Exception {
        String email = "cand-" + UUID.randomUUID() + "@test.local";
        String body = "{\"name\":\"Asha\",\"email\":\"" + email + "\",\"password\":\"Password12345\"}";

        assertEquals(201, call("POST", "/api/auth/register", body, null, null).statusCode());
        assertEquals(409, call("POST", "/api/auth/register", body, null, null).statusCode());
        assertEquals(401, login(email, "WrongPassword123").statusCode());

        HttpResponse<String> login = login(email, "Password12345");
        assertEquals(200, login.statusCode());
        String token = accessToken(login);

        HttpResponse<String> me = call("GET", "/api/auth/me", null, token, null);
        assertEquals(200, me.statusCode());
        assertTrue(me.body().contains(email));

        assertEquals(401, call("GET", "/api/auth/me", null, null, null).statusCode());
        assertEquals(403, call("GET", "/api/interviewers", null, token, null).statusCode());

        String cookie = refreshCookie(login);
        HttpResponse<String> refreshed = call("POST", "/api/auth/refresh", null, null, cookie);
        assertEquals(200, refreshed.statusCode());
        assertEquals(401, call("POST", "/api/auth/refresh", null, null, cookie).statusCode());
    }

    @Test
    void hrInvitesInterviewer() throws Exception {
        String hr = accessToken(login("hr@test.local", "AdminPass12345"));
        String email = "int-" + UUID.randomUUID() + "@test.local";
        String body = "{\"name\":\"Ravi\",\"email\":\"" + email + "\",\"designation\":\"SDE\",\"expertise\":[\"Java\"]}";

        HttpResponse<String> created = call("POST", "/api/interviewers", body, hr, null);
        assertEquals(201, created.statusCode(), created.body());
        assertEquals(409, call("POST", "/api/interviewers", body, hr, null).statusCode());

        HttpResponse<String> list = call("GET", "/api/interviewers", null, hr, null);
        assertEquals(200, list.statusCode());
        assertTrue(list.body().contains(email));

        // An invited interviewer has no password yet, so cannot sign in.
        assertEquals(401, login(email, "Password12345").statusCode());
    }
}