package no.nav.aareg.dist.api.service;

import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.AaregTilgangskontrollConsumer;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.dto.Tilgang;
import no.nav.aareg.dist.api.domain.AaregServicesDistMapper;
import no.nav.aareg.dist.api.testdata.ArbeidsforholdDistTestdataBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSSTED_ID;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_FNR;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.OPPLYSNINGSPLIKTIG_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class TilgangskontrollServiceTest {

    private final TilgangskontrollService service = new TilgangskontrollService(mock(AaregTilgangskontrollConsumer.class));
    private final ArbeidsforholdDistTestdataBuilder testdata = new ArbeidsforholdDistTestdataBuilder();

    @Test
    void bruker_alle_tre_identer_og_krever_et_tilgangstreff() {
        var tillatt = AaregServicesDistMapper.map(testdata.defaultArbeidsforhold().build());
        var manglerTilgang = AaregServicesDistMapper.map(testdata.defaultArbeidsforhold().withArbeidssted("annet-sted").build());

        var filtrert = service.filtrerArbeidsforhold(List.of(tillatt, manglerTilgang), List.of(tilgang(true)));

        assertEquals(List.of(tillatt), filtrert);
    }

    @Test
    void bruker_foerste_svar_naar_samme_kombinasjon_er_med_flere_ganger() {
        var treff = AaregServicesDistMapper.map(testdata.defaultArbeidsforhold().build());

        var filtrert = service.filtrerArbeidsforhold(List.of(treff), List.of(tilgang(false), tilgang(true)));

        assertEquals(List.of(), filtrert);
    }

    private static Tilgang tilgang(boolean harTilgang) {
        return new Tilgang(OPPLYSNINGSPLIKTIG_ID, ARBEIDSSTED_ID, ARBEIDSTAKER_FNR, null, harTilgang, false, false);
    }
}
