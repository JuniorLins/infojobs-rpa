package com.rpa.infojobs.service;

import com.rpa.infojobs.dto.request.UserRequest;
import com.rpa.infojobs.dto.response.UserResponse;
import com.rpa.infojobs.exception.ResourceNotFoundException;
import com.rpa.infojobs.exception.UserAlreadyExistsException;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.UserRole;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.security.AesEncryptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AesEncryptionService aesEncryptionService;

    @Transactional
    public UserResponse createUser(UserRequest request) {
        String email = normalize(request.getEmail());
        String infojobsEmail = normalize(request.getInfojobsEmail());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new UserAlreadyExistsException("Já existe um usuário com o e-mail " + email);
        }

        // Duas contas do sistema apontando para o mesmo usuário do InfoJobs
        // gerariam candidaturas duplicadas no site.
        if (userRepository.existsByInfojobsEmailIgnoreCase(infojobsEmail)) {
            throw new UserAlreadyExistsException(
                    "Esta conta do InfoJobs já está vinculada a outro usuário do sistema");
        }

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .name(trimToNull(request.getName()))
                .infojobsEmail(infojobsEmail)
                .infojobsPassword(aesEncryptionService.encrypt(request.getInfojobsPassword()))
                .role(request.getRole() == null ? UserRole.CANDIDATE : request.getRole())
                .active(true)
                .build();

        User saved = userRepository.save(user);
        log.info("Usuário criado: id={} role={}", saved.getId(), saved.getRole());
        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        return UserResponse.from(findUser(id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public void deleteUser(UUID id) {
        User user = findUser(id);
        userRepository.delete(user);
        log.info("Usuário removido: id={}", id);
    }

    /** Regrava a senha do InfoJobs no formato de criptografia atual (GCM). */
    @Transactional
    public void regravarCredencialCifrada(UUID userId, String senhaEmClaro) {
        User user = findUser(userId);
        user.setInfojobsPassword(aesEncryptionService.encrypt(senhaEmClaro));
        userRepository.save(user);
        log.info("Credencial do InfoJobs migrada para o formato AES-GCM (usuário {})", userId);
    }

    @Transactional(readOnly = true)
    public User findUser(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + id));
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmailIgnoreCase(normalize(email))
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado: " + email));
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
