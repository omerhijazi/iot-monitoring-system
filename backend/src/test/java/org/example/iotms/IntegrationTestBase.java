package org.example.iotms;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "iotms.device.offline-after-seconds=1",
                "iotms.device.offline-check-interval-ms=3600000",
                // the main application.properties reads these from the environment, which tests don't have
                "spring.datasource.username=test",
                "spring.datasource.password=test"
        })
@Import(TestcontainersConfig.class)
public abstract class IntegrationTestBase {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {};

    @Value("${local.server.port}")
    private int port;

    private RestClient http;

    @BeforeEach
    void createClient() {
        http = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                // don't throw on 4xx/5xx: the tests assert on status codes themselves
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> { })
                .build();
    }

    // ---- HTTP helpers ----

    protected ResponseEntity<Map<String, Object>> post(String path, Object body) {
        return http.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toEntity(MAP);
    }

    protected ResponseEntity<Map<String, Object>> put(String path, Object body) {
        return http.put().uri(path).contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toEntity(MAP);
    }

    protected ResponseEntity<Map<String, Object>> get(String path) {
        return http.get().uri(path).retrieve().toEntity(MAP);
    }

    protected List<Map<String, Object>> getList(String path) {
        return http.get().uri(path).retrieve().body(LIST);
    }

    @SuppressWarnings("unchecked")
    protected List<Map<String, Object>> reportRows(String path) {
        var response = get(path);
        assertThat(status(response)).isEqualTo(200);
        return (List<Map<String, Object>>) response.getBody().get("data");
    }

    protected static int status(ResponseEntity<?> response) {
        return response.getStatusCode().value();
    }

    protected static double num(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).doubleValue();
    }

    // ---- domain helpers: every test creates its own random data, so tests never interfere ----

    protected UUID registerDevice() {
        var response = post("/api/devices", Map.of(
                "serialNumber", "TEST-" + UUID.randomUUID(),
                "name", "Test machine",
                "location", "Test lab"));
        assertThat(status(response)).isEqualTo(201);
        return UUID.fromString((String) response.getBody().get("id"));
    }

    protected long createProduct(String price) {
        var response = post("/api/products", Map.of(
                "sku", "T-" + UUID.randomUUID(),
                "name", "Test product",
                "price", new BigDecimal(price)));
        assertThat(status(response)).isEqualTo(201);
        return ((Number) response.getBody().get("id")).longValue();
    }

    protected void setStock(UUID deviceId, long productId, int quantity) {
        var response = put("/api/devices/" + deviceId + "/inventory/" + productId,
                Map.of("quantity", quantity, "capacity", 50, "lowStockThreshold", 3));
        assertThat(status(response)).isEqualTo(204);
    }

    protected int stockOf(UUID deviceId, long productId) {
        return getList("/api/devices/" + deviceId + "/inventory").stream()
                .filter(item -> ((Number) item.get("productId")).longValue() == productId)
                .map(item -> ((Number) item.get("quantity")).intValue())
                .findFirst()
                .orElseThrow();
    }

    protected ResponseEntity<Map<String, Object>> sell(UUID deviceId, UUID transactionId, long productId,
                                                       int quantity, String paymentStatus) {
        return post("/api/devices/" + deviceId + "/transactions", Map.of(
                "id", transactionId.toString(),
                "productId", productId,
                "quantity", quantity,
                "paymentStatus", paymentStatus));
    }
}