package me.mchdf.mcbot.database.query;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import me.mchdf.mcbot.database.SQLDataSource;
import me.mchdf.mcbot.database.SQLQuery;
import me.mchdf.mcbot.ticket.OpenTicket;
import me.mchdf.mcbot.ticket.TicketButton;
import me.mchdf.mcbot.ticket.TicketConfig;
import net.dv8tion.jda.api.JDA;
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
    /** 예전 고정 버튼에서 옮겨 오지 않은 버튼으로 연 티켓의 type. 컬럼은 10자까지 */
    private static final String CUSTOM_TYPE = "CUSTOM";

    /**
     * guild_id, button_id, log_channel_id는 INVISIBLE 컬럼이라 SELECT *에 나오지 않고, 이름을 적어야 쓸 수 있다.
     *
     * @param log 대화를 옮겨 적을 스레드. 기록하지 않으면 null
     * @return 기록을 저장했으면 true. false면 호출한 쪽이 방금 만든 채널과 스레드를 정리해야 한다.
     */
    public static boolean createTicket(TextChannel channel, User user, TicketButton button, @Nullable ThreadChannel log) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement create = connection.prepareStatement(
                        "INSERT INTO ticket_channel (channel_name, channel_id, type, thread_id, member_id, guild_id, button_id, log_channel_id) "
                                + "VALUES (?,?,?,?,?,?,?,?);")
        ) {
            create.setString(1, channel.getName());
            create.setString(2, channel.getId());
            create.setString(3, button.legacyType() != null ? button.legacyType() : CUSTOM_TYPE);
            create.setString(4, log == null ? "" : log.getId());
            create.setString(5, user.getId());
            create.setLong(6, channel.getGuild().getIdLong());
            create.setLong(7, button.id());
            create.setObject(8, log == null ? null : log.getParentChannel().getIdLong(), Types.BIGINT);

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

    public static boolean hasTicket(Guild guild, User user, long buttonId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement find = connection.prepareStatement("SELECT channel_id FROM ticket_channel WHERE guild_id = ? AND member_id = ? AND button_id = ?;")
        ) {
            find.setLong(1, guild.getIdLong());
            find.setString(2, user.getId());
            find.setLong(3, buttonId);
            ResultSet rs = find.executeQuery();
            return rs.next();
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return false;
    }

    /** @return 열려 있는 티켓의 채널이 아니면 null */
    public static @Nullable OpenTicket find(String channelId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement find = connection.prepareStatement("SELECT thread_id, log_channel_id, button_id FROM ticket_channel WHERE channel_id = ?;")
        ) {
            find.setString(1, channelId);
            ResultSet rs = find.executeQuery();
            if (rs.next()) {
                return new OpenTicket(rs.getString("thread_id"),
                        TicketConfigs.nullableLong(rs, "log_channel_id"), TicketConfigs.nullableLong(rs, "button_id"));
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
        return null;
    }

    /**
     * 예전 버전의 봇이 만들어 길드를 모르는 티켓에 길드, 버튼, 기록 채널을 채운다. 채널을 찾지 못한 티켓은 그대로 둔다.
     * 비어 있으면 중복 확인에 걸리지 않고, 보관된 기록 스레드와 담당 역할도 찾지 못한다.
     */
    public static void fillMissingGuilds(JDA jda) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement query = connection.prepareStatement("SELECT channel_id, type FROM ticket_channel WHERE guild_id IS NULL;");
                PreparedStatement update = connection.prepareStatement(
                        "UPDATE ticket_channel SET guild_id = ?, button_id = ?, log_channel_id = ? WHERE channel_id = ? AND guild_id IS NULL;")
        ) {
            Map<Long, TicketConfig> configs = new HashMap<>();
            ResultSet rs = query.executeQuery();
            while (rs.next()) {
                String channelId = rs.getString("channel_id");
                TextChannel channel = jda.getTextChannelById(channelId);
                if (channel == null) {
                    continue;
                }
                long guildId = channel.getGuild().getIdLong();
                TicketConfig config = configs.computeIfAbsent(guildId, TicketConfigs::load);
                if (config == null) {
                    // 설정을 읽지 못했다. 길드만 채우면 다시 채울 기회가 없으므로 다음 실행에 맡긴다.
                    continue;
                }
                TicketButton button = config.legacyButton(rs.getString("type"));
                update.setLong(1, guildId);
                update.setObject(2, button == null ? null : button.id(), Types.BIGINT);
                update.setObject(3, config.logChannelId(), Types.BIGINT);
                update.setString(4, channelId);
                update.executeUpdate();
                LOGGER.info("예전 티켓의 길드를 채움: channel={}, guild={}", channelId, guildId);
            }
        } catch (SQLException e) {
            SQLQuery.printQueryERROR(e);
        }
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
     */
    public static void purgeMissingTickets(Guild guild, User user, long buttonId) {
        List<String> missing = new ArrayList<>();
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT channel_id FROM ticket_channel WHERE guild_id = ? AND member_id = ? AND button_id = ?")
        ) {
            query.setLong(1, guild.getIdLong());
            query.setString(2, user.getId());
            query.setLong(3, buttonId);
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
            LOGGER.info("채널이 사라진 티켓 기록 정리: channel={}, user={}, button={}", channelId, user.getId(), buttonId);
            deleteTicketByChannelId(channelId);
        }
    }

    public static @Nullable TextChannel getTicketChannel(Guild guild, User user, long buttonId) {
        try (
            final Connection connection = SQLDataSource.getConnection();
            PreparedStatement query = connection.prepareStatement("SELECT channel_id FROM ticket_channel WHERE guild_id = ? AND member_id = ? AND button_id = ?")
        ) {
            query.setLong(1, guild.getIdLong());
            query.setString(2, user.getId());
            query.setLong(3, buttonId);
            ResultSet rs = query.executeQuery();
            // 채널이 이미 삭제된 오래된 기록이 섞여 있을 수 있으므로, 실제로 남아 있는 채널을 찾는다.
            while (rs.next()) {
                TextChannel channel = guild.getTextChannelById(rs.getString("channel_id"));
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
