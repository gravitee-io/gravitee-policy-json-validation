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

import com.fasterxml.jackson.databind.JsonNode;
import com.github.fge.jackson.JsonLoader;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps the parsed tree of each schema content a policy instance has seen, so a schema resolved from a registry
 * resource is parsed once instead of on every request or message. The content itself is the key: a registry that
 * returns a different schema returns a different content, and is parsed again.
 *
 * @author GraviteeSource Team
 */
public class ParsedSchemaCache {

    static final int MAX_ENTRIES = 100;

    private final Map<String, JsonNode> parsedSchemas = new ConcurrentHashMap<>();
    private final SchemaParser parser;

    public ParsedSchemaCache() {
        this(JsonLoader::fromString);
    }

    ParsedSchemaCache(SchemaParser parser) {
        this.parser = parser;
    }

    public JsonNode parse(String content) throws IOException {
        JsonNode cached = parsedSchemas.get(content);
        if (cached != null) {
            return cached;
        }
        JsonNode parsed = parser.parse(content);
        if (parsed == null) {
            return null;
        }
        if (parsedSchemas.size() >= MAX_ENTRIES) {
            parsedSchemas.clear();
        }
        JsonNode previous = parsedSchemas.putIfAbsent(content, parsed);
        return previous != null ? previous : parsed;
    }

    @FunctionalInterface
    interface SchemaParser {
        JsonNode parse(String content) throws IOException;
    }
}
