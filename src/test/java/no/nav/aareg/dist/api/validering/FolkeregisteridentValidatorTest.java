package no.nav.aareg.dist.api.validering;

import org.junit.jupiter.api.Test;

import static no.nav.aareg.dist.api.validering.FolkeregisteridentValidator.erGyldigFolkergisterIdentifikator;
import static org.assertj.core.api.Assertions.assertThat;

class FolkeregisteridentValidatorTest {

    @Test
    void godtar_syntetisk_d_nummer_fra_nav() {
        assertThat(erGyldigFolkergisterIdentifikator("49620499950")).isTrue();
    }

    @Test
    void godtar_syntetisk_foedselsnummer_fra_nav() {
        assertThat(erGyldigFolkergisterIdentifikator("29420499912")).isTrue();
    }

    @Test
    void godtar_29_februar_i_skuddaar() {
        assertThat(erGyldigFolkergisterIdentifikator("29820499903")).isTrue();
    }

    @Test
    void avviser_29_februar_utenfor_skuddaar_selv_med_gyldige_kontrollsifre() {
        assertThat(erGyldigFolkergisterIdentifikator("29820399909")).isFalse();
    }

    @Test
    void avviser_dato_som_ikke_finnes_selv_med_gyldige_kontrollsifre() {
        assertThat(erGyldigFolkergisterIdentifikator("32840499900")).isFalse();
    }

    @Test
    void avviser_feil_kontrollsiffer() {
        assertThat(erGyldigFolkergisterIdentifikator("29820499904")).isFalse();
    }

    @Test
    void avviser_manglende_identifikator() {
        assertThat(erGyldigFolkergisterIdentifikator(null)).isFalse();
    }
}
