import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

public final class ApiClient {
    private static final String BASE_URL = System.getProperty("shop.api.base",
            "https://lakehead-students-shop.onrender.com/api").replaceAll("/+$", "");
    private static final CookieManager COOKIES = new CookieManager();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .cookieHandler(COOKIES)
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private ApiClient() {}

    public static JsonElement get(String path) throws InterruptedException {
        return request("GET", path, null, 200);
    }

    public static JsonElement request(String method, String path, JsonObject data, int expectedStatus)
            throws InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(BASE_URL + path))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(75));
        if (data != null) {
            builder.header("Content-Type", "application/json");
        }
        HttpRequest request = builder.method(method, data == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(data.toString())).build();

        HttpResponse<String> response;
        try {
            response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException error) {
            throw new IllegalStateException("The marketplace server took too long to respond.", error);
        } catch (IOException error) {
            throw new IllegalStateException("Could not connect to the marketplace server.", error);
        }

        JsonElement result;
        try {
            result = JsonParser.parseString(response.body());
        } catch (JsonParseException error) {
            result = null;
        }
        if (response.statusCode() != expectedStatus) {
            if (result != null && result.isJsonObject()) {
                JsonElement error = result.getAsJsonObject().get("error");
                if (error != null && error.isJsonPrimitive()) {
                    throw new IllegalStateException(error.getAsString());
                }
            }
            throw new IllegalStateException("Marketplace server returned HTTP " + response.statusCode() + ".");
        }
        if (result == null || result.isJsonNull()) {
            throw new IllegalStateException("The marketplace server returned an invalid response.");
        }
        return result;
    }

    public static String errorMessage(Exception error) {
        Throwable cause = error instanceof ExecutionException ? error.getCause() : error;
        return cause instanceof IllegalStateException ? cause.getMessage() : "Could not complete the request.";
    }

    private static int authenticate(String path, JsonObject data, int status) throws InterruptedException {
        COOKIES.getCookieStore().removeAll();
        JsonElement response = request("POST", path, data, status);
        JsonElement user = response.isJsonObject() ? response.getAsJsonObject().get("user") : null;
        if (user == null || !user.isJsonObject()) {
            throw new IllegalStateException("The marketplace server did not return an account.");
        }
        JsonElement id = user.getAsJsonObject().get("id");
        if (id == null || !id.isJsonPrimitive() || !id.getAsJsonPrimitive().isNumber()
                || id.getAsInt() <= 0) {
            throw new IllegalStateException("The marketplace server returned an invalid account.");
        }
        return id.getAsInt();
    }

    public static int login(String email, String password) throws InterruptedException {
        JsonObject data = new JsonObject();
        data.addProperty("email", email);
        data.addProperty("password", password);
        return authenticate("/login", data, 200);
    }

    public static int register(String username, String email, String password) throws InterruptedException {
        JsonObject data = new JsonObject();
        data.addProperty("username", username);
        data.addProperty("email", email);
        data.addProperty("password", password);
        return authenticate("/register", data, 201);
    }
}
