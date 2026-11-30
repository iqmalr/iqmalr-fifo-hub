package com.iqmalr.iqmalrfifohub.model.response;

import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LogoutResponse {
    private String message;
    private Long expiredIn;
}
