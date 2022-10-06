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
import net.dv8tion.jda.api.entities.MessageEmbed.Field;

public class GlancesAPI {
    public static final Gson GSON = new GsonBuilder().registerTypeAdapter(Date.class, new DateSerializer()).create();

    public static Field cpuField() {
        HttpResponse<String> response = null;
        try {
            URI uri = new URI("http://monitor.mchdf.ga/api/3/cpu");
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
        CPU cpuClass = GSON.fromJson(response.body(), CPU.class);
        return new Field("CPU", "Core : " + cpuClass.getCPUCore() + "\nTotal : " + cpuClass.getCPUTotal() + "\nIdle : " + cpuClass.getCPUIdle(), true);
    }

    public static Field memField() {
        HttpResponse<String> response = null;
        try {
            URI uri = new URI("http://monitor.mchdf.ga/api/3/mem");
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
        Memory memClass = GSON.fromJson(response.body(), Memory.class);
        return new Field("Memory", "Percent : " + memClass.getMemPercent() + "\nTotal : " + memClass.getMemTotal() + "\nFree : " + memClass.getMemFree() + "\nUsed : " + memClass.getMemUsed(), true);
    }

    public static String getUptime() {
        HttpResponse<String> response = null;
        try {
            URI uri = new URI("http://monitor.mchdf.ga/api/3/uptime");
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
        return response.body();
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