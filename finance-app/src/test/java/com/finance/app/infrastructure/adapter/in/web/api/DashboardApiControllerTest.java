package com.finance.app.infrastructure.adapter.in.web.api;

import org.junit.jupiter.api.Test;

import java.security.Principal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DashboardApiControllerTest {

    private final DashboardApiController controller = new DashboardApiController();

    @Test
    void dashboard_returnsUsernameFromPrincipal() {
        Principal principal = mock(Principal.class);
        when(principal.getName()).thenReturn("alice");

        Map<String, String> result = controller.dashboard(principal);

        assertThat(result).containsEntry("username", "alice");
    }
}
