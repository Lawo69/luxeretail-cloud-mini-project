package lk.ousl.group29.customer.controller;

import lk.ousl.group29.customer.exception.GlobalExceptionHandler;
import lk.ousl.group29.customer.repository.InMemoryCustomerRepository;
import lk.ousl.group29.customer.service.CustomerService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CustomerControllerTest {

    private MockMvc mockMvc;

    private static final String CUSTOMER_JSON = """
            {
                "fullName": "John Silva",
                "email": "john@example.com",
                "phone": "0771234567",
                "shippingAddress": "Colombo, Sri Lanka"
            }
            """;

    @BeforeEach
    void setUp() {

        CustomerService customerService =
                new CustomerService(
                        new InMemoryCustomerRepository());

        mockMvc = MockMvcBuilders
                .standaloneSetup(
                        new CustomerController(customerService),
                        new HealthController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnHealthStatus() throws Exception {

        mockMvc.perform(get("/api/customers/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void shouldCreateCustomer() throws Exception {

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerId").exists())
                .andExpect(jsonPath("$.fullName").value("John Silva"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldReturnCustomerList() throws Exception {

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_JSON))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customers[0].email")
                        .value("john@example.com"));
    }

    @Test
    void shouldReturnNotFound() throws Exception {

        mockMvc.perform(get("/api/customers/INVALID-ID"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDuplicateCustomer() throws Exception {

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_JSON))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_JSON))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldRejectInvalidEmail() throws Exception {

        String invalidCustomer = """
                {
                    "fullName": "John Silva",
                    "email": "invalid-email",
                    "phone": "0771234567",
                    "shippingAddress": "Colombo"
                }
                """;

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidCustomer))
                .andExpect(status().isBadRequest());
    }
}