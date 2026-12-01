package com.bluemoon.desktop.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Client REST dùng chung cho AAS, HOM, HRM. Mọi phản hồi backend bọc trong ApiResponse
 * {success, message, data, errors}; các hàm trả về nút "data".
 */
public class ApiClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final String baseUrl;
    private volatile String token;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getToken() {
        return token;
    }

    public JsonNode get(String path, Map<String, Object> query) throws ApiException {
        return send("GET", path + queryString(query), null);
    }

    public JsonNode post(String path, Object body) throws ApiException {
        return send("POST", path, body);
    }

    public JsonNode put(String path, Object body) throws ApiException {
        return send("PUT", path, body);
    }

    public JsonNode patch(String path, Object body) throws ApiException {
        return send("PATCH", path, body);
    }

    public JsonNode delete(String path) throws ApiException {
        return send("DELETE", path, null);
    }

    /** Tải file nhị phân (xuất Excel danh sách căn hộ). */
    public byte[] download(String path, Map<String, Object> query) throws ApiException {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path + queryString(query)))
                    .timeout(Duration.ofSeconds(30)).GET();
            if (token != null) b.header("Authorization", "Bearer " + token);
            HttpResponse<byte[]> res = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() / 100 != 2) {
                throw toException(res.statusCode(), new String(res.body(), StandardCharsets.UTF_8));
            }
            return res.body();
        } catch (IOException e) {
            throw new ApiException(0, "Không kết nối được máy chủ, vui lòng thử lại", null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Yêu cầu bị gián đoạn", null);
        }
    }

    private JsonNode send(String method, String path, Object payload) throws ApiException {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json");
            if (token != null) b.header("Authorization", "Bearer " + token);
            HttpRequest.BodyPublisher body = payload == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload));
            HttpResponse<String> res = http.send(b.method(method, body).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() / 100 != 2) {
                throw toException(res.statusCode(), res.body());
            }
            if (res.body() == null || res.body().isBlank()) return MissingNode.getInstance();
            return mapper.readTree(res.body()).path("data");
        } catch (IOException e) {
            throw new ApiException(0, "Không kết nối được máy chủ, vui lòng thử lại", null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Yêu cầu bị gián đoạn", null);
        }
    }

    private ApiException toException(int status, String body) {
        String message = null;
        List<String> fields = new ArrayList<>();
        try {
            JsonNode root = mapper.readTree(body == null ? "" : body);
            message = root.path("message").asText(null);
            for (JsonNode e : root.path("errors")) {
                fields.add(e.path("message").asText());
            }
        } catch (IOException ignored) {
            // thân phản hồi không phải JSON
        }
        if (message == null || message.isBlank()) {
            message = switch (status) {
                case 401 -> "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại";
                case 403 -> "Bạn không có quyền thực hiện thao tác này";
                case 404 -> "Không tìm thấy dữ liệu";
                case 409 -> "Dữ liệu bị trùng hoặc xung đột";
                default -> "Lỗi hệ thống, vui lòng thử lại";
            };
        }
        return new ApiException(status, message, fields);
    }

    private static String queryString(Map<String, Object> query) {
        if (query == null || query.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Object> e : query.entrySet()) {
            if (e.getValue() == null || e.getValue().toString().isBlank()) continue;
            sb.append(sb.length() == 0 ? '?' : '&')
              .append(URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8)).append('=')
              .append(URLEncoder.encode(e.getValue().toString(), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }
}
