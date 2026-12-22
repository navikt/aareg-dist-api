package no.nav.aareg.dist.api.wiremock.aareg.services;

import no.nav.aareg.dist.api.wiremock.WireMockStub;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDist;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDistSokeresultat;
import no.nav.aareg.kontrakter.v2.jackson.AaregV2Module;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.springframework.http.HttpHeaders.CONTENT_TYPE;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

public class AaregServicesStub implements WireMockStub {

    public static final String PATH = "/api/v2/arbeidsforhold/sok/dist";

    private final JsonMapper jsonMapper = JsonMapper.builder().addModule(new AaregV2Module()).build();

    @Override
    public void registerResponseMappingBeforeEach() {
        setArbeidsforholdResponse(List.of());
    }

    public void setArbeidsforholdResponse(List<ArbeidsforholdDist> arbeidsforhold) {
        svarForSide(null, arbeidsforhold, null);
    }

    public void svarForSide(String inngaaendeToken, List<ArbeidsforholdDist> arbeidsforhold, String nesteToken) {
        svar(inngaaendeToken, 200, jsonMapper.writeValueAsString(new ArbeidsforholdDistSokeresultat(arbeidsforhold, nesteToken)));
    }

    public void setupForFailOnPost() {
        svar(null, 500, "");
    }

    public void svar(String inngaaendeToken, int status, String body) {
        var mapping = post(urlPathEqualTo(PATH))
                .withHeader("Nav-Aareg-Kontekst", equalTo("SYSTEM"))
                .withHeader("Authorization", equalTo("Bearer token"));

        if (inngaaendeToken == null) {
            mapping.withRequestBody(notMatching("(?s).*\"nextPageToken\"\\s*:\\s*\".*"));
        } else {
            mapping.withRequestBody(matchingJsonPath("$.nextPageToken", equalTo(inngaaendeToken)));
        }

        stubFor(mapping.willReturn(aResponse()
                .withHeader(CONTENT_TYPE, APPLICATION_JSON_VALUE)
                .withStatus(status)
                .withBody(body)));
    }
}
