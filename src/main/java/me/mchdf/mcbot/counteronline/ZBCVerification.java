package me.mchdf.mcbot.counteronline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.Gson;

import me.mchdf.mcbot.counteronline.DiscordVerificationData.MainClass;

import com.google.gson.*;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.lang.reflect.Type;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class ZBCVerification {
    
    private static final String API_KEY = System.getenv("zbcAPI_KEY");
    private static final String ZBC_API = System.getenv("zbcAPI");

    private static final Logger LOGGER = LoggerFactory.getLogger(ZBCVerification.class);

    private static final Gson GSON = new GsonBuilder().registerTypeAdapter(Date.class, new DateSerializer()).create();

    public static MainClass getMainData(HttpResponse<String> info) {
        MainClass data = GSON.fromJson(info.body(), MainClass.class);
        return data;
    }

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
            LOGGER.error("오류 발생\n" + e);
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

    public static class DateSerializer implements JsonDeserializer<Date> {

        static final SimpleDateFormat FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

        @Override
        public Date deserialize(JsonElement element, Type type, JsonDeserializationContext context) throws JsonParseException {
            try {
                return FORMAT.parse(element.getAsJsonPrimitive().getAsString());
            } catch (ParseException ignored) {
                return new Date();
            }
        }
    }
}
