package com.promoit.otp.service;

import com.promoit.otp.dao.OtpCodeDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// Фоновый поток: раз в N секунд переводит протухшие ACTIVE-коды в EXPIRED.
public class OtpExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(OtpExpirationScheduler.class);

    private final OtpCodeDao otpCodeDao;
    private final int intervalSeconds;
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "otp-expiration-scheduler");
        t.setDaemon(true);
        return t;
    });

    public OtpExpirationScheduler(OtpCodeDao otpCodeDao, int intervalSeconds) {
        this.otpCodeDao = otpCodeDao;
        this.intervalSeconds = intervalSeconds;
    }

    public void start() {
        executor.scheduleAtFixedRate(this::markExpired, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        log.info("Планировщик пометки просроченных OTP-кодов запущен (интервал {} сек)", intervalSeconds);
    }

    private void markExpired() {
        try {
            int updated = otpCodeDao.markExpired(LocalDateTime.now());
            if (updated > 0) {
                log.info("Помечено просроченными {} OTP-код(ов)", updated);
            }
        } catch (Exception e) {
            log.error("Ошибка в задаче пометки просроченных кодов: {}", e.getMessage(), e);
        }
    }

    public void stop() {
        executor.shutdownNow();
        log.info("Планировщик пометки просроченных OTP-кодов остановлен");
    }
}
