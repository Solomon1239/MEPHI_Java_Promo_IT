package com.promoit.otp.service;

import com.promoit.otp.dao.OtpCodeDao;
import com.promoit.otp.dao.OtpConfigDao;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.OtpCode;
import com.promoit.otp.model.OtpConfig;
import com.promoit.otp.model.OtpStatus;
import com.promoit.otp.service.notification.ChannelType;
import com.promoit.otp.service.notification.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.UUID;

public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    private final OtpCodeDao otpCodeDao;
    private final OtpConfigDao otpConfigDao;
    private final NotificationDispatcher dispatcher;
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpCodeDao otpCodeDao, OtpConfigDao otpConfigDao, NotificationDispatcher dispatcher) {
        this.otpCodeDao = otpCodeDao;
        this.otpConfigDao = otpConfigDao;
        this.dispatcher = dispatcher;
    }

    public OtpCode generateAndSend(long userId, String operationId, ChannelType channel, String destination) {
        OtpConfig config = otpConfigDao.find()
                .orElseThrow(() -> ApiException.notFound("Конфигурация OTP не найдена"));

        String opId = (operationId == null || operationId.isBlank())
                ? UUID.randomUUID().toString()
                : operationId;
        String value = generateCode(config.getCodeLength());
        LocalDateTime now = LocalDateTime.now();

        OtpCode code = new OtpCode();
        code.setUserId(userId);
        code.setOperationId(opId);
        code.setCode(value);
        code.setStatus(OtpStatus.ACTIVE);
        code.setChannel(channel.name());
        code.setExpiresAt(now.plusSeconds(config.getTtlSeconds()));
        otpCodeDao.create(code);

        log.info("Сгенерирован OTP-код id={} для userId={} operationId={} канал={}",
                code.getId(), userId, opId, channel);

        dispatcher.dispatch(channel, destination, value);

        return code;
    }

    public void validate(long userId, String operationId, String code) {
        if (code == null || code.isBlank()) {
            throw ApiException.badRequest("Код не может быть пустым");
        }

        OtpCode found = otpCodeDao.findActive(userId, code, blankToNull(operationId))
                .orElseThrow(() -> ApiException.badRequest("Неверный код или код не найден"));

        if (found.getExpiresAt().isBefore(LocalDateTime.now())) {
            otpCodeDao.markExpired(LocalDateTime.now());
            throw ApiException.badRequest("Срок действия кода истёк");
        }

        otpCodeDao.markUsed(found.getId());
        log.info("OTP-код id={} успешно валидирован и помечен USED", found.getId());
    }

    private String generateCode(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }
}
