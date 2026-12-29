package lk.ousl.group29.shipping;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ShipmentControllerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ShipmentController())
                .build();
    }

    @Test
    void shouldCreateAndFindShipment() throws Exception {
        mockMvc.perform(post("/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ORDER-100\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value("ORDER-100"))
                .andExpect(jsonPath("$.trackingId").exists())
                .andExpect(jsonPath("$.status").value("PENDING"));

        mockMvc.perform(get("/shipments/ORDER-100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value("ORDER-100"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void shouldRejectDuplicateShipment() throws Exception {
        mockMvc.perform(post("/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ORDER-101\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ORDER-101\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldUpdateShipmentStatus() throws Exception {
        mockMvc.perform(post("/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"ORDER-102\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/shipments/ORDER-102/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value("ORDER-102"))
                .andExpect(jsonPath("$.status").value("SHIPPED"));
    }

    @Test
    void shouldReturnNotFoundWhenShipmentDoesNotExist() throws Exception {
        mockMvc.perform(get("/shipments/UNKNOWN"))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/shipments/UNKNOWN/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectInvalidShipmentRequests() throws Exception {
        mockMvc.perform(post("/shipments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\" \"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/shipments/ORDER-103/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
