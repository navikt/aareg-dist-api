package no.nav.aareg.dist.api.service;

import lombok.RequiredArgsConstructor;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.AaregTilgangskontrollConsumer;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.dto.Kontekst;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.dto.Tilgang;
import no.nav.aareg.dist.api.consumer.aareg.tilgangskontroll.dto.TilgangsforespoerselRequest;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidsforhold;
import no.nav.aareg.kontrakter.v2.SokArbeidsforholdDistRequest;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

@Component
@RequiredArgsConstructor
public class TilgangskontrollService {

    private final AaregTilgangskontrollConsumer tilgangskontrollConsumer;

    public List<Tilgang> hentTilganger(List<Arbeidsforhold> arbeidsforholdliste, SokArbeidsforholdDistRequest sokRequest) {
        var forespurteArbeidstakere = new HashSet<TilgangsforespoerselRequest.Arbeidstaker>();

        if (arbeidsforholdliste.isEmpty()) {
            forespurteArbeidstakere.add(new TilgangsforespoerselRequest.Arbeidstaker(
                    sokRequest.opplysningspliktigId(), sokRequest.arbeidsstedId(), sokRequest.arbeidstakerId()
            ));
        } else {
            arbeidsforholdliste.forEach(arbeidsforhold -> forespurteArbeidstakere.add(hentArbeidstaker(arbeidsforhold)));
        }

        var tilgangsforespoerselRequest = new TilgangsforespoerselRequest(Kontekst.SYSTEM_UTEN_TILGANG_TIL_ADRESSEBESKYTTELSE, TilgangsforespoerselRequest.Operasjon.LESE, forespurteArbeidstakere);
        var tilgangskontrollResposne = tilgangskontrollConsumer.kontrollerTilganger(tilgangsforespoerselRequest);

        var tilganger = tilgangskontrollResposne.tilganger();

        if (tilganger.isEmpty()) {
            throw new IllegalStateException("Fant ingen tilganger");
        }

        return tilganger;
    }

    public List<Arbeidsforhold> filtrerArbeidsforhold(List<Arbeidsforhold> arbeidsforholdliste, List<Tilgang> tilganger) {
        var tilgangPerArbeidstaker = new HashMap<TilgangsforespoerselRequest.Arbeidstaker, Boolean>();
        for (var tilgang : tilganger) {
            var arbeidstaker = new TilgangsforespoerselRequest.Arbeidstaker(
                    tilgang.opplysningspliktigIdentifikator(),
                    tilgang.arbeidsstedIdentifikator(),
                    tilgang.arbeidstakerIdentifkator()
            );
            tilgangPerArbeidstaker.putIfAbsent(arbeidstaker, tilgang.harTilgang());
        }

        return arbeidsforholdliste.stream()
                .filter(arbeidsforhold -> Boolean.TRUE.equals(tilgangPerArbeidstaker.get(hentArbeidstaker(arbeidsforhold))))
                .toList();
    }

    private TilgangsforespoerselRequest.Arbeidstaker hentArbeidstaker(Arbeidsforhold arbeidsforhold) {
        return new TilgangsforespoerselRequest.Arbeidstaker(
                arbeidsforhold.getOpplysningspliktig().getIdent(),
                arbeidsforhold.getArbeidssted().getIdent(),
                arbeidsforhold.getArbeidstaker().getIdent()
        );
    }
}
