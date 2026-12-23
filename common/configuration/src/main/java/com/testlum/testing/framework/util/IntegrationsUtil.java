package com.testlum.testing.framework.util;

import com.testlum.testing.framework.EnvToIntegrationMap;
import com.testlum.testing.framework.constant.ExceptionMessage;
import com.testlum.testing.framework.env.AliasEnv;
import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.framework.exception.IntegrationDisabledException;
import com.testlum.testing.model.global_config.Ai;
import com.testlum.testing.model.global_config.Api;
import com.testlum.testing.model.global_config.AuthStrategy;
import com.testlum.testing.model.global_config.Clickhouse;
import com.testlum.testing.model.global_config.Dynamo;
import com.testlum.testing.model.global_config.Elasticsearch;
import com.testlum.testing.model.global_config.GraphqlApi;
import com.testlum.testing.model.global_config.Integration;
import com.testlum.testing.model.global_config.Integrations;
import com.testlum.testing.model.global_config.Kafka;
import com.testlum.testing.model.global_config.Lambda;
import com.testlum.testing.model.global_config.Mongo;
import com.testlum.testing.model.global_config.Mysql;
import com.testlum.testing.model.global_config.Oracle;
import com.testlum.testing.model.global_config.Postgres;
import com.testlum.testing.model.global_config.Rabbitmq;
import com.testlum.testing.model.global_config.Redis;
import com.testlum.testing.model.global_config.S3;
import com.testlum.testing.model.global_config.Sendgrid;
import com.testlum.testing.model.global_config.Ses;
import com.testlum.testing.model.global_config.Smtp;
import com.testlum.testing.model.global_config.SqlDatabase;
import com.testlum.testing.model.global_config.Sqs;
import com.testlum.testing.model.global_config.Totp;
import com.testlum.testing.model.global_config.Twilio;
import com.testlum.testing.model.global_config.WebsocketApi;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

@Component
@Slf4j
public class IntegrationsUtil {

    private static final String DEFAULT_ALIAS = "DEFAULT";

    private final EnvToIntegrationMap envToIntegrations;
    private final Map<IntegrationsPredicate, IntegrationListMethod> configToIntegrationListMap;

    public IntegrationsUtil(final EnvToIntegrationMap envToIntegrations) {
        this.envToIntegrations = envToIntegrations;
        this.configToIntegrationListMap = createConfigToIntegratonMap();
    }

    private Map<IntegrationsPredicate, IntegrationListMethod> createConfigToIntegratonMap() {
        Map<IntegrationsPredicate, IntegrationListMethod> map = new LinkedHashMap<>();
        registerAiIntegrations(map);
        registerApiIntegrations(map);
        registerDatabaseIntegrations(map);
        registerMessagingIntegrations(map);
        registerCloudIntegrations(map);
        registerNotificationIntegrations(map);
        return Collections.unmodifiableMap(map);
    }

    private void registerAiIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(Ai.class), i -> i.getAiIntegration().getAi());
    }

    private void registerApiIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(Api.class), i -> i.getApis().getApi());
        map.put(c -> c.equals(WebsocketApi.class), i -> i.getWebsockets().getApi());
        map.put(c -> c.equals(GraphqlApi.class), i -> i.getGraphqlIntegration().getApi());
    }

    private void registerDatabaseIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(Postgres.class), i -> i.getPostgresIntegration().getPostgres());
        map.put(c -> c.equals(Mysql.class), i -> i.getMysqlIntegration().getMysql());
        map.put(c -> c.equals(Oracle.class), i -> i.getOracleIntegration().getOracle());
        map.put(c -> c.equals(Clickhouse.class), i -> i.getClickhouseIntegration().getClickhouse());
        map.put(c -> c.equals(SqlDatabase.class), i -> i.getSqlDatabaseIntegration().getSqlDatabase());
        map.put(c -> c.equals(Redis.class), i -> i.getRedisIntegration().getRedis());
        map.put(c -> c.equals(Mongo.class), i -> i.getMongoIntegration().getMongo());
        map.put(c -> c.equals(Dynamo.class), i -> i.getDynamoIntegration().getDynamo());
        map.put(c -> c.equals(Elasticsearch.class), i -> i.getElasticsearchIntegration().getElasticsearch());
    }

    private void registerMessagingIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(Kafka.class), i -> i.getKafkaIntegration().getKafka());
        map.put(c -> c.equals(Rabbitmq.class), i -> i.getRabbitmqIntegration().getRabbitmq());
        map.put(c -> c.equals(Sqs.class), i -> i.getSqsIntegration().getSqs());
    }

    private void registerCloudIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(S3.class), i -> i.getS3Integration().getS3());
        map.put(c -> c.equals(Lambda.class), i -> i.getLambdaIntegration().getLambda());
    }

    private void registerNotificationIntegrations(final Map<IntegrationsPredicate, IntegrationListMethod> map) {
        map.put(c -> c.equals(Ses.class), i -> i.getSesIntegration().getSes());
        map.put(c -> c.equals(Smtp.class), i -> i.getSmtpIntegration().getSmtp());
        map.put(c -> c.equals(Sendgrid.class), i -> i.getSendgridIntegration().getSendgrid());
        map.put(c -> c.equals(Twilio.class), i -> i.getTwilioIntegration().getTwilio());
        map.put(c -> c.equals(Totp.class), i -> i.getTotpIntegration().getTotp());
    }

    public <T extends Integration> T findForAliasEnv(final Class<T> clazz, final AliasEnv aliasEnv) {
        List<T> intList = findListByEnv(clazz, aliasEnv.getEnvironment());
        return findForAlias(intList, aliasEnv.getAlias());
    }

    @SuppressWarnings("unchecked")
    public <T extends Integration> List<T> findListByEnv(final Class<T> clazz, final String env) {
        Integrations integration = envToIntegrations.get(env);
        if (integration == null) {
            return Collections.emptyList();
        }
        IntegrationListMethod integrationListMethod = configToIntegrationListMap.entrySet().stream()
                .filter(e -> e.getKey().test(clazz))
                .findFirst()
                .map(Map.Entry::getValue)
                .orElseThrow(() -> new DefaultFrameworkException(
                        String.format(ExceptionMessage.INTEGRATION_NOT_FOUND, clazz.getSimpleName())));
        return (List<T>) integrationListMethod.apply(integration);
    }

    public <T extends Integration> T findApiForAlias(final List<T> apiIntegrations, final String alias) {
        return getIntegrationByAliasOrThrow(apiIntegrations, alias, ExceptionMessage.API_NOT_FOUND);
    }

    public <T extends Integration> T findForAlias(final List<T> integrationList, final String alias) {
        return getIntegrationByAliasOrThrow(integrationList, alias, ExceptionMessage.ALIAS_NOT_FOUND);
    }

    private <T extends Integration> T getIntegrationByAliasOrThrow(final List<T> integrations,
                                                                   final String alias,
                                                                   final String message) {
        String computedAlias = alias == null ? DEFAULT_ALIAS : alias;
        return integrations.stream()
                .filter(Integration::isEnabled)
                .filter(integration -> integration.getAlias().equals(computedAlias))
                .findFirst()
                .orElseThrow(() -> new IntegrationDisabledException(message, computedAlias));
    }

    public <T extends Integration> boolean isEnabled(final List<T> integrations) {
        return integrations.stream().anyMatch(Integration::isEnabled);
    }

    public <T extends AuthStrategy> T findAuthStrategy(final Class<T> clazz, final AliasEnv aliasEnv) {
        AuthStrategy strategy = findAuthStrategyByAlias(aliasEnv);
        if (!strategy.isEnabled()) {
            throw new IntegrationDisabledException(ExceptionMessage.AUTH_STRATEGY_DISABLED, strategy.getAlias());
        }
        if (!clazz.isInstance(strategy)) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.AUTH_STRATEGY_TYPE_MISMATCH,
                    strategy.getAlias(),
                    strategy.getClass().getSimpleName(),
                    clazz.getSimpleName());
        }
        return clazz.cast(strategy);
    }

    private AuthStrategy findAuthStrategyByAlias(final AliasEnv aliasEnv) {
        String alias = aliasEnv.getAlias() == null ? DEFAULT_ALIAS : aliasEnv.getAlias();
        List<AuthStrategy> matches = findAuthStrategies(aliasEnv.getEnvironment())
                .stream()
                .filter(strategy -> alias.equals(strategy.getAlias()))
                .toList();
        if (matches.size() != 1) {
            throw new DefaultFrameworkException(
                    ExceptionMessage.AUTH_STRATEGY_COUNT_INVALID,
                    alias, aliasEnv.getEnvironment(), matches.size());
        }
        return matches.get(0);
    }

    private List<AuthStrategy> findAuthStrategies(final String environment) {
        Integrations integrations = envToIntegrations.get(environment);
        if (integrations == null) {
            throw new DefaultFrameworkException(ExceptionMessage.AUTH_INTEGRATIONS_ENV_NOT_FOUND, environment);
        }
        if (integrations.getAuthStrategies() == null) {
            throw new DefaultFrameworkException(ExceptionMessage.AUTH_STRATEGIES_ENV_NOT_FOUND, environment);
        }
        return integrations.getAuthStrategies().getJwtOrBasicOrCustom();
    }

    private interface IntegrationsPredicate extends Predicate<Class<? extends Integration>> {
    }

    private interface IntegrationListMethod extends Function<Integrations, List<? extends Integration>> {
    }
}
