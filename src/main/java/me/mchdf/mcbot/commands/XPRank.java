package me.mchdf.mcbot.commands;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Version;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

public class XPRank extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(XPRank.class);
    
    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("rank")) {
            return;
        }

        HttpResponse<String> response = null;
        try {
            URI uri = new URI("https://api.mchdf.moe/api/user/xp/" + event.getUser().getId());
            HttpClient client = HttpClient.newBuilder().version(Version.HTTP_2).build();
            
            HttpRequest request = HttpRequest.newBuilder()
                    .GET()
                    .uri(uri)
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 404) {
                event.reply("MCBOT XP 서버에 존재하지 않는것 같군요....(개발중)").setEphemeral(true).queue();
                return;
            } else {
                event.reply("https://api.mchdf.moe/api/user/xp/" + event.getUser().getId()).setEphemeral(true).queue();;
                return;
            }
        } catch (Exception e) {
            LOGGER.error("오류 발생\n" + e);
        }
    }
}
