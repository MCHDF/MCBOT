package me.mchdf.mcbot.commands;

import me.mchdf.mcbot.database.SQLDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class CountCh extends ListenerAdapter {

    private static final Logger LOGGER = LoggerFactory.getLogger(CountCh.class);

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if(!event.getName().equals("카운트채널")) {
            return;
        }

        switch (event.getOption("countch_choice").getAsString()) {
            case "countch_check" -> onCountChannelCheck(event);
            case "countch_config" -> onCountChannelConfig(event);
            case "countch_delete" -> onCountChannelDelete(event);
            case "countch_change_name" -> onCountChannelChangeName(event);
            default -> onCountChannelCheck(event);
        }

        /* Todo
         * 멤버 카운트 채널 지정, 삭제
         * 카운트 채널 이름 변경
         */
    }

    public void onCountChannelCheck(SlashCommandInteractionEvent event) {
        String channel_id;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT * FROM guild_config WHERE guild_id = ?;")
        ) {
            statement.setString(1, event.getGuild().getId());
            ResultSet rs = statement.executeQuery();
            if(rs.next()) {
                channel_id = rs.getString("countCh_id");
            } else {
                channel_id = null;
            }

            if (channel_id != null) {
                event.reply("<#" + channel_id + ">").setEphemeral(true).queue();
            } else {
                event.reply("현재 존재하지 않습니다.").setEphemeral(true).queue();
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

    }

    public void onCountChannelConfig(SlashCommandInteractionEvent event) {

    }

    public void onCountChannelDelete(SlashCommandInteractionEvent event) {

    }

    public void onCountChannelChangeName(SlashCommandInteractionEvent event) {

    }
}
