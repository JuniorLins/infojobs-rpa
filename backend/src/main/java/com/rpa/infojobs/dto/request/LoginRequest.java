package com.rpa.infojobs.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginRequest {

    @NotBlank(message = "e-mail é obrigatório")
    @Email(message = "e-mail inválido")
    @Size(max = 180, message = "e-mail muito longo")
    private String email;

    @NotBlank(message = "senha é obrigatória")
    @Size(max = 200, message = "senha muito longa")
    private String password;
}
