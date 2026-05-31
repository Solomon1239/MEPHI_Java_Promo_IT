package com.promoit.otp.service;

import com.promoit.otp.dao.OtpCodeDao;
import com.promoit.otp.dao.OtpConfigDao;
import com.promoit.otp.dao.UserDao;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.OtpConfig;
import com.promoit.otp.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

// Админские операции: настройки OTP и управление пользователями.
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private static final int MIN_LENGTH = 4;
    private static final int MAX_LENGTH = 10;

    private final OtpConfigDao otpConfigDao;
    private final UserDao userDao;
    private final OtpCodeDao otpCodeDao;

    public AdminService(OtpConfigDao otpConfigDao, UserDao userDao, OtpCodeDao otpCodeDao) {
        this.otpConfigDao = otpConfigDao;
        this.userDao = userDao;
        this.otpCodeDao = otpCodeDao;
    }

    public OtpConfig getConfig() {
        return otpConfigDao.find()
                .orElseThrow(() -> ApiException.notFound("Конфигурация OTP не найдена"));
    }

    // Меняем длину кода и время жизни. Заодно проверяем, что значения в адекватных пределах.
    public OtpConfig updateConfig(int codeLength, int ttlSeconds) {
        if (codeLength < MIN_LENGTH || codeLength > MAX_LENGTH) {
            throw ApiException.badRequest(
                    "Длина кода должна быть в диапазоне [" + MIN_LENGTH + ", " + MAX_LENGTH + "]");
        }
        if (ttlSeconds <= 0) {
            throw ApiException.badRequest("Время жизни кода должно быть положительным");
        }
        OtpConfig saved = otpConfigDao.save(codeLength, ttlSeconds);
        log.info("Конфигурация OTP обновлена: length={}, ttlSeconds={}", codeLength, ttlSeconds);
        return saved;
    }

    // Список обычных пользователей (без админов).
    public List<User> listNonAdminUsers() {
        return userDao.findAllNonAdmins();
    }

    // Удаляем пользователя и сразу подчищаем все его коды.
    public void deleteUser(long userId) {
        User user = userDao.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Пользователь не найден"));
        if (user.getRole() == com.promoit.otp.model.Role.ADMIN) {
            throw ApiException.forbidden("Нельзя удалить администратора");
        }
        int codes = otpCodeDao.deleteByUserId(userId);
        boolean removed = userDao.deleteById(userId);
        if (!removed) {
            throw ApiException.notFound("Пользователь не найден");
        }
        log.info("Удалён пользователь id={} вместе с {} OTP-кодами", userId, codes);
    }
}
