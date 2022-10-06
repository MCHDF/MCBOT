package me.mchdf.mcbot.counteronline;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public class ZBCVerification {
    
    private static final String API_KEY = System.getenv("zbcAPI_KEY");
    private static final String ZBC_API = System.getenv("zbcAPI");

    public static HttpResponse<String> getInformation(String id) {
        HttpResponse<String> response = null;
        try {
            Map<Object, Object> data = new HashMap<>();
            data.put("verification_code", API_KEY);
            data.put("id", id);
            URI uri = new URI(ZBC_API);
            HttpClient client = HttpClient.newBuilder().version(Version.HTTP_2).build();
            
            HttpRequest request = HttpRequest.newBuilder()
                    .POST(ofFormData(data))
                    .uri(uri)
                    .setHeader("Content-type", "application/x-www-form-urlencoded")
                    .setHeader("charset", "utf-8")
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            System.out.println("오류발생");
        }
        return response;
    }

    public static HttpRequest.BodyPublisher ofFormData(Map<Object, Object> data) {
        var builder = new StringBuilder();
        for (Map.Entry<Object, Object> entry : data.entrySet()) {
            if (builder.length() > 0) {
                builder.append("&");
            }
            builder.append(URLEncoder.encode(entry.getKey().toString(), StandardCharsets.UTF_8));
            builder.append("=");
            builder.append(URLEncoder.encode(entry.getValue().toString(), StandardCharsets.UTF_8));
        }
        return HttpRequest.BodyPublishers.ofString(builder.toString());
    }
}
