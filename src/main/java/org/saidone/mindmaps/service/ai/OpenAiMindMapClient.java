/*
 * Alice's Simple Mind Maps
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.mindmaps.service.ai;

import org.saidone.mindmaps.i18n.Messages;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.saidone.mindmaps.dto.MindMapDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
class OpenAiMindMapClient {

    private final ObjectMapper objectMapper;
    private final RestClient openAiRestClient;

    @Value("${app.openai.api-key:}")
    private String apiKey;

    @Value("${app.openai.model:gpt-5.4-mini}")
    private String model;

    private Map<String, Object> responseFormat;
    private Map<String, Object> photoResponseFormat;

    private static final String MIND_MAP_JSON_SCHEMA = """
            {
              "type": "object",
              "additionalProperties": false,
              "required": ["title", "prizes", "stylePreset", "nodes"],
              "properties": {
                "title": { "type": "string" },
                "prizes": {
                  "type": "array", "minItems": 5, "maxItems": 5,
                  "items": { "type": "string", "minLength": 1, "maxLength": 120 }
                },
                "stylePreset": { "type": "string", "enum": ["CLASSIC", "TRUE_SUMMER"] },
                "nodes": {
                  "type": "array",
                  "minItems": 1,
                  "maxItems": 30,
                  "items": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": ["text", "description", "hint", "hint2", "hint3", "emoji", "branchText", "imageUri", "imageKeywords", "parentId"],
                    "properties": {
                      "text": { "type": "string", "minLength": 1, "maxLength": 120 },
                      "description": { "type": "string", "minLength": 1, "maxLength": 280 },
                      "hint": { "type": "string", "minLength": 1, "maxLength": 280 },
                      "hint2": { "type": "string", "minLength": 1, "maxLength": 280 },
                      "hint3": { "type": "string", "minLength": 1, "maxLength": 280 },
                      "emoji": { "type": "string" },
                      "branchText": { "type": "string" },
                      "imageUri": { "type": "string", "enum": [""] },
                      "imageKeywords": {
                        "description": "3-4 distinct English search terms: first a concrete visual subject in 1-3 words retaining any essential civilization, era, place or species qualifier; second the map context; remaining terms are visual details. Avoid books and covers.",
                        "type": "array",
                        "minItems": 3,
                        "maxItems": 4,
                        "items": { "type": "string", "minLength": 1, "maxLength": 100 }
                      },
                      "parentId": { "type": ["integer", "null"] }
                    }
                  }
                }
              }
            }
            """;

    private static final String PHOTO_MAP_JSON_SCHEMA = """
            {
              "type": "object",
              "additionalProperties": false,
              "required": ["title", "nodes"],
              "properties": {
                "title": { "type": "string" },
                "nodes": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "additionalProperties": false,
                    "required": ["text", "description", "emoji", "branchText", "parentId"],
                    "properties": {
                      "text": { "type": "string", "minLength": 1, "maxLength": 120 },
                      "description": { "type": "string", "maxLength": 255 },
                      "emoji": { "type": "string" },
                      "branchText": { "type": "string", "maxLength": 120 },
                      "parentId": { "type": ["integer", "null"] }
                    }
                  }
                }
              }
            }
            """;

    @PostConstruct
    void initSchema() {
        try {
            responseFormat = responseFormat("mindmap_dto_request", MIND_MAP_JSON_SCHEMA);
            photoResponseFormat = responseFormat("mindmap_photo_transcription", PHOTO_MAP_JSON_SCHEMA);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(Messages.text("backend.schema.json.di.openai.non.valido"), e);
        }
    }

    private Map<String, Object> responseFormat(String name, String jsonSchema) throws JsonProcessingException {
        val schema = objectMapper.readValue(jsonSchema, new TypeReference<Map<String, Object>>() {});
        return Map.of("type", "json_schema", "json_schema", Map.of("name", name, "strict", true, "schema", schema));
    }

    MindMapDto generateMindMap(String systemPrompt, Object userContent) {
        return requestMindMap(systemPrompt, userContent, responseFormat);
    }

    MindMapDto transcribeMindMap(String systemPrompt, Object userContent) {
        return requestMindMap(systemPrompt, userContent, photoResponseFormat);
    }

    private MindMapDto requestMindMap(String systemPrompt, Object userContent, Map<String, Object> format) {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException(Messages.text("backend.chiave.api.di.openai.non.configurata.imposta.app.openai.api.key"));
        }

        val payload = Map.of(
                "model", model,
                "response_format", format,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userContent)
                )
        );
        val responseBody = openAiRestClient.post()
                .uri("/chat/completions")
                .header(HttpHeaders.AUTHORIZATION, String.format("Bearer %s", apiKey))
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .body(String.class);

        try {
            val root = objectMapper.readTree(responseBody);
            val rawJson = root.path("choices").path(0).path("message").path("content").asText();
            return objectMapper.readValue(rawJson, MindMapDto.class);
        } catch (Exception e) {
            log.error("Risposta OpenAI non valida (tipo errore: {}).", e.getClass().getSimpleName());
            throw new IllegalStateException(Messages.text("backend.la.risposta.di.openai.non.e.valida.o.e.incompleta"));
        }
    }

}
