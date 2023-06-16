package me.mchdf.mcbot;

import me.mchdf.mcbot.automod.AutoMod;
import me.mchdf.mcbot.commands.*;
import me.mchdf.mcbot.context.CountWords;
import me.mchdf.mcbot.context.UserContext;
import me.mchdf.mcbot.counteronline.GenericThread;
import me.mchdf.mcbot.forums.ForumPostLog;
import me.mchdf.mcbot.game.Love;
import me.mchdf.mcbot.game.RSP;
import me.mchdf.mcbot.glances.Glances;
import me.mchdf.mcbot.guild.GuildDataManualSave;
import me.mchdf.mcbot.guild.GuildJoin;
import me.mchdf.mcbot.guild.GuildExit;
import me.mchdf.mcbot.guild.GuildMemberAdd;
import me.mchdf.mcbot.guild.GuildMemberRemove;
import me.mchdf.mcbot.log.EntryChannel;
import me.mchdf.mcbot.log.MessageLogChannel;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.database.PiSQL;
import me.mchdf.mcbot.message.MessageReceived;
import me.mchdf.mcbot.message.MessageDelete;
import me.mchdf.mcbot.message.MessageUpdate;
import me.mchdf.mcbot.ticket.TicketMessageReceived;
import me.mchdf.mcbot.ticket.TicketMessageUpdate;
import me.mchdf.mcbot.utils.Config;

import me.mchdf.mcbot.utils.GenericEvents;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.cache.CacheFlag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Main extends ListenerAdapter {

        private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);

        public static JDA bot;
        public static final String TOKEN = Config.CLIENT_TOKEN;
        public static User owner;

        public static void main(String... args) {

                PiSQL.connect();

                JDABuilder builder;
                builder = JDABuilder.createDefault(TOKEN)

                                // Events
                                .addEventListeners(
                                                // Message
                                                new MessageReceived(),
                                                new MessageDelete(),
                                                new MessageUpdate(),

                                                // Forum
                                                new ForumPostLog(),

                                                // Ticket
                                                new TicketManagement(),
                                                new TicketMessageReceived(),
                                                new TicketMessageUpdate(),

                                                // Guild
                                                new GuildJoin(),
                                                new GuildExit(),
                                                new GuildMemberAdd(),
                                                new GuildMemberRemove())

                                // Util
                                .addEventListeners(
                                                new Ping(),
                                                new About(),
                                                new UserInfo(),
                                                new ChatClear(),
                                                new Help(),
                                                new Maintenance(),
                                                new GuildInfo(),
                                                new Glances(),
                                                new OneShot(),
                                                new Test(),
                                                new TicketSlash())

                                // FUN
                                .addEventListeners(
                                                new Love(),
                                                new XP(),
                                                new RSP())

                                // Moderate
                                .addEventListeners(
                                                new LogChannelManager(),
                                                new EntryChannel(),
                                                new MessageLogChannel(),
                                                new CountChannel(),
                                                new GuildDataManualSave(),
                                                new GenericThread(),
                                                new GenericEvents(),
                                                new AutoMod())

                                .addEventListeners(
                                                // ContextMenu
                                                new UserContext(),
                                                new CountWords())

                                .addEventListeners(new Ready())
                                .setContextEnabled(true);

                try {
                        builder.setAutoReconnect(true);
                        builder.enableIntents(
                                        GatewayIntent.GUILD_MEMBERS,
                                        GatewayIntent.GUILD_MESSAGES,
                                        GatewayIntent.GUILD_VOICE_STATES,
                                        GatewayIntent.MESSAGE_CONTENT,
                                        GatewayIntent.AUTO_MODERATION_CONFIGURATION,
                                        GatewayIntent.AUTO_MODERATION_EXECUTION,
                                        GatewayIntent.GUILD_PRESENCES,
                                        GatewayIntent.GUILD_EMOJIS_AND_STICKERS,
                                        GatewayIntent.SCHEDULED_EVENTS)
                                .enableCache(
                                        CacheFlag.ONLINE_STATUS,
                                        CacheFlag.EMOJI,
                                        CacheFlag.STICKER,
                                        CacheFlag.SCHEDULED_EVENTS,
                                        CacheFlag.VOICE_STATE,
                                        CacheFlag.MEMBER_OVERRIDES);
                        builder.setEventPassthrough(true);
                        bot = builder.build();
                        LOGGER.info("BOT build done.");
                        owner = bot.retrieveApplicationInfo().complete().getOwner();
                        LOGGER.debug(bot.getEventManager().getRegisteredListeners().toString());
                        bot.awaitReady();
                } catch (Exception e) {
                        LOGGER.warn("봇을 빌드하는 도중에 문제가 발생하였습니다.");
                        e.printStackTrace();
                }
        }
}
