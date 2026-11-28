package com.bluemoon.common.crypto;

import com.bluemoon.common.exception.BlueMoonException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

@DisplayName("NationalIdCrypto Unit Tests – NFR-SEC-004")
class NationalIdCryptoTest {

    private NationalIdCrypto crypto;

    @BeforeEach
    void setUp() {
        crypto = new NationalIdCrypto("Test-AES-Secret-Key", "Test-HMAC-Secret-Key");
    }

    @Test
    @DisplayName("Mã hóa AES-GCM tạo IV ngẫu nhiên, giải mã đúng và hash HMAC nhất quán")
    void protect_encryptsAndHashesCorrectly() {
        NationalIdCrypto.Protected p1 = crypto.protect("001088001234");
        NationalIdCrypto.Protected p2 = crypto.protect("001088001234");

        assertThat(p1.cipher()).isNotEqualTo(p2.cipher());
        assertThat(crypto.decrypt(p1.cipher())).isEqualTo("001088001234");
        assertThat(p1.hash()).hasSize(64).isEqualTo(p2.hash());
        assertThat(p1.last4()).isEqualTo("1234");
        assertThat(NationalIdCrypto.mask(p1.last4())).isEqualTo("****1234");
    }

    @Test
    @DisplayName("Chấp nhận CMND 9 số và CCCD 12 số; từ chối định dạng sai")
    void validateFormat_accepts9Or12DigitsAndRejectsInvalid() {
        assertThat(crypto.isValidFormat("123456789")).isTrue();
        assertThat(crypto.isValidFormat("001088001234")).isTrue();
        assertThat(crypto.isValidFormat("12345678")).isFalse();
        assertThat(crypto.isValidFormat("00108800123A")).isFalse();

        assertThatThrownBy(() -> crypto.requireValid("12345"))
                .isInstanceOf(BlueMoonException.class)
                .hasMessageContaining("12 chữ số");
    }
}
