package no.nav.aareg.dist.api.graphql;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.http.Fault;
import graphql.execution.AbortExecutionException;
import graphql.execution.InputMapDefinesTooManyFieldsException;
import graphql.schema.CoercingParseValueException;
import graphql.schema.DataFetchingEnvironment;
import no.nav.aareg.dist.api.config.security.exception.MaskinportenTokenException;
import no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler;
import no.nav.aareg.dist.api.domain.api.v1.MaritimAnsettelsesdetaljer;
import no.nav.aareg.dist.api.graphql.exception.UgyldigInput;
import no.nav.aareg.dist.api.service.ArbeidsforholdDataService;
import no.nav.aareg.dist.api.testdata.ArbeidsforholdDistTestdataBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static ch.qos.logback.classic.Level.ERROR;
import static ch.qos.logback.classic.Level.INFO;
import static graphql.ErrorType.ExecutionAborted;
import static graphql.ErrorType.ValidationError;
import static java.util.UUID.randomUUID;
import static no.nav.aareg.dist.api.config.security.MaskinportenClaimsService.CONSUMER;
import static no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler.Arbeidsforholdstatus.AKTIV;
import static no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler.Arbeidsforholdstatus.AVSLUTTET;
import static no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler.Arbeidsforholdtype.maritimtArbeidsforhold;
import static no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler.Arbeidsforholdtype.ordinaertArbeidsforhold;
import static no.nav.aareg.dist.api.domain.FinnArbeidsforholdVariabler.Rapporteringsordning.A_ORDNINGEN;
import static no.nav.aareg.dist.api.graphql.GraphQLRequestBuilder.FINN_ARBEIDSFORHOLD_VARIABLER;
import static no.nav.aareg.dist.api.graphql.GraphQLRequestBuilder.finnArbeidsforhold;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.MANGLENDE_IDENTIFIKATOR;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.MANGLENDE_VARIABEL_ARBEIDSFORHOLDSTATUS;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.MANGLENDE_VARIABEL_ARBEIDSFORHOLDTYPE;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.MANGLENDE_VARIABEL_RAPPORTERINGSORDNING;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_DATA;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_ANSATT_DATO_INTERVALL;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_ANSATT_FRA;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_ARBEIDSSTED_ID;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_ARBEIDSTAKER_ID;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_OPPLSYNINGSPLIKTIG_ID;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistApiFeilkode.UGYLDIG_VARIABEL_VERDI;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistErrorMessage.ERRORMESSAGE_INTERN_FEIL;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistErrorMessage.ERRORMESSAGE_UGYLDIG_DATA;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistFeilkode.INTERN_FEIL;
import static no.nav.aareg.dist.api.graphql.exception.AaregDistFeilkode.UGYLDIG_SPOERRING;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSSTED_ID;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_1_FNR;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_2_FNR;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_FNR;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.OPPLYSNINGSPLIKTIG_ID;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdDistTestdataBuilder.RAPPORTERINGSMAANED;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdDistTestdataBuilder.START;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdDistTestdataBuilder.TIDSPUNKT;
import static no.nav.aareg.dist.api.util.LoggerMockingUtil.logMessageExists;
import static no.nav.aareg.dist.api.wiremock.aareg.services.AaregServicesStub.PATH;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("GraphQL - Query - finnArbeidsforhold")
class FinnArbeidsforholdTest extends GraphQLTestBase {

    private static final Set<FinnArbeidsforholdVariabler.Arbeidsforholdtype> DEFAULT_ARBEIDSFORHOLDTYPE_SETT = Set.of(
            ordinaertArbeidsforhold,
            maritimtArbeidsforhold
    );

    private static final Set<FinnArbeidsforholdVariabler.Rapporteringsordning> DEFAULT_RAPPORTERINGSORDNING_SETT = Set.of(
            A_ORDNINGEN
    );

    private static final Set<FinnArbeidsforholdVariabler.Arbeidsforholdstatus> DEFAULT_ARBEIDSFORHOLDSTATUS_SETT = Set.of(
            AKTIV,
            AVSLUTTET
    );

    private static final String TILGANGSKONTROLL_PATH = "/aareg-tilgangskontroll/api/v1/kontroller";

    private final ArbeidsforholdDistTestdataBuilder testdataBuilder = new ArbeidsforholdDistTestdataBuilder();

    private String correlationId;

    @Override
    @BeforeEach
    void setUp() {
        super.setUp();
        correlationId = randomUUID().toString();
    }

    @Test
    @DisplayName("Skal finne tom arbeidsforholdliste")
    void scenario01() {
        aaregServicesStub.setArbeidsforholdResponse(List.of());

        var response = query(finnArbeidsforhold()
                .opplysningspliktigId(OPPLYSNINGSPLIKTIG_ID)
                .arbeidsstedId(ARBEIDSSTED_ID)
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
        );

        assertAll(
                () -> assertNoData(response),
                () -> assertNoErrors(response),
                () -> verify(mockedAuditLogAppender, times(1)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, 0)
        );
    }

    @Test
    @DisplayName("Skal finne arbeidsforholdliste for arbeidstaker med ordinært og maritimt arbeidsforhold")
    void scenario02() {
        var arbeidsforholdOrdinaert = testdataBuilder.defaultArbeidsforhold()
                .withArbeidsforholdType(ordinaertArbeidsforhold.name())
                .build();
        var arbeidsforholdMaritimt = testdataBuilder.defaultArbeidsforhold()
                .withArbeidsforholdType(maritimtArbeidsforhold.name())
                .build();

        var arbeidsforholdliste = List.of(arbeidsforholdOrdinaert, arbeidsforholdMaritimt);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        var correlationId = "my-correlation-id";

        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .opplysningspliktigId(OPPLYSNINGSPLIKTIG_ID)
                .arbeidsstedId(ARBEIDSSTED_ID)
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        assertAll(
                () -> assertDataCount(arbeidsforholdliste.size(), response),
                () -> assertNoErrors(response),
                () -> verify(mockedAuditLogAppender, times(1)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, Optional.of(correlationId), arbeidsforholdliste.size())
        );
    }

    @Test
    @DisplayName("Skal sende ansettelsesdatofilter videre til aareg-services")
    void sender_ansattdatofiltrene_videre() {
        aaregServicesStub.setArbeidsforholdResponse(List.of());

        var response = query(finnArbeidsforhold()
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansattFra("2020-01-02")
                .ansattTil("2024-12-31")
        );

        assertNoErrors(response);
        WireMock.verify(WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.ansattFra", WireMock.equalTo("2020-01-02")))
                .withRequestBody(WireMock.matchingJsonPath("$.ansattTil", WireMock.equalTo("2024-12-31"))));
    }

    @Test
    void sender_alle_sju_identifikatorkombinasjoner_uten_aa_endre_verdiene() {
        var identifikatorer = List.of("arbeidstakerId", "arbeidsstedId", "opplysningspliktigId");
        var verdier = List.of(ARBEIDSTAKER_FNR, ARBEIDSSTED_ID, OPPLYSNINGSPLIKTIG_ID);

        for (int kombinasjon = 1; kombinasjon < 8; kombinasjon++) {
            WireMock.resetAllRequests();
            var arbeidstakerId = (kombinasjon & 1) != 0 ? ARBEIDSTAKER_FNR : null;
            var arbeidsstedId = (kombinasjon & 2) != 0 ? ARBEIDSSTED_ID : null;
            var opplysningspliktigId = (kombinasjon & 4) != 0 ? OPPLYSNINGSPLIKTIG_ID : null;

            var response = query(personsok().arbeidstakerId(arbeidstakerId).arbeidsstedId(arbeidsstedId).opplysningspliktigId(opplysningspliktigId));

            assertNoErrors(response);
            assertNoData(response);
            var forventetKall = WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH));
            for (int indeks = 0; indeks < identifikatorer.size(); indeks++) {
                var jsonPath = "$." + identifikatorer.get(indeks);
                var forventetFelt = (kombinasjon & (1 << indeks)) != 0
                        ? WireMock.matchingJsonPath(jsonPath, WireMock.equalTo(verdier.get(indeks)))
                        : WireMock.not(WireMock.matchingJsonPath(jsonPath));
                forventetKall.withRequestBody(forventetFelt);
            }
            WireMock.verify(1, forventetKall);
        }
    }

    @Test
    void henter_alle_sider_selv_om_en_mellomside_er_tom() {
        var forste = testdataBuilder.defaultArbeidsforhold().build();
        var siste = testdataBuilder.defaultArbeidsforhold().build();
        aaregServicesStub.svarForSide(null, List.of(forste), "side-2+/=");
        aaregServicesStub.svarForSide("side-2+/=", List.of(), "side-3");
        aaregServicesStub.svarForSide("side-3", List.of(siste), null);

        var response = query(personsok());

        assertNoErrors(response);
        assertEquals(List.of(forste.id(), siste.id()), response.data().finnArbeidsforhold().getArbeidsforhold()
                .stream().map(arbeidsforhold -> arbeidsforhold.getId()).toList());
        WireMock.verify(3, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.arbeidstakerId", WireMock.equalTo(ARBEIDSTAKER_FNR)))
                .withRequestBody(WireMock.matchingJsonPath("$.ansettelsesdetaljerhistorikk", WireMock.equalTo("false")))
                .withRequestBody(WireMock.matchingJsonPath("$.inkluder", WireMock.equalToJson("""
                        ["PERMISJONER", "PERMITTERINGER", "TIMER_MED_TIMELOENN", "UTENLANDSOPPHOLD", "ID_HISTORIKK", "VARSLER"]
                        """, true, false))));
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo("/texas/token"))
                .withRequestBody(WireMock.matchingJsonPath("$.target", WireMock.equalTo("api://dev-fss.arbeidsforhold.aareg-services-nais/.default")))
                .withRequestBody(WireMock.matchingJsonPath("$.identity_provider", WireMock.equalTo("azuread"))));
        verify(mockedAuditLogAppender).doAppend(auditLogEventArgumentCaptor.capture());
        assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, 2);
    }

    @Test
    void henter_nytt_token_til_neste_side_naar_levetiden_er_for_kort_for_gjenbruk() {
        var target = "api://dev-fss.arbeidsforhold.aareg-services-nais/.default";
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo("/texas/token"))
                .withRequestBody(WireMock.matchingJsonPath("$.target", WireMock.equalTo(target)))
                .atPriority(1)
                .willReturn(WireMock.okJson("""
                        {"access_token":"token","token_type":"Bearer","expires_in":1}
                        """)));
        aaregServicesStub.svarForSide(null, List.of(), "side-2");
        aaregServicesStub.svarForSide("side-2", List.of(testdataBuilder.defaultArbeidsforhold().build()), null);

        var response = query(personsok());

        assertNoErrors(response);
        assertDataCount(1, response);
        WireMock.verify(2, WireMock.postRequestedFor(WireMock.urlPathEqualTo("/texas/token"))
                .withRequestBody(WireMock.matchingJsonPath("$.target", WireMock.equalTo(target))));
    }

    @Test
    void sender_bare_feltgruppene_som_graphql_har_valgt_og_beholder_dem_paa_neste_side() {
        aaregServicesStub.svarForSide(null, List.of(), "side-2");
        aaregServicesStub.svarForSide("side-2", List.of(testdataBuilder.defaultArbeidsforhold().build()), null);

        var response = query(personsok().requestFile("queries/finnArbeidsforholdFeltvalg.graphql"));

        assertNoErrors(response);
        assertDataCount(1, response);
        WireMock.verify(2, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.inkluder", WireMock.equalToJson(
                        "[\"PERMISJONER\", \"UTENLANDSOPPHOLD\"]", true, false))));
    }

    @Test
    void sender_tom_feltgruppeliste_naar_bare_grunnfelter_er_valgt() {
        aaregServicesStub.svar(null, 200, """
                {"arbeidsforhold":[{
                    "id":"grunnfelttreff",
                    "arbeidstaker":{"ident":"%s"},
                    "arbeidssted":{"type":"Underenhet","ident":"%s"},
                    "opplysningspliktig":{"type":"Hovedenhet","ident":"%s"}
                }]}
                """.formatted(ARBEIDSTAKER_FNR, ARBEIDSSTED_ID, OPPLYSNINGSPLIKTIG_ID));

        var response = query(personsok().requestFile("queries/finnArbeidsforholdGrunnfelter.graphql"));

        assertNoErrors(response);
        assertDataCount(1, response);
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.inkluder", WireMock.equalToJson("[]"))));
        verify(mockedAuditLogAppender).doAppend(auditLogEventArgumentCaptor.capture());
        assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, 1);
    }

    @Test
    void avviser_gjentatt_sidetoken_uten_delresultat() {
        aaregServicesStub.svarForSide(null, List.of(testdataBuilder.defaultArbeidsforhold().build()), "side-2");
        aaregServicesStub.svarForSide("side-2", List.of(), "side-2");

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(2, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH)));
    }

    @Test
    void avviser_blankt_sidetoken() {
        aaregServicesStub.svarForSide(null, List.of(), " ");

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH)));
    }

    @Test
    void avviser_manglende_arbeidsforholdsliste() {
        aaregServicesStub.svar(null, 200, "{}");

        bekreftIntegrasjonsfeilUtenAudit();
    }

    @Test
    void avviser_null_respons() {
        aaregServicesStub.svar(null, 200, "null");

        bekreftIntegrasjonsfeilUtenAudit();
    }

    @Test
    void avviser_ugyldig_json() {
        aaregServicesStub.svar(null, 200, "{\"arbeidsforhold\": [");

        bekreftIntegrasjonsfeilUtenAudit();
    }

    @Test
    void avviser_ukjent_ansettelsesdetaljtype() {
        aaregServicesStub.svar(null, 200, "{\"arbeidsforhold\":[{\"ansettelsesdetaljer\":[{\"type\":\"Ukjent\"}]}]}");

        bekreftIntegrasjonsfeilUtenAudit();
    }

    @Test
    void avviser_ukjent_arbeidsstedtype() {
        aaregServicesStub.svar(null, 200, """
                {"arbeidsforhold":[{"arbeidstaker":{"ident":"test"},"arbeidssted":{"type":"Ukjent","ident":"test"}}]}
                """);

        bekreftIntegrasjonsfeilUtenAudit();
    }

    @Test
    void feil_paa_senere_side_gir_ikke_delresultat_eller_utleveringsaudit() {
        aaregServicesStub.svarForSide(null, List.of(testdataBuilder.defaultArbeidsforhold().build()), "side-2");
        aaregServicesStub.svar("side-2", 500, "");

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(2, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH)));
    }

    @Test
    void returnerer_intern_feil_naar_forbindelsen_til_aareg_services_brytes() {
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo(PATH))
                .atPriority(1)
                .willReturn(WireMock.aResponse().withFault(Fault.EMPTY_RESPONSE)));

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH)));
    }

    @Test
    void kaller_ikke_aareg_services_naar_texas_svarer_uten_token() {
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo("/texas/token"))
                .atPriority(1)
                .willReturn(WireMock.okJson("{}")));

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo("/texas/token")));
        WireMock.verify(0, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH)));
    }

    @Test
    void utleverer_ikke_data_naar_tilgangskontroll_svarer_med_tjenestefeil() {
        aaregServicesStub.setArbeidsforholdResponse(List.of(testdataBuilder.defaultArbeidsforhold().build()));
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH))
                .atPriority(1)
                .willReturn(WireMock.serverError()));

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH)));
    }

    @Test
    void utleverer_ikke_data_naar_tilgangskontroll_avviser_forespoerselen() {
        aaregServicesStub.setArbeidsforholdResponse(List.of(testdataBuilder.defaultArbeidsforhold().build()));
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH))
                .atPriority(1)
                .willReturn(WireMock.badRequest()));

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH)));
    }

    @Test
    void utleverer_ikke_data_naar_tilgangskontroll_returnerer_tom_liste() {
        aaregServicesStub.setArbeidsforholdResponse(List.of(testdataBuilder.defaultArbeidsforhold().build()));
        WireMock.stubFor(WireMock.post(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH))
                .atPriority(1)
                .willReturn(WireMock.okJson("""
                        {"tilganger":[]}
                        """)));

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH)));
    }

    @Test
    void avviser_treff_med_manglende_arbeidstaker_foer_tilgangskontroll() {
        aaregServicesStub.svar(null, 200, """
                {"arbeidsforhold":[{}]}
                """);

        bekreftIntegrasjonsfeilUtenAudit();
        WireMock.verify(0, WireMock.postRequestedFor(WireMock.urlPathEqualTo(TILGANGSKONTROLL_PATH)));
    }

    @Test
    void returnerer_de_fire_detaljtypene_og_bevarer_presisjon_og_underhistorikk() {
        var typer = Set.of(FinnArbeidsforholdVariabler.Arbeidsforholdtype.values());
        var ordninger = Set.of(FinnArbeidsforholdVariabler.Rapporteringsordning.values());
        var treff = typer.stream().map(type -> testdataBuilder.defaultArbeidsforhold()
                .withArbeidsforholdType(type.name())
                .withRapporteringsordning(type == maritimtArbeidsforhold ? "FOER_A_ORDNINGEN" : "A_ORDNINGEN")
                .build()).toList();
        aaregServicesStub.setArbeidsforholdResponse(treff);

        var response = query(personsok()
                .arbeidsforholdtype(typer)
                .rapporteringsordning(ordninger)
                .ansattFra("2024-01-01")
                .ansettelsesdetaljerhistorikk(false));

        assertNoErrors(response);
        var arbeidsforhold = response.data().finnArbeidsforhold().getArbeidsforhold();
        assertEquals(Set.of("Ordinaer", "Maritim", "Frilanser", "Forenklet"), arbeidsforhold.stream()
                .map(af -> af.getAnsettelsesdetaljer().getFirst().getType()).collect(java.util.stream.Collectors.toSet()));
        assertEquals(Set.of("A_ORDNINGEN", "FOER_A_ORDNINGEN"), arbeidsforhold.stream()
                .map(af -> af.getRapporteringsordning().getKode()).collect(java.util.stream.Collectors.toSet()));

        var maritimt = arbeidsforhold.stream().filter(af -> af.getType().getKode().equals(maritimtArbeidsforhold.name())).findFirst().orElseThrow();
        var maritimtKildetreff = treff.stream().filter(af -> af.type().kode().equals(maritimtArbeidsforhold.name())).findFirst().orElseThrow();
        var detaljer = (MaritimAnsettelsesdetaljer) maritimt.getAnsettelsesdetaljer().getFirst();
        assertAll(
                () -> assertEquals(maritimtKildetreff.id(), maritimt.getId()),
                () -> assertEquals(maritimtKildetreff.uuid(), maritimt.getUuid()),
                () -> assertEquals(TIDSPUNKT, maritimt.getOpprettet()),
                () -> assertEquals(TIDSPUNKT, maritimt.getSistBekreftet()),
                () -> assertEquals(TIDSPUNKT, maritimt.getSistEndret()),
                () -> assertEquals(START, maritimt.getAnsettelsesperiode().getStartdato()),
                () -> assertNull(maritimt.getAnsettelsesperiode().getSluttdato()),
                () -> assertEquals(RAPPORTERINGSMAANED, detaljer.getRapporteringsmaaneder().getFra()),
                () -> assertEquals(RAPPORTERINGSMAANED, detaljer.getRapporteringsmaaneder().getTil()),
                () -> assertEquals(37.125, detaljer.getAntallTimerPrUke()),
                () -> assertEquals("kode", detaljer.getFartsomraade().getKode()),
                () -> assertEquals("kode", detaljer.getSkipsregister().getKode()),
                () -> assertEquals("kode", detaljer.getFartoeystype().getKode()),
                () -> assertEquals(10.125, maritimt.getTimerMedTimeloenn().getFirst().getAntall()),
                () -> assertEquals(RAPPORTERINGSMAANED, maritimt.getTimerMedTimeloenn().getFirst().getRapporteringsmaaned()),
                () -> assertEquals(RAPPORTERINGSMAANED, maritimt.getUtenlandsopphold().getFirst().getRapporteringsmaaned()),
                () -> assertEquals(25.25, maritimt.getPermisjoner().getFirst().getProsent()),
                () -> assertEquals(75.75, maritimt.getPermitteringer().getFirst().getProsent()),
                () -> assertEquals("tidligere-id", maritimt.getIdHistorikk().getFirst().getId()),
                () -> assertEquals("kode", maritimt.getVarsler().getFirst().getVarsling().getKode())
        );
    }

    @Test
    void sender_historikkvalg_og_beholder_gruppene_fra_services() {
        aaregServicesStub.setArbeidsforholdResponse(List.of(testdataBuilder.defaultArbeidsforhold().withHistorikk(true).build()));

        var response = query(personsok().ansettelsesdetaljerhistorikk(true));

        assertNoErrors(response);
        assertEquals(2, response.data().finnArbeidsforhold().getArbeidsforhold().getFirst().getAnsettelsesdetaljer().size());
        WireMock.verify(WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.ansettelsesdetaljerhistorikk", WireMock.equalTo("true"))));
    }

    @Test
    void bruker_gjeldende_identer_for_tilgang_og_audit_ved_historisk_personsoek() {
        var historiskIdent = ARBEIDSTAKER_1_FNR;
        var personligArbeidsgiver = ARBEIDSTAKER_2_FNR;
        var treff = testdataBuilder.defaultArbeidsforhold().withPersonligArbeidsgiver(personligArbeidsgiver).build();
        aaregServicesStub.setArbeidsforholdResponse(List.of(treff));
        aaregTilgangskontrollStub.setAdressebeskyttedePersoner(List.of(historiskIdent));

        var response = query(personsok().arbeidstakerId(historiskIdent)
                .arbeidsstedId(personligArbeidsgiver).opplysningspliktigId(personligArbeidsgiver)
                .correlationId(correlationId));

        assertNoErrors(response);
        var arbeidsforhold = response.data().finnArbeidsforhold().getArbeidsforhold().getFirst();
        assertAll(
                () -> assertEquals(ARBEIDSTAKER_FNR, arbeidsforhold.getArbeidstaker().getIdent()),
                () -> assertEquals("Person", arbeidsforhold.getArbeidssted().getType()),
                () -> assertEquals(personligArbeidsgiver, arbeidsforhold.getArbeidssted().getIdent()),
                () -> assertEquals("Person", arbeidsforhold.getOpplysningspliktig().getType()),
                () -> assertEquals(personligArbeidsgiver, arbeidsforhold.getOpplysningspliktig().getIdent())
        );
        WireMock.verify(WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.arbeidstakerId", WireMock.equalTo(historiskIdent))));
        verify(mockedAuditLogAppender).doAppend(auditLogEventArgumentCaptor.capture());
        assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, Optional.of(correlationId), 1);
    }

    @Test
    void delvis_avvist_personsoek_returnerer_bare_tillatt_treff_og_auditerer_avslag() {
        var beskyttetArbeidsgiver = ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING;
        var tillatt = testdataBuilder.defaultArbeidsforhold().build();
        var avvist = testdataBuilder.defaultArbeidsforhold().withPersonligArbeidsgiver(beskyttetArbeidsgiver).build();
        aaregServicesStub.setArbeidsforholdResponse(List.of(avvist, tillatt));
        aaregTilgangskontrollStub.setAdressebeskyttedePersoner(List.of(beskyttetArbeidsgiver));

        var response = query(personsok());

        assertNoErrors(response);
        assertDataCount(1, response);
        assertEquals(tillatt.id(), response.data().finnArbeidsforhold().getArbeidsforhold().getFirst().getId());
        verify(mockedAuditLogAppender).doAppend(auditLogEventArgumentCaptor.capture());
        assertAuditDeny(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR);
    }

    @Test
    void audit_for_arbeidsstedsoek_beskriver_utleveringen_selv_med_avvist_treff_for_samme_person() {
        var beskyttetArbeidsgiver = ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING;
        var tillatt = testdataBuilder.defaultArbeidsforhold().build();
        var avvist = testdataBuilder.defaultArbeidsforhold().withPersonligArbeidsgiver(beskyttetArbeidsgiver).build();
        aaregServicesStub.setArbeidsforholdResponse(List.of(avvist, tillatt));
        aaregTilgangskontrollStub.setAdressebeskyttedePersoner(List.of(beskyttetArbeidsgiver));

        var response = query(personsok().arbeidstakerId(null).arbeidsstedId(ARBEIDSSTED_ID));

        assertNoErrors(response);
        assertDataCount(1, response);
        verify(mockedAuditLogAppender).doAppend(auditLogEventArgumentCaptor.capture());
        assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, 1);
    }

    @Test
    void behold_treff_med_sluttdato_i_dag_naar_services_returnerer_det_som_aktivt() {
        var iDag = LocalDate.now();
        aaregServicesStub.setArbeidsforholdResponse(List.of(testdataBuilder.defaultArbeidsforhold().withSluttdato(iDag).build()));

        var response = query(personsok().arbeidsforholdstatus(Set.of(AKTIV)));

        assertNoErrors(response);
        assertEquals(iDag, response.data().finnArbeidsforhold().getArbeidsforhold().getFirst().getAnsettelsesperiode().getSluttdato());
        verifiserStatusfilter("AKTIV");
    }

    @Test
    void utvider_ikke_avsluttet_soek_for_aa_hente_treff_med_sluttdato_i_dag() {
        aaregServicesStub.setArbeidsforholdResponse(List.of());

        var response = query(personsok().arbeidsforholdstatus(Set.of(AVSLUTTET)));

        assertNoErrors(response);
        assertNoData(response);
        verifiserStatusfilter("AVSLUTTET");
    }

    private void verifiserStatusfilter(String status) {
        WireMock.verify(1, WireMock.postRequestedFor(WireMock.urlPathEqualTo(PATH))
                .withRequestBody(WireMock.matchingJsonPath("$.arbeidsforholdstatuser.size()", WireMock.equalTo("1")))
                .withRequestBody(WireMock.matchingJsonPath("$.arbeidsforholdstatuser[0]", WireMock.equalTo(status))));
    }

    private GraphQLRequestBuilder personsok() {
        return finnArbeidsforhold()
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT);
    }

    private void bekreftIntegrasjonsfeilUtenAudit() {
        var response = query(personsok());

        assertErrorMessage(ERRORMESSAGE_INTERN_FEIL, response);
        assertErrormessageCodes(getExpectedErrormessageCodes(INTERN_FEIL), response);
        assertNoData(response);
        verify(mockedAuditLogAppender, times(0)).doAppend(any());
    }

    @Test
    @DisplayName("Skal avvise ugyldig format for ansettelsesdato")
    void scenarioUgyldigAnsattDatoFormat() {
        var response = query(finnArbeidsforhold()
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansattFra("2020-13-01")
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(getExpectedErrormessageCodes(UGYLDIG_VARIABEL_ANSATT_FRA), response),
                () -> assertErrormessageDetails(getExpectedErrormessageDetails(UGYLDIG_VARIABEL_ANSATT_FRA), response),
                () -> assertNoData(response)
        );
    }

    @Test
    @DisplayName("Skal avvise ansettelsesdatointervall der ansattFra er etter ansattTil")
    void scenarioUgyldigAnsattDatoIntervall() {
        var response = query(finnArbeidsforhold()
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansattFra("2024-01-01")
                .ansattTil("2023-12-31")
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(getExpectedErrormessageCodes(UGYLDIG_VARIABEL_ANSATT_DATO_INTERVALL), response),
                () -> assertErrormessageDetails(getExpectedErrormessageDetails(UGYLDIG_VARIABEL_ANSATT_DATO_INTERVALL), response),
                () -> assertNoData(response)
        );
    }

    @Test
    @DisplayName("Skal bare returnere arbeidsforhold for arbeidstaker(e) som IKKE har adresseskjerming")
    void scenario03() {
        var arbeidsforholdUtenAdresseskjerming = testdataBuilder.defaultArbeidsforhold().withArbeidstaker(ARBEIDSTAKER_FNR).build();
        var arbeidsforholdMedAdresseskjerming = testdataBuilder.defaultArbeidsforhold().withArbeidstaker(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING).build();

        var arbeidsforholdliste = List.of(arbeidsforholdUtenAdresseskjerming, arbeidsforholdMedAdresseskjerming);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        aaregTilgangskontrollStub.setAdressebeskyttedePersoner(List.of(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING));

        var response = query(finnArbeidsforhold()
                .opplysningspliktigId(OPPLYSNINGSPLIKTIG_ID)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        assertDataExists(response);

        var responsArbeidsforholdliste = response.data().finnArbeidsforhold().getArbeidsforhold();

        assertAll(
                () -> assertNoErrors(response),
                () -> assertTrue(responsArbeidsforholdliste.size() < arbeidsforholdliste.size()),
                () -> assertTrue(responsArbeidsforholdliste.stream().map(arbeidsforhold -> arbeidsforhold.getArbeidstaker().getIdent()).toList().contains(ARBEIDSTAKER_FNR)),
                () -> assertFalse(responsArbeidsforholdliste.stream().map(arbeidsforhold -> arbeidsforhold.getArbeidstaker().getIdent()).toList().contains(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING)),
                () -> verify(mockedAuditLogAppender, times(1)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, responsArbeidsforholdliste.size())
        );
    }

    @Test
    @DisplayName("Skal ikke returnere arbeidsforhold når søk på arbeidstaker som har adresseskjerming")
    void scenario04() {
        var arbeidsforholdMedAdresseskjerming = testdataBuilder.defaultArbeidsforhold().withArbeidstaker(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING).build();

        var arbeidsforholdliste = List.of(arbeidsforholdMedAdresseskjerming);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        aaregTilgangskontrollStub.setAdressebeskyttedePersoner(List.of(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING));

        var response = query(finnArbeidsforhold()
                .arbeidstakerId(ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        assertAll(
                () -> assertNoErrors(response),
                () -> assertNoData(response),
                () -> verify(mockedAuditLogAppender, times(1)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditDeny(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR_MED_ADRESSESKJERMING)
        );
    }

    @Test
    @DisplayName("Skal finne arbeidsforholdliste for arbeidssted")
    void scenario05() {
        var arbeidsforholdArbeidstaker1 = testdataBuilder.defaultArbeidsforhold()
                .withArbeidssted(ARBEIDSSTED_ID)
                .withArbeidstaker(ARBEIDSTAKER_1_FNR)
                .build();
        var arbeidsforholdArbeidstaker2 = testdataBuilder.defaultArbeidsforhold()
                .withArbeidssted(ARBEIDSSTED_ID)
                .withArbeidstaker(ARBEIDSTAKER_2_FNR)
                .build();

        var arbeidsforholdliste = List.of(arbeidsforholdArbeidstaker1, arbeidsforholdArbeidstaker2);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        var response = query(finnArbeidsforhold()
                .arbeidsstedId(ARBEIDSSTED_ID)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        assertDataExists(response);

        var responsArbeidsforholdliste = response.data().finnArbeidsforhold().getArbeidsforhold();

        assertAll(
                () -> assertDataCount(arbeidsforholdliste.size(), response),
                () -> assertNoErrors(response),
                () -> verify(mockedAuditLogAppender, times(2)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_1_FNR, responsArbeidsforholdliste.size()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_2_FNR, responsArbeidsforholdliste.size())
        );
    }

    @Test
    @DisplayName("Skal finne arbeidsforholdliste for 'inline-query'")
    void scenario06() {
        var arbeidsforhold = testdataBuilder.defaultArbeidsforhold().build();

        var arbeidsforholdliste = List.of(arbeidsforhold);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        var response = query(finnArbeidsforhold("queries/finnArbeidsforholdInlineQuery.graphql", true));

        assertAll(
                () -> assertDataCount(arbeidsforholdliste.size(), response),
                () -> assertNoErrors(response)
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-001 [UgyldigInput]")
    void scenario10() {
        var response = query(finnArbeidsforhold().correlationId(correlationId).withoutVariables());

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_SPOERRING // AA-001
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                UGYLDIG_SPOERRING // AA-001
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + UgyldigInput.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-001 [InputMapDefinesTooManyFieldsException]")
    void scenario11() {
        var response = query(finnArbeidsforhold().correlationId(correlationId).withUgyldigVariabel());

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_SPOERRING // AA-001
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                UGYLDIG_SPOERRING // AA-001
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + InputMapDefinesTooManyFieldsException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-001 [ValidationError]")
    void scenario12() {
        var response = query(finnArbeidsforhold("queries/finnArbeidsforholdInvalidInlineQuery.graphql", true).correlationId(correlationId));

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_SPOERRING // AA-001
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                UGYLDIG_SPOERRING // AA-001
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + graphql.validation.ValidationError.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-200, AA-201, AA-202, AA-203 [UgyldigInput]")
    void scenario20() {
        var response = query(finnArbeidsforhold().correlationId(correlationId));

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                MANGLENDE_IDENTIFIKATOR, // AA-200
                MANGLENDE_VARIABEL_ARBEIDSFORHOLDTYPE, // AA-201
                MANGLENDE_VARIABEL_RAPPORTERINGSORDNING, // AA-202
                MANGLENDE_VARIABEL_ARBEIDSFORHOLDSTATUS // AA-203
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                MANGLENDE_IDENTIFIKATOR, // AA-200
                MANGLENDE_VARIABEL_ARBEIDSFORHOLDTYPE, // AA-201
                MANGLENDE_VARIABEL_RAPPORTERINGSORDNING, // AA-202
                MANGLENDE_VARIABEL_ARBEIDSFORHOLDSTATUS // AA-203
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + UgyldigInput.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-204, AA-205, AA-206 [UgyldigInput]")
    void scenario21() {
        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .opplysningspliktigId("ugyldig-opplysningspliktig-id")
                .arbeidsstedId("ugyldig-arbeidssted-id")
                .arbeidstakerId("ugyldig-arbeidstaker-id")
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
        );

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_VARIABEL_OPPLSYNINGSPLIKTIG_ID, // AA-204
                UGYLDIG_VARIABEL_ARBEIDSSTED_ID, // AA-205
                UGYLDIG_VARIABEL_ARBEIDSTAKER_ID // AA-206
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                UGYLDIG_VARIABEL_OPPLSYNINGSPLIKTIG_ID, // AA-204
                UGYLDIG_VARIABEL_ARBEIDSSTED_ID, // AA-205
                UGYLDIG_VARIABEL_ARBEIDSTAKER_ID // AA-206
        );

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + UgyldigInput.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-207 (ugyldig arbeidsforholdtype) [CoercingParseValueException]")
    void scenario22() {
        Map<String, Object> variables = Map.of(
                FINN_ARBEIDSFORHOLD_VARIABLER, Map.of(
                        "arbeidstakerId", ARBEIDSTAKER_FNR,
                        "arbeidsforholdtype", Set.of("ugyldig-arbeidsforholdtype"),
                        "rapporteringsordning", DEFAULT_RAPPORTERINGSORDNING_SETT,
                        "arbeidsforholdstatus", DEFAULT_ARBEIDSFORHOLDSTATUS_SETT
                )
        );

        var response = query(finnArbeidsforhold().correlationId(correlationId), variables);

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_VARIABEL_VERDI // AA-207
        );

        var expectedErrormessageDetails = new LinkedHashSet<>(List.of(
                "\"arbeidsforholdtype\""
        ));

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + CoercingParseValueException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-207 (ugyldig rapporteringsordning) [CoercingParseValueException]")
    void scenario23() {
        Map<String, Object> variables = Map.of(
                FINN_ARBEIDSFORHOLD_VARIABLER, Map.of(
                        "arbeidstakerId", ARBEIDSTAKER_FNR,
                        "arbeidsforholdtype", DEFAULT_ARBEIDSFORHOLDTYPE_SETT,
                        "rapporteringsordning", Set.of("ugyldig-rapporteringsordning"),
                        "arbeidsforholdstatus", DEFAULT_ARBEIDSFORHOLDSTATUS_SETT
                )
        );

        var response = query(finnArbeidsforhold().correlationId(correlationId), variables);

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_VARIABEL_VERDI // AA-207
        );

        var expectedErrormessageDetails = new LinkedHashSet<>(List.of(
                "\"rapporteringsordning\""
        ));

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + CoercingParseValueException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med inputvalideringsfeil: AA-207 (ugyldig arbeidsforholdstatus) [CoercingParseValueException]")
    void scenario24() {
        Map<String, Object> variables = Map.of(
                FINN_ARBEIDSFORHOLD_VARIABLER, Map.of(
                        "arbeidstakerId", ARBEIDSTAKER_FNR,
                        "arbeidsforholdtype", DEFAULT_ARBEIDSFORHOLDTYPE_SETT,
                        "rapporteringsordning", DEFAULT_RAPPORTERINGSORDNING_SETT,
                        "arbeidsforholdstatus", Set.of("ugyldig-arbeidsforholdstatus")
                )
        );

        var response = query(finnArbeidsforhold().correlationId(correlationId), variables);

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_VARIABEL_VERDI // AA-207
        );

        var expectedErrormessageDetails = new LinkedHashSet<>(List.of(
                "\"arbeidsforholdstatus\""
        ));

        assertAll(
                () -> assertErrorMessage(UgyldigInput.ERRORMESSAGE, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, INFO, correlationId, ValidationError.name() + "|" + CoercingParseValueException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med 2 ugyldig data feil: AA-002 [NonNullableFieldWasNullError]")
    void scenario25() {
        var arbeidsforholdUtenOpprettet = testdataBuilder.defaultArbeidsforhold()
                .withArbeidsforholdType(ordinaertArbeidsforhold.name())
                .withOpprettet(null)
                .build();

        var arbeidsforholdUtenSistBekreftet = testdataBuilder.defaultArbeidsforhold()
                .withArbeidsforholdType(maritimtArbeidsforhold.name())
                .withSistBekreftet(null)
                .build();

        var arbeidsforholdliste = List.of(arbeidsforholdUtenOpprettet, arbeidsforholdUtenSistBekreftet);

        aaregServicesStub.setArbeidsforholdResponse(arbeidsforholdliste);

        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                UGYLDIG_DATA, // AA-002
                UGYLDIG_DATA // AA-002
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                UGYLDIG_DATA, // AA-002
                UGYLDIG_DATA // AA-002
        );

        var errorMessages = List.of(ERRORMESSAGE_UGYLDIG_DATA, ERRORMESSAGE_UGYLDIG_DATA);

        assertAll(
                () -> assertErrorMessages(errorMessages, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, errorMessages.size(), response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, errorMessages.size(), response),
                () -> assertNoData(response),
                () -> verify(mockedAuditLogAppender, times(1)).doAppend(auditLogEventArgumentCaptor.capture()),
                () -> assertAuditPermit(auditLogEventArgumentCaptor, ARBEIDSTAKER_FNR, arbeidsforholdliste.size()),
                () -> verify(mockedSystemLogAppender, times(6)).doAppend(systemLogEventArgumentCaptor.capture())
        );
    }

    @Test
    @DisplayName("Feiler med intern feil når token ikke inneholder 'consumer': AA-000 [MaskinportenTokenException]")
    void scenario30() {
        setCustomClaimsToExclude(CONSUMER);

        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .opplysningspliktigId(OPPLYSNINGSPLIKTIG_ID)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
        );

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                INTERN_FEIL // AA-000
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                INTERN_FEIL // AA-000
        );

        assertAll(
                () -> assertErrorMessage(ERRORMESSAGE_INTERN_FEIL, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedAuditLogAppender, times(0)).doAppend(any()),
                () -> verify(mockedSystemLogAppender, times(4)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, ERROR, correlationId, ExecutionAborted.name())),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, ERROR, correlationId, MaskinportenTokenException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Feiler med intern feil ved 'runtime-exception': AA-000 [RuntimeException]")
    void scenario31() {
        aaregServicesStub.setupForFailOnPost();

        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .opplysningspliktigId(OPPLYSNINGSPLIKTIG_ID)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
        );

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                INTERN_FEIL // AA-000
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                INTERN_FEIL // AA-000
        );

        assertAll(
                () -> assertErrorMessage(ERRORMESSAGE_INTERN_FEIL, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedAuditLogAppender, times(0)).doAppend(any()),
                () -> verify(mockedSystemLogAppender, times(4)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, ERROR, correlationId, ExecutionAborted.name()))
        );
    }

    @Test
    @DisplayName("Feiler med intern feil når en ikke-håndtert GraphQLException inntreffer: AA-000 [AbortExecutionException]")
    @Disabled
        // Alle feil skal være håndtert så denne situasjonen er vanskelig å tvinge fram
    void scenario33() {
        var arbeidsforholdDataServiceMock = mock(ArbeidsforholdDataService.class);

        when(arbeidsforholdDataServiceMock.hentArbeidsforhold(any(FinnArbeidsforholdVariabler.class), any(DataFetchingEnvironment.class))).thenThrow(new AbortExecutionException());

        var response = query(finnArbeidsforhold()
                .correlationId(correlationId)
                .arbeidstakerId(ARBEIDSTAKER_FNR)
                .arbeidsforholdtype(DEFAULT_ARBEIDSFORHOLDTYPE_SETT)
                .rapporteringsordning(DEFAULT_RAPPORTERINGSORDNING_SETT)
                .arbeidsforholdstatus(DEFAULT_ARBEIDSFORHOLDSTATUS_SETT)
                .ansettelsesdetaljerhistorikk(true)
        );

        var expectedErrormessageCodes = getExpectedErrormessageCodes(
                INTERN_FEIL // AA-000
        );

        var expectedErrormessageDetails = getExpectedErrormessageDetails(
                INTERN_FEIL // AA-000
        );

        assertAll(
                () -> assertErrorMessage(ERRORMESSAGE_INTERN_FEIL, response),
                () -> assertErrormessageCodes(expectedErrormessageCodes, response),
                () -> assertErrormessageDetails(expectedErrormessageDetails, response),
                () -> assertNoData(response),
                () -> verify(mockedAuditLogAppender, times(0)).doAppend(any()),
                () -> verify(mockedSystemLogAppender, times(2)).doAppend(systemLogEventArgumentCaptor.capture()),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, ERROR, correlationId, ExecutionAborted.name())),
                () -> assertTrue(logMessageExists(systemLogEventArgumentCaptor, ERROR, correlationId, AbortExecutionException.class.getSimpleName()))
        );
    }

    @Test
    @DisplayName("Returnerer 401 og 'tom' respons når token ikke er satt i request til graphql")
    void scenario34() {
        disableAuthorization();
        setExpectedHttpStatus(HttpStatus.UNAUTHORIZED);

        var response = query(finnArbeidsforhold());

        assertNull(response);
    }

    @Test
    @DisplayName("Returnerer 401 og 'tom' respons når token har feil scope")
    void scenario35() {
        setCustomClaims("scope", "nav:noeannet/enn/v1/arbeidsforhold");
        setExpectedHttpStatus(HttpStatus.UNAUTHORIZED);

        var response = query(finnArbeidsforhold());

        assertNull(response);
    }
}