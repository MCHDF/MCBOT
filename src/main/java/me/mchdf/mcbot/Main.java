package me.mchdf.mcbot;

import lombok.extern.slf4j.Slf4j;
import me.mchdf.mcbot.commands.About;
import me.mchdf.mcbot.commands.ChatClear;
import me.mchdf.mcbot.commands.CountCh;
import me.mchdf.mcbot.commands.GuildInfo;
import me.mchdf.mcbot.commands.Help;
import me.mchdf.mcbot.commands.LogCh;
import me.mchdf.mcbot.commands.Maintenance;
import me.mchdf.mcbot.commands.MCServices;
import me.mchdf.mcbot.commands.MessageLog;
import me.mchdf.mcbot.commands.Ping;
import me.mchdf.mcbot.commands.UserInfo;
import me.mchdf.mcbot.context.CountWords;
import me.mchdf.mcbot.context.UserContext;
import me.mchdf.mcbot.counteronline.ReVerification;
import me.mchdf.mcbot.counteronline.socket.SocketClient;
import me.mchdf.mcbot.counteronline.GenericThread;
import me.mchdf.mcbot.economy.Economy;
import me.mchdf.mcbot.game.Love;
import me.mchdf.mcbot.glances.Glances;
import me.mchdf.mcbot.guild.GuildDataManualSave;
import me.mchdf.mcbot.guild.GuildJoin;
import me.mchdf.mcbot.guild.GuildExit;
import me.mchdf.mcbot.guild.GuildMemberAdd;
import me.mchdf.mcbot.guild.GuildMemberRemove;
import me.mchdf.mcbot.guild.GuildMemberUpdate;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.database.PiSQL;
import me.mchdf.mcbot.message.MessageReceived;
import me.mchdf.mcbot.message.MessageDelete;
import me.mchdf.mcbot.message.MessageUpdate;
import me.mchdf.mcbot.slash.CountChTitle;
import me.mchdf.mcbot.ticket.TicketMessageReceived;
import me.mchdf.mcbot.ticket.TicketMessageUpdate;
import me.mchdf.mcbot.utils.CacheAllUser;
import me.mchdf.mcbot.utils.Config;
import me.mchdf.mcbot.xp.XP;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.utils.cache.CacheFlag;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Slf4j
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
                        new MessageReceived(),
                        new MessageDelete(),
                        new MessageUpdate(),
                        new TicketManagement(),
                        new TicketMessageReceived(),
                        new TicketMessageUpdate(),

                        new GuildJoin(),
                        new GuildExit(),

                        new GuildMemberAdd(),
                        new GuildMemberRemove(),
                        new GuildMemberUpdate())

                // Util
                .addEventListeners(
                        new Ping(),
                        new About(),
                        new UserInfo(),
                        new ChatClear(),
                        new ReVerification(),
                        new Help(),
                        new MCServices(),
                        new Maintenance(),
                        new GuildInfo(),
                        new Glances())

                // FUN
                .addEventListeners(
                        new XP(),
                        new Economy(),
                        new Love()
                )

                // Moderate
                .addEventListeners(
                        new LogCh(),
                        new CountCh(),
                        new MessageLog(),
                        new GuildDataManualSave(),
                        new GenericThread()
                )

                .addEventListeners(
                        // ContextMenu
                        new UserContext(),
                        new CountWords(),

                        // SlashCommands
                        new CountChTitle())

                .addEventListeners(new Ready())
                .setContextEnabled(true);

        try {
            builder.setAutoReconnect(true);
            builder.enableCache(CacheFlag.MEMBER_OVERRIDES);
            builder.enableIntents(
                    GatewayIntent.GUILD_MEMBERS,
                    GatewayIntent.GUILD_MESSAGES,
                    GatewayIntent.GUILD_VOICE_STATES, GatewayIntent.MESSAGE_CONTENT
            );
            bot = builder.build();
            LOGGER.info("봇 빌드 완료!");
            owner = bot.retrieveApplicationInfo().complete().getOwner();
            LOGGER.info("Owner: " + owner);
            LOGGER.debug(bot.getEventManager().getRegisteredListeners().toString());
            CacheAllUser.cacheStart();
            bot.awaitReady();
            SocketClient.run();
        } catch (Exception e) {
            LOGGER.warn("봇을 빌드하는 도중에 문제가 발생하였습니다.");
            e.printStackTrace();
        }
    }
}
