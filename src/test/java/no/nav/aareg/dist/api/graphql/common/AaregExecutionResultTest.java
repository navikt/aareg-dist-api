package no.nav.aareg.dist.api.graphql.common;

import graphql.GraphqlErrorBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static graphql.ExecutionResultImpl.newExecutionResult;
import static org.assertj.core.api.Assertions.assertThat;

class AaregExecutionResultTest {

    @Test
    void henter_arbeidsforhold_fra_graphql_resultatet() {
        var arbeidsforhold = Map.<String, Object>of("id", "123");
        var graphqlResultat = newExecutionResult()
                .data(Map.of("finnArbeidsforhold", Map.of("arbeidsforhold", List.of(arbeidsforhold))))
                .build();

        var resultat = new AaregExecutionResult("finnArbeidsforhold", graphqlResultat);

        assertThat(resultat.getData()).containsExactly(arbeidsforhold);
    }

    @Test
    void fjerner_delresultat_naar_graphql_har_feil() {
        var graphqlResultat = newExecutionResult()
                .data(Map.of("finnArbeidsforhold", Map.of("arbeidsforhold", List.of(Map.of("id", "123")))))
                .addError(GraphqlErrorBuilder.newError().message("Tjenestefeil").build())
                .build();

        var resultat = new AaregExecutionResult("finnArbeidsforhold", graphqlResultat);

        assertThat(resultat.toSpecification()).containsKey("errors").doesNotContainKey("data");
        assertThat(resultat.getData()).isEmpty();
    }
}
