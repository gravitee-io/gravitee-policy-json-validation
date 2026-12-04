
<!-- GENERATED CODE - DO NOT ALTER THIS OR THE FOLLOWING LINES -->
# JSON Validation

[![Gravitee.io](https://img.shields.io/static/v1?label=Available%20at&message=Gravitee.io&color=1EC9D2)](https://download.gravitee.io/#graviteeio-apim/plugins/policies/gravitee-policy-json-validation/)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://github.com/gravitee-io/gravitee-policy-json-validation/blob/master/LICENSE.txt)
[![Releases](https://img.shields.io/badge/semantic--release-conventional%20commits-e10079?logo=semantic-release)](https://github.com/gravitee-io/gravitee-policy-json-validation/releases)
[![CircleCI](https://circleci.com/gh/gravitee-io/gravitee-policy-json-validation.svg?style=svg)](https://circleci.com/gh/gravitee-io/gravitee-policy-json-validation)

## Overview
You can use the `json-validation` policy to validate JSON payloads. This policy
uses [JSON Schema Validator](https://github.com/java-json-tools/json-schema-validator).

For HTTP protocols: it returns 400 BAD REQUEST when request validation fails and 500 INTERNAL ERROR when response
validation fails, with a custom error message body.

For native protocols (Kafka Gateway): it executes configured strategy (rejects produce request, invalidates partition or
appends record header).

It supports multiple sources of the schema used for validation (static or schema registry resource based with dynamic
schema subject mapping).

It can inject processing report messages into request metrics for analytics.

## Phase

### V3 engine

| onRequestContent | onResponseContent |
|------------------|-------------------|
| X                | X                 |

### V4 engine

| onRequest | onResponse | onMessageRequest | onMessageResponse |
|-----------|------------|------------------|-------------------|
| X         | X          | X                | X                 |

### Native API - Kafka Gateway

| onRequest | onResponse | PUBLISH (onMessageRequest) | SUBSCRIBE (onMessageResponse) |
|-----------|------------|----------------------------|-------------------------------|
|           |            | X                          | X                             |


## Usage
## Configuration

| Property            | Required           | Description                                                                                                                                                                                                                                             | Type                         | Default                 |
|---------------------|--------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------|-------------------------|
| scope               | X                  | Policy scope from where the policy is executed                                                                                                                                                                                                          | Policy scope                 | REQUEST_CONTENT         |
| errorMessage        | X                  | Custom error message in JSON format. SpEL is allowed.                                                                                                                                                                                                   | string                       | {"error":"Bad request"} |
| schema (legacy)     |                    | Legacy JSON schema. Gateways older than 4.12 read only this field and ignore schemaSource. If some of your gateways are older than 4.12, fill it with the same schema as schemaSource and keep the two identical: when both are filled, gateways and engines do not agree on which one wins.                                                                      | string                       |                         |
| schemaSource        | X                  | Defines the schema source to resolve the validation schema.                                                                                                                                                                                             | Schema Source object         |                         |
| deepCheck           |                    | Validate descendant even if JSON parent container is invalid                                                                                                                                                                                            | boolean                      | false                   |
| validateUnchecked   |                    | Unchecked validation means that conditions which would normally cause the processing to stop with an exception are instead inserted into the resulting report. Warning: anomalous events (e.g. invalid schema or unresolved JSON Reference) are masked. | boolean                      | false                   |
| straightRespondMode |                    | Only for RESPONSE scope. When enabled, responses that fail validation are still forwarded to the client unchanged. Validation failures are recorded in the metrics for further inspection.                                                              | boolean                      | false                   |
| returnDetailedErrorReport |              | When enabled, the error response body returns a per-violation detail string (JSON pointer + reason) instead of the configured errorMessage; SpEL is not evaluated. Warning: exposes schema structure to callers, disable in production unless trusted.   | boolean                      | false                   |
| nativeErrorHandling | X (for Native API) | Defines error handling strategy for consumer/producer if policy is used in native API (Kafka Gateway protocol).                                                                                                                                         | Native Error Handling object |                         |

### Schema Source

Specifies the source used to resolve schemas for validation. You can choose between:

- **Static schema** – provide the schema definition directly.
- **Resource-based schema registry** – provide the resource name and a mapping expression to resolve the schema subject dynamically (e.g., using `{#message.topic}` to derive the subject from the topic name).

### Native Error Handling

The `nativeErrorHandling` option is available **only for Native API (Kafka Gateway protocol)** and defines the
validation error handling strategy for `SUBSCRIBE` and `PUBLISH` phases.

#### onSubscribe (SUBSCRIBE phase)

| Strategy             | Description                                                                      |
|----------------------|----------------------------------------------------------------------------------|
| INVALIDATE_PARTITION | The partition fails with `CORRUPT_MESSAGE` at the invalid record's offset. |
| ADD_RECORD_HEADER    | A record header containing validation error information is added to the record.  |

For a consumer, `INVALIDATE_PARTITION` delivers the records of the partition up to the invalid one, then answers the partition with a `CORRUPT_MESSAGE` error at the offset of the invalid record. The consumer's `poll()` raises a `KafkaException` ("Encountered corrupt message when fetching offset ...") for that partition until the application seeks past the record. The other partitions are delivered. Before APIM 4.14, the gateway answers the whole fetch with the error instead: the consumer receives nothing and fetches again, without seeing any error.

For a share consumer (share groups, KIP-932), `INVALIDATE_PARTITION` refuses the invalid record only: the gateway takes it out of the response and acknowledges it as `REJECT`, so the broker moves it to the dead-letter queue of the group, or archives it when the group has none. The other records of the partition are delivered.

#### onPublish (PUBLISH phase)

| Strategy                 | Description                                                                                    |
|--------------------------|------------------------------------------------------------------------------------------------|
| FAIL_WITH_INVALID_RECORD | Entire produce request is failed (all partitions) and no messages are delivered to the broker. |



## Errors
These templates are defined at the API level, in the "Entrypoint" section for v4 APIs, or in "Response Templates" for v2 APIs.
The error keys sent by this policy are as follows:

| Key |
| ---  |
| JSON_INVALID_PAYLOAD |
| JSON_INVALID_FORMAT |
| JSON_INVALID_RESPONSE_PAYLOAD |
| JSON_INVALID_RESPONSE_FORMAT |



## Phases
The `json-validation` policy can be applied to the following API types and flow phases.

### Compatible API types

* `PROXY`
* `MESSAGE`
* `NATIVE KAFKA`

### Supported flow phases:

* Publish
* Subscribe
* Request
* Response

## Compatibility matrix
Strikethrough text indicates that a version is deprecated.

| Plugin version| APIM |
| --- | ---  |
|1.x|4.5 and lower |
|2.x|4.6 and greater |
|3.x|4.12 to 4.13 |
|4.x|4.14 and greater |


## Configuration options


#### 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| Deep check<br>`deepCheck`| boolean|  | | Instructs the validator as to whether it should validate children even if the container (array or object) fails to validate.|
| Http error message<br>`errorMessage`| string|  | | Http error message to send when request is not valid. Status code is 400 as Bad request for REQUEST scope. Status code is 500 as Internal Error for RESPONSE scope (without straight respond mode). e.g: {"error":"Bad request"}|
| Error handling strategy<br>`nativeErrorHandling`| object|  | | <br/>See "Error handling strategy" section.|
| Return detailed error report<br>`returnDetailedErrorReport`| boolean|  | | Return per-field JSON Schema validation detail in the error response instead of the generic error message. Warning: exposes schema structure to callers — disable in production unless callers are trusted.|
| JSON Schema (legacy)<br>`schema`| string|  | | Legacy field. Gateways older than 4.12 read only this field and ignore Schema source. If some of your gateways are older than 4.12, fill it with the same schema as Schema source and keep the two identical: when both are filled, gateways and engines do not agree on which one wins. Otherwise leave it empty and use Schema source.|
| SchemaSource<br>`schemaSource`| object|  | | Schema source<br/>See "SchemaSource" section.|
| Straight respond mode<br>`straightRespondMode`| boolean|  | | Only for RESPONSE scope. When enabled, responses that fail validation are still forwarded to the client unchanged. Validation failures are recorded in the metrics for further inspection.|
| Validate unchecked<br>`validateUnchecked`| boolean|  | | Unchecked validation means that conditions which would normally cause the processing to stop with an exception are instead inserted into the resulting report. Warning: this means that anomalous events like an unresolvable JSON Reference, or an invalid schema, are masked!|


#### Error handling strategy (Object)
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Description  |
|:----------------------|:-----------------------|:----------:|:-------------|
| PublishErrorHandling<br>`onPublish`| object|  | Error handling for publish phase<br/>See "PublishErrorHandling" section.|
| SubscribeErrorHandling<br>`onSubscribe`| object|  | Error handling for subscribe phase<br/>See "SubscribeErrorHandling" section.|


#### PublishErrorHandling (Object)
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Description  |
|:----------------------|:-----------------------|:----------:|:-------------|
| Strategy<br>`strategy`| object| ✅| Strategy of PublishErrorHandling<br>Values: `FAIL_WITH_INVALID_RECORD`|


#### PublishErrorHandling: Fail with invalid record `strategy = "FAIL_WITH_INVALID_RECORD"` 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| No properties | | | | | | | 

#### SubscribeErrorHandling (Object)
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Description  |
|:----------------------|:-----------------------|:----------:|:-------------|
| Strategy<br>`strategy`| object| ✅| Strategy of SubscribeErrorHandling<br>Values: `INVALIDATE_PARTITION` `ADD_RECORD_HEADER`|


#### SubscribeErrorHandling: Invalidate partition `strategy = "INVALIDATE_PARTITION"` 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| No properties | | | | | | | 

#### SubscribeErrorHandling: Add record header `strategy = "ADD_RECORD_HEADER"` 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| Record header name<br>`headerName`| string| ✅| | Record header name to append validation error|


#### SchemaSource (Object)
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Description  |
|:----------------------|:-----------------------|:----------:|:-------------|
| Source Type<br>`sourceType`| object| ✅| Source Type of SchemaSource<br>Values: `STATIC_SCHEMA` `SCHEMA_REGISTRY_RESOURCE`|


#### SchemaSource: Static schema `sourceType = "STATIC_SCHEMA"` 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| JSON Schema<br>`staticSchema`| string| ✅| | JSON Schema used for request payload validation|


#### SchemaSource: Schema registry `sourceType = "SCHEMA_REGISTRY_RESOURCE"` 
| Name <br>`json name`  | Type <br>`constraint`  | Mandatory  | Default  | Description  |
|:----------------------|:-----------------------|:----------:|:---------|:-------------|
| Resource name<br>`resourceName`| string| ✅| | Name of the schema registry resource|
| Schema mapping<br>`schemaMapping`| string| ✅| | EL that evaluates to schema subject|




## Examples

*Proxy API on Request phase*
```json
{
  "api": {
    "definitionVersion": "V4",
    "type": "PROXY",
    "name": "JSON Validation example API",
    "flows": [
      {
        "name": "Common Flow",
        "enabled": true,
        "selectors": [
          {
            "type": "HTTP",
            "path": "/",
            "pathOperator": "STARTS_WITH"
          }
        ],
        "request": [
          {
            "name": "JSON Validation",
            "enabled": true,
            "policy": "json-validation",
            "configuration":
              {
                  "schemaSource": {
                      "sourceType": "STATIC_SCHEMA",
                      "staticSchema": "{\"title\": \"Person\", \"type\": \"object\", \"properties\": {\"name\": {\"type\": \"string\"}}, \"required\": [\"name\"]}"
                  },
                  "errorMessage": "Payload does not match configured schema",
                  "validateUnchecked": false,
                  "deepCheck": false
              }
          }
        ]
      }
    ]
  }
}

```
*Proxy API on Response phase*
```json
{
  "api": {
    "definitionVersion": "V4",
    "type": "PROXY",
    "name": "JSON Validation example API",
    "flows": [
      {
        "name": "Common Flow",
        "enabled": true,
        "selectors": [
          {
            "type": "HTTP",
            "path": "/",
            "pathOperator": "STARTS_WITH"
          }
        ],
        "response": [
          {
            "name": "JSON Validation",
            "enabled": true,
            "policy": "json-validation",
            "configuration":
              {
                  "schemaSource": {
                      "sourceType": "STATIC_SCHEMA",
                      "staticSchema": "{\"title\": \"Person\", \"type\": \"object\", \"properties\": {\"name\": {\"type\": \"string\"}}, \"required\": [\"name\"]}"
                  },
                  "errorMessage": "Payload does not match configured schema",
                  "validateUnchecked": false,
                  "deepCheck": false
              }
          }
        ]
      }
    ]
  }
}

```
*Message API on Request phase*
```yaml
apiVersion: "gravitee.io/v1alpha1"
kind: "ApiV4Definition"
metadata:
    name: "json-validation-message-api-crd"
spec:
    name: "JSON Validation example"
    type: "MESSAGE"
    flows:
      - name: "Common Flow"
        enabled: true
        selectors:
            matchRequired: false
            mode: "DEFAULT"
        message_request:
          - name: "JSON Validation"
            enabled: true
            policy: "json-validation"
            configuration:
              deepCheck: false
              errorMessage: Payload does not match configured schema
              schemaSource:
                  sourceType: STATIC_SCHEMA
                  staticSchema: '{"title": "Person", "type": "object", "properties": {"name": {"type": "string"}}, "required": ["name"]}'
              validateUnchecked: false

```
*Message API on Response phase*
```yaml
apiVersion: "gravitee.io/v1alpha1"
kind: "ApiV4Definition"
metadata:
    name: "json-validation-message-api-crd"
spec:
    name: "JSON Validation example"
    type: "MESSAGE"
    flows:
      - name: "Common Flow"
        enabled: true
        selectors:
            matchRequired: false
            mode: "DEFAULT"
        message_response:
          - name: "JSON Validation"
            enabled: true
            policy: "json-validation"
            configuration:
              deepCheck: false
              errorMessage: Payload does not match configured schema
              schemaSource:
                  sourceType: STATIC_SCHEMA
                  staticSchema: '{"title": "Person", "type": "object", "properties": {"name": {"type": "string"}}, "required": ["name"]}'
              validateUnchecked: false

```
*Kafka subscribe with INVALIDATE_PARTITION strategy*
```yaml
apiVersion: "gravitee.io/v1alpha1"
kind: "ApiV4Definition"
metadata:
    name: "json-validation-kafka-native-api-crd"
spec:
    name: "JSON Validation example"
    type: "NATIVE"
    flows:
      - name: "Common Flow"
        enabled: true
        selectors:
            matchRequired: false
            mode: "DEFAULT"
        subscribe:
          - name: "JSON Validation"
            enabled: true
            policy: "json-validation"
            configuration:
              nativeErrorHandling:
                  onSubscribe:
                      strategy: INVALIDATE_PARTITION
              schemaSource:
                  resourceName: externalSchemaRegistry
                  schemaMapping: '{#message.topic}'
                  sourceType: SCHEMA_REGISTRY_RESOURCE

```
*Kafka subscribe with ADD_RECORD_HEADER strategy*
```yaml
apiVersion: "gravitee.io/v1alpha1"
kind: "ApiV4Definition"
metadata:
    name: "json-validation-kafka-native-api-crd"
spec:
    name: "JSON Validation example"
    type: "NATIVE"
    flows:
      - name: "Common Flow"
        enabled: true
        selectors:
            matchRequired: false
            mode: "DEFAULT"
        subscribe:
          - name: "JSON Validation"
            enabled: true
            policy: "json-validation"
            configuration:
              nativeErrorHandling:
                  onSubscribe:
                      headerName: ValidationError
                      strategy: ADD_RECORD_HEADER
              schemaSource:
                  resourceName: externalSchemaRegistry
                  schemaMapping: '{#message.topic}'
                  sourceType: SCHEMA_REGISTRY_RESOURCE

```
*Kafka publish with FAIL_WITH_INVALID_RECORD strategy*
```yaml
apiVersion: "gravitee.io/v1alpha1"
kind: "ApiV4Definition"
metadata:
    name: "json-validation-kafka-native-api-crd"
spec:
    name: "JSON Validation example"
    type: "NATIVE"
    flows:
      - name: "Common Flow"
        enabled: true
        selectors:
            matchRequired: false
            mode: "DEFAULT"
        publish:
          - name: "JSON Validation"
            enabled: true
            policy: "json-validation"
            configuration:
              nativeErrorHandling:
                  onPublish:
                      strategy: FAIL_WITH_INVALID_RECORD
              schemaSource:
                  resourceName: externalSchemaRegistry
                  schemaMapping: '{#message.topic}'
                  sourceType: SCHEMA_REGISTRY_RESOURCE

```


## Changelog

#### [4.0.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0...4.0.1) (2026-12-04)


##### Bug Fixes

* parse a schema-registry schema once per content instead of per message ([407bea6](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/407bea66a6347bf637d6aace6a9f570b0edb0fe2))

### [4.0.0](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/3.0.3...4.0.0) (2026-11-25)


##### Bug Fixes

* **deps:** build on the released APIM 4.14.0 BOM ([8d9d34a](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/8d9d34abdd24864b59ad53c34e8f96b14ffd2610))
* **deps:** import the APIM 4.14 BOM and drop the kafka-clients pin ([b6f5d14](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/b6f5d14cce51d59afd629278d00a38e9b545bc92)), closes [gravitee-api-management#21717](https://github.com/gravitee-api-management/issues/21717)
* let the gateway narrow an invalid record to its partition instead of stalling the consumer ([ca39e53](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/ca39e535cc482a8fedc6dbfc099b1e508c0ec543))
* name the invalid partition of a produce topic given by id ([1ac0ad6](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/1ac0ad6ef95f0edddd20c903fb32edb5d14b4418))


* build!: move to the gravitee orb 6 and parent 25 ([a2044e8](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/a2044e80517582968f374ccdf8705388a6f94673))
* feat!: run on Kafka 4.4 ([d398a28](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/d398a2887d50fef01476e13bfeda2c604b38f233))


##### Features

* reject an invalid record handed to a share consumer ([49a2e71](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/49a2e71fb8ee34a4a6ae7724bc52a8b1d0074cb8))


##### BREAKING CHANGES

* compiled for Java 25; requires a Java 25 runtime (APIM
4.14 or later).

https://gravitee.atlassian.net/browse/ESM-289
* requires APIM 4.14 or later. Use 3.x on APIM 4.12 to 4.13.

https://gravitee.atlassian.net/browse/ESM-289

### [4.0.0-alpha.7](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.6...4.0.0-alpha.7) (2026-11-23)


##### Bug Fixes

* let the gateway narrow an invalid record to its partition instead of stalling the consumer ([49fd358](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/49fd35880c3e093d8cb6542440b639640cf61fd2))

### [4.0.0-alpha.6](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.5...4.0.0-alpha.6) (2026-11-13)


##### Bug Fixes

* refuse an invalid record from an acks=0 producer without a NullPointerException ([b85d63c](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/b85d63c825ef79ce2e25d419602de9a478379da4))

### [4.0.0-alpha.5](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.4...4.0.0-alpha.5) (2026-11-12)


##### Bug Fixes

* name the invalid partition of a produce topic given by id ([bee141e](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/bee141e38f398503258c3e383c9cbd5b245645d1))

### [4.0.0-alpha.4](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.3...4.0.0-alpha.4) (2026-11-09)


##### Features

* reject an invalid record handed to a share consumer ([28a6fb5](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/28a6fb58101cdd8d7718ffd0ae18a2770eeb4d27))

### [4.0.0-alpha.3](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.2...4.0.0-alpha.3) (2026-10-30)


##### Bug Fixes

* **deps:** import the APIM 4.14 BOM and drop the kafka-clients pin ([2a12316](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/2a12316fa67951ce3ec6c46a9aa9cb5630aaf3bf)), closes [gravitee-api-management#21717](https://github.com/gravitee-api-management/issues/21717)

### [4.0.0-alpha.2](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/4.0.0-alpha.1...4.0.0-alpha.2) (2026-10-28)


* build!: move to the gravitee orb 6 and parent 25 ([b29f877](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/b29f877b235ff9be156d6474538e7055818e9207))


##### BREAKING CHANGES

* compiled for Java 25; requires a Java 25 runtime (APIM
4.14 or later).

https://gravitee.atlassian.net/browse/ESM-289

### [4.0.0-alpha.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/3.0.2...4.0.0-alpha.1) (2026-10-27)


* feat!: run on Kafka 4.4 ([9cfef29](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/9cfef2945de90f98ef6bd2f9d68ae2941365296d))


##### BREAKING CHANGES

* requires APIM 4.14 or later. Use 3.x on APIM 4.12 to 4.13.

https://gravitee.atlassian.net/browse/ESM-289

#### [3.0.3](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/3.0.2...3.0.3) (2026-11-13)


##### Bug Fixes

* refuse an invalid record from an acks=0 producer without a NullPointerException ([13172fe](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/13172fe2dfd55e190356db3d24d9945ef22b5e4b))

#### [3.0.2](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/3.0.1...3.0.2) (2026-10-14)


##### Bug Fixes

* do not let an empty schema source shadow the legacy schema ([c11f945](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/c11f945118d769247bfe8f5c8363ed0ca72d330a))

#### [3.0.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/3.0.0...3.0.1) (2026-09-28)


##### Bug Fixes

* **deps:** move to gravitee-reactor-message 5.0.3 ([1d5c6cc](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/1d5c6cc1fa234e547c4c649ba9d4585f972b74be))

### [3.0.0](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.1.4...3.0.0) (2026-06-25)


##### Bug Fixes

* handle schemaSource static schema in the V3 legacy path ([50140c4](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/50140c48dac646eeee3de8439017100ce50fb8c9))
* Improve JSON validation error handling ([a009c99](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/a009c9977c929aebdce026feee2ecf8217778a25))


* fix!: correct swapped RESPONSE error keys in HttpSource enum (#78) ([bfcba5d](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/bfcba5d9b7196af4e130ba1ec05282a5b77718a8)), closes [#78](https://github.com/gravitee-io/gravitee-policy-json-validation/issues/78)


##### Features

* add returnDetailedErrorReport flag to surface per-violation detail ([#79](https://github.com/gravitee-io/gravitee-policy-json-validation/issues/79)) ([a78f495](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/a78f4958162fbc21bca40df36932fa6905e420ba))
* added support for kafka gateway protocol ([3aa89b2](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/3aa89b23109ff6fcb026e1fb059f5c0a42f2d7cf))
* integration with schema registry resources ([baf5d9a](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/baf5d9ae41d48d2ca6ccf941750c6a235827d4da))


##### Performance Improvements

* parse static JSON schema once instead of on every request ([#81](https://github.com/gravitee-io/gravitee-policy-json-validation/issues/81)) ([761f662](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/761f662e55bdfcd1b7c930cd6b118999f84a6010))


##### BREAKING CHANGES

* response-scope JSON validation now emits
JSON_INVALID_RESPONSE_PAYLOAD for payload (schema) failures and
JSON_INVALID_RESPONSE_FORMAT for parse/format failures. APIs whose
response templates were authored against the previously-swapped keys
must update them.

#### [2.1.4](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.1.3...2.1.4) (2026-05-29)


##### Bug Fixes

* force version of rhino ([aeaac0e](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/aeaac0e63b4b0eff03d53d748824916029256939))

#### [2.1.3](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.1.2...2.1.3) (2026-05-29)


##### Bug Fixes

* **deps:** change rhino scope ([#72](https://github.com/gravitee-io/gravitee-policy-json-validation/issues/72)) ([95662f0](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/95662f0cc0fee1eddb2e88027b9710293c6014db))

#### [2.1.2](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.1.1...2.1.2) (2026-05-21)


##### Bug Fixes

* **deps:** Excluding jackson-core deps to fix security vulnerabilities ([67e75dd](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/67e75dd12d15e8d97d736778ae34c3271a6298b0))

#### [2.1.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.1.0...2.1.1) (2026-03-11)


##### Bug Fixes

* improve JSON validation error handling ([67306e0](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/67306e07eac0aeef38c99569b735cecd922de200))

### [2.1.0](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.0.3...2.1.0) (2025-11-13)


##### Features

* support JSON Schema v3.1 serialization in JsonValidationOAIOperationVisitor ([1472a48](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/1472a48f67ae27d5a9515742a3286e2600f04b28))

#### [2.0.3](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.0.2...2.0.3) (2025-03-13)


##### Bug Fixes

* JSON validation policy message not published ([0a3b3f7](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/0a3b3f7125ce5a9e748217d997a81b84ab1f61d1))

#### [2.0.2](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.0.1...2.0.2) (2025-01-17)


##### Bug Fixes

* naming ([7c390b0](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/7c390b0173d2144dc3bdc108cb520cedae8cd1a2))

#### [2.0.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/2.0.0...2.0.1) (2025-01-17)


##### Bug Fixes

* change the error code ([44bbf67](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/44bbf67c89584c33f2a9e2a930a0ccf8112eb3a7))

### [2.0.0](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/1.7.1...2.0.0) (2025-01-07)


##### chore

* **deps:** bump gravitee-parent to 22 ([3301141](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/33011415b2cf7b2f7430451a853a8a177b45653c))


##### Features

* **async:** allow use policy in async API ([df608a9](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/df608a9b7eaf323b99b514fff8509bdc0ee48dfb))


##### BREAKING CHANGES

* **async:** now compatible with APIM 4.6 or greater

APIM-7216
* **deps:** now use JDK 17 as source and target compilation

#### [1.7.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/1.7.0...1.7.1) (2024-06-17)


##### Bug Fixes

* improve json-schema with V4 PolicyStudio ([310021d](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/310021d2277d5937611de0633496f4a6b49294ae))

### [1.7.0](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/1.6.2...1.7.0) (2023-12-19)


##### Features

* enable policy on REQUEST phase for message APIs ([69bda3f](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/69bda3fb7787f160fa44774f8884eba57dbae8cd)), closes [gravitee-io/issues#9430](https://github.com/gravitee-io/issues/issues/9430)

#### [1.6.2](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/1.6.1...1.6.2) (2023-07-20)


##### Bug Fixes

* update policy description ([c868322](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/c86832205e2f2ee08ac1d91ea799aa57b3f92a7d))

#### [1.6.1](https://github.com/gravitee-io/gravitee-policy-json-validation/compare/1.6.0...1.6.1) (2022-03-28)


##### Bug Fixes

* stop propagating request to backend if not valid ([877f812](https://github.com/gravitee-io/gravitee-policy-json-validation/commit/877f812294f72ac87c8cc9b4c5ad76f87d0b86bf))

