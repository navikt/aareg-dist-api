package no.nav.aareg.dist.api.testdata;

import lombok.With;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDist;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDist.ArbeidstakerDist;
import no.nav.aareg.kontrakter.v2.ArbeidsforholdDist.PartDist;
import no.nav.aareg.kontrakter.v2.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSSTED_ID;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.ARBEIDSTAKER_FNR;
import static no.nav.aareg.dist.api.testdata.ArbeidsforholdTestdataBuilder.OPPLYSNINGSPLIKTIG_ID;

public class ArbeidsforholdDistTestdataBuilder {

    public static final LocalDate START = LocalDate.of(2020, 1, 2);
    public static final YearMonth RAPPORTERINGSMAANED = YearMonth.of(2021, 3);
    public static final LocalDateTime TIDSPUNKT = LocalDateTime.of(2020, 1, 2, 3, 4, 5, 123_456_789);
    private static final Kodeverksentitet KODEVERK = new Kodeverksentitet("kode", "beskrivelse");
    private static final Rapporteringsmaaneder MAANEDER = new Rapporteringsmaaneder(RAPPORTERINGSMAANED, RAPPORTERINGSMAANED);

    public Builder defaultArbeidsforhold() {
        return new Builder(ARBEIDSTAKER_FNR, ARBEIDSSTED_ID, null, "ordinaertArbeidsforhold", "A_ORDNINGEN",
                TIDSPUNKT, TIDSPUNKT, null, false);
    }

    @With
    public record Builder(
            String arbeidstaker,
            String arbeidssted,
            String personligArbeidsgiver,
            String arbeidsforholdType,
            String rapporteringsordning,
            LocalDateTime opprettet,
            LocalDateTime sistBekreftet,
            LocalDate sluttdato,
            boolean historikk
    ) {
        public ArbeidsforholdDist build() {
            var arbeidsforholdId = UUID.randomUUID().toString();
            var sted = personligArbeidsgiver == null ? new PartDist("Underenhet", arbeidssted) : new PartDist("Person", personligArbeidsgiver);
            var pliktig = personligArbeidsgiver == null ? new PartDist("Hovedenhet", OPPLYSNINGSPLIKTIG_ID) : new PartDist("Person", personligArbeidsgiver);
            var idHistorikk = List.of(new IdHistorikk("tidligere-id", null));
            var detaljer = detaljer();

            return new ArbeidsforholdDist(
                    arbeidsforholdId, new Kodeverksentitet(arbeidsforholdType, "Arbeidsforhold"),
                    new ArbeidstakerDist(arbeidstaker), sted, pliktig,
                    new Ansettelsesperiode(START, sluttdato, null, KODEVERK, null),
                    historikk ? List.of(detaljer, detaljer) : List.of(detaljer),
                    List.of(new Permisjon("permisjon", KODEVERK, START, null, 25.25, KODEVERK, idHistorikk, null)),
                    List.of(new Permittering("permittering", KODEVERK, START, null, 75.75, KODEVERK, idHistorikk, null)),
                    List.of(new TimerMedTimeloenn(10.125, START, null, RAPPORTERINGSMAANED, null)),
                    List.of(new Utenlandsopphold(KODEVERK, START, null, RAPPORTERINGSMAANED, null)),
                    idHistorikk, List.of(new Varsel(Varselentitet.Arbeidsforhold, KODEVERK)),
                    new Kodeverksentitet(rapporteringsordning, "Rapporteringsordning"),
                    UUID.randomUUID().toString(), opprettet, sistBekreftet, TIDSPUNKT
            );
        }

        private Ansettelsesdetaljer detaljer() {
            return switch (arbeidsforholdType) {
                case "ordinaertArbeidsforhold" -> new OrdinaerAnsettelsesdetaljer(KODEVERK, KODEVERK, KODEVERK, 37.125, 99.75, START, START, MAANEDER, null);
                case "maritimtArbeidsforhold" -> new MaritimAnsettelsesdetaljer(KODEVERK, KODEVERK, KODEVERK, KODEVERK, KODEVERK, KODEVERK,
                        37.125, 99.75, START, START, MAANEDER, null);
                case "frilanserOppdragstakerHonorarPersonerMm" -> new FrilanserAnsettelsesdetaljer(null, null, KODEVERK, null, null, null, null, MAANEDER, null);
                case "forenkletOppgjoersordning" -> new ForenkletAnsettelsesdetaljer(null, null, KODEVERK, null, null, null, null, MAANEDER, null);
                default -> throw new IllegalArgumentException(arbeidsforholdType);
            };
        }
    }
}
