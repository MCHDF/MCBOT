package me.mchdf.mcbot.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import me.mchdf.mcbot.counteronline.socket.SocketClient;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.ticket.TicketManagement;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Ticket {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ticket.class);

    public static void closeByButton(ButtonInteractionEvent event) {
        String id = Ticket.getTickeThreadIdByChannelId(event.getChannel().getId());
        ThreadChannel thread = event.getGuild().getThreadChannelById(id);
        if (thread != null) closeByButton0(event, thread);
        else {
            TextChannel thCh = event.getGuild().getTextChannelById("934571351749054494");
            thCh.retrieveArchivedPrivateThreadChannels().queue(channels -> {
                for (ThreadChannel tempCh : channels) {
                    if (tempCh.getId().equals(id)) {
                        closeByButton0(event, tempCh);
                        return;
                    }
                }
                event.deferReply(true).setContent("처리하지 못했습니다.").queue();
            });
        }
    }

    private static void closeByButton0(ButtonInteractionEvent event, ThreadChannel thread) {
        Role admin = event.getGuild().getRoleById("671989651484966912");
        Role staff = event.getGuild().getRoleById("671990343780270090");
        Member member = event.getMember();
        TextChannel channel = event.getChannel().asTextChannel();

        if (thread.isArchived() || thread.isLocked()) {
            thread.getManager().setArchived(false).setLocked(false).queue();
        }

        boolean isAdmin = event.getMember().getRoles().contains(admin);
        boolean isStaff = event.getMember().getRoles().contains(staff);

        if (isAdmin || isStaff) {
            String thread_close;
            if (member.getNickname() != null) {
                thread_close = "**운영진 " + member.getNickname() + "(" + member.getUser().getAsTag() + ")님이 티켓을 닫았습니다.**";
            } else {
                thread_close = "**운영진 " + member.getUser().getAsTag() + "님이 티켓을 닫았습니다.**";
            }
            if (Ticket.isTicket(event.getChannel().asTextChannel())) {
                if (Ticket.hasTicketThread(event.getChannel().getId())) {
                    thread.sendMessage(thread_close).queue();
                }
                Ticket.deleteTicket(event.getChannel().asTextChannel());
            } else if (SQLQuery.isReportChannel(event.getChannel().asTextChannel())) {
                ThreadChannel threadChannel = SQLQuery.getReportThreadChannel(channel.getId());
                threadChannel.sendMessage(thread_close).queue();
                SQLQuery.deleteReportChannel(event.getChannel().asTextChannel());
            } else {
                return;
            }
            if (isGameChatSupport(event.getChannel().asTextChannel())) {
                TicketManagement.discord_info = "MCTicketClose-" + channel.getId();
                SocketClient.sendData = true;
            }
            event.getChannel().delete().queue();
            thread.getManager().setArchived(true);
            LOGGER.info("'{}' 님이 '{}' 티켓을 닫음", event.getMember().getUser().getAsTag(), channel.getName());
        } else {
            event.reply("사용할 수 없습니다.").setEphemeral(true).queue();
        }
    }

    public static void createTicket(TextChannel channel, User user, TicketType type, String thread_id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement create = connection.prepareStatement("INSERT INTO ticket_channel VALUES(?,?,?,?,?);");
        ) {
            create.setString(1, channel.getName());
            create.setString(2, channel.getId());
            create.setString(3, type.toString());
            create.setString(4, thread_id);
            create.setString(5, user.getId());

            create.execute();

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static void cacheTicketMessage(String channel_id, String thread_id, String ticket_message, String thread_message) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement cache = connection.prepareStatement("INSERT INTO ticket_thread VALUES (?,?,?,?);");
        ) {
            cache.setString(1, channel_id);
            cache.setString(2, thread_id);
            cache.setString(3, ticket_message);
            cache.setString(4, thread_message);

            cache.execute();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void deleteTicket(TextChannel channel) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement del_channel = connection.prepareStatement("DELETE FROM ticket_channel WHERE channel_id = ?;");
                PreparedStatement del_thread = connection.prepareStatement("DELETE FROM ticket_thread WHERE channel_id = ?;");
        ) {
            del_channel.setString(1, channel.getId());
            del_thread.setString(1, channel.getId());

            del_channel.execute();
            del_thread.execute();

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static boolean isTicket(TextChannel channel) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement check = connection.prepareStatement("SELECT channel_id from ticket_channel WHERE channel_id = ?;");
        ) {
            check.setString(1, channel.getId());
            boolean is = check.executeQuery().next();
            return is;
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    public static boolean hasTicket(User user, TicketType type) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement find = connection.prepareStatement("SELECT * FROM ticket_channel WHERE member_id = ? AND type = ?;");
        ) {
            find.setString(1, user.getId());
            find.setString(2, type.toString());
            ResultSet rs = find.executeQuery();
            if (rs.next()) {
                return true;
            } else {
                return false;
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    public static boolean hasTicketThread(String channel_id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement find = connection.prepareStatement("SELECT thread_id from ticket_channel WHERE channel_id = ?;");
        ) {
            find.setString(1, channel_id);

            ResultSet rs = find.executeQuery();

            if (rs.next() && !rs.getString("thread_id").isEmpty()) {
                return true;
            } else {
                return false;
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    public static String getTickeThreadIdByChannelId(String channel_id) {
        String channel = null;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement thread = connection.prepareStatement("SELECT thread_id FROM ticket_channel WHERE channel_id = ?;");
        ) {
            thread.setString(1, channel_id);
            ResultSet rs = thread.executeQuery();
            rs.next();
            channel = rs.getString("thread_id");
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return channel;
    }

    public static String getTicketThreadIdByThreadId(String thread_id) {
        String id = null;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement thread = connection.prepareStatement("SELECT thread_id FROM ticket_channel WHERE thread_id = ?;");
        ) {
            thread.setString(1, thread_id);
            ResultSet rs = thread.executeQuery();
            if (rs.next()) {
                id = rs.getString("thread_id");
            }

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return id;
    }

    public static boolean hasTicketThreadByThreadId(String thread_id) {
        boolean is = false;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement thread = connection.prepareStatement("SELECT thread_id FROM ticket_channel WHERE thread_id = ?;");
        ) {
            thread.setString(1, thread_id);
            ResultSet rs = thread.executeQuery();
            if (rs.next()) {
                is = true;
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return is;
    }

    public static void addGameChatSupport(String ticket_id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement chat = connection.prepareStatement("INSERT INTO zbc_chat_support VALUES(?,null)")
        ) {
            chat.setString(1, ticket_id);
            chat.execute();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static boolean isGameChatSupport(TextChannel channel) {
        boolean is = false;
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement finder = connection.prepareStatement("SELECT * FROM zbc_chat_support WHERE ticket_id = ?")
        ) {
            finder.setString(1, channel.getId());
            ResultSet rs = finder.executeQuery();
            if (rs.next()) {
                is = true;
            }

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return is;
    }
}
