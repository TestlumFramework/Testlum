package com.testlum.testing.framework.webmock;

import com.testlum.testing.framework.exception.DefaultFrameworkException;
import com.testlum.testing.model.global_config.WebRoute;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.testlum.testing.framework.webmock.WebRoutesForTest.webRoute;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebRoutePathTest {

    private static final WebRoute PAYMENTS = webRoute("PAYMENTS", null, "/api/payments");
    private static final WebRoute ORDER = webRoute("ORDER", null, "/api/orders/{id}/items");

    @Test
    void pathWithoutVariableIsUsedAsIs() {
        assertEquals(Set.of("/api/payments"), WebRoutePath.resolve(PAYMENTS, null));
        assertEquals(Set.of("/a%20b"), WebRoutePath.resolve(webRoute("A", null, "/a%20b"), null));
    }

    @Test
    void nonAsciiCharactersOfThePathAreEncoded() {
        assertEquals(Set.of("/%D0%B7/x"), WebRoutePath.resolve(webRoute("A", null, "/з/x"), null));
    }

    @Test
    void matchValueReplacesTheVariable() {
        assertEquals(Set.of("/api/orders/42/items"), WebRoutePath.resolve(ORDER, "42"));
    }

    @Test
    void matchValueIsEncodedInBothWaysPagesDoIt() {
        assertEquals(Set.of("/api/orders/a@b.com/items", "/api/orders/a%40b.com/items"),
                WebRoutePath.resolve(ORDER, "a@b.com"));
        assertEquals(Set.of("/api/orders/a%2Fb%20(1)*/items"), WebRoutePath.resolve(ORDER, "a/b (1)*"));
        assertEquals(Set.of("/api/orders/$1/items", "/api/orders/%241/items"), WebRoutePath.resolve(ORDER, "$1"));
    }

    @Test
    void pathWithVariableNeedsMatchValue() {
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> WebRoutePath.resolve(ORDER, null));
        assertTrue(e.getMessage().contains("ORDER") && e.getMessage().contains("needs matchValue"), e.getMessage());
        assertThrows(DefaultFrameworkException.class, () -> WebRoutePath.resolve(ORDER, " "));
    }

    @Test
    void pathWithoutVariableRejectsMatchValue() {
        DefaultFrameworkException e = assertThrows(DefaultFrameworkException.class,
                () -> WebRoutePath.resolve(PAYMENTS, "42"));
        assertTrue(e.getMessage().contains("PAYMENTS") && e.getMessage().contains("'42'"), e.getMessage());
    }
}
