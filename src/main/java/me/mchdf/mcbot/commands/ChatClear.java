package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.utils.Alert;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.List;

public class ChatClear extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (event.getName().equals("clear")) {
            if(!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                event.reply(Alert.REQUIRE_ADMINISTRATOR).setEphemeral(true).queue();
                return;
            }

            int size = event.getOption("number").getAsInt();
            List<Message> msg = event.getChannel().getHistory().retrievePast(size).complete();

            event.getChannel().purgeMessages(msg);
            event.reply("🗑️ 메시지 `" + size + "` 개를 삭제하였습니다. 🗑").setEphemeral(true).queue();
        }
    }

    @Override
    public void onMessageReceived(@NotNull MessageReceivedEvent event) {
        if(event.isWebhookMessage() || !event.isFromGuild()) {
            return;
        }

        String[] args = event.getMessage().getContentDisplay().split(" ");
        if (args[0].equals("!clear")) {
            if (!event.getMember().hasPermission(Permission.ADMINISTRATOR)) {
                event.getChannel().sendMessage(Alert.REQUIRE_ADMINISTRATOR).queue();
                return;
            }

            int size = 0;

            try {
                size = Integer.parseInt(args[1]);
            } catch (Exception e) {
                Message error = event.getChannel().sendMessage("🔢 `!clear <number(1~100)>`").complete();
                error.delete().delay(Duration.ofSeconds(30)).queue();
                return;
            }

            if(size > 100 || size < 0) {
                Message notice = event.getChannel().sendMessage("🔢 `1~100`").complete();
                notice.delete().delay(Duration.ofSeconds(30)).queue();
                return;
            }

            List<Message> msg = event.getChannel().getHistory().retrievePast(size).complete();

            event.getChannel().purgeMessages(msg);

            Message message = event.getChannel().sendMessage("🗑️ 메시지 `" + size + "` 개를 삭제하였습니다. 🗑").complete();
            message.delete().delay(Duration.ofSeconds(30)).queue();
        }
    }
}
