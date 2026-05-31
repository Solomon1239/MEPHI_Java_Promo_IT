package com.promoit.otp.security;

import com.promoit.otp.model.Role;

// Кто пришёл по токену. Фильтр авторизации кладёт это в атрибут HttpExchange.
public record AuthPrincipal(long userId, String login, Role role) {

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
