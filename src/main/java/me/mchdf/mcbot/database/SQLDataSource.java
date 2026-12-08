package me.mchdf.mcbot.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public final class SQLDataSource {

    private static final Logger LOGGER = LoggerFactory.getLogger(SQLDataSource.class);
    private static HikariDataSource dataSource;
    private static HikariConfig config;

    public static void setConfig(@NotNull HikariConfigBuilder builder) {
        builder.getConfig().setMaximumPoolSize(10);
        builder.getConfig().setConnectionTimeout(30000);
        config = builder.build();
        dataSource = new HikariDataSource(config);
    }

    public static void closePool() {
        dataSource.close();
    }

    public static @NotNull Connection getConnection() throws SQLException {
        if (dataSource == null) {
            LOGGER.error("Database Not Connected");
            dataSource = new HikariDataSource(config);
        }

        return dataSource.getConnection();
    }

    public static void close(@Nullable Connection connection, @Nullable PreparedStatement... statements) {
        try {
            if (connection != null) connection.close();
            for (PreparedStatement statement : statements) {
                if (statement != null) statement.close();
            }
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    public static int getRowCount(final ResultSet result) throws SQLException {
        result.last();
        int rowCount = result.getRow();
        result.beforeFirst();
        return rowCount;
    }
}
