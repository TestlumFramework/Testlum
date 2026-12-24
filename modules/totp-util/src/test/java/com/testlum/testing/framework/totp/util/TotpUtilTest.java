package com.testlum.testing.framework.totp.util;

import com.testlum.testing.framework.env.AliasEnv;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.util.IntegrationsProvider;
import com.testlum.testing.framework.wait.util.WaitUtil;
import com.testlum.testing.model.global_config.Totp;
import com.testlum.testing.model.global_config.TotpAlgorithm;
import org.apache.commons.codec.binary.Base32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TotpUtilTest {

    private static final String SEED = "1234567890";
    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private final IntegrationsProvider integrationsProvider = mock(IntegrationsProvider.class);
    private final WaitUtil waitUtil = mock(WaitUtil.class);
    private final Clock clock = mock(Clock.class);
    private final TotpUtil totpUtil = new TotpUtil(integrationsProvider, waitUtil, clock);

    @ParameterizedTest
    @CsvSource({
            "SHA1, 20, 59, 94287082",
            "SHA256, 32, 59, 46119246",
            "SHA512, 64, 59, 90693936",
            "SHA1, 20, 1111111109, 07081804",
            "SHA256, 32, 1111111109, 68084774",
            "SHA512, 64, 1111111109, 25091201",
            "SHA1, 20, 1111111111, 14050471",
            "SHA256, 32, 1111111111, 67062674",
            "SHA512, 64, 1111111111, 99943326",
            "SHA1, 20, 1234567890, 89005924",
            "SHA256, 32, 1234567890, 91819424",
            "SHA512, 64, 1234567890, 93441116",
            "SHA1, 20, 2000000000, 69279037",
            "SHA256, 32, 2000000000, 90698825",
            "SHA512, 64, 2000000000, 38618901",
            "SHA1, 20, 20000000000, 65353130",
            "SHA256, 32, 20000000000, 77737706",
            "SHA512, 64, 20000000000, 47863826"
    })
    void matchesRfc6238Vectors(final String algorithm, final int seedLength, final long seconds, final String code) {
        byte[] key = SEED.repeat(7).substring(0, seedLength).getBytes(StandardCharsets.US_ASCII);

        TotpGenerator generator = new TotpGenerator(key, TotpAlgorithm.fromValue(algorithm), 8);

        assertEquals(code, generator.generate(seconds / 30));
    }

    @Test
    void usesIntegrationSettings() {
        Totp totp = new Totp();
        byte[] key = SEED.repeat(4).substring(0, 32).getBytes(StandardCharsets.US_ASCII);
        totp.setSecret(new Base32().encodeAsString(key));
        totp.setAlgorithm(TotpAlgorithm.SHA_256);
        totp.setDigits(8);
        totp.setPeriod(30);
        when(integrationsProvider.findForAliasEnv(Totp.class, new AliasEnv("ADMIN", "dev"))).thenReturn(totp);
        when(clock.millis()).thenReturn(1111111111_000L);

        assertEquals("67062674", totpUtil.createSupplier("ADMIN", null, "dev").get());
    }

    @Test
    void calculatesCodeAtTheMomentOfUse() {
        Supplier<String> supplier = totpUtil.createSupplier("DEFAULT", SECRET, "dev");
        verify(clock, never()).millis();

        when(clock.millis()).thenReturn(1111111111_000L);
        assertEquals("050471", supplier.get());
        when(clock.millis()).thenReturn(1234567890_000L);
        assertEquals("005924", supplier.get());
    }

    @Test
    void waitsForNextCodeWhenCurrentOneIsAboutToExpire() {
        when(clock.millis()).thenReturn(1111111109_000L);

        assertEquals("050471", totpUtil.createSupplier("DEFAULT", SECRET, "dev").get());

        verify(waitUtil).sleep(1000, TimeUnit.MILLISECONDS);
    }

    @Test
    void doesNotWaitWhenCodeIsValidLongEnough() {
        when(clock.millis()).thenReturn(1111111105_000L);

        assertEquals("081804", totpUtil.createSupplier("DEFAULT", SECRET, "dev").get());

        verify(waitUtil, never()).sleep(anyLong(), any());
    }

    @Test
    void acceptsSecretFormattedForHumans() {
        when(clock.millis()).thenReturn(1111111111_000L);

        String secret = "gezd gnbv gy3t qojq gezd-gnbv-gy3t-qojq";

        assertEquals("050471", totpUtil.createSupplier("DEFAULT", secret, "dev").get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not base32!", "01890189", "=", "A"})
    void rejectsInvalidSecretImmediatelyWithoutExposingIt(final String secret) {
        DefaultFrameworkException exception = assertThrows(DefaultFrameworkException.class,
                () -> totpUtil.createSupplier("DEFAULT", secret, "dev"));

        assertEquals("TOTP secret must be a non-empty Base32 string", exception.getMessage());
    }

    @Test
    void doesNotExposeInlineSecretInReport() {
        CommandResult result = new CommandResult();

        totpUtil.addInfo("code", "DEFAULT", SECRET, result);

        assertEquals("code", result.getMetadata().get("Name"));
        assertFalse(result.getMetadata().containsValue(SECRET));
    }

    @Test
    void publicConstructorUsesSystemClock() {
        Clock fixed = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
        String epochCode = new TotpUtil(integrationsProvider, waitUtil, fixed)
                .createSupplier("DEFAULT", SECRET, "dev").get();

        assertEquals("755224", epochCode);
        assertEquals(6, new TotpUtil(integrationsProvider, waitUtil)
                .createSupplier("DEFAULT", SECRET, "dev").get().length());
    }
}
