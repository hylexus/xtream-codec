/*
 * Copyright 2024-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.hylexus.xtream.codec.base.web.handler.servlet;

import io.github.hylexus.xtream.codec.base.web.domain.values.XtreamApiProblemDetails;
import io.github.hylexus.xtream.codec.base.web.exception.XtreamHttpTransparentException;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;

/**
 * @author Codex (AI)
 */
class BaseXtreamInternalRfc7807StyleWebExceptionHandlerServletTest {

    private final BaseXtreamInternalRfc7807StyleWebExceptionHandlerServlet handler =
            new BaseXtreamInternalRfc7807StyleWebExceptionHandlerServlet();
    private final HttpServletRequest request = mock(HttpServletRequest.class);

    @Test
    void transparentExceptionRendersGivenStatusAndBody() throws Throwable {
        final Object body = java.util.Map.of("msg", "透传错误");
        final var ex = new XtreamHttpTransparentException(422, body);

        final ResponseEntity<?> response = this.handler.handleThrowable(this.request, ex);

        assertNotNull(response);
        assertEquals(422, response.getStatusCode().value());
        assertEquals(body, response.getBody());
    }

    @Test
    void responseStatusExceptionRendersProblemDetails() throws Throwable {
        final var ex = new ResponseStatusException(HttpStatus.FORBIDDEN, "权限不足");

        final ResponseEntity<?> response = this.handler.handleThrowable(this.request, ex);

        assertNotNull(response);
        assertEquals(403, response.getStatusCode().value());
        assertInstanceOf(XtreamApiProblemDetails.class, response.getBody());
    }

    @Test
    void plainThrowableRendersServerError() throws Throwable {
        final var ex = new RuntimeException("内部错误");

        final ResponseEntity<?> response = this.handler.handleThrowable(this.request, ex);

        assertNotNull(response);
        assertEquals(500, response.getStatusCode().value());
        assertInstanceOf(XtreamApiProblemDetails.class, response.getBody());
    }

    @Test
    void plainThrowableWithNullMessageStillRenders() throws Throwable {
        final var ex = new RuntimeException((String) null);

        final ResponseEntity<?> response = this.handler.handleThrowable(this.request, ex);

        assertNotNull(response);
        assertEquals(500, response.getStatusCode().value());
    }
}
