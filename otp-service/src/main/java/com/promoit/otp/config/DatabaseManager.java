package com.promoit.otp.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

// Пул соединений на HikariCP + драйвер PostgreSQL. На старте, если включено,
// прогоняет schema.sql. Дальше все DAO берут соединения отсюда и работают
// на чистом JDBC, без всяких ORM.
public final class DatabaseManager {

    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);

    private final HikariDataSource dataSource;

    public DatabaseManager(AppConfig config) {
        HikariConfig hikari = new HikariConfig();
        hikari.setJdbcUrl(config.getString("db.url"));
        hikari.setUsername(config.getString("db.username"));
        hikari.setPassword(config.getString("db.password"));
        hikari.setMaximumPoolSize(config.getInt("db.pool.size", 10));
        hikari.setDriverClassName("org.postgresql.Driver");
        hikari.setPoolName("otp-pool");

        this.dataSource = new HikariDataSource(hikari);
        log.info("Пул соединений с БД инициализирован: {}", config.getString("db.url"));

        if (config.getBoolean("db.init.schema", true)) {
            initSchema();
        }
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    // Гоним schema.sql целиком. Операторы идемпотентны, так что не страшно при каждом старте.
    private void initSchema() {
        String sql = readResource("schema.sql");
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            log.info("Схема БД проверена/создана из schema.sql");
        } catch (SQLException e) {
            throw new IllegalStateException("Не удалось инициализировать схему БД", e);
        }
    }

    private String readResource(String name) {
        try (InputStream in = DatabaseManager.class.getClassLoader().getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException("Ресурс не найден: " + name);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось прочитать ресурс " + name, e);
        }
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("Пул соединений с БД закрыт");
        }
    }
}
