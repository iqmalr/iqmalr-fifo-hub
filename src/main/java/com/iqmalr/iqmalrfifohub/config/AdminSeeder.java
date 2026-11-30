package com.iqmalr.iqmalrfifohub.config;

import com.iqmalr.iqmalrfifohub.constant.Constant;
import com.iqmalr.iqmalrfifohub.constant.UserRole;
import com.iqmalr.iqmalrfifohub.entity.UserAccount;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

// First super admin: there is no public register endpoint, so an empty user table needs env credentials.
@Component
@org.springframework.core.annotation.Order(1)
@RequiredArgsConstructor
public class AdminSeeder implements ApplicationRunner {
    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    @Value("${iqmalrfifohub.admin.username:}")
    private String username;
    @Value("${iqmalrfifohub.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (userAccountRepository.count() > 0) {
            return;
        }
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new IllegalStateException(Constant.SUPER_ADMIN_MISSING);
        }
        userAccountRepository.save(UserAccount.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .role(UserRole.ROLE_SUPER_ADMIN)
                .build());
    }
}
