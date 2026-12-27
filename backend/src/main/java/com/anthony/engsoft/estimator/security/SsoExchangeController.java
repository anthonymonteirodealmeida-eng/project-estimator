package com.anthony.engsoft.estimator.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/sso")
public class SsoExchangeController {

    private final SsoTokenService tokenService;

    public SsoExchangeController(SsoTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @PostMapping("/exchange")
    @ResponseStatus(HttpStatus.OK)
    public ExchangeResponse exchange(@Valid @RequestBody ExchangeRequest request) {
        try {
            return new ExchangeResponse(tokenService.exchangeSiteTicket(request.ticket()));
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired sign-in ticket.");
        }
    }

    public record ExchangeRequest(@NotBlank @Size(max = 2048) String ticket) {}

    public record ExchangeResponse(String token) {}
}
