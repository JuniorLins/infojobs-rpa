package com.rpa.infojobs.service;

import com.rpa.infojobs.dto.request.UserRequest;
import com.rpa.infojobs.dto.response.UserResponse;
import com.rpa.infojobs.exception.UserAlreadyExistsException;
import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.UserRole;
import com.rpa.infojobs.repository.UserRepository;
import com.rpa.infojobs.security.AesEncryptionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AesEncryptionService aesEncryptionService;

    @InjectMocks
    private UserService userService;

    @Test
    void recusaEmailJaCadastrado() {
        when(userRepository.existsByEmailIgnoreCase("admin@sistema.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request("admin@sistema.com")))
                .isInstanceOf(UserAlreadyExistsException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void recusaContaInfojobsJaVinculada() {
        when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(userRepository.existsByInfojobsEmailIgnoreCase("info@exemplo.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request("novo@sistema.com")))
                .isInstanceOf(UserAlreadyExistsException.class)
                .hasMessageContaining("InfoJobs");
    }

    @Test
    void criaUsuarioComRolePadraoCandidatoESenhasProtegidas() {
        when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(userRepository.existsByInfojobsEmailIgnoreCase(anyString())).thenReturn(false);
        when(passwordEncoder.encode("senhaForte1")).thenReturn("$2a$hash");
        when(aesEncryptionService.encrypt("infojobsPass")).thenReturn("v1:cifrado");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserRequest request = request("Novo@Sistema.com");
        request.setRole(null);

        UserResponse response = userService.createUser(request);

        assertThat(response.email()).isEqualTo("novo@sistema.com");
        assertThat(response.role()).isEqualTo(UserRole.CANDIDATE.name());
        verify(passwordEncoder).encode("senhaForte1");
        verify(aesEncryptionService).encrypt("infojobsPass");
    }

    private UserRequest request(String email) {
        UserRequest request = new UserRequest();
        request.setEmail(email);
        request.setPassword("senhaForte1");
        request.setName("Fulano");
        request.setInfojobsEmail("info@exemplo.com");
        request.setInfojobsPassword("infojobsPass");
        request.setRole(UserRole.CANDIDATE);
        return request;
    }
}
