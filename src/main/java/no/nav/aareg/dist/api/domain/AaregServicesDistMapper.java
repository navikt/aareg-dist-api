package no.nav.aareg.dist.api.domain;

import no.nav.aareg.dist.api.consumer.exception.UnrecoverableException;
import no.nav.aareg.dist.api.domain.api.v1.Ansettelsesdetaljer;
import no.nav.aareg.dist.api.domain.api.v1.Ansettelsesperiode;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidsforhold;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidssted;
import no.nav.aareg.dist.api.domain.api.v1.Arbeidstaker;
import no.nav.aareg.dist.api.domain.api.v1.ForenkletAnsettelsesdetaljer;
import no.nav.aareg.dist.api.domain.api.v1.FrilanserAnsettelsesdetaljer;
import no.nav.aareg.dist.api.domain.api.v1.Hovedenhet;
import no.nav.aareg.dist.api.domain.api.v1.IdHistorikk;
import no.nav.aareg.dist.api.domain.api.v1.Kodeverksentitet;
import no.nav.aareg.dist.api.domain.api.v1.MaritimAnsettelsesdetaljer;
import no.nav.aareg.dist.api.domain.api.v1.Opplysningspliktig;
import no.nav.aareg.dist.api.domain.api.v1.OrdinaerAnsettelsesdetaljer;
import no.nav.aareg.dist.api.domain.api.v1.Permisjon;
import no.nav.aareg.dist.api.domain.api.v1.Permittering;
import no.nav.aareg.dist.api.domain.api.v1.Person;
import no.nav.aareg.dist.api.domain.api.v1.Rapporteringsmaaneder;
import no.nav.aareg.dist.api.domain.api.v1.TimerMedTimeloenn;
import no.nav.aareg.dist.api.domain.api.v1.Underenhet;
import no.nav.aareg.dist.api.domain.api.v1.Utenlandsopphold;
import no.nav.aareg.dist.api.domain.api.v1.Varsel;
import no.nav.aareg.dist.api.domain.api.v1.Varselentitet;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDist;

import java.util.List;
import java.util.function.Function;

import static org.springframework.util.StringUtils.hasText;

public final class AaregServicesDistMapper {

    private AaregServicesDistMapper() {
    }

    public static Arbeidsforhold map(ArbeidsforholdDist treff) {
        if (treff == null || treff.arbeidstaker() == null || !hasText(treff.arbeidstaker().ident())) {
            throw new UnrecoverableException("Arbeidstaker mangler i treff fra aareg-services");
        }

        return new Arbeidsforhold(
                treff.id(),
                map(treff.type()),
                new Arbeidstaker(treff.arbeidstaker().ident()),
                mapArbeidssted(treff.arbeidssted()),
                mapOpplysningspliktig(treff.opplysningspliktig()),
                treff.ansettelsesperiode() == null ? null : map(treff.ansettelsesperiode()),
                mapListe(treff.ansettelsesdetaljer(), AaregServicesDistMapper::map),
                mapListe(treff.permisjoner(), AaregServicesDistMapper::map),
                mapListe(treff.permitteringer(), AaregServicesDistMapper::map),
                mapListe(treff.timerMedTimeloenn(), AaregServicesDistMapper::map),
                mapListe(treff.utenlandsopphold(), AaregServicesDistMapper::map),
                mapListe(treff.idHistorikk(), AaregServicesDistMapper::map),
                mapListe(treff.varsler(), AaregServicesDistMapper::map),
                map(treff.rapporteringsordning()),
                treff.uuid(),
                treff.opprettet(),
                treff.sistBekreftet(),
                treff.sistEndret()
        );
    }

    private static Arbeidssted mapArbeidssted(ArbeidsforholdDist.PartDist part) {
        if (part == null || part.type() == null || !hasText(part.ident())) {
            throw new UnrecoverableException("Arbeidssted mangler type eller ident i treff fra aareg-services");
        }

        return switch (part.type()) {
            case "Person" -> person(part.ident());
            case "Underenhet" -> {
                var underenhet = new Underenhet();
                underenhet.setIdent(part.ident());
                yield underenhet;
            }
            default -> throw new UnrecoverableException("Ukjent arbeidsstedstype fra aareg-services");
        };
    }

    private static Opplysningspliktig mapOpplysningspliktig(ArbeidsforholdDist.PartDist part) {
        if (part == null || part.type() == null || !hasText(part.ident())) {
            throw new UnrecoverableException("Opplysningspliktig mangler type eller ident i treff fra aareg-services");
        }

        return switch (part.type()) {
            case "Person" -> person(part.ident());
            case "Hovedenhet" -> {
                var hovedenhet = new Hovedenhet();
                hovedenhet.setIdent(part.ident());
                yield hovedenhet;
            }
            default -> throw new UnrecoverableException("Ukjent opplysningspliktigtype fra aareg-services");
        };
    }

    private static Person person(String ident) {
        var person = new Person();
        person.setIdent(ident);
        return person;
    }

    private static Ansettelsesperiode map(no.nav.aareg.kontrakter.v2.Ansettelsesperiode periode) {
        var resultat = new Ansettelsesperiode(map(periode.sluttaarsak()), map(periode.varsling()));
        resultat.setStartdato(periode.startdato());
        resultat.setSluttdato(periode.sluttdato());
        return resultat;
    }

    private static Ansettelsesdetaljer map(no.nav.aareg.kontrakter.v2.Ansettelsesdetaljer detaljer) {
        Ansettelsesdetaljer resultat = switch (detaljer) {
            case no.nav.aareg.kontrakter.v2.OrdinaerAnsettelsesdetaljer _ -> new OrdinaerAnsettelsesdetaljer();
            case no.nav.aareg.kontrakter.v2.FrilanserAnsettelsesdetaljer _ -> new FrilanserAnsettelsesdetaljer();
            case no.nav.aareg.kontrakter.v2.ForenkletAnsettelsesdetaljer _ -> new ForenkletAnsettelsesdetaljer();
            case no.nav.aareg.kontrakter.v2.MaritimAnsettelsesdetaljer maritim -> {
                var resultatMaritim = new MaritimAnsettelsesdetaljer();
                resultatMaritim.setFartsomraade(map(maritim.fartsomraade()));
                resultatMaritim.setFartoeystype(map(maritim.fartoeystype()));
                resultatMaritim.setSkipsregister(map(maritim.skipsregister()));
                yield resultatMaritim;
            }
        };

        resultat.setAnsettelsesform(map(detaljer.ansettelsesform()));
        resultat.setArbeidstidsordning(map(detaljer.arbeidstidsordning()));
        resultat.setYrke(map(detaljer.yrke()));
        resultat.setAntallTimerPrUke(detaljer.antallTimerPrUke());
        resultat.setAvtaltStillingsprosent(detaljer.avtaltStillingsprosent());
        resultat.setSisteLoennsendring(detaljer.sisteLoennsendring());
        resultat.setSisteStillingsprosentendring(detaljer.sisteStillingsprosentendring());
        var maaneder = detaljer.rapporteringsmaaneder();
        resultat.setRapporteringsmaaneder(maaneder == null ? null : new Rapporteringsmaaneder(maaneder.fra(), maaneder.til()));
        return resultat;
    }

    private static Permisjon map(no.nav.aareg.kontrakter.v2.Permisjon permisjon) {
        var resultat = new Permisjon();
        resultat.setId(permisjon.id());
        resultat.setType(map(permisjon.type()));
        resultat.setStartdato(permisjon.startdato());
        resultat.setSluttdato(permisjon.sluttdato());
        resultat.setProsent(permisjon.prosent());
        resultat.setVarsling(map(permisjon.varsling()));
        resultat.setIdHistorikk(mapListe(permisjon.idHistorikk(), AaregServicesDistMapper::map));
        return resultat;
    }

    private static Permittering map(no.nav.aareg.kontrakter.v2.Permittering permittering) {
        var resultat = new Permittering();
        resultat.setId(permittering.id());
        resultat.setType(map(permittering.type()));
        resultat.setStartdato(permittering.startdato());
        resultat.setSluttdato(permittering.sluttdato());
        resultat.setProsent(permittering.prosent());
        resultat.setVarsling(map(permittering.varsling()));
        resultat.setIdHistorikk(mapListe(permittering.idHistorikk(), AaregServicesDistMapper::map));
        return resultat;
    }

    private static TimerMedTimeloenn map(no.nav.aareg.kontrakter.v2.TimerMedTimeloenn timer) {
        var resultat = new TimerMedTimeloenn(timer.antall(), timer.rapporteringsmaaned());
        resultat.setStartdato(timer.startdato());
        resultat.setSluttdato(timer.sluttdato());
        return resultat;
    }

    private static Utenlandsopphold map(no.nav.aareg.kontrakter.v2.Utenlandsopphold opphold) {
        var resultat = new Utenlandsopphold(map(opphold.land()), opphold.rapporteringsmaaned());
        resultat.setStartdato(opphold.startdato());
        resultat.setSluttdato(opphold.sluttdato());
        return resultat;
    }

    private static IdHistorikk map(no.nav.aareg.kontrakter.v2.IdHistorikk historikk) {
        return new IdHistorikk(historikk.id());
    }

    private static Varsel map(no.nav.aareg.kontrakter.v2.Varsel varsel) {
        var entitet = varsel.entitet() == null ? null : Varselentitet.valueOf(varsel.entitet().name());
        return new Varsel(entitet, map(varsel.varsling()));
    }

    private static Kodeverksentitet map(no.nav.aareg.kontrakter.v2.Kodeverksentitet kodeverk) {
        return kodeverk == null ? null : new Kodeverksentitet(kodeverk.kode(), kodeverk.beskrivelse());
    }

    private static <T, R> List<R> mapListe(List<T> elementer, Function<T, R> mapper) {
        return elementer == null ? null : elementer.stream().map(element -> element == null ? null : mapper.apply(element)).toList();
    }
}
