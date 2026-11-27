package com.rpa.infojobs.dto.request;

import com.rpa.infojobs.model.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserRequest {

    @NotBlank(message = "e-mail é obrigatório")
    @Email(message = "e-mail inválido")
    @Size(max = 180, message = "e-mail muito longo")
    private String email;

    @NotBlank(message = "senha é obrigatória")
    @Size(min = 8, max = 72, message = "a senha deve ter entre 8 e 72 caracteres")
    private String password;

    @Size(max = 120, message = "nome muito longo")
    private String name;

    @NotBlank(message = "e-mail do InfoJobs é obrigatório")
    @Email(message = "e-mail do InfoJobs inválido")
    @Size(max = 180, message = "e-mail do InfoJobs muito longo")
    private String infojobsEmail;

    @NotBlank(message = "senha do InfoJobs é obrigatória")
    @Size(max = 200, message = "senha do InfoJobs muito longa")
    private String infojobsPassword;

    /** ADMIN ou CANDIDATE; padrão CANDIDATE quando omitido. */
    private UserRole role;
}
