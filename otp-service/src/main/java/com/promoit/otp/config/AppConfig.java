package com.promoit.otp.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Properties;

// Конфиг приложения в одном месте. Базово читаем application.properties,
// но любой ключ можно перебить переменной окружения: db.url -> DB_URL.
// Удобно для прода — секреты не держим в файле.
public final class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);
    private static final String FILE = "application.properties";

    private static AppConfig instance;

    private final Properties props = new Properties();

    private AppConfig() {
        try (InputStream in = AppConfig.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("Не найден " + FILE + " в classpath");
            }
            props.load(in);
            log.info("Конфигурация загружена из {}", FILE);
        } catch (Exception e) {
            throw new IllegalStateException("Не удалось загрузить конфигурацию приложения", e);
        }
    }

    public static synchronized AppConfig get() {
        if (instance == null) {
            instance = new AppConfig();
        }
        return instance;
    }

    public String getString(String key) {
        String env = System.getenv(toEnvKey(key));
        if (env != null && !env.isBlank()) {
            return env;
        }
        return props.getProperty(key);
    }

    public String getString(String key, String defaultValue) {
        String value = getString(key);
        return value == null ? defaultValue : value;
    }

    public int getInt(String key, int defaultValue) {
        String value = getString(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            log.warn("Некорректное число для ключа {}='{}', используется {}", key, value, defaultValue);
            return defaultValue;
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = getString(key);
        return value == null ? defaultValue : Boolean.parseBoolean(value.trim());
    }

    private static String toEnvKey(String key) {
        return key.toUpperCase().replace('.', '_');
    }
}
