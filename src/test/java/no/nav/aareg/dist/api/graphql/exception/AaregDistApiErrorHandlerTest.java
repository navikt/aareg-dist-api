package no.nav.aareg.dist.api.graphql.exception;

import graphql.ErrorType;
import graphql.GraphQLError;
import graphql.execution.DataFetcherExceptionHandlerParameters;
import graphql.execution.InputMapDefinesTooManyFieldsException;
import graphql.execution.NonNullableValueCoercedAsNullException;
import graphql.schema.CoercingSerializeException;
import graphql.schema.GraphQLInputObjectType;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static graphql.ErrorType.ExecutionAborted;
import static graphql.ErrorType.ValidationError;
import static graphql.Scalars.GraphQLString;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.MANGLENDE_IDENTIFIKATOR;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_DATA;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_VERDI;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistErrorMessage.ERRORMESSAGE_INTERN_FEIL;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistErrorMessage.ERRORMESSAGE_UGYLDIG_DATA;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistFeilkode.INTERN_FEIL;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistFeilkode.UGYLDIG_SPOERRING;
import static no.nav.aareg.dist.api.graphql.exception.AaregGraphQLException.FIELD_ERRORMESSAGES;
import static no.nav.aareg.dist.api.graphql.exception.Errormessage.FIELD_CODE;
import static no.nav.aareg.dist.api.graphql.exception.Errormessage.FIELD_DETAILS;
import static no.nav.aareg.dist.api.graphql.exception.Errormessage.FIELD_MESSAGE;
import static org.assertj.core.api.Assertions.assertThat;

class AaregDistApiErrorHandlerTest {

    private final AaregDistApiErrorHandler handler = new AaregDistApiErrorHandler();

    @Test
    void bevarer_feilmelding_og_feilkoder_for_ugyldig_input() {
        var exception = new UgyldigInput(List.of(MANGLENDE_IDENTIFIKATOR));

        var error = håndter(exception);

        assertKlassifisering(error, UgyldigInput.ERRORMESSAGE, ValidationError);
        assertThat(error.getExtensions()).isEqualTo(exception.getExtensions());
    }

    @Test
    void oppgir_feltnavn_for_ugyldig_variabelverdi() {
        var error = håndter(new CoercingSerializeException("Ugyldig verdi for rapporteringsordning"));

        assertKlassifisering(error, UgyldigInput.ERRORMESSAGE, ValidationError);
        assertThat(error.getExtensions()).containsEntry(FIELD_ERRORMESSAGES, List.of(Map.of(
                FIELD_CODE, UGYLDIG_VARIABEL_VERDI.getKode(),
                FIELD_MESSAGE, UGYLDIG_VARIABEL_VERDI.getBeskrivelse(),
                FIELD_DETAILS, "rapporteringsordning"
        )));
    }

    @Test
    void rapporterer_ukjent_felt_som_ugyldig_spoerring() {
        var type = GraphQLInputObjectType.newInputObject().name("Filter")
                .field(field -> field.name("kjent").type(GraphQLString)).build();
        var error = håndter(new InputMapDefinesTooManyFieldsException(type, "ukjent"));

        assertKlassifisering(error, UgyldigInput.ERRORMESSAGE, ValidationError);
        assertThat(error.getExtensions()).containsEntry(FIELD_ERRORMESSAGES, List.of(feildetaljer(UGYLDIG_SPOERRING)));
    }

    @Test
    void rapporterer_null_i_obligatorisk_verdi_som_ugyldig_data() {
        var error = håndter(new NonNullableValueCoercedAsNullException(GraphQLString));

        assertKlassifisering(error, ERRORMESSAGE_UGYLDIG_DATA, ExecutionAborted);
        assertThat(error.getExtensions()).containsEntry(FIELD_ERRORMESSAGES, List.of(feildetaljer(UGYLDIG_DATA)));
    }

    @Test
    void skjuler_detaljer_fra_uventede_unntak() {
        var error = håndter(new IllegalStateException("intern teknisk detalj"));

        assertKlassifisering(error, ERRORMESSAGE_INTERN_FEIL, ExecutionAborted);
        assertThat(error.getExtensions()).containsEntry(FIELD_ERRORMESSAGES, feildetaljer(INTERN_FEIL));
        assertThat(error.toSpecification().toString()).doesNotContain("intern teknisk detalj");
    }

    private GraphQLError håndter(Throwable exception) {
        var parameters = DataFetcherExceptionHandlerParameters.newExceptionParameters()
                .exception(exception)
                .build();

        return handler.handleException(parameters).join().getErrors().getFirst();
    }

    private static void assertKlassifisering(GraphQLError error, String melding, ErrorType klassifisering) {
        assertThat(error.getMessage()).isEqualTo(melding);
        assertThat(error.getErrorType()).isEqualTo(klassifisering);
    }

    private static Map<String, String> feildetaljer(AaregDistFeilkode feilkode) {
        var detaljer = new LinkedHashMap<String, String>();
        detaljer.put(FIELD_CODE, feilkode.getKode());
        detaljer.put(FIELD_MESSAGE, feilkode.getBeskrivelse());
        detaljer.put(FIELD_DETAILS, feilkode.getDetaljer());
        return detaljer;
    }
}
