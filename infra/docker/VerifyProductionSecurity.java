import java.net.URI;
import java.net.http.*;
import java.time.Duration;

class VerifyProductionSecurity {
    public static void main(String[] args) throws Exception {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        String base = "https://localhost:8443";
        var health = client.send(HttpRequest.newBuilder(URI.create(base + "/actuator/health"))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(health.statusCode() == 200 && health.body().contains("UP"), "HTTPS health");
        var anonymous = client.send(HttpRequest.newBuilder(URI.create(base + "/api/v1/auth/logout"))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.discarding());
        check(anonymous.statusCode() == 401, "Anonymous protected operation rejected (401)");
        var cors = client.send(HttpRequest.newBuilder(URI.create(base + "/actuator/health"))
                .header("Origin", "https://untrusted.invalid").GET().build(), HttpResponse.BodyHandlers.discarding());
        check(cors.statusCode() == 403 && cors.headers().firstValue("Access-Control-Allow-Origin").isEmpty(),
                "Untrusted cross-origin request rejected (403)");
        var env = client.send(HttpRequest.newBuilder(URI.create(base + "/actuator/env"))
                .GET().build(), HttpResponse.BodyHandlers.discarding());
        check(env.statusCode() == 401 || env.statusCode() == 403 || env.statusCode() == 404,
                "Anonymous actuator environment unavailable");
    }
    private static void check(boolean passed, String label) {
        if (!passed) throw new IllegalStateException("FAIL: " + label);
        System.out.println("PASS: " + label);
    }
}
