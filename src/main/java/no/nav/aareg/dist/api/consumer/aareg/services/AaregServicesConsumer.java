package no.nav.aareg.dist.api.consumer.aareg.services;

import lombok.RequiredArgsConstructor;
import no.nav.aareg.dist.api.consumer.exception.UnrecoverableException;
import no.nav.aareg.dist.api.consumer.texas.TexasConsumer;
import no.nav.aareg.dist.api.consumer.texas.dto.TexasResponse;
import no.nav.aareg.dist.api.domain.AaregServicesDistMapper;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidsforhold;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDistSokeresultat;
import no.nav.aareg.kontrakter.v2.SokArbeidsforholdDistRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.springframework.http.MediaType.APPLICATION_JSON;

@Component
@RequiredArgsConstructor
public class AaregServicesConsumer {

    private static final int TOKENMARGIN_SEKUNDER = 15;

    private final RestClient aaregServicesRestClient;
    private final TexasConsumer texasConsumer;

    @Value("${app.scope.aareg.services}")
    private String aaregServicesScope;

    public List<Arbeidsforhold> hentArbeidsforhold(SokArbeidsforholdDistRequest request) {
        var arbeidsforhold = new ArrayList<Arbeidsforhold>();
        var setteSidetoken = new HashSet<String>();
        var sideforesporsel = request;
        TexasResponse token = null;
        long gjenbrukTil = 0;

        while (true) {
            var naa = System.nanoTime();
            if (token == null || naa - gjenbrukTil >= 0) {
                token = texasConsumer.hentEntraTokenMedLevetid(aaregServicesScope);
                var levetid = token.expiresIn();
                gjenbrukTil = naa + TimeUnit.SECONDS.toNanos(
                        levetid == null ? 0 : Math.max(0L, (long) levetid - TOKENMARGIN_SEKUNDER)
                );
            }

            var side = hentSide(sideforesporsel, token.accessToken());
            if (side == null || side.arbeidsforhold() == null) {
                throw new UnrecoverableException("Arbeidsforholdslisten mangler i svaret fra aareg-services");
            }

            var sidetoken = side.nextPageToken();
            if (sidetoken != null && (sidetoken.isBlank() || !setteSidetoken.add(sidetoken))) {
                throw new UnrecoverableException("Ugyldig eller gjentatt sidetoken fra aareg-services");
            }

            side.arbeidsforhold().forEach(treff -> arbeidsforhold.add(AaregServicesDistMapper.map(treff)));
            if (sidetoken == null) {
                return arbeidsforhold;
            }

            sideforesporsel = new SokArbeidsforholdDistRequest(
                    request.arbeidstakerId(),
                    request.arbeidsstedId(),
                    request.opplysningspliktigId(),
                    request.arbeidsforholdtyper(),
                    request.rapporteringsordninger(),
                    request.arbeidsforholdstatuser(),
                    request.ansattFra(),
                    request.ansattTil(),
                    request.ansettelsesdetaljerhistorikk(),
                    sidetoken,
                    request.inkluder()
            );
        }
    }

    private ArbeidsforholdDistSokeresultat hentSide(SokArbeidsforholdDistRequest request, String tilgangstoken) {
        try {
            return aaregServicesRestClient.post()
                    .uri("/api/v2/arbeidsforhold/sok/dist")
                    .header("Nav-Aareg-Kontekst", "SYSTEM")
                    .headers(headers -> headers.setBearerAuth(tilgangstoken))
                    .contentType(APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ArbeidsforholdDistSokeresultat.class);
        } catch (ResourceAccessException e) {
            throw new ResourceAccessException("Kunne ikke kontakte aareg-services");
        } catch (RestClientException e) {
            throw new UnrecoverableException("Kunne ikke lese svaret fra aareg-services");
        }
    }
}
