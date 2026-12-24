package com.testlum.testing.framework.totp.util;

import com.testlum.log.LogFormat;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.env.AliasEnv;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.report.CommandResult;
import com.testlum.testing.framework.util.IntegrationsProvider;
import com.testlum.testing.framework.wait.util.WaitUtil;
import com.testlum.testing.model.global_config.Totp;
import com.testlum.testing.model.global_config.TotpAlgorithm;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base32;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;

@Slf4j
@Component
public class TotpUtil {

    private static final int DEFAULT_DIGITS = 6;
    private static final int DEFAULT_PERIOD = 30;
    private static final long MIN_VALIDITY_MILLIS = 5000;
    private static final Pattern BASE32_PATTERN = Pattern.compile("[A-Z2-7]{2,}=*");

    private static final String NAME = "Name";
    private static final String SECRET_SOURCE = "Secret source";
    private static final String INLINE_SECRET = "Inline secret";
    private static final String ALIAS_SOURCE = "Alias <%s>";
    private static final String NAME_LOG = LogFormat.table(NAME);
    private static final String SECRET_SOURCE_LOG = LogFormat.table(SECRET_SOURCE);

    private final IntegrationsProvider integrationsProvider;
    private final WaitUtil waitUtil;
    private final Clock clock;

    @Autowired
    public TotpUtil(final IntegrationsProvider integrationsProvider, final WaitUtil waitUtil) {
        this(integrationsProvider, waitUtil, Clock.systemUTC());
    }

    TotpUtil(final IntegrationsProvider integrationsProvider, final WaitUtil waitUtil, final Clock clock) {
        this.integrationsProvider = integrationsProvider;
        this.waitUtil = waitUtil;
        this.clock = clock;
    }

    public Supplier<String> createSupplier(final String alias, final String secret, final String environment) {
        return StringUtils.isNotBlank(secret)
                ? createSupplier(secret, null, null, null)
                : createSupplier(integrationsProvider.findForAliasEnv(Totp.class, new AliasEnv(alias, environment)));
    }

    private Supplier<String> createSupplier(final Totp totp) {
        return createSupplier(totp.getSecret(), totp.getAlgorithm(), totp.getDigits(), totp.getPeriod());
    }

    private Supplier<String> createSupplier(final String secret, final TotpAlgorithm algorithm,
                                            final Integer digits, final Integer period) {
        TotpGenerator generator = new TotpGenerator(decodeSecret(secret),
                ObjectUtils.getIfNull(algorithm, TotpAlgorithm.SHA_1),
                ObjectUtils.getIfNull(digits, DEFAULT_DIGITS));
        long periodMillis = TimeUnit.SECONDS.toMillis(ObjectUtils.getIfNull(period, DEFAULT_PERIOD));
        return () -> generator.generate(resolveTimeStep(periodMillis));
    }

    public void addInfo(final String name, final String alias, final String secret, final CommandResult result) {
        String source = StringUtils.isNotBlank(secret) ? INLINE_SECRET : String.format(ALIAS_SOURCE, alias);
        log.info(NAME_LOG, name);
        log.info(SECRET_SOURCE_LOG, source);
        result.put(NAME, name);
        result.put(SECRET_SOURCE, source);
    }

    private long resolveTimeStep(final long periodMillis) {
        long now = clock.millis();
        long timeStep = now / periodMillis;
        long remaining = periodMillis - now % periodMillis;
        if (remaining < MIN_VALIDITY_MILLIS && periodMillis > MIN_VALIDITY_MILLIS) {
            waitUtil.sleep(remaining, TimeUnit.MILLISECONDS);
            return timeStep + 1;
        }
        return timeStep;
    }

    private byte[] decodeSecret(final String secret) {
        String normalized = StringUtils.defaultString(secret).replaceAll("[\\s-]", StringUtils.EMPTY)
                .toUpperCase(Locale.ROOT);
        if (!BASE32_PATTERN.matcher(normalized).matches()) {
            throw new DefaultFrameworkException(ExceptionMessage.TOTP_SECRET_INVALID);
        }
        return new Base32().decode(normalized);
    }
}
