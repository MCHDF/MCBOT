package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import me.mchdf.mcbot.Main;
import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.utils.TicketType;
import net.dv8tion.jda.api.entities.*;
import net.dv8tion.jda.api.entities.channel.ChannelType;
import net.dv8tion.jda.api.entities.channel.middleman.MessageChannel;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.ThreadChannel;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Ticket {

    private static final Logger LOGGER = LoggerFactory.getLogger(Ticket.class);

    /** @return 기록을 저장했으면 true. false면 호출한 쪽이 방금 만든 채널과 스레드를 정리해야 한다. */
    public static boolean createTicket(TextChannel channel, User user, TicketType type, String thread_id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement create = connection.prepareStatement("INSERT INTO ticket_channel VALUES(?,?,?,?,?);")
        ) {
            create.setString(1, channel.getName());
            create.setString(2, channel.getId());
            create.setString(3, type.toString());
            create.setString(4, thread_id);
            create.setString(5, user.getId());

            create.execute();
            return true;
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
            return false;
        }
    }

    public static void cacheTicketMessage(String channel_id, String thread_id, String ticket_message, String thread_message) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement cache = connection.prepareStatement("INSERT INTO ticket_thread VALUES (?,?,?,?);")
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

    /** 신고 기능(ReportMessageUpdate)에서만 쓴다. 신고 기능을 다시 만들 때 함께 정리한다. */
    public static void updateTicketMessage(String updatedMessage, String messageId, ThreadChannel threadChannel) {

        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("SELECT thread_message from ticket_thread WHERE ticket_message = ?;")
        ) {
            statement.setString(1, messageId);
            ResultSet rs = statement.executeQuery();
            if (rs.next()) {
                threadChannel.editMessageById(rs.getString("thread_message"), updatedMessage).queue();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void deleteTicket(MessageChannel channel) {
        if (channel == null || channel.getType() != ChannelType.TEXT) {
            return;
        }
        deleteTicketByChannelId(channel.getId());
    }

    /** 채널 ID로 티켓 기록을 지운다. 티켓이 아닌 채널이면 아무 일도 일어나지 않는다. */
    public static void deleteTicketByChannelId(String channelId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement del_channel = connection.prepareStatement("DELETE FROM ticket_channel WHERE channel_id = ?;");
                PreparedStatement del_thread = connection.prepareStatement("DELETE FROM ticket_thread WHERE channel_id = ?;")
        ) {
            del_channel.setString(1, channelId);
            del_thread.setString(1, channelId);

            del_channel.execute();
            del_thread.execute();

        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    public static boolean isTicket(TextChannel channel) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement check = connection.prepareStatement("SELECT channel_id from ticket_channel WHERE channel_id = ?;")
        ) {
            check.setString(1, channel.getId());
            return check.executeQuery().next();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    public static boolean isTicket(MessageChannel channel) {
        if (channel == null || channel.getType() != ChannelType.TEXT) {
            return false;
        }

        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement check = connection.prepareStatement(
                        "SELECT channel_id FROM ticket_channel WHERE channel_id = ?;"
                )
        ) {
            check.setString(1, channel.getId());
            return check.executeQuery().next();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
            return false;
        }
    }

    public static boolean hasTicket(User user, TicketType type) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement find = connection.prepareStatement("SELECT * FROM ticket_channel WHERE member_id = ? AND type = ?;")
        ) {
            find.setString(1, user.getId());
            find.setString(2, type.toString());
            ResultSet rs = find.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    /** @return 티켓 채널이 아니거나 연결된 스레드가 없으면 null */
    public static @Nullable String getThreadIdByChannelId(String channel_id) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement thread = connection.prepareStatement("SELECT thread_id FROM ticket_channel WHERE channel_id = ?;")
        ) {
            thread.setString(1, channel_id);
            ResultSet rs = thread.executeQuery();
            if (rs.next() && !rs.getString("thread_id").isEmpty()) {
                return rs.getString("thread_id");
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return null;
    }

    /** 열려 있는 모든 티켓의 채널 ID */
    public static List<String> getOpenChannelIds() {
        List<String> ids = new ArrayList<>();
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement query = connection.prepareStatement("SELECT channel_id FROM ticket_channel;")
        ) {
            ResultSet rs = query.executeQuery();
            while (rs.next()) {
                ids.add(rs.getString("channel_id"));
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return ids;
    }

    /** 티켓 메시지를 옮겨 적은 스레드 메시지 ID. 긴 글은 여러 개로 나뉘며, 보낸 순서대로 돌려준다. */
    public static List<String> getThreadMessageIds(String ticketMessageId) {
        List<String> ids = new ArrayList<>();
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement query = connection.prepareStatement("SELECT thread_message FROM ticket_thread WHERE ticket_message = ?;")
        ) {
            query.setString(1, ticketMessageId);
            ResultSet rs = query.executeQuery();
            while (rs.next()) {
                ids.add(rs.getString("thread_message"));
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        // Discord ID는 시간순으로 커진다.
        ids.sort(Comparator.comparingLong(Long::parseLong));
        return ids;
    }

    public static void deleteThreadMessage(String threadMessageId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement delete = connection.prepareStatement("DELETE FROM ticket_thread WHERE thread_message = ?;")
        ) {
            delete.setString(1, threadMessageId);
            delete.executeUpdate();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
    }

    /**
     * 채널이 이미 사라진 티켓 기록을 지운다. 채널을 직접 삭제했는데 봇이 꺼져 있었던 경우처럼 기록만 남은 것을 정리한다.
     * 길드가 로드되어 있어야 "채널이 없다"를 믿을 수 있으므로, 그 길드에서 온 이벤트를 처리할 때만 호출한다.
     * ticket_channel에는 길드 구분이 없어 티켓을 한 길드에서만 쓴다는 전제에 기댄다. 여러 길드로 넓히면 길드 컬럼부터 추가해야 한다.
     */
    public static void purgeMissingTickets(Guild guild, User user, TicketType type) {
        List<String> missing = new ArrayList<>();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT channel_id FROM ticket_channel WHERE member_id = ? AND type = ?")
        ) {
            query.setString(1, user.getId());
            query.setString(2, type.name());
            ResultSet rs = query.executeQuery();
            while (rs.next()) {
                String channelId = rs.getString("channel_id");
                if (guild.getTextChannelById(channelId) == null) {
                    missing.add(channelId);
                }
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
            return;
        }
        for (String channelId : missing) {
            LOGGER.info("채널이 사라진 티켓 기록 정리: channel={}, user={}, type={}", channelId, user.getId(), type);
            deleteTicketByChannelId(channelId);
        }
    }

    public static @Nullable TextChannel getTicketChannel(User user, TicketType type) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT * FROM ticket_channel WHERE member_id = ? AND type = ?")
        ) {
            query.setString(1, user.getId());
            query.setString(2, type.name());
            ResultSet rs = query.executeQuery();
            // 채널이 이미 삭제된 오래된 기록이 섞여 있을 수 있으므로, 실제로 남아 있는 채널을 찾는다.
            while (rs.next()) {
                TextChannel channel = Main.bot.getTextChannelById(rs.getString("channel_id"));
                if (channel != null) {
                    return channel;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
}
