/*
 * Copyright © 2015 The Gravitee team (http://gravitee.io)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.gravitee.policy.jsonvalidation;

import static io.gravitee.policy.jsonvalidation.configuration.errorhandling.PublishValidationErrorStrategy.FAIL_WITH_INVALID_RECORD;
import static io.gravitee.policy.jsonvalidation.kafka.factory.TestKafkaApiMessageFactory.createFailedProduceResponseWithTwoPartitions;
import static io.gravitee.policy.jsonvalidation.kafka.factory.TestNativeErrorHandlingConfigurationFactory.createNativeErrorHandling;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.fge.jackson.JsonLoader;
import io.gravitee.el.TemplateEngine;
import io.gravitee.gateway.api.buffer.Buffer;
import io.gravitee.gateway.reactive.api.context.http.HttpPlainExecutionContext;
import io.gravitee.gateway.reactive.api.context.http.HttpPlainRequest;
import io.gravitee.gateway.reactive.api.context.kafka.KafkaExecutionContext;
import io.gravitee.gateway.reactive.api.context.kafka.KafkaMessageExecutionContext;
import io.gravitee.gateway.reactive.api.context.kafka.KafkaMessageRequest;
import io.gravitee.gateway.reactive.api.context.kafka.KafkaRequest;
import io.gravitee.gateway.reactive.api.message.kafka.KafkaMessage;
import io.gravitee.policy.jsonvalidation.configuration.JsonValidationPolicyConfiguration;
import io.gravitee.policy.jsonvalidation.configuration.schema.SchemaSource;
import io.gravitee.policy.jsonvalidation.configuration.schema.SchemaSourceType;
import io.gravitee.policy.jsonvalidation.kafka.stub.KafkaMessageStub;
import io.gravitee.policy.jsonvalidation.schema.TestSchema;
import io.gravitee.resource.api.ResourceManager;
import io.gravitee.resource.schema_registry.api.SchemaRegistryResource;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import java.io.IOException;
import java.util.function.Function;
import org.apache.kafka.common.InvalidRecordException;
import org.apache.kafka.common.protocol.Errors;
import org.apache.kafka.common.requests.AbstractResponse;
import org.apache.kafka.common.requests.ProduceRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * @author GraviteeSource Team
 */
@ExtendWith(MockitoExtension.class)
class JsonValidationPolicySchemaRegistryTest {

    private static final String RESOURCE_NAME = "schema-registry";
    private static final String SUBJECT = "person";
    private static final String SCHEMA_MAPPING = "{#message.topic}";

    private static final String NAME_REQUIRED_SCHEMA = """
        {
            "type": "object",
            "properties": { "name": { "type": "string" } },
            "required": ["name"]
        }""";

    private static final String AGE_REQUIRED_SCHEMA = """
        {
            "type": "object",
            "properties": { "age": { "type": "integer" } },
            "required": ["age"]
        }""";

    @Mock
    private JsonValidationPolicyConfiguration configuration;

    @Mock
    private ResourceManager resourceManager;

    @Mock
    private SchemaRegistryResource<?> schemaRegistryResource;

    @Mock
    private TemplateEngine templateEngine;

    @BeforeEach
    void setUp() {
        when(configuration.getSchemaSource()).thenReturn(
            SchemaSource.builder()
                .sourceType(SchemaSourceType.SCHEMA_REGISTRY_RESOURCE)
                .resourceName(RESOURCE_NAME)
                .schemaMapping(SCHEMA_MAPPING)
                .build()
        );
        when(resourceManager.getResource(RESOURCE_NAME, SchemaRegistryResource.class)).thenReturn(schemaRegistryResource);
        when(templateEngine.eval(SCHEMA_MAPPING, String.class)).thenReturn(Maybe.just(SUBJECT));
    }

    // A registry resource may hand back a new Schema object, with a new content string, on every lookup.
    private static TestSchema freshSchema(String content) {
        return new TestSchema(new String(content.toCharArray()), SUBJECT);
    }

    @Test
    void parsesRegistrySchemaOnceAcrossKafkaMessages() throws IOException {
        when(schemaRegistryResource.getSchema(SUBJECT)).thenAnswer(invocation -> Maybe.just(freshSchema(NAME_REQUIRED_SCHEMA)));
        KafkaFlow flow = new KafkaFlow();
        JsonValidationPolicy policy = new JsonValidationPolicy(configuration);

        try (MockedStatic<JsonLoader> jsonLoader = mockStatic(JsonLoader.class, CALLS_REAL_METHODS)) {
            Function<KafkaMessage, Maybe<KafkaMessage>> onMessage = flow.onMessage(policy);
            for (int i = 0; i < 3; i++) {
                KafkaMessageStub message = new KafkaMessageStub("{\"name\":\"foo\"}");
                onMessage.apply(message).test().assertValue(message);
            }

            jsonLoader.verify(() -> JsonLoader.fromString(NAME_REQUIRED_SCHEMA), times(1));
        }
    }

    @Test
    void validatesAgainstNewSchemaWhenRegistryReturnsDifferentContent() throws IOException {
        when(schemaRegistryResource.getSchema(SUBJECT)).thenReturn(
            Maybe.just(freshSchema(NAME_REQUIRED_SCHEMA)),
            Maybe.just(freshSchema(AGE_REQUIRED_SCHEMA))
        );
        KafkaFlow flow = new KafkaFlow();
        when(flow.produceRequest.getErrorResponse(anyInt(), any(InvalidRecordException.class))).thenReturn(
            createFailedProduceResponseWithTwoPartitions(Errors.INVALID_RECORD)
        );
        when(flow.ctx.interruptWith(any(AbstractResponse.class))).thenReturn(Completable.error(new IllegalStateException("rejected")));
        JsonValidationPolicy policy = new JsonValidationPolicy(configuration);
        Function<KafkaMessage, Maybe<KafkaMessage>> onMessage = flow.onMessage(policy);

        KafkaMessageStub first = new KafkaMessageStub("{\"name\":\"foo\"}");
        onMessage.apply(first).test().assertValue(first);

        onMessage.apply(new KafkaMessageStub("{\"name\":\"foo\"}")).test().assertError(IllegalStateException.class);
    }

    @Test
    void parsesRegistrySchemaOnceAcrossHttpRequests() throws IOException {
        when(schemaRegistryResource.getSchema(SUBJECT)).thenAnswer(invocation -> Maybe.just(freshSchema(NAME_REQUIRED_SCHEMA)));
        HttpPlainExecutionContext ctx = mock(HttpPlainExecutionContext.class);
        HttpPlainRequest request = mock(HttpPlainRequest.class);
        lenient()
            .when(ctx.withLogger(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(ctx.getComponent(ResourceManager.class)).thenReturn(resourceManager);
        when(ctx.getTemplateEngine()).thenReturn(templateEngine);
        when(ctx.request()).thenReturn(request);
        when(request.body()).thenAnswer(invocation -> Maybe.just(Buffer.buffer("{\"name\":\"foo\"}")));
        JsonValidationPolicy policy = new JsonValidationPolicy(configuration);

        try (MockedStatic<JsonLoader> jsonLoader = mockStatic(JsonLoader.class, CALLS_REAL_METHODS)) {
            policy.onRequest(ctx).test().assertComplete();
            policy.onRequest(ctx).test().assertComplete();

            jsonLoader.verify(() -> JsonLoader.fromString(NAME_REQUIRED_SCHEMA), times(1));
        }
    }

    private class KafkaFlow {

        private final KafkaMessageExecutionContext msgCtx = mock(KafkaMessageExecutionContext.class);
        private final KafkaExecutionContext ctx = mock(KafkaExecutionContext.class);
        private final KafkaMessageRequest messageRequest = mock(KafkaMessageRequest.class);
        private final KafkaRequest request = mock(KafkaRequest.class);
        private final ProduceRequest produceRequest = mock(ProduceRequest.class);

        KafkaFlow() {
            lenient()
                .when(msgCtx.withLogger(any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
            lenient().when(msgCtx.executionContext()).thenReturn(ctx);
            lenient().when(ctx.request()).thenReturn(request);
            lenient().when(request.delegate()).thenReturn(produceRequest);
            when(msgCtx.request()).thenReturn(messageRequest);
            when(messageRequest.onMessage(any())).thenReturn(Completable.complete());
            when(msgCtx.getComponent(ResourceManager.class)).thenReturn(resourceManager);
            when(msgCtx.getTemplateEngine(any())).thenReturn(templateEngine);
            when(configuration.getNativeErrorHandling()).thenReturn(createNativeErrorHandling(FAIL_WITH_INVALID_RECORD));
        }

        @SuppressWarnings("unchecked")
        Function<KafkaMessage, Maybe<KafkaMessage>> onMessage(JsonValidationPolicy policy) {
            policy.onMessageRequest(msgCtx).test().assertComplete();
            ArgumentCaptor<Function<KafkaMessage, Maybe<KafkaMessage>>> captor = ArgumentCaptor.forClass(Function.class);
            verify(messageRequest).onMessage(captor.capture());
            return captor.getValue();
        }
    }
}
