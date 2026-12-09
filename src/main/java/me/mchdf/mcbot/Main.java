package me.mchdf.mcbot;

import me.mchdf.mcbot.commands.*;
import me.mchdf.mcbot.context.*;
import me.mchdf.mcbot.game.*;
import me.mchdf.mcbot.guild.*;
import me.mchdf.mcbot.log.*;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.database.PiSQL;
import me.mchdf.mcbot.message.*;
import me.mchdf.mcbot.ticket.*;
import me.mchdf.mcbot.utils.Config;

import me.mchdf.mcbot.utils.GenericEvents;
import me.mchdf.mcbot.voice.VoiceConnected;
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

                        // Voice
                        new VoiceConnected(),

                        // Ticket
                        new TicketManagement(),
                        new TicketMessageReceived(),
                        new TicketMessageUpdate(),

                        // Guild
                        new GuildJoin(),
                        new GuildExit(),
                        new GuildMemberAdd(),
                        new GuildMemberRemove(),
                        new GuildChannelDelete()
                )

                // Util
                .addEventListeners(
                        new Ping(),
                        new About(),
                        new UserInfo(),
                        new GuildInfo(),
                        new TicketSlash()
                )

                // FUN
                .addEventListeners(
                        new Love(),
                        new XP(),
                        new RSP(),
                        new Dice(),
                        new Counting(),
                        new RussianRoulette()
                )

                // Moderate
                .addEventListeners(
                        new LogChannelManager(),
                        new EntryChannel(),
                        new VoiceEntry(),
                        new MessageLogChannel(),
                        new CountChannel(),
                        new GuildDataManualSave(),
                        new GenericEvents()
                )

                .addEventListeners(
                        // ContextMenu
                        new UserContext(),
                        new CountWords()
                )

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
            bot.setRequiredScopes("applications.commands");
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
