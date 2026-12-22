package no.nav.aareg.dist.api.graphql;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GraphQLRequestTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void leser_variabler_fra_json_objekt() {
        var request = objectMapper.readValue("""
                {"variables":{"filter":{"historikk":true}}}
                """, GraphQLRequest.class);

        assertThat(request.getVariables()).containsEntry("filter", Map.of("historikk", true));
    }

    @Test
    void leser_variabler_fra_json_kodet_som_streng() {
        var request = objectMapper.readValue("""
                {"variables":"{\\"filter\\":{\\"historikk\\":true}}"}
                """, GraphQLRequest.class);

        assertThat(request.getVariables()).containsEntry("filter", Map.of("historikk", true));
    }

    @Test
    void leser_blank_variabelstreng_som_tomt_objekt() {
        var request = objectMapper.readValue("""
                {"variables":" "}
                """, GraphQLRequest.class);

        assertThat(request.getVariables()).isEmpty();
    }
}
