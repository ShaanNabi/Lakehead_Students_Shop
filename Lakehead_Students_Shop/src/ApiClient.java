import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class ApiClient {
    private static final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    public static final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(cookies).connectTimeout(Duration.ofSeconds(5)).build();

    private static int authenticate(String route, JsonObject data) throws Exception {
        cookies.getCookieStore().removeAll();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:5000/api/" + route))
                .timeout(Duration.ofSeconds(15)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(data.toString())).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
        if (response.statusCode() != 200 && response.statusCode() != 201)
            throw new IllegalStateException(result.has("error") ? result.get("error").getAsString() : "Login failed");
        return result.getAsJsonObject("user").get("id").getAsInt();
    }

    public static int loginToFlask(String email, String password) throws Exception {
        JsonObject data = new JsonObject();
        data.addProperty("email", email);
        data.addProperty("password", password);
        return authenticate("login", data);
    }

    public static int register(String name, String email, String password) throws Exception {
        String[] parts = name.trim().split("\\s+", 2);
        JsonObject data = new JsonObject();
        data.addProperty("first_name", parts[0]);
        data.addProperty("last_name", parts.length > 1 ? parts[1] : parts[0]);
        data.addProperty("email", email);
        data.addProperty("password", password);
        return authenticate("register", data);
    }
}
