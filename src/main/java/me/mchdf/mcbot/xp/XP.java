package me.mchdf.mcbot.xp;

import java.awt.*;
import java.time.Instant;

import javax.annotation.Nonnull;

import me.mchdf.mcbot.query.MCUser;
import me.mchdf.mcbot.user.UserData;
import me.mchdf.mcbot.user.UserDataManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jetbrains.annotations.NotNull;

public class XP extends ListenerAdapter {

    @Override
    public void onSlashCommandInteraction(@NotNull SlashCommandInteractionEvent event) {
        if (!event.isFromGuild()) {
            event.reply("DM으로는 지원하지 않습니다.").queue();
            return;
        }

        if (event.getName().equals("xp")) {
            User user = event.getUser();
            UserData data = UserDataManager.getData().getUserData(user);
            if (!data.isAllowedXP()) {
                event.reply("먼저 XP 서비스에 가입해주세요! `/서비스`").setEphemeral(true).queue();
            } else {
                event.replyFiles(FileUpload.fromData(XPManager.getXPCard(user))).queue();
            }
        }
    }
}
