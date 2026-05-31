package com.promoit.otp;

import com.promoit.otp.api.AdminHandler;
import com.promoit.otp.api.AuthHandler;
import com.promoit.otp.api.HttpServerBootstrap;
import com.promoit.otp.api.OtpHandler;
import com.promoit.otp.config.AppConfig;
import com.promoit.otp.config.DatabaseManager;
import com.promoit.otp.dao.OtpCodeDao;
import com.promoit.otp.dao.OtpConfigDao;
import com.promoit.otp.dao.UserDao;
import com.promoit.otp.security.JwtService;
import com.promoit.otp.security.PasswordEncoder;
import com.promoit.otp.service.AdminService;
import com.promoit.otp.service.AuthService;
import com.promoit.otp.service.OtpExpirationScheduler;
import com.promoit.otp.service.OtpService;
import com.promoit.otp.service.notification.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        AppConfig config = AppConfig.get();

        // Инфраструктура
        DatabaseManager db = new DatabaseManager(config);

        // DAO
        UserDao userDao = new UserDao(db);
        OtpConfigDao otpConfigDao = new OtpConfigDao(db);
        OtpCodeDao otpCodeDao = new OtpCodeDao(db);

        // Безопасность
        PasswordEncoder passwordEncoder = new PasswordEncoder();
        JwtService jwtService = new JwtService(config);

        // Сервисы
        NotificationDispatcher dispatcher = new NotificationDispatcher(config);
        AuthService authService = new AuthService(userDao, passwordEncoder, jwtService);
        AdminService adminService = new AdminService(otpConfigDao, userDao, otpCodeDao);
        OtpService otpService = new OtpService(otpCodeDao, otpConfigDao, dispatcher);

        // Планировщик пометки просроченных кодов
        int interval = config.getInt("otp.expiration.scan.interval.seconds", 30);
        OtpExpirationScheduler scheduler = new OtpExpirationScheduler(otpCodeDao, interval);
        scheduler.start();

        // HTTP-слой
        AuthHandler authHandler = new AuthHandler(authService, jwtService);
        AdminHandler adminHandler = new AdminHandler(adminService);
        OtpHandler otpHandler = new OtpHandler(otpService, config.getString("otp.default.channel", "FILE"));

        HttpServerBootstrap bootstrap = new HttpServerBootstrap(
                config.getInt("server.port", 8080),
                config.getInt("server.threads", 10),
                jwtService,
                authHandler,
                adminHandler,
                otpHandler);
        bootstrap.start();

        // Корректное завершение
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Завершение работы приложения...");
            bootstrap.stop();
            scheduler.stop();
            db.close();
        }));

        log.info("Приложение OTP Protection Service успешно запущено");
    }
}
