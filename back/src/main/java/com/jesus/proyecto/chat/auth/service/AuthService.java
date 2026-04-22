package com.jesus.proyecto.chat.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jesus.proyecto.chat._general.config.JwtConfig;
import com.jesus.proyecto.chat._general.config.SecurityConfig;
import com.jesus.proyecto.chat._general.exceptions.MyAuthException;
import com.jesus.proyecto.chat.auth.dto.AuthRequest;
import com.jesus.proyecto.chat.auth.dto.AuthResponse;
import com.jesus.proyecto.chat.auth.dto.RegistroRequest;
import com.jesus.proyecto.chat.auth.entity.RefreshToken;
import com.jesus.proyecto.chat.auth.repository.RefreshTokenRepository;
import com.jesus.proyecto.chat.usuarios.entity.Usuario;
import com.jesus.proyecto.chat.usuarios.repository.UsuarioRepository;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    @Value("${cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${cookie.same-site:Lax}")
    private String cookieSameSite;

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final CustomUserDetailsService userDetailsService;
    private final SecurityConfig securityConfig;
    private final JwtConfig jwtConfig;

    @Transactional
    public AuthResponse registrar(RegistroRequest request, HttpServletResponse response) {
        if (usuarioRepository.existsByUsuario(request.getUsuario())) {
            throw new MyAuthException(Map.of("error", "El usuario ya existe"));
        }

        Usuario usuario = new Usuario();
        usuario.setUsuario(request.getUsuario());
        usuario.setNombre(request.getNombre());
        usuario.setPassword(securityConfig.passwordEncoder().encode(request.getPassword()));

        Usuario guardado = usuarioRepository.save(usuario);

        generarTokensYCookies(guardado, response);

        return crearResponse(guardado);
    }

    @Transactional
    public AuthResponse autenticar(AuthRequest request, HttpServletResponse response) {

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            request.getUsuario(),
                            request.getPassword()));
        } catch (AuthenticationException e) {
            throw new MyAuthException("Usuario o password incorrectos");
        }

        Usuario usuario = usuarioRepository.findByUsuario(authentication.getName())
                .orElseThrow(() -> new MyAuthException("Usuario no encontrado"));

        usuario.setFechaUltimaConexion(Instant.now());

        usuarioRepository.save(usuario);

        generarTokensYCookies(usuario, response);

        return crearResponse(usuario);
    }

    private void generarTokensYCookies(Usuario usuario, HttpServletResponse response) {

        UserDetails userDetails = userDetailsService.loadUserByUsername(usuario.getUsuario());

        Map<String, Object> claims =  Map.of("userId", usuario.getId()) ;

        String accessToken = jwtService.generarAccessToken(userDetails, claims);
        String refreshToken = jwtService.generarRefreshToken(userDetails,claims);

        guardarRefreshToken(refreshToken, usuario);

        añadirAccessCookie(response, accessToken);
        añadirRefreshCookie(response, refreshToken);
    }

    @Transactional
    public ResponseEntity<?> refrescarAccessToken(HttpServletRequest request, HttpServletResponse response) {

        String refreshTokenJwt = extraerRefreshToken(request);

        RefreshToken refreshToken = validarRefreshToken(refreshTokenJwt);

        Usuario usuario = refreshToken.getUsuario();
        UserDetails userDetails = userDetailsService.loadUserByUsername(usuario.getUsuario());

        String token = jwtService.generarAccessToken(userDetails, Map.of("userId", usuario.getId()) );

        añadirAccessCookie(response, token);

        rotarRefreshSiEsNecesario(refreshToken, usuario, userDetails, response);

        return ResponseEntity.ok().build();
    }

    private String extraerRefreshToken(HttpServletRequest request) {
        if (request.getCookies() == null) {
            throw new MyAuthException("Refresh token no encontrado");
        }

        for (Cookie cookie : request.getCookies()) {
            if ("refreshToken".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }

        throw new MyAuthException("Refresh token no encontrado");
    }

    private RefreshToken validarRefreshToken(String tokenJwt) {

        RefreshToken refreshToken = refreshTokenRepository.findByToken(tokenJwt)
                .orElseThrow(() -> new MyAuthException("Refresh token invalido"));

        if (refreshToken.isRevocado()) {
            throw new MyAuthException("Refresh token revocado");
        }

        if (Instant.now().isAfter(refreshToken.getFechaExpiracion())) {
            refreshToken.setRevocado(true);
            refreshTokenRepository.save(refreshToken);
            throw new MyAuthException("Refresh token expirado");
        }

        return refreshToken;
    }

    private void rotarRefreshSiEsNecesario(
            RefreshToken refreshToken,
            Usuario usuario,
            UserDetails userDetails,
            HttpServletResponse response
    ) {
        long tiempoRestante = refreshToken.getFechaExpiracion().toEpochMilli()
                - Instant.now().toEpochMilli();

        if (tiempoRestante >= jwtConfig.getRefreshRotation()) {
            return;
        }

        refreshToken.setRevocado(true);
        refreshTokenRepository.save(refreshToken);

        Map<String, Object> claims =  Map.of("userId", usuario.getId()) ;

        String newRefreshToken = jwtService.generarRefreshToken(userDetails,claims);

        guardarRefreshToken(newRefreshToken, usuario);

        añadirRefreshCookie(response, newRefreshToken);
    }

    private void guardarRefreshToken(String token, Usuario usuario) {
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken(token);
        refreshToken.setUsuario(usuario);
        refreshToken.setRevocado(false);
        refreshToken.setFechaExpiracion(
                Instant.now().plusMillis(jwtConfig.getRefreshExpiration()));
        refreshTokenRepository.save(refreshToken);
    }

    private AuthResponse crearResponse(Usuario usuario) {
        AuthResponse resp = new AuthResponse();
        resp.setId(usuario.getId());
        resp.setUsuario(usuario.getUsuario());
        resp.setNombre(usuario.getNombre());
        return resp;
    }

    private void añadirAccessCookie(HttpServletResponse response, String token) {
        añadirCookie(response, "accessToken", token, jwtConfig.getAccessExpiration(), "/");
    }

    private void añadirRefreshCookie(HttpServletResponse response, String token) {
        añadirCookie(response, "refreshToken", token, jwtConfig.getRefreshExpiration(), "/api/auth/refresh");
    }

    private void añadirCookie(
            HttpServletResponse response,
            String nombre,
            String token,
            long edad,
            String path
    ) {
        ResponseCookie cookie = ResponseCookie.from(nombre, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path(path)
                .maxAge(Duration.ofMillis(Math.max(0, edad)))
                .build();

        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void cerrarSesion(HttpServletRequest request, HttpServletResponse response) {
        try {
            String token = extraerRefreshToken(request);

            refreshTokenRepository.findByToken(token).ifPresent(refreshToken -> {
                refreshToken.setRevocado(true);
                refreshTokenRepository.save(refreshToken);
            });
        } catch (Exception ignored) {
            // Aunque la cookie ya no exista, el logout debe limpiar igualmente.
        }

        limpiarCookies(response);
    }

    public void limpiarCookies(HttpServletResponse response) {
        añadirCookie(response, "accessToken", "", 0, "/");
        añadirCookie(response, "refreshToken", "", 0, "/api/auth/refresh");
    }
}