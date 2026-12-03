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
package io.gravitee.policy.jsonvalidation.schema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.fge.jackson.JsonLoader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ParsedSchemaCacheTest {

    private static final String SCHEMA = "{\"type\":\"object\"}";
    private static final String OTHER_SCHEMA = "{\"type\":\"string\"}";

    private final List<String> parsedContents = new ArrayList<>();

    private JsonNode countingParse(String content) throws IOException {
        parsedContents.add(content);
        return JsonLoader.fromString(content);
    }

    @Test
    void parsesEqualContentOnce() throws IOException {
        ParsedSchemaCache cache = new ParsedSchemaCache(this::countingParse);

        JsonNode first = cache.parse(SCHEMA);
        JsonNode second = cache.parse(new String(SCHEMA.toCharArray()));

        assertThat(second).isSameAs(first);
        assertThat(parsedContents).containsExactly(SCHEMA);
    }

    @Test
    void parsesEachDistinctContent() throws IOException {
        ParsedSchemaCache cache = new ParsedSchemaCache(this::countingParse);

        JsonNode first = cache.parse(SCHEMA);
        JsonNode other = cache.parse(OTHER_SCHEMA);

        assertThat(other).isNotEqualTo(first).isEqualTo(JsonLoader.fromString(OTHER_SCHEMA));
        assertThat(parsedContents).containsExactly(SCHEMA, OTHER_SCHEMA);
    }

    @Test
    void doesNotKeepFailedParse() throws IOException {
        List<String> attempts = new ArrayList<>();
        ParsedSchemaCache cache = new ParsedSchemaCache(content -> {
            attempts.add(content);
            if (attempts.size() == 1) {
                throw new IOException("unreadable schema");
            }
            return JsonLoader.fromString(content);
        });

        assertThatThrownBy(() -> cache.parse(SCHEMA)).isInstanceOf(IOException.class);
        assertThat(cache.parse(SCHEMA)).isEqualTo(JsonLoader.fromString(SCHEMA));
        assertThat(attempts).hasSize(2);
    }

    @Test
    void doesNotKeepNullParse() throws IOException {
        ParsedSchemaCache cache = new ParsedSchemaCache(content -> {
            parsedContents.add(content);
            return null;
        });

        assertThat(cache.parse(SCHEMA)).isNull();
        assertThat(cache.parse(SCHEMA)).isNull();
        assertThat(parsedContents).hasSize(2);
    }

    @Test
    void returnsTreeStoredByConcurrentParseOfSameContent() throws IOException {
        JsonNode[] storedMeanwhile = new JsonNode[1];
        ParsedSchemaCache[] holder = new ParsedSchemaCache[1];
        holder[0] = new ParsedSchemaCache(content -> {
            parsedContents.add(content);
            if (parsedContents.size() == 1) {
                storedMeanwhile[0] = holder[0].parse(content);
            }
            return JsonLoader.fromString(content);
        });

        JsonNode result = holder[0].parse(SCHEMA);

        assertThat(result).isSameAs(storedMeanwhile[0]);
        assertThat(holder[0].parse(SCHEMA)).isSameAs(storedMeanwhile[0]);
    }

    @Test
    void startsOverOnceFull() throws IOException {
        ParsedSchemaCache cache = new ParsedSchemaCache(this::countingParse);
        for (int i = 0; i < ParsedSchemaCache.MAX_ENTRIES; i++) {
            cache.parse(schemaWithTitle(i));
        }

        cache.parse(schemaWithTitle(0));
        assertThat(parsedContents).hasSize(ParsedSchemaCache.MAX_ENTRIES);

        cache.parse(schemaWithTitle(ParsedSchemaCache.MAX_ENTRIES));
        cache.parse(schemaWithTitle(0));
        assertThat(parsedContents).hasSize(ParsedSchemaCache.MAX_ENTRIES + 2);
    }

    private static String schemaWithTitle(int index) {
        return "{\"title\":\"schema-" + index + "\"}";
    }
}
