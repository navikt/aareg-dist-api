package no.nav.aareg.dist.api.graphql.coercing;

import graphql.GraphQLContext;
import graphql.execution.CoercedVariables;
import graphql.language.IntValue;
import graphql.language.StringValue;
import graphql.schema.CoercingParseLiteralException;
import graphql.schema.CoercingSerializeException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TidsskalarTest {

    private static final GraphQLContext CONTEXT = GraphQLContext.getDefault();
    private static final CoercedVariables VARIABLES = CoercedVariables.emptyVariables();

    @Test
    void dato_leser_og_skriver_iso_dato() {
        var dato = DateCoercing.INSTANCE.parseLiteral(StringValue.of("2024-02-29"), VARIABLES, CONTEXT, Locale.ROOT);

        assertThat(dato).isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(DateCoercing.INSTANCE.serialize(dato, CONTEXT, Locale.ROOT)).isEqualTo("2024-02-29");
    }

    @Test
    void dato_avviser_dato_som_ikke_finnes() {
        assertThatThrownBy(() -> DateCoercing.INSTANCE.parseLiteral(StringValue.of("2025-02-29"), VARIABLES, CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingParseLiteralException.class)
                .hasMessageContaining("YYYY-MM-DD");
    }

    @Test
    void dato_avviser_tall_som_literal() {
        assertThatThrownBy(() -> DateCoercing.INSTANCE.parseLiteral(IntValue.of(1), VARIABLES, CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingParseLiteralException.class);
    }

    @Test
    void aar_og_maaned_leser_og_skriver_iso_maaned() {
        var maaned = YearMonthCoercing.INSTANCE.parseLiteral(StringValue.of("2024-02"), VARIABLES, CONTEXT, Locale.ROOT);

        assertThat(maaned).isEqualTo(YearMonth.of(2024, 2));
        assertThat(YearMonthCoercing.INSTANCE.serialize(maaned, CONTEXT, Locale.ROOT)).isEqualTo("2024-02");
    }

    @Test
    void aar_og_maaned_avviser_maaned_som_ikke_finnes() {
        assertThatThrownBy(() -> YearMonthCoercing.INSTANCE.parseLiteral(StringValue.of("2024-13"), VARIABLES, CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingParseLiteralException.class)
                .hasMessageContaining("YYYY-MM");
    }

    @Test
    void aar_og_maaned_avviser_tall_som_literal() {
        assertThatThrownBy(() -> YearMonthCoercing.INSTANCE.parseLiteral(IntValue.of(1), VARIABLES, CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingParseLiteralException.class);
    }

    @Test
    void tidspunkt_bevarer_broekdeler_av_sekund() {
        var tidspunkt = LocalDateTime.of(2024, 2, 29, 12, 30, 45, 123_456_000);

        assertThat(DateTimeCoercing.INSTANCE.serialize(tidspunkt, CONTEXT, Locale.ROOT))
                .isEqualTo("2024-02-29T12:30:45.123456");
    }

    @Test
    void tidsskalarer_avviser_strenger_ved_serialisering() {
        assertThatThrownBy(() -> DateCoercing.INSTANCE.serialize("2024-02-29", CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingSerializeException.class);
        assertThatThrownBy(() -> YearMonthCoercing.INSTANCE.serialize("2024-02", CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingSerializeException.class);
        assertThatThrownBy(() -> DateTimeCoercing.INSTANCE.serialize("2024-02-29T12:30", CONTEXT, Locale.ROOT))
                .isInstanceOf(CoercingSerializeException.class);
    }
}
