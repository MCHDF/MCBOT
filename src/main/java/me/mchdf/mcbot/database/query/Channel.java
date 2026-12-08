package me.mchdf.mcbot.database.query;

import me.mchdf.mcbot.database.SQLDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;

public class Channel {


    public static void updateEntryLogChannel(String guildId, String channelId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE guild_config SET logCh_id = ? WHERE guild_id = ?;")
        ) {
            statement.setString(1, channelId);
            statement.setString(2, guildId);
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void removeEntryLogChannel(String guildId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE guild_config SET logCh_id=null WHERE guild_id = ?;")
        ) {
            statement.setString(1, guildId);
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void updateVoiceEntryLogChannel(String guildId, String channelId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE guild_config SET voicelogCh_id = ? WHERE guild_id = ?;")
        ) {
            statement.setString(1, channelId);
            statement.setString(2, guildId);
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void removeVoiceEntryLogChannel(String guildId) {
        try (
                final Connection connection = SQLDataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("UPDATE guild_config SET voiceLogCh_id=null WHERE guild_id = ?;")
        ) {
            statement.setString(1, guildId);
            statement.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
