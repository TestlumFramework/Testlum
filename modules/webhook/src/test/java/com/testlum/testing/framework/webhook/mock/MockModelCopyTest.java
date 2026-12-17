package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.util.JacksonService;
import com.testlum.testing.model.scenario.Mock;
import com.testlum.testing.model.scenario.MockBodyKey;
import com.testlum.testing.model.scenario.MockHeader;
import com.testlum.testing.model.scenario.MockQueryParam;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.testlum.testing.framework.webhook.mock.MockModels.bodyKey;
import static com.testlum.testing.framework.webhook.mock.MockModels.header;
import static com.testlum.testing.framework.webhook.mock.MockModels.inlineResponse;
import static com.testlum.testing.framework.webhook.mock.MockModels.mock;
import static com.testlum.testing.framework.webhook.mock.MockModels.queryParam;
import static com.testlum.testing.framework.webhook.mock.MockModels.request;
import static com.testlum.testing.framework.webhook.mock.MockModels.response;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class MockModelCopyTest {

    private final JacksonService jacksonService = new JacksonService();

    @Test
    void mockKeepsItsRequestConditionsAndResponseThroughTheCopy() {
        Mock original = mock("BANK",
                request("POST", "/v1/payments",
                        header("X-Api-Key", "secret"), queryParam("mode", "test"), bodyKey("card.number", "4111")),
                response(201, "bank_approved.json", header("X-Bank-Id", "7")));

        String json = jacksonService.writeValueToCopiedString(original);
        Mock copy = jacksonService.readCopiedValue(json, Mock.class);

        assertEquals("BANK", copy.getAlias());
        assertEquals("POST", copy.getRequest().getMethod());
        assertEquals("/v1/payments", copy.getRequest().getPath());
        List<Object> conditions = copy.getRequest().getHeaderOrQueryParamOrBodyKey();
        assertEquals("secret", assertInstanceOf(MockHeader.class, conditions.get(0)).getValue());
        assertEquals("test", assertInstanceOf(MockQueryParam.class, conditions.get(1)).getValue());
        assertEquals("4111", assertInstanceOf(MockBodyKey.class, conditions.get(2)).getValue());
        assertEquals(201, copy.getResponse().getStatus());
        assertEquals("bank_approved.json", copy.getResponse().getFile());
        assertEquals("7", copy.getResponse().getHeader().get(0).getValue());
    }

    @Test
    void inlineBodyKeepsItsVariablesForInjection() {
        Mock original = mock("BANK", null, inlineResponse(200, "{\"card\": \"{{cardNumber}}\"}"));

        Mock copy = jacksonService.readCopiedValue(jacksonService.writeValueToCopiedString(original), Mock.class);

        assertEquals("{\"card\": \"{{cardNumber}}\"}", copy.getResponse().getBody());
    }
}
