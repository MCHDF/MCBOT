package me.mchdf.mcbot.database;

import com.zaxxer.hikari.HikariConfig;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * HikariConfig 객체 Builder 클래스
 * <p>
 * 1순위 - hikaricp.configurationFile <br>
 * 2순위 - System Property <br>
 * 3순위 - Software config <br>
 * <p>
 * 순서대로 읽으며, 이미 값이 등록되어 있는 경우 나중에 입력된 값을 무시합니다.
 */
public final class HikariConfigBuilder {

    @Getter
    private final HikariConfig config;

    public HikariConfigBuilder() {
        this.config = new HikariConfig();
        this.config.setDriverClassName(org.mariadb.jdbc.Driver.class.getName());
        this.config.setConnectionTestQuery("SELECT 1"); // Test Query
    }

    /**
     * JdbcUrl을 설정합니다.
     *
     * @param jdbcUrl 설정할 JdbcUrl
     * @return this
     */
    @NotNull
    public HikariConfigBuilder setJdbcUrl(@Nullable String jdbcUrl) {
        if (this.config.getJdbcUrl() != null || this.config.getDataSourceProperties().getProperty("serverName") != null) return this;
        String url = System.getProperty("HIKARI_JDBC_URL", jdbcUrl);
        if (url == null || url.length() == 0) throw new NullPointerException("jdbcUrl can not be null.");
        this.config.setJdbcUrl(url);
        return this;
    }

    /**
     * username을 설정합니다.
     *
     * @param username 설정할 user name
     * @return this
     */
    @NotNull
    public HikariConfigBuilder setUsername(@Nullable String username) {
        if (this.config.getUsername() != null || this.config.getDataSourceProperties().getProperty("user") != null) return this;
        String name = System.getProperty("HIKARI_USERNAME", username);
        if (name == null || name.length() == 0) throw new NullPointerException("username can not be null.");
        this.config.setUsername(name);
        return this;
    }

    /**
     * 비밀번호를 설정합니다.
     *
     * @param password 설정할 password
     * @return this
     */
    @NotNull
    public HikariConfigBuilder setPassword(@Nullable String password) {
        if (this.config.getPassword() != null || this.config.getDataSourceProperties().getProperty("password") != null) return this;
        String pw = System.getProperty("HIKARI_PASSWORD", password);
        if (pw == null || pw.length() == 0) throw new NullPointerException("password can not be null.");
        this.config.setPassword(pw);
        return this;
    }

    /**
     * Property를 추가합니다.
     *
     * @param property 추가할 property
     * @return this
     */
    @NotNull
    public HikariConfigBuilder addDataSourceProperty(@Nullable Map<String, Object> property) {
        if (property == null) return this;
        for (Map.Entry<String, Object> entry : property.entrySet())
            this.config.addDataSourceProperty(entry.getKey(), entry.getValue());
        return this;
    }

    /**
     * Build it!
     *
     * @return HikariConfig result
     */
    @NotNull
    public HikariConfig build() {
        return config;
    }
}
