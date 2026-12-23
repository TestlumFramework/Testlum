package com.testlum.testing.framework.webhook.mock;

import com.testlum.testing.framework.util.JacksonService;
import com.testlum.testing.model.scenario.Mock;
import org.junit.jupiter.api.Test;

import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.header;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.inlineResponse;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.mock;
import static com.testlum.testing.framework.webhook.mock.MockModelsForTest.response;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MockModelCopyTest {

    private final JacksonService jacksonService = new JacksonService();

    @Test
    void mockKeepsItsMethodMatchValueAndResponseThroughTheCopy() {
        Mock original = mock("BANK", "POST", "{{cardNumber}}",
                response(201, "bank_approved.json", header("X-Bank-Id", "7")));

        String json = jacksonService.writeValueToCopiedString(original);
        Mock copy = jacksonService.readCopiedValue(json, Mock.class);

        assertEquals("BANK", copy.getAlias());
        assertEquals("POST", copy.getMethod());
        assertEquals("{{cardNumber}}", copy.getMatchValue());
        assertEquals(201, copy.getResponse().getStatus());
        assertEquals("bank_approved.json", copy.getResponse().getFile());
        assertEquals("7", copy.getResponse().getHeader().get(0).getValue());
    }

    @Test
    void inlineBodyKeepsItsVariablesForInjection() {
        Mock original = mock("BANK", inlineResponse(200, "{\"card\": \"{{cardNumber}}\"}"));

        Mock copy = jacksonService.readCopiedValue(jacksonService.writeValueToCopiedString(original), Mock.class);

        assertEquals("{\"card\": \"{{cardNumber}}\"}", copy.getResponse().getBody());
    }
}
