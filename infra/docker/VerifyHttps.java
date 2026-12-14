import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import javax.net.ssl.SSLException;
import java.io.IOException;

class VerifyHttps {
    public static void main(String[] args) throws Exception {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        var response = client.send(HttpRequest.newBuilder(URI.create("https://localhost:8443/actuator/health"))
                .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 || !response.body().matches("(?s).*\\\"status\\\"\\s*:\\s*\\\"UP\\\".*")) {
            throw new IllegalStateException("HTTPS health failed: " + response.statusCode() + " " + response.body());
        }
        System.out.println("HTTPS health: " + response.body());
        System.out.println("TLS protocol: " + response.sslSession().orElseThrow().getProtocol());
        try {
            var plain = client.send(HttpRequest.newBuilder(URI.create("http://localhost:8443/actuator/health"))
                    .timeout(Duration.ofSeconds(5)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (plain.statusCode() < 400) throw new IllegalStateException("Plain HTTP was accepted: " + plain.statusCode());
            System.out.println("PASS: plaintext HTTP rejected (" + plain.statusCode() + ")");
        } catch (IOException e) {
            System.out.println("PASS: plaintext HTTP could not reach HTTPS listener (" + e.getClass().getSimpleName() + ")");
        }
    }
}
