package com.salman.payments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Full API tests with real security, transactions and the in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentsApiIntegrationTest {

    private static final String PASSWORD = "Correct-Horse-42";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String register(String name) throws Exception {
        String email = name.toLowerCase().replace(' ', '.') + "." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        String body = """
                {"email": "%s", "password": "%s", "fullName": "%s"}
                """.formatted(email, PASSWORD, name);
        String response = mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private String login(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"" + email + "\", \"password\": \"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private JsonNode me(String token) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private ResultActions pay(String token, String path, String key, String json) throws Exception {
        return mockMvc.perform(post("/api/payments/" + path)
                .header("Authorization", "Bearer " + token)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    @Test
    void protectedEndpointsRequireAValidToken() throws Exception {
        mockMvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/me").header("Authorization", "Bearer not-a-real-token")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejectedWithAGenericMessage() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"nobody@example.com\", \"password\": \"whatever-123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void depositThenTransferMovesMoneyBetweenWallets() throws Exception {
        String alice = register("Alice Smith");
        String bob = register("Bob Jones");
        String bobAccount = me(bob).get("accountNumber").asText();

        pay(alice, "deposit", newKey(), "{\"amount\": 200.00}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.walletBalanceAfter").value(200.0));
        pay(alice, "transfer", newKey(), "{\"toAccountNumber\": \"" + bobAccount + "\", \"amount\": 75.25}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.walletBalanceAfter").value(124.75));

        assertEquals(0, new BigDecimal("75.25").compareTo(me(bob).get("balance").decimalValue()));
        mockMvc.perform(get("/api/wallet/transactions").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("TRANSFER"));
    }

    @Test
    void retryingWithTheSameIdempotencyKeyDoesNotChargeTwice() throws Exception {
        String user = register("Carol White");
        String key = newKey();

        String first = pay(user, "deposit", key, "{\"amount\": 50.00}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.replayed").value(false))
                .andReturn().getResponse().getContentAsString();
        String second = pay(user, "deposit", key, "{\"amount\": 50.00}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.replayed").value(true))
                .andReturn().getResponse().getContentAsString();

        assertEquals(objectMapper.readTree(first).get("transactionId"), objectMapper.readTree(second).get("transactionId"));
        assertEquals(0, new BigDecimal("50.00").compareTo(me(user).get("balance").decimalValue()));
    }

    @Test
    void reusingAnIdempotencyKeyForADifferentRequestIsRejected() throws Exception {
        String user = register("Dan Brown");
        String key = newKey();
        pay(user, "deposit", key, "{\"amount\": 50.00}").andExpect(status().isCreated());

        pay(user, "deposit", key, "{\"amount\": 60.00}").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void overdraftIsRejectedAndNothingChanges() throws Exception {
        String user = register("Eve Adams");
        String other = me(register("Frank Moore")).get("accountNumber").asText();
        pay(user, "deposit", newKey(), "{\"amount\": 20.00}").andExpect(status().isCreated());

        pay(user, "transfer", newKey(), "{\"toAccountNumber\": \"" + other + "\", \"amount\": 20.01}")
                .andExpect(status().isUnprocessableEntity());
        pay(user, "withdraw", newKey(), "{\"amount\": 25.00}").andExpect(status().isUnprocessableEntity());

        assertEquals(0, new BigDecimal("20.00").compareTo(me(user).get("balance").decimalValue()));
    }

    @Test
    void missingOrInvalidIdempotencyKeyIsRejected() throws Exception {
        String user = register("Gina Lopez");
        mockMvc.perform(post("/api/payments/deposit").header("Authorization", "Bearer " + user)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 5.00}"))
                .andExpect(status().isBadRequest());
        pay(user, "deposit", "short", "{\"amount\": 5.00}").andExpect(status().isBadRequest());
    }

    @Test
    void regularUsersCantReachAdminEndpoints() throws Exception {
        String user = register("Hank Green");
        mockMvc.perform(get("/api/admin/reconciliation").header("Authorization", "Bearer " + user))
                .andExpect(status().isForbidden());
    }

    @Test
    void concurrentTransfersNeverOverdrawAndTheBooksStillBalance() throws Exception {
        String sender = register("Ivy Chen");
        String recipient = me(register("Jack Patel")).get("accountNumber").asText();
        pay(sender, "deposit", newKey(), "{\"amount\": 100.00}").andExpect(status().isCreated());

        // 20 simultaneous $10 transfers against a $100 balance: at most 10 can succeed.
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            results.add(pool.submit(() -> pay(sender, "transfer", newKey(),
                    "{\"toAccountNumber\": \"" + recipient + "\", \"amount\": 10.00}").andReturn().getResponse().getStatus()));
        }
        int succeeded = 0;
        for (Future<Integer> f : results) {
            if (f.get() == 201) {
                succeeded++;
            }
        }
        pool.shutdown();

        BigDecimal balance = me(sender).get("balance").decimalValue();
        assertTrue(succeeded <= 10, "More transfers succeeded than the balance allows: " + succeeded);
        assertTrue(balance.signum() >= 0, "Balance went negative: " + balance);
        assertEquals(0, new BigDecimal(100 - 10 * succeeded).compareTo(balance));

        String admin = login("admin@example.com", "LocalAdmin-ChangeMe-1");
        mockMvc.perform(get("/api/admin/reconciliation").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consistent").value(true))
                .andExpect(jsonPath("$.sumOfAllBalances").value(0.0));
    }
}
