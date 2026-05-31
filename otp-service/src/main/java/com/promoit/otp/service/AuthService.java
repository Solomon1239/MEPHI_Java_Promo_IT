package com.promoit.otp.service;

import com.promoit.otp.dao.UserDao;
import com.promoit.otp.exception.ApiException;
import com.promoit.otp.model.Role;
import com.promoit.otp.model.User;
import com.promoit.otp.security.JwtService;
import com.promoit.otp.security.PasswordEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Регистрация и вход пользователей.
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserDao userDao, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    // Заводим нового пользователя. Второго админа создать не дадим (проверка ниже).
    public User register(String login, String rawPassword, Role role) {
        if (login == null || login.isBlank()) {
            throw ApiException.badRequest("login не может быть пустым");
        }
        if (rawPassword == null || rawPassword.length() < 4) {
            throw ApiException.badRequest("Пароль должен содержать не менее 4 символов");
        }
        if (userDao.existsByLogin(login)) {
            throw ApiException.conflict("Пользователь с таким логином уже существует");
        }
        if (role == Role.ADMIN && userDao.adminExists()) {
            throw ApiException.conflict("Администратор уже существует, второго создать нельзя");
        }

        User user = new User();
        user.setLogin(login);
        user.setPasswordHash(passwordEncoder.hash(rawPassword));
        user.setRole(role);
        User created = userDao.create(user);
        log.info("Зарегистрирован пользователь id={} login={} role={}",
                created.getId(), created.getLogin(), created.getRole());
        return created;
    }

    // Сверяем логин/пароль и отдаём JWT.
    public String login(String login, String rawPassword) {
        User user = userDao.findByLogin(login)
                .orElseThrow(() -> ApiException.unauthorized("Неверный логин или пароль"));
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw ApiException.unauthorized("Неверный логин или пароль");
        }
        String token = jwtService.generateToken(user);
        log.info("Пользователь login={} успешно аутентифицирован", login);
        return token;
    }
}
