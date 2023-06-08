package me.mchdf.mcbot.glances;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

import me.mchdf.mcbot.glances.GlancesData.CPU;
import me.mchdf.mcbot.glances.GlancesData.Memory;

public class GlancesAPI {
    public static final Gson GSON = new GsonBuilder().registerTypeAdapter(Date.class, new DateSerializer()).create();
    public static final String MCURL = "https://mn.mchdf.moe/api/3/";

    public static int getStatus() {
        return getResponse(GlancesType.STATUS).statusCode();
    }
    public static CPU getCPU() {
        return GSON.fromJson(getResponse(GlancesType.CPU).body(), CPU.class);
    }

    public static Memory getMemory() {
        return GSON.fromJson(getResponse(GlancesType.MEMORY).body(), Memory.class);
    }

    public static String getUptime() {
        return getResponse(GlancesType.UPTIME).body();
    }

    public static GlancesData.System getSystemInfo() {
        return GSON.fromJson(getResponse(GlancesType.SYSTEM).body(), GlancesData.System.class);
    }

    public static HttpResponse<String> getResponse(GlancesType type) {
        String api = null;
        switch (type) {
            case CPU -> api = "cpu";
            case MEMORY -> api = "mem";
            case STATUS -> api = "status";
            case SYSTEM -> api = "system";
            case UPTIME -> api = "uptime";
        }
        HttpResponse<String> response = null;
        try {
            URI uri = new URI(MCURL + api);
            HttpClient client = HttpClient.newBuilder().version(Version.HTTP_2).build();
            HttpRequest request = HttpRequest.newBuilder()
                    .GET()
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