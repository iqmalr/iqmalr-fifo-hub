package com.iqmalr.iqmalrfifohub;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.iqmalr.iqmalrfifohub.config.AdminSeeder;
import com.iqmalr.iqmalrfifohub.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AuthIntegrationTest extends AbstractIntegrationTest {
    @Value("${iqmalrfifohub.secret-key}") String secret;

    @Test
    void loginOk_wrongPasswordAndUnknownUserGiveSameMessage_deactivatedRejected() throws Exception {
        String token = adminToken();
        assertFalse(token.isBlank());

        MvcResult wrong = call("POST", "/api/v1/auth/login", null, Map.of("username", "admin", "password", "wrong-pass"));
        MvcResult unknown = call("POST", "/api/v1/auth/login", null, Map.of("username", "ghost-user", "password", "wrong-pass"));
        assertEquals(401, wrong.getResponse().getStatus());
        assertEquals(401, unknown.getResponse().getStatus());
        assertEquals("Invalid credentials", body(wrong).get("message").asText());
        assertEquals(body(wrong).get("message").asText(), body(unknown).get("message").asText());

        String username = unique("victim");
        MvcResult created = call("POST", "/api/v1/users", token, Map.of("username", username, "password", "password123", "role", "ROLE_STAFF"));
        String id = body(created).at("/data/id").asText();
        assertEquals(200, status("PATCH", "/api/v1/users/" + id + "/deactivate", token, null));
        MvcResult deactivated = call("POST", "/api/v1/auth/login", null, Map.of("username", username, "password", "password123"));
        assertEquals(401, deactivated.getResponse().getStatus());
        assertEquals("Invalid credentials", body(deactivated).get("message").asText());
    }

    @Test
    void protectedEndpoints_401WithoutValidToken() throws Exception {
        assertEquals(401, status("GET", "/api/v1/products", null, null));
        assertEquals(401, status("GET", "/api/v1/products", "garbage.token.value", null));
        String expired = JWT.create().withSubject("admin").withClaim("role", "ROLE_SUPER_ADMIN")
                .withExpiresAt(new Date(System.currentTimeMillis() - 60_000)).sign(Algorithm.HMAC512(secret));
        assertEquals(401, status("GET", "/api/v1/products", expired, null));
        // body uses the same CommonResponse shape as every other error
        MvcResult r = call("GET", "/api/v1/products", null, null);
        assertEquals(401, body(r).get("statusCode").asInt());
    }

    @Test
    void loggedOutTokenIsRejected_andResponseDoesNotEchoToken() throws Exception {
        String token = adminToken();
        assertEquals(200, status("GET", "/api/v1/products", token, null));
        MvcResult out = call("POST", "/api/v1/auth/logout", token, null);
        assertEquals(200, out.getResponse().getStatus());
        assertFalse(out.getResponse().getContentAsString().contains(token));
        assertEquals(401, status("GET", "/api/v1/products", token, null));
        assertEquals(401, status("POST", "/api/v1/auth/logout", null, null));
    }

    @Test
    void registerEndpointsAreGone() throws Exception {
        assertEquals(401, status("POST", "/api/v1/auth/register", null, Map.of("username", "evil", "password", "password123")));
        assertEquals(401, status("POST", "/api/v1/auth/register/user", null, Map.of("username", "evil", "password", "password123")));
    }

    @Test
    void userCreationRules() throws Exception {
        String warehouse = tokenFor("ROLE_WAREHOUSE_ADMIN");
        String manager = tokenFor("ROLE_MANAGER");
        String staff = tokenFor("ROLE_STAFF");

        assertEquals(201, status("POST", "/api/v1/users", warehouse, Map.of("username", unique("s"), "password", "password123", "role", "ROLE_STAFF")));
        assertEquals(403, status("POST", "/api/v1/users", warehouse, Map.of("username", unique("m"), "password", "password123", "role", "ROLE_MANAGER")));
        assertEquals(403, status("POST", "/api/v1/users", manager, Map.of("username", unique("s"), "password", "password123", "role", "ROLE_STAFF")));
        assertEquals(403, status("POST", "/api/v1/users", staff, Map.of("username", unique("s"), "password", "password123", "role", "ROLE_STAFF")));
        // duplicate username
        String dup = unique("dup");
        assertEquals(201, status("POST", "/api/v1/users", adminToken(), Map.of("username", dup, "password", "password123", "role", "ROLE_STAFF")));
        assertEquals(409, status("POST", "/api/v1/users", adminToken(), Map.of("username", dup, "password", "password123", "role", "ROLE_STAFF")));
    }

    @Test
    void warehouseAdminSeesOnlyStaff() throws Exception {
        String warehouse = tokenFor("ROLE_WAREHOUSE_ADMIN");
        MvcResult r = call("GET", "/api/v1/users?size=100", warehouse, null);
        assertEquals(200, r.getResponse().getStatus());
        for (var node : body(r).get("data")) {
            assertEquals("ROLE_STAFF", node.get("role").asText());
        }
    }

    @Test
    void selfDeactivationAndPasswordRules() throws Exception {
        String token = adminToken();
        MvcResult me = call("GET", "/api/v1/users?size=100", token, null);
        String adminId = null;
        for (var node : body(me).get("data")) {
            if (node.get("username").asText().equals("admin")) {
                adminId = node.get("id").asText();
            }
        }
        assertNotNull(adminId);
        assertEquals(409, status("PATCH", "/api/v1/users/" + adminId + "/deactivate", token, null));

        String username = unique("pw");
        MvcResult created = call("POST", "/api/v1/users", token, Map.of("username", username, "password", "password123", "role", "ROLE_STAFF"));
        String id = body(created).at("/data/id").asText();
        String own = login(username, "password123");
        assertEquals(400, status("PATCH", "/api/v1/users/" + id + "/password", own, Map.of("oldPassword", "wrong", "newPassword", "newpassword1")));
        assertEquals(200, status("PATCH", "/api/v1/users/" + id + "/password", own, Map.of("oldPassword", "password123", "newPassword", "newpassword1")));
        assertNotNull(login(username, "newpassword1"));
        // another staff cannot change it
        String other = tokenFor("ROLE_STAFF");
        assertEquals(403, status("PATCH", "/api/v1/users/" + id + "/password", other, Map.of("oldPassword", "x", "newPassword", "newpassword2")));
        // super admin can without the old password
        assertEquals(200, status("PATCH", "/api/v1/users/" + id + "/password", token, Map.of("newPassword", "newpassword3")));
    }

    @Test
    void validationReturns400WithFieldNames() throws Exception {
        MvcResult noUsername = call("POST", "/api/v1/users", adminToken(), Map.of("password", "password123", "role", "ROLE_STAFF"));
        assertEquals(400, noUsername.getResponse().getStatus());
        assertTrue(body(noUsername).get("message").asText().contains("username"));
        MvcResult shortPw = call("POST", "/api/v1/users", adminToken(), Map.of("username", unique("v"), "password", "short", "role", "ROLE_STAFF"));
        assertEquals(400, shortPw.getResponse().getStatus());
        assertTrue(body(shortPw).get("message").asText().contains("password"));
    }

    @Test
    void failedLoginsAreRateLimited() throws Exception {
        int last = 0;
        for (int i = 0; i < 6; i++) {
            last = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/auth/login")
                            .with(r -> {
                                r.setRemoteAddr("203.0.113.77");
                                return r;
                            })
                            .contentType("application/json").content("{\"username\":\"admin\",\"password\":\"bad-password\"}"))
                    .andReturn().getResponse().getStatus();
        }
        assertEquals(429, last);
    }

    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;

    @Test
    void seederFailsFastWhenNoUserAndNoCredentials() {
        UserAccountRepository empty = Mockito.mock(UserAccountRepository.class);
        Mockito.when(empty.count()).thenReturn(0L);
        AdminSeeder seeder = new AdminSeeder(empty, encoder);
        ReflectionTestUtils.setField(seeder, "username", "");
        ReflectionTestUtils.setField(seeder, "password", "");
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> seeder.run(null));
        assertTrue(e.getMessage().contains("SUPER_ADMIN_USERNAME"));
    }
}
