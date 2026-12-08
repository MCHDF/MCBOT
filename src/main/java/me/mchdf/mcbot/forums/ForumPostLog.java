package me.mchdf.mcbot.forums;

import me.mchdf.mcbot.guild.GuildData;
import me.mchdf.mcbot.guild.GuildDataManager;
import me.mchdf.mcbot.utils.Config;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.concrete.ForumChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.middleman.GuildChannel;
import net.dv8tion.jda.api.events.channel.ChannelCreateEvent;
import net.dv8tion.jda.api.events.channel.ChannelDeleteEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.awt.*;
import java.time.Instant;

public class ForumPostLog extends ListenerAdapter {

    @Override
    public void onChannelCreate(ChannelCreateEvent event) {
        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        if (data.hasEntryLogChannel()) {
            TextChannel logCh = data.getEntryLogChannel();
            if (event.isFromGuild() && event.getChannelType().equals(ChannelType.FORUM)) {
                logCh.sendMessage("포럼이 생성됨").queue();
            }

            if (event.getChannelType().isThread()) {
                GuildChannel parent = event.getChannel().asThreadChannel().getParentChannel();
                if (parent instanceof ForumChannel forum) {
                    if(event.getChannel().asThreadChannel().getParentChannel().asForumChannel().getId().equals("1085405738140172328")) {
                        System.out.println("포럼에서 포스트 생성됨");
                        logCh.sendMessage("포럼에서 포스트가 생성됨. (<#" + event.getChannel().getId() + ">)").queue();
                        MessageEmbed embed = new EmbedBuilder()
                                .setTitle("포스트 생성")
                                .setColor(Color.GREEN)
                                .setTimestamp(Instant.now())
                                .setDescription("새로운 포스트가 생성되었습니다.")
                                .addField("[ 포럼 ]", forum.getAsMention(), true)
                                .addField("[ 포스트 ]", event.getChannel().getAsMention(), true)
                                .build();
                        logCh.sendMessageEmbeds(embed).queue();
                    }
                }
            }
        }
    }

    @Override
    public void onChannelDelete(ChannelDeleteEvent event) {
        if (!event.getGuild().getId().equals(Config.ZBC_GUILD_ID)) {
            return;
        }

        GuildData data = GuildDataManager.getData().fromGuild(event.getGuild());

        if (data.hasEntryLogChannel()) {
            TextChannel logCh = data.getEntryLogChannel();
            if (event.isFromGuild() && event.getChannelType().equals(ChannelType.FORUM)) {
                logCh.sendMessage("포럼이 삭제됨").queue();
            }

            if (event.getChannelType().isThread()) {
                GuildChannel parent = event.getChannel().asThreadChannel().getParentChannel();
                if (parent instanceof ForumChannel forum) {
                    if(event.getChannel().asThreadChannel().getParentChannel().asForumChannel().getId().equals("1085405738140172328")) {
                        System.out.println("포럼에서 포스트 삭제됨");
                        logCh.sendMessage("포럼에서 포스트가 삭제됨. (" + event.getChannel().getName() + ")").queue();
                        MessageEmbed embed = new EmbedBuilder()
                                .setTitle("포스트 삭제")
                                .setColor(Color.RED)
                                .setTimestamp(Instant.now())
                                .setDescription("포스트가 삭제되었습니다.")
                                .addField("[ 포럼 ]", forum.getAsMention(), true)
                                .addField("[ 포스트 ]", "#" + event.getChannel().getName(), true)
                                .build();
                        logCh.sendMessageEmbeds(embed).queue();
                    }
                }
            }
        }
    }
}
