package com.testlum.testing.framework.validator;

import com.testlum.testing.framework.FileSearcher;
import com.testlum.testing.framework.TestResourceSettings;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link IntegrationsValidator} verifying alias uniqueness,
 * cross-environment consistency, and auth validation.
 */
class IntegrationsValidatorTest {

    private IntegrationsValidator validator;
    private FileSearcher fileSearcher;

    @BeforeEach
    void setUp() {
        fileSearcher = mock(FileSearcher.class);
        final TestResourceSettings settings = mock(TestResourceSettings.class);
        when(settings.getEnvConfigFolder()).thenReturn(new File("/test"));
        when(fileSearcher.searchFileFromEnvFolder(anyString(), anyString()))
                .thenReturn(Optional.of(new File("/test/integrations.xml")));
        validator = new IntegrationsValidator(fileSearcher, settings);
    }

    @Nested
    class ValidateEmptyMap {
        @Test
        void emptyMapDoesNotThrow() {
            assertDoesNotThrow(() -> validator.validate(Map.of()));
        }
    }

    @Nested
    class ValidateNoIntegrations {
        @Test
        void emptyIntegrationsDoNotThrow() {
            final Integrations env1 = new Integrations();
            final Integrations env2 = new Integrations();
            final Map<String, Integrations> map = new LinkedHashMap<>();
            map.put("dev", env1);
            map.put("staging", env2);
            assertDoesNotThrow(() -> validator.validate(map));
        }
    }

    @Nested
    class ValidateApiIntegrations {
        @Test
        void matchingApisAcrossEnvsDoNotThrow() {
            final Map<String, Integrations> map = new LinkedHashMap<>();
            map.put("dev", createIntegrationsWithApi("myApi"));
            map.put("staging", createIntegrationsWithApi("myApi"));
            assertDoesNotThrow(() -> validator.validate(map));
        }

        @Test
        void mismatchedApiAliasThrows() {
            final Map<String, Integrations> map = new LinkedHashMap<>();
            map.put("dev", createIntegrationsWithApi("api1"));
            map.put("staging", createIntegrationsWithApi("api2"));
            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(map));
        }

        @Test
        void apiInOneEnvOnlyThrows() {
            final Map<String, Integrations> map = new LinkedHashMap<>();
            map.put("dev", createIntegrationsWithApi("api1"));
            map.put("staging", new Integrations());
            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(map));
        }

        @Test
        void duplicateAliasInSameEnvThrows() {
            final Integrations integrations = new Integrations();
            final Apis apis = new Apis();
            apis.getApi().add(createApi("dup", true));
            apis.getApi().add(createApi("dup", true));
            integrations.setApis(apis);

            final Map<String, Integrations> map = new LinkedHashMap<>();
            map.put("dev", integrations);
            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(map));
        }
    }

    @Nested
    class ValidateDisabledAuthStrategies {
        @Test
        void disabledProvidersDoNotRequireValidConfiguration() {
            GoogleAuthStrategy google = google(null, "");
            google.setEnabled(false);
            MicrosoftAuthStrategy microsoft = microsoft(null, "", "invalid/tenant", "");
            microsoft.setEnabled(false);

            assertDoesNotThrow(() -> validator.validate(Map.of("dev", authConfig(google, microsoft))));
        }

        @Test
        void disabledStrategyDoesNotHaveToExistInOtherEnvironments() {
            GoogleAuthStrategy google = google(null, null);
            google.setEnabled(false);

            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "dev", authConfig(google), "staging", new Integrations())));
        }

        @Test
        void disabledAliasesStillHaveToBeUnique() {
            GoogleAuthStrategy first = google(null, null);
            first.setEnabled(false);
            GoogleAuthStrategy second = google(null, null);
            second.setEnabled(false);

            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(Map.of("dev", authConfig(first, second))));
        }

        @Test
        void disabledAliasCannotDuplicateAnEnabledAlias() {
            GoogleAuthStrategy disabled = google(null, null);
            disabled.setEnabled(false);

            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "dev", authConfig(disabled, google("client", "secret")))));
        }

        @Test
        void enabledStrategyMustBeEnabledInEveryEnvironment() {
            GoogleAuthStrategy disabled = google(null, null);
            disabled.setEnabled(false);

            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "dev", authConfig(google("client", "secret")), "staging", authConfig(disabled))));
        }
    }

    @Nested
    class ValidateAuthConsistency {
        @Test
        void matchingStrategiesWithDifferentEndpointsDoNotThrow() {
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "dev", authConfig(jwt("JWT", "http://dev/login")),
                    "staging", authConfig(jwt("JWT", "http://staging/login")))));
        }

        @Test
        void missingStrategyInAnotherEnvironmentThrows() {
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "dev", authConfig(jwt("JWT", "http://dev/login")), "staging", new Integrations())));
        }

        @Test
        void mismatchedStrategyTypeThrows() {
            BasicAuthStrategy basic = new BasicAuthStrategy();
            basic.setAlias("JWT");
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "dev", authConfig(jwt("JWT", "http://dev/login")), "staging", authConfig(basic))));
        }

        @Test
        void duplicateAliasesAcrossTypesThrowEvenInOneEnvironment() {
            BasicAuthStrategy basic = new BasicAuthStrategy();
            basic.setAlias("JWT");
            Integrations config = authConfig(jwt("JWT", "http://dev/login"), basic);
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of("dev", config)));
        }

        @Test
        void mismatchedAliasesThrow() {
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "dev", authConfig(jwt("FIRST", "http://dev/login")),
                    "staging", authConfig(jwt("SECOND", "http://staging/login")))));
        }

        @Test
        void differentCustomClassesAcrossEnvironmentsDoNotThrow() {
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "local", authConfig(custom("example.CustomAuthLocal")),
                    "regression", authConfig(custom("example.CustomAuthRegression")))));
        }

        @Test
        void matchingCustomClassesDoNotThrow() {
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "dev", authConfig(custom("example.CustomAuth")),
                    "staging", authConfig(custom("example.CustomAuth")))));
        }
    }

    @Nested
    class ValidateGoogleConfiguration {
        @Test
        void differentClientsAcrossEnvironmentsAreAllowed() {
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "local", authConfig(google("local-client", "local-secret")),
                    "regression", authConfig(google("regression-client", "regression-secret")))));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void missingClientIdIsRejected(final String clientId) {
            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(Map.of("local", authConfig(google(clientId, "secret")))));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void missingClientSecretIsRejected(final String clientSecret) {
            assertThrows(DefaultFrameworkException.class,
                    () -> validator.validate(Map.of("local", authConfig(google("client", clientSecret)))));
        }

        @Test
        void googleCannotShareAnAliasWithAnotherStrategy() {
            JwtAuthStrategy jwt = jwt("GOOGLE", "http://localhost/login");
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(google("client", "secret"), jwt))));
        }

        @Test
        void googleCannotBeReplacedByAnotherStrategyTypeAcrossEnvironments() {
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(google("client", "secret")),
                    "regression", authConfig(jwt("GOOGLE", "http://localhost/login")))));
        }
    }

    @Nested
    class ValidateMicrosoftConfiguration {
        @Test
        void defaultTenantAndDifferentEnvironmentConfigurationsAreAllowed() {
            MicrosoftAuthStrategy local = microsoft("local-client", "local-secret", "common", "User.Read");
            MicrosoftAuthStrategy regression = microsoft("ci-client", "ci-secret", "organizations", "Mail.Read");
            assertEquals("common", local.getTenant());
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "local", authConfig(local), "regression", authConfig(regression))));
        }

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   "})
        void missingRequiredValuesAreRejectedWithoutExposingSecrets(final String value) {
            for (String field : java.util.List.of("clientId", "clientSecret", "scope")) {
                MicrosoftAuthStrategy strategy = microsoft("client", "private-value", "common", "User.Read");
                if ("clientId".equals(field)) {
                    strategy.setClientId(value);
                } else if ("clientSecret".equals(field)) {
                    strategy.setClientSecret(value);
                } else {
                    strategy.setScope(value);
                }
                DefaultFrameworkException error = assertThrows(DefaultFrameworkException.class,
                        () -> validator.validate(Map.of("local", authConfig(strategy))));
                assertFalse(error.getMessage().contains("private-value"));
            }
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   ", "common/path", "../common", "common?x=1", "tenant name"})
        void invalidTenantIsRejected(final String tenant) {
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(microsoft("client", "secret", tenant, "User.Read")))));
        }

        @ParameterizedTest
        @ValueSource(strings = {"common", "organizations", "consumers", "example.onmicrosoft.com",
                "12345678-1234-1234-1234-123456789abc"})
        void supportedTenantFormatsAreAccepted(final String tenant) {
            assertDoesNotThrow(() -> validator.validate(Map.of(
                    "local", authConfig(microsoft("client", "secret", tenant, "User.Read")))));
        }

        @Test
        void duplicateAliasAndDifferentStrategyTypesAcrossEnvironmentsAreRejected() {
            MicrosoftAuthStrategy strategy = microsoft("client", "secret", "common", "User.Read");
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(strategy, jwt("MICROSOFT", "http://localhost/login")))));
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(strategy),
                    "regression", authConfig(jwt("MICROSOFT", "http://localhost/login")))));
            assertThrows(DefaultFrameworkException.class, () -> validator.validate(Map.of(
                    "local", authConfig(strategy), "regression", new Integrations())));
        }
    }

    private MicrosoftAuthStrategy microsoft(final String clientId, final String clientSecret,
                                           final String tenant, final String scope) {
        MicrosoftAuthStrategy strategy = new MicrosoftAuthStrategy();
        strategy.setAlias("MICROSOFT");
        strategy.setClientId(clientId);
        strategy.setClientSecret(clientSecret);
        strategy.setTenant(tenant);
        strategy.setScope(scope);
        strategy.setEnabled(true);
        return strategy;
    }

    private GoogleAuthStrategy google(final String clientId, final String clientSecret) {
        GoogleAuthStrategy strategy = new GoogleAuthStrategy();
        strategy.setAlias("GOOGLE");
        strategy.setClientId(clientId);
        strategy.setClientSecret(clientSecret);
        strategy.setEnabled(true);
        return strategy;
    }

    private Integrations authConfig(final AuthStrategy... strategies) {
        Integrations config = new Integrations();
        AuthStrategies registry = new AuthStrategies();
        registry.getJwtOrBasicOrCustom().addAll(java.util.List.of(strategies));
        config.setAuthStrategies(registry);
        return config;
    }

    private JwtAuthStrategy jwt(final String alias, final String endpoint) {
        JwtAuthStrategy strategy = new JwtAuthStrategy();
        strategy.setAlias(alias);
        strategy.setLoginEndpoint(endpoint);
        strategy.setEnabled(true);
        return strategy;
    }

    private CustomAuthStrategy custom(final String className) {
        CustomAuthStrategy strategy = new CustomAuthStrategy();
        strategy.setAlias("CUSTOM");
        strategy.setClassName(className);
        strategy.setEnabled(true);
        return strategy;
    }

    private Integrations createIntegrationsWithApi(final String alias) {
        final Integrations integrations = new Integrations();
        final Apis apis = new Apis();
        apis.getApi().add(createApi(alias, true));
        integrations.setApis(apis);
        return integrations;
    }

    private Api createApi(final String alias, final boolean enabled) {
        final Api api = new Api();
        api.setAlias(alias);
        api.setEnabled(enabled);
        return api;
    }
}
