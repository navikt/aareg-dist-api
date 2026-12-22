package no.nav.aareg.dist.api.service;

import graphql.schema.DataFetchingEnvironment;
import lombok.RequiredArgsConstructor;
import no.nav.aareg.dist.api.audit.AuditLogger;
import no.nav.aareg.dist.api.audit.Auditelement;
import no.nav.aareg.dist.api.config.security.MaskinportenClaimsService;
import no.nav.aareg.dist.api.consumer.aareg.services.AaregServicesConsumer;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.dto.Tilgang;
import no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidsforhold;
import no.nav.aareg.kontrakter.v2.Arbeidsforholdstatus;
import no.nav.aareg.kontrakter.v2.Arbeidsforholdtype;
import no.nav.aareg.kontrakter.v2.DistDataelement;
import no.nav.aareg.kontrakter.v2.Rapporteringsordning;
import no.nav.aareg.kontrakter.v2.SokArbeidsforholdDistRequest;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static java.lang.Boolean.TRUE;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static no.nav.aareg.dist.api.config.security.MaskinportenClaimsService.CONSUMER;
import static no.nav.aareg.dist.api.config.security.MaskinportenClaimsService.SUPPLIER;
import static no.nav.aareg.dist.api.graphql.utils.GraphQLUtil.toCompactJson;
import static no.nav.aareg.dist.api.graphql.utils.GraphQLUtil.toGraphQLRequest;
import static no.nav.aareg.dist.api.request.RequestHeaders.CORRELATION_ID;
import static org.springframework.util.StringUtils.hasText;

@Service
@RequiredArgsConstructor
public class ArbeidsforholdDataService {

    private static final Map<String, DistDataelement> VALGFRIE_FELTGRUPPER = Map.of(
            "permisjoner", DistDataelement.PERMISJONER,
            "permitteringer", DistDataelement.PERMITTERINGER,
            "timerMedTimeloenn", DistDataelement.TIMER_MED_TIMELOENN,
            "utenlandsopphold", DistDataelement.UTENLANDSOPPHOLD,
            "idHistorikk", DistDataelement.ID_HISTORIKK,
            "varsler", DistDataelement.VARSLER
    );

    private final AaregServicesConsumer aaregServicesConsumer;

    private final TilgangskontrollService tilgangskontrollService;

    private final MaskinportenClaimsService maskinportenClaimsService;

    private final AuditLogger auditLogger;

    @Value("${app.name}")
    private String appName;

    public List<Arbeidsforhold> hentArbeidsforhold(FinnArbeidsforholdVariabler finnArbeidsforholdVariabler, DataFetchingEnvironment dataFetchingEnvironment) {

        var sokRequest = tilDistSok(finnArbeidsforholdVariabler, valgteFeltgrupper(dataFetchingEnvironment));

        var arbeidsforholdliste = aaregServicesConsumer.hentArbeidsforhold(sokRequest);
        var tilganger = tilgangskontrollService.hentTilganger(arbeidsforholdliste, sokRequest);
        var filtrertArbeidsforholdliste = tilgangskontrollService.filtrerArbeidsforhold(arbeidsforholdliste, tilganger);

        if ((filtrertArbeidsforholdliste.size() < arbeidsforholdliste.size()) && hasText(finnArbeidsforholdVariabler.getArbeidstakerId())) {
            loggIngenTilgang(finnArbeidsforholdVariabler.getArbeidstakerId(), dataFetchingEnvironment);
        } else if ((filtrertArbeidsforholdliste.isEmpty() && hasText(finnArbeidsforholdVariabler.getArbeidstakerId()))) {
            loggTilgangUtenData(finnArbeidsforholdVariabler.getArbeidstakerId(), dataFetchingEnvironment, tilganger);
        } else {
            loggTilgang(filtrertArbeidsforholdliste, dataFetchingEnvironment);
        }

        return filtrertArbeidsforholdliste;
    }

    private static Set<DistDataelement> valgteFeltgrupper(DataFetchingEnvironment dataFetchingEnvironment) {
        var feltgrupper = EnumSet.noneOf(DistDataelement.class);
        for (var listefelt : dataFetchingEnvironment.getSelectionSet().getImmediateFields()) {
            if (!listefelt.getName().equals("arbeidsforhold")) {
                continue;
            }
            for (var felt : listefelt.getSelectionSet().getImmediateFields()) {
                var feltgruppe = VALGFRIE_FELTGRUPPER.get(felt.getName());
                if (feltgruppe != null) {
                    feltgrupper.add(feltgruppe);
                }
            }
        }
        return feltgrupper;
    }

    private static SokArbeidsforholdDistRequest tilDistSok(
            FinnArbeidsforholdVariabler finnArbeidsforholdVariabler,
            Set<DistDataelement> feltgrupper
    ) {
        var arbeidsforholdtyper = finnArbeidsforholdVariabler.getArbeidsforholdtype()
                .stream()
                .map(type -> Arbeidsforholdtype.valueOf(type.name()))
                .collect(Collectors.toSet());

        var rapporteringsordninger = finnArbeidsforholdVariabler.getRapporteringsordning()
                .stream()
                .map(rapporteringsordning -> Rapporteringsordning.valueOf(rapporteringsordning.name()))
                .collect(Collectors.toSet());

        var arbeidsforholdstatuser = finnArbeidsforholdVariabler.getArbeidsforholdstatus()
                .stream()
                .map(status -> Arbeidsforholdstatus.valueOf(status.name()))
                .collect(Collectors.toSet());

        return new SokArbeidsforholdDistRequest(
                finnArbeidsforholdVariabler.getArbeidstakerId(),
                finnArbeidsforholdVariabler.getArbeidsstedId(),
                finnArbeidsforholdVariabler.getOpplysningspliktigId(),
                arbeidsforholdtyper,
                rapporteringsordninger,
                arbeidsforholdstatuser,
                parseDate(finnArbeidsforholdVariabler.getAnsattFra()),
                parseDate(finnArbeidsforholdVariabler.getAnsattTil()),
                TRUE.equals(finnArbeidsforholdVariabler.getAnsettelsesdetaljerhistorikk()),
                null,
                feltgrupper
        );
    }

    private static LocalDate parseDate(String date) {
        return date != null ? LocalDate.parse(date) : null;
    }

    private void loggTilgang(
            List<Arbeidsforhold> arbeidsforholdliste,
            DataFetchingEnvironment dataFetchingEnvironment
    ) {
        var arbeidstakeridentifikatorer = arbeidsforholdliste.stream()
                .map(arbeidsforhold -> arbeidsforhold.getArbeidstaker().getIdent())
                .collect(toUnmodifiableSet());
        var auditelement = opprettAuditelement(arbeidstakeridentifikatorer, arbeidsforholdliste.size(), dataFetchingEnvironment);
        auditLogger.loggUtlevering(auditelement);
    }

    private void loggTilgangUtenData(
            String arbeidstakerId,
            DataFetchingEnvironment dataFetchingEnvironment,
            List<Tilgang> tilganger
    ) {
        var auditelement = opprettAuditelement(Set.of(arbeidstakerId), 0, dataFetchingEnvironment);
        auditLogger.loggTilgang(auditelement, tilganger);
    }

    private void loggIngenTilgang(
            String arbeidstakerId,
            DataFetchingEnvironment dataFetchingEnvironment
    ) {
        var auditelement = opprettAuditelement(Set.of(arbeidstakerId), 0, dataFetchingEnvironment);
        auditLogger.loggIngenTilgang(auditelement);
    }

    private Auditelement opprettAuditelement(
            Set<String> arbeidstakeridentifikatorer,
            int antallArbeidsforhold,
            DataFetchingEnvironment dataFetchingEnvironment
    ) {
        var konsumentId = maskinportenClaimsService.hentOrgnrFraToken().get(CONSUMER);
        var databehandlerId = maskinportenClaimsService.hentOrgnrFraToken().get(SUPPLIER);
        var graphqlRequest = toGraphQLRequest(dataFetchingEnvironment, true);

        return Auditelement.builder()
                .ressurs(Arbeidsforhold.class.getSimpleName())
                .arbeidstakeridentifikatorer(arbeidstakeridentifikatorer)
                .konsumentId(konsumentId)
                .databehandlerId(databehandlerId)
                .kilde(appName)
                .korrelasjonId(MDC.get(CORRELATION_ID))
                .dataforespoersel(graphqlRequest.getQuery())
                .datafilter(toCompactJson(graphqlRequest.getVariables()))
                .dataresponsAntall(antallArbeidsforhold)
                .build();
    }
}
