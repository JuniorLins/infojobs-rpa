package com.rpa.infojobs.service;

import com.rpa.infojobs.dto.request.LoginRequest;
import com.rpa.infojobs.dto.response.AuthResponse;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthenticationService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    /**
     * Autentica e emite o token.
     *
     * @throws org.springframework.security.authentication.BadCredentialsException
     *         para e-mail inexistente, senha errada ou usuário inativo
     *         (mensagem idêntica nos três casos, de propósito).
     */
    @Transactional
    public AuthResponse authenticate(LoginRequest request) {
        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword()));

        User user = (User) authentication.getPrincipal();

        // UPDATE pontual em vez de save() da entidade inteira
        userRepository.updateLastLogin(user.getId(), LocalDateTime.now());

        String token = jwtService.generateToken(user);
        log.info("Login efetuado: id={}", user.getId());

        return new AuthResponse(
                token,
                "Bearer",
                user.getId(),
                user.getEmail(),
                user.getName(),
                user.getRole().name(),
                jwtService.getExpirationMillis() / 1000
        );
    }
}
