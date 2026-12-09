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
    private static final CookieManager cookieManager = new CookieManager();
    public static final HttpClient client;
    static {
        cookieManager.setCookiePolicy(CookiePolicy.ACCEPT_ALL);
        client = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }
    private static int authenticate(String route, JsonObject data) throws Exception {
        cookieManager.getCookieStore().removeAll();
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("https://lakehead-students-shop.onrender.com/api/" + route))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(data.toString()))
                .build();
        HttpResponse<String> response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
        JsonObject result = JsonParser.parseString(response.body()).getAsJsonObject();
        if (response.statusCode() != 200 && response.statusCode() != 201) {
            throw new IllegalStateException(
                    result.has("error")
                            ? result.get("error").getAsString()
                            : "Authentication failed"
            );
        }
        return result.getAsJsonObject("user").get("id").getAsInt();
    }
    // Log in using email and password
    public static int login(String email, String password) {
        JsonObject data = new JsonObject();
        data.addProperty("email", email);
        data.addProperty("password", password);
        try {
            return authenticate("login", data);
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }
    // Register using username, email and password
    public static int register(String username, String email, String password) {
        JsonObject data = new JsonObject();
        data.addProperty("username", username);
        data.addProperty("email", email);
        data.addProperty("password", password);
        try {
            return authenticate("register", data);
        } catch (Exception e) {
            e.printStackTrace();
            return -1;
        }
    }
}