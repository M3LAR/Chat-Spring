package com.jesus.proyecto.chat._general.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import lombok.Getter;

@Component
public class JwtConfig {

    @Value("${jwt.secret.key}")
    private String secretKey;

    @Value("${jwt.access.expiration}")
    private String accessExpirationStr;

    @Value("${jwt.refresh.expiration}")
    private String refreshExpirationStr;

    @Value("${jwt.refresh.rotation}")
    private String refreshRotationStr;

    @Getter
    private long accessExpiration;

    @Getter
    private long refreshExpiration;

    @Getter
    private long refreshRotation;

    @PostConstruct
    private void inicializar() {
        // Los @Value todavía no están rellenos cuando se inicializan los campos,
        // así que las duraciones se calculan después de la inyección.
        accessExpiration = parseDurationOrDefault(accessExpirationStr, 15 * 60 * 1000L);
        refreshExpiration = parseDurationOrDefault(refreshExpirationStr, 7 * 24 * 60 * 60 * 1000L);
        refreshRotation = parseDurationOrDefault(refreshRotationStr, 3 * 24 * 60 * 60 * 1000L);
    }

    public String getSecretKey() {
        if (secretKey == null || secretKey.length() < 32) {
            throw new IllegalArgumentException("Clave secreta debe ser al menos 256 bits (32 chars ASCII)");
        }
        return secretKey;
    }

    private long parseDurationOrDefault(String durationStr, long valorPorDefecto) {
        try {
            return parseDuration(durationStr);
        } catch (Exception e) {
            return valorPorDefecto;
        }
    }

    private static long parseDuration(String durationStr) throws IllegalArgumentException {
        if (durationStr == null || durationStr.isBlank()) {
            throw new IllegalArgumentException("Formato de expiración inválido. Usa 'ms', 's', 'm', 'h' o 'd'");
        }

        String valor = durationStr.trim().toLowerCase();

        if (valor.endsWith("ms")) {
            return Long.parseLong(valor.substring(0, valor.length() - 2));
        }
        if (valor.endsWith("s")) {
            return Long.parseLong(valor.substring(0, valor.length() - 1)) * 1000L;
        }
        if (valor.endsWith("m")) {
            return Long.parseLong(valor.substring(0, valor.length() - 1)) * 60 * 1000L;
        }
        if (valor.endsWith("h")) {
            return Long.parseLong(valor.substring(0, valor.length() - 1)) * 3600 * 1000L;
        }
        if (valor.endsWith("d")) {
            return Long.parseLong(valor.substring(0, valor.length() - 1)) * 24 * 60 * 60 * 1000L;
        }

        throw new IllegalArgumentException("Formato de expiración inválido. Usa 'ms', 's', 'm', 'h' o 'd'");
    }
}
