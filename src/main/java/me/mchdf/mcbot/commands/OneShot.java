package me.mchdf.mcbot.commands;


import me.mchdf.mcbot.counteronline.ZBCVerification;
import me.mchdf.mcbot.counteronline.DiscordVerificationData.DataClass;
import me.mchdf.mcbot.counteronline.DiscordVerificationData.MainClass;
import me.mchdf.mcbot.database.SQLDataSource;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.command.UserContextInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;

public class OneShot extends ListenerAdapter {

    @Override
    public void onUserContextInteraction(UserContextInteractionEvent event) {
        if (!event.getName().equals("OneShot Information")) {
            return;
        }
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (!event.getName().equals("oneshot")) {
            return;
        }

        if (event.getSubcommandName().equals("info")) {
            if (event.getOptions().isEmpty()) {
                event.reply("확인할 유저를 꼭 지정해주세요!").setEphemeral(true).queue();
                return;
            }
            User target = event.getOption("user").getAsUser();
            MainClass data = ZBCVerification.getMainData(ZBCVerification.getInformation(target.getId()));
            if (data.getStatus() == 0) {
                event.reply("카운터온라인 인증이 되어있지 않은 유저입니다.\n" +
                        "데이터 확인이 불가능합니다.").setEphemeral(true).queue();
            } else if (data.getStatus() == 1) {
                DataClass dataClass = data.getDataClass().get(0);
                String pUUID = dataClass.getUUID();
                try (
                        final Connection connection = SQLDataSource.getConnection();
                        PreparedStatement statement = connection.prepareStatement("SELECT * FROM oneshot.userinfo WHERE uuid=?;")
                ) {
                    statement.setString(1, pUUID);
                    ResultSet rs = statement.executeQuery();
                    if (rs.next()) {
                        int kill = rs.getInt("kill");
                        int death = rs.getInt("death");
                        int level = rs.getInt("level");
                        int xp = rs.getInt("xp");
                        String status = rs.getString("status");
                        String lastJoin = rs.getString("lastjoin");
                        String name = rs.getString("name");

                        EmbedBuilder embed = new EmbedBuilder()
                                .setTitle(name)
                                .setTimestamp(Instant.now())
                                .addField("[ K/D ]", kill + " / " + death, true)
                                .addField("[ Level ]", "Lv." + level + "\n" + xp + " / " + (level * 300), true)
                                .addField("[ Last Join ]", lastJoin, false)
                                .setFooter("OneShot");
                        if (status.equals("ONLINE")) {
                            embed.setColor(Color.GREEN)
                                    .addField("[ Status ]", "Online", true);
                        } else if (status.equals("OFFLINE")) {
                            embed.setColor(Color.RED)
                                    .addField("[ Status ]", "Offline", true);
                        }
                        event.replyEmbeds(embed.build()).setEphemeral(true).queue();
                    } else {
                        event.reply("OneShot 데이터에 존재하지 않습니다.").setEphemeral(true).queue();
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }
    }
}
