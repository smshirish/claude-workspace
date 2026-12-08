package com.finance.app;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T30-1: the unused authentication use case (#30) is no longer on the classpath. */
class RemovedAuthServiceTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "com.finance.app.application.service.AuthenticationApplicationService",
            "com.finance.app.domain.port.in.AuthenticateUserUseCase"
    })
    void removedType_isNotLoadable(String className) {
        assertThatThrownBy(() -> Class.forName(className))
                .isInstanceOf(ClassNotFoundException.class);
    }
}
