package no.nav.aareg.dist.api.status;

import no.nav.aareg.dist.api.config.NaisActuators;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StatusendepunkterTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new StatusController(), new NaisActuators(new ThreadPoolTaskExecutor()))
            .build();

    @Test
    void status_returnerer_ok_i_json() throws Exception {
        mvc.perform(get("/status").accept(APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.description").value(""));
    }

    @Test
    void readiness_returnerer_ok() throws Exception {
        mvc.perform(get("/internal/isReady")).andExpect(status().isOk());
    }

    @Test
    void liveness_returnerer_ok() throws Exception {
        mvc.perform(get("/internal/isAlive")).andExpect(status().isOk());
    }
}
