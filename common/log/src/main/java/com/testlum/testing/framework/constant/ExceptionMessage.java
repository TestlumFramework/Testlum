package com.testlum.testing.framework.constant;

import com.testlum.log.LogFormat;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class ExceptionMessage {

    public static final String INTEGRATION_CONFIG_FILENAME = "integration.xml";
    public static final String UI_CONFIG_FILENAME = "ui.xml";

    public static final String NOT_DECLARED_WITH_INTERPRETER_FOR_CLASS =
            "Each non abstract interpreter must declare annotation InterpreterForClass. "
                    + "Class %s do not have this annotation";
    public static final String FUNCTION_FOR_COMMAND_NOT_FOUND =
            "Function for class %s not found. Please register algorithm for interpreter";
    public static final String NOT_DECLARED_WITH_EXECUTOR_FOR_CLASS =
            "Each non abstract executor must declare annotation ExecutorForClass. Class %s do not have this annotation";
    public static final String EXECUTOR_FOR_UI_COMMAND_NOT_FOUND =
            "Executor for class %s not found";
    public static final String INTERPRETER_NOT_FOUND =
            "Interpreter for class %s not found";
    public static final String MISSING_CONSTRUCTOR =
            "Missing constructor for class: %s";

    public static final String ALIAS_BY_STORAGE_NAME_NOT_FOUND =
            "Alias for data storage [%s] not found. Available aliases are %s";

    public static final String NO_ENABLED_ENVIRONMENTS_FOUND =
            "No enabled environments found in configuration file";
    public static final String DUPLICATE_ENVIRONMENT_FOLDER =
            "Duplicate environment folder found in configuration file";
    public static final String NO_ENABLED_REPORT_GENERATORS_FOUND =
            LogFormat.withRed("At least one report generator must be enabled");
    public static final String STOP_IF_NON_PARSED_SCENARIO =
            LogFormat.withYellow("The execution has been stopped because of the enabled <StopIfInvalidScenario>");
    public static final String VALID_SCENARIOS_NOT_FOUND =
            LogFormat.withRed("Valid scenarios are not found");
    public static final String NO_SCENARIOS_FILTERED_BY_TAGS =
            LogFormat.withRed("There are no active scenarios by enabled tags");
    public static final String NO_ENABLED_TAGS_CONFIG =
            LogFormat.withRed("No enabled tags in runScenariosByTag configuration");
    public static final String TEST_RAIL_CASE_REFERENCE_MISSING =
            "<testRail> requires either 'testCaseId' or 'caseMatchKeyValue' attribute, but neither is set";
    public static final String TEST_RAIL_CASE_REFERENCE_AMBIGUOUS =
            "<testRail> accepts either 'testCaseId' or 'caseMatchKeyValue' attribute, but both are set";

    public static final String INTEGRATION_NOT_FOUND =
            "Cannot find integration configuration for <%s>";
    public static final String ALIAS_NOT_FOUND =
            "Cannot find enabled integration with alias <%s>";
    public static final String API_NOT_FOUND =
            "Cannot find api with alias <%s>";
    public static final String AUTH_NOT_FOUND =
            "Cannot find auth strategy with alias <%s>";
    public static final String AUTH_ALIASES_DOESNT_MATCH =
            "<Http> command alias doesn't match with <auth> alias";

    public static final String SCENARIO_CANNOT_BE_INCLUDED_TO_ITSELF =
            "Scenario cannot be included to itself";
    public static final String UNSUPPORTED_MIGRATION_FORMAT =
            "Unsupported data file format was found in <migration> tag. For %s allowed extensions are: %s, %s";
    public static final String DB_NOT_SUPPORTED = "Database by name %s not supported";

    public static final String SAME_APPIUM_URL = "Can`t use the same Appium server URL for scenario with "
            + "<mobilebrowser> & <native> tags";
    public static final String SAME_MOBILE_DEVICES = "Can`t use the same mobile devices for scenario with "
            + "<mobilebrowser> & <native> tags";
    public static final String NOT_ENABLED_BROWSERS = "Web configuration should be declared "
            + "and enabled. At least 1 browser must be enabled";
    public static final String NOT_ENABLED_MOBILEBROWSER_DEVICE = "Mobilebrowser configuration should be declared "
            + "and enabled. At least 1 mobilebrowser device must be enabled";
    public static final String NOT_ENABLED_NATIVE_DEVICE = "Native configuration should be declared "
            + "and enabled. At least 1 native device must be enabled";
    public static final String NO_LOCATOR_FOUND_FOR_INNER_SCROLL = "No locator found for the inner scroll";

    public static final String DRIVER_INITIALIZER_NOT_FOUND = "Driver initializer not found";
    public static final String UNKNOWN_MOBILE_PLATFORM_NAME = "Unknown mobile platform name: %s";
    public static final String UNKNOWN_CONNECTION_TYPE = "Unknown connection type: %s";
    public static final String BROWSER_STACK_CONFIGURATION_NOT_FOUND = "Cannot find <BrowserStackLogin> configuration";

    public static final String WEB_DRIVER_NOT_INIT = "The webDriver for <web> has not been initialized, "
            + "check your configuration in config file";
    public static final String MOBILEBROWSER_DRIVER_NOT_INIT = "The webDriver for <mobilebrowser> has not been "
            + "initialized, check your configuration in config file";
    public static final String NATIVE_DRIVER_NOT_INIT = "The webDriver for <native> has not been initialized, "
            + "check your configuration in config file";

    public static final String UI_CONFIG_NOT_PRESENT_IN_ALL_ENVS = LogFormat.withRed("Number of enabled <%s> blocks does not"
            + " match the number of enabled environments");
    public static final String BASE_URLS_ARE_SAME = LogFormat.withRed("<baseUrl> must be different for each <%s> block in all "
            + "enabled environments (" + UI_CONFIG_FILENAME + " files)");
    public static final String ENVIRONMENT_MISSING_DEVICES_OR_BROWSERS = LogFormat.withRed("One or more of your environments "
            + "does not have enabled <%ss> in <%s> block");
    public static final String UI_ALIASES_NOT_DIFFER = LogFormat.withRed("More than one enabled <%s> was found in "
            + "<%s> settings with alias <%s> in the config by path: %s");
    public static final String UI_ALIASES_NOT_MATCH = LogFormat.withRed("Enabled %s <%s> in <%s> block with alias <%s> not"
            + " found or not enabled in all enabled environments (" + UI_CONFIG_FILENAME + " files)");
    public static final String CONNECTION_TYPE_NOT_MATCH = LogFormat.withRed("Connection type in <%s> block must be the same "
            + "in all enabled environments (" + UI_CONFIG_FILENAME + " files)");
    public static final String SAME_APPIUM_SERVER_URLS = LogFormat.withRed("<AppiumServer> connection url must be different "
            + "for each <%s> settings in all enabled environments (" + UI_CONFIG_FILENAME + " files)");
    public static final String BROWSERSTACK_LOGIN_NOT_CONFIGURED = LogFormat.withRed("To use the <BrowserStack> connection "
            + "type requires <browserStackLogin> settings to be configured in all enabled environments "
            + "(" + UI_CONFIG_FILENAME + " files)");
    public static final String DEVICE_PLATFORMS_NOT_MATCH = LogFormat.withRed("<device> in <%s> block with alias <%s> must "
            + "have the same <platformName> param in all enabled environments (" + UI_CONFIG_FILENAME + " files)"
    );
    public static final String CAPABILITIES_TYPE_NOT_MATCH_WITH_CONNECTION_TYPE = LogFormat.withRed("<device> with alias <%s> "
            + "in <%s> block has capabilities type that does not match with block <connection> type in the config by "
            + "path: %s");
    public static final String CAPABILITIES_TYPE_NOT_MATCH_IN_ALL_ENVS = LogFormat.withRed("<device> with alias <%s> in <%s> "
            + "block has capabilities type that does not match with this device capabilities type in other enabled "
            + "environments (" + UI_CONFIG_FILENAME + " files)");
    public static final String INTEGRATIONS_MISMATCH_ENVS = LogFormat.withRed("<%s> integration must be configured and "
            + "enabled in all enabled environments or not configured/disabled at all");
    public static final String SAME_INTEGRATION_ALIAS = LogFormat.withRed("More than one enabled <%s> integration was found "
            + "with alias <%s> in the config by path: %s");
    public static final String INTEGRATION_ALIAS_NOT_MATCH = LogFormat.withRed("<%s> integration with alias <%s> not found "
            + "in all enabled environments (" + INTEGRATION_CONFIG_FILENAME + " files)");
    public static final String AUTH_NOT_PRESENT_IN_ALL_ENVS = LogFormat.withRed("<Api> integration with alias <%s> have "
            + "configuration for <auth> command, but not in all enabled environments (" + INTEGRATION_CONFIG_FILENAME
            + " files)");
    public static final String AUTH_LOGOUT_NOT_MATCH = LogFormat.withRed("<Api> integration with alias <%s> must have the "
            + "same setup for <autoLogout> argument in <auth> command in all enabled environments ("
            + INTEGRATION_CONFIG_FILENAME + " files)");
    public static final String AUTH_STRATEGY_NOT_MATCH = LogFormat.withRed("<Api> integration with alias <%s> must have the "
            + "same setup for <authStrategy> argument in <auth> command in all enabled environments ("
            + INTEGRATION_CONFIG_FILENAME + " files)");
    public static final String AUTH_CUSTOM_CLASS_NAME_NOT_MATCH = LogFormat.withRed("<Api> integration with alias <%s> must "
            + "have the same setup for <authCustomClassName> argument in <auth> command in all enabled environments"
            + " (" + INTEGRATION_CONFIG_FILENAME + " files)");
    public static final String FAILED_CONDITION_EXPRESSION =
            """
            Condition '%s' failed to evaluate.
            Expression: %s
            Reason: %s

            The SpEL expression must evaluate to a Boolean value (true or false).

            Valid examples:
            • true
            • false
            • 1 == 1
            • {{flag}}
            • '{{status}}' == 'active'
            • {{amount}} > 100
            """;
    public static final String VARIATIONS_NOT_FOUND = "Variations for %s not found";
    public static final String VARIATION_FILE_IS_EMPTY = "Variation %s file in the %s is empty";
    public static final String VARIATIONS_NOT_USED = "Variations are present in the %s but not used";
    public static final String VARIATION_ROW_COLUMNS_MISMATCH = "Variations file %s declares %d columns (%s), "
                                                                + "but line %d has %d. Every row must contain the same number of comma separated values as the header";
    public static final String ENV_VARIABLE_NOT_FOUND = "No such environmental variable as <%s>";

    public static final String UNABLE_PARSE_FILE_WITH_LOCATORS = "Unable to parse file %s with locators. Error: %s";
    public static final String LOCATOR_ID_HAS_DUPLICATE_LOCATOR =
            "Locator id from page <%s> has duplicate locator with id <%s>";
    public static final String INCORRECT_NAMING_FOR_LOCATOR_ID =
            "Incorrect naming for %s. Expect format: <pageName.locatorId>";
    public static final String UNABLE_TO_FIND_LOCATOR_BY_PATH = "Unable to find locator [%s] by path";

    public static final String SLOW_COMMAND_PROCESSING = "Slow command processing detected. "
            + "Took %d ms, threshold %d ms";

    public static final String REDIS_COMMAND_NOT_FOUND = "Redis command was not provided";
    public static final String TIME_UNIT_UNKNOWN_TYPE = "Time unit unknown type: %s";

    public static final String UNEXPECTED_WEBSOCKET_MESSAGE_TYPE = "Unexpected websocket message type: %s";

    public static final String VAR_TYPE_NOT_SUPPORTED = "Type of <%s> command is not supported";
    public static final String VAR_QUERY_RESULT_ERROR =
            "Query result is empty. Perhaps your database is empty or there is no such value in the database";
    public static final String GENERATION_METHOD_NOT_SUPPORTED = "Random string generation method is not supported";
    public static final String ASSERT_TYPE_NOT_SUPPORTED = "Assert command %s not supported";
    public static final String HOT_KEY_NOT_SUPPORTED = "Hotkey command %s not supported";
    public static final String NAVIGATE_NOT_SUPPORTED = "Navigate command %s not supported";
    public static final String DROP_DOWN_NOT_SUPPORTED = "Drop down by method by %s not supported";
    public static final String CUSTOM_DROP_DOWN_NOT_SUPPORTED =
            "Provided drop down by method %s not supported.\n"
                    + "For custom drop down You can select only one value by text per scenario step";
    public static final String JS_FILE_UNREADABLE = "The .js file by path ./javascript/%s unreadable";
    public static final String IMAGES_SIZE_MISMATCH = "The images don't match. Image comparison state is -> "
            + "SIZE_MISMATCH%n" + "Expected image size: %sx%s%n" + "Actual image size: %sx%s";
    public static final String IMAGES_MISMATCH = "The images don't match. Image comparison state is -> MISMATCH. "
            + "Difference percent: %s";
    public static final String IOS_NOT_SUPPORT_PART_COMMAND = "iOS mobilebrowser does not support <part> command";
    public static final String WEB_ELEMENT_ATTRIBUTE_NOT_EXIST = "Web element does not have attribute <%s>";

    public static final String DRAG_AND_DROP_FILE_NOT_FOUND = "Drag and drop file with name <%s> not found";
    public static final String SCROLL_TO_ELEMENT_NOT_SUPPORTED = "Scroll to the element by %s percents not supported";
    public static final String SCROLL_TYPE_NOT_FOUND = "Scroll type <%s> not supported";
    public static final String INVALID_LOCATOR =
            "Locator type is not supported for INNER scroll. Your locator -> <%s>.";
    public static final String SWIPE_TYPE_NOT_FOUND = "Swipe direction <%s> is not supported";
    public static final String TAB_NOT_FOUND = "No tab found to work with";
    public static final String TAB_OUT_OF_BOUNDS = "Cannot close the tab №<%s> because there are only %s tabs";
    public static final String CANNOT_SWITCH_TO_WEBVIEW = "Cannot switch to the web view. Web context was not found";
    public static final String ALERT_NOT_VISIBLE = "Alert hasn't been visible";
    public static final String DATE_FORMATTING_FAILED = "Failed to format date result using pattern '%s'. Error: %s";
    public static final String INVALID_DATE_FORMAT_PATTERN = "Invalid date format pattern: '%s'. "
            + "Please check Java DateTimeFormatter documentation. Error: %s";
    public static final String INVALID_TIMEZONE = "Invalid timezone: '%s'. "
            + "Valid examples: 'UTC', 'UTC+1', 'UTC-1' .";
    public static final String VALUE_DOES_NOT_MATCH_FORMAT = "Value '%s' does not match the format '%s'. "
            + "Please ensure the value strictly follows the pattern.";
    public static final String POOR_DATETIME_INFORMATION = "Parsed value '%s' with format '%s' "
            + "lacks enough information (Date or Time) to build a result.";
    public static final String XSD_FILE_NOT_READABLE = "Cannot read %s. %s";
    public static final String UNEXPECTED_XML_NAMESPACE =
            """
            File '%s' declares XML namespace '%s', but '%s' is expected.
            If you are upgrading from an earlier Testlum release, update the xmlns in this file.
            """;
    public static final String REPEAT_TYPE_IS_NOT_PROVIDED = """
            <repeat> must specify either 'times' or 'variations'.
            Use 'times' to run the commands a fixed number of times, or 'variations' to run them once per variation""";
    public static final String AUTH_STRATEGIES_NOT_CONFIGURED = "Section <authStrategies> is not configured";
    public static final String AUTH_DUPLICATE_ALIAS = "More than one auth strategy was found with alias <%s>";

    public static final String AUTH_LOGIN_RESPONSE_EMPTY = "Login response is empty for auth strategy <%s>";
    public static final String AUTH_LOGIN_TOKEN_INVALID =
            "Login response must contain a non-empty string token for auth strategy <%s>";
    public static final String AUTH_CUSTOM_LOGIN_TOKEN_INVALID =
            "Login response must contain a non-empty token for auth strategy <%s>";
    public static final String AUTH_STRATEGY_UNSUPPORTED = "Unsupported auth strategy <%s>";
    public static final String MICROSOFT_TOKEN_CREDENTIALS_INVALID =
            "Microsoft token request requires non-empty clientId, clientSecret, tenant, scope and refreshToken";
    public static final String MICROSOFT_AUTH_TENANT_INVALID = "Microsoft auth strategy <%s> has an invalid tenant";
    public static final String GOOGLE_TOKEN_CREDENTIALS_INVALID =
            "Google token request requires non-empty clientId, clientSecret and refreshToken";
    public static final String OAUTH_CREDENTIALS_FILENAME_EMPTY = "OAuth credentials file name must not be empty";
    public static final String OAUTH_CREDENTIALS_NOT_OBJECT =
            "OAuth credentials file <%s> must contain a JSON object";
    public static final String OAUTH_REFRESH_TOKEN_INVALID =
            "OAuth credentials file <%s> must contain a non-empty string refreshToken";
    public static final String OAUTH_CREDENTIALS_READ_FAILED = "Cannot read OAuth credentials file <%s>";
    public static final String OAUTH_CREDENTIALS_JSON_INVALID = "OAuth credentials file <%s> must contain valid JSON";
    public static final String AUTH_TOKEN_VARIABLE_INVALID = "Auth token variable must have an unused nonblank name";
    public static final String AUTH_ACCESS_TOKEN_NOT_EXPOSED = "Auth strategy does not expose an access token";
    public static final String AUTH_STRATEGY_DISABLED = "Auth strategy <%s> is disabled";
    public static final String AUTH_STRATEGY_TYPE_MISMATCH = "Auth strategy <%s> has type <%s>, expected <%s>";
    public static final String AUTH_STRATEGY_COUNT_INVALID =
            "Expected one auth strategy <%s> in environment <%s>, found %d";
    public static final String AUTH_INTEGRATIONS_ENV_NOT_FOUND = "Cannot find integrations for environment <%s>";
    public static final String AUTH_STRATEGIES_ENV_NOT_FOUND = "Cannot find <authStrategies> for environment <%s>";
    public static final String GOOGLE_AUTH_CLIENT_ID_EMPTY =
            "Google auth strategy <%s> requires a non-empty clientId";
    public static final String GOOGLE_AUTH_CLIENT_SECRET_EMPTY =
            "Google auth strategy <%s> requires a non-empty clientSecret";
    public static final String MICROSOFT_AUTH_FIELD_EMPTY = "Microsoft auth strategy <%s> requires a non-empty %s";
    public static final String AUTH_ACCESS_TOKEN_EMPTY = "Auth strategy did not provide an access token";
    public static final String OAUTH_TOKEN_TRANSPORT_ERROR =
            "%s token request failed for auth strategy <%s>: transport error";
    public static final String OAUTH_TOKEN_TYPE_INVALID = "%s token response for auth strategy <%s> must use Bearer";
    public static final String OAUTH_TOKEN_RESPONSE_EMPTY = "%s token response is empty for auth strategy <%s>";
    public static final String OAUTH_TOKEN_RESPONSE_NOT_OBJECT =
            "%s token response must be a JSON object for strategy <%s>";
    public static final String OAUTH_TOKEN_RESPONSE_JSON_INVALID =
            "%s token response contains invalid JSON for strategy <%s>";
    public static final String OAUTH_TOKEN_RESPONSE_FIELD_INVALID =
            "%s token response for strategy <%s> requires a non-empty string %s";
    public static final String OAUTH_TOKEN_EXPIRES_IN_INVALID =
            "%s token response for strategy <%s> requires a positive integer expires_in";
    public static final String OAUTH_TOKEN_REQUEST_FAILED =
            "%s token request failed for auth strategy <%s>: HTTP %d %s";
    public static final String TOTP_SECRET_INVALID = "TOTP secret must be a non-empty Base32 string";
    public static final String TOTP_GENERATION_FAILED = "Unable to generate TOTP code";
    public static final String AUTH_JWT_LOGIN_FAILED = "JWT login failed for auth strategy <%s>";
    public static final String AUTH_LOGIN_TOKEN_NOT_FOUND =
            "Login response does not contain token at path <%s> for auth strategy <%s>";
    public static final String AUTH_CUSTOM_CONSTRUCTOR_FAILED = "Custom auth constructor failed: %s";
    public static final String AUTH_CUSTOM_INSTANTIATION_FAILED = "Cannot instantiate custom auth class: %s";
}
