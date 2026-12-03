package com.salman.bank;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Exercises the real REST API end to end against an in-memory database. */
@SpringBootTest(properties = "bank.demo-data=false")
@AutoConfigureMockMvc
class BankingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String openAccount(String name, String deposit) throws Exception {
        String json = """
                {"ownerName": "%s", "email": "test@example.com", "type": "CHECKING", "initialDeposit": %s}
                """.formatted(name, deposit);
        String body = mockMvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("accountNumber").asText();
    }

    @Test
    void openDepositWithdrawAndTransfer() throws Exception {
        String alice = openAccount("Alice Smith", "100.00");
        String bob = openAccount("Bob Jones", "0");

        mockMvc.perform(post("/api/accounts/" + alice + "/deposit").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 50.00, \"description\": \"Paycheck\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanceAfter").value(150.0));

        mockMvc.perform(post("/api/transfers").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromAccount\": \"" + alice + "\", \"toAccount\": \"" + bob + "\", \"amount\": 30.00}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromBalanceAfter").value(120.0));

        mockMvc.perform(get("/api/accounts/" + bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(30.0));

        mockMvc.perform(get("/api/accounts/" + alice + "/transactions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void overdraftIsRejectedWith422() throws Exception {
        String account = openAccount("Carol White", "20.00");

        mockMvc.perform(post("/api/accounts/" + account + "/withdraw").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 25.00}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void invalidRequestReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ownerName\": \"\", \"email\": \"not-an-email\", \"type\": \"CHECKING\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.ownerName").exists());
    }

    @Test
    void unknownAccountReturns404() throws Exception {
        mockMvc.perform(get("/api/accounts/0000000000"))
                .andExpect(status().isNotFound());
    }
}
