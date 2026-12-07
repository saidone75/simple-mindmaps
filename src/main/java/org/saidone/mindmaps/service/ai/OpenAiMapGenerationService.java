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

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.saidone.mindmaps.dto.MapGenerationRequestDto;
import org.saidone.mindmaps.dto.MindMapDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.IllegalFormatException;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OpenAiMapGenerationService implements MapGenerationService {
    private final ObjectMapper objectMapper;
    private final OpenAiMindMapClient client;

    @Value("${app.openai.system-prompt:classpath:prompts/mindmap-system.md}")
    private Resource systemPromptResource;
    private String systemPromptTemplate;

    @PostConstruct
    void loadSystemPrompt() {
        try {
            systemPromptTemplate = systemPromptResource.getContentAsString(StandardCharsets.UTF_8);
            if (!StringUtils.hasText(systemPromptTemplate)) throw new IllegalStateException("Il system prompt è vuoto.");
            // Validate formatting at startup rather than on the first generation request.
            String.format(systemPromptTemplate, 3, "branchText è sempre vuota.");
        } catch (IOException | IllegalFormatException ex) {
            throw new IllegalStateException("Impossibile caricare o formattare il system prompt.", ex);
        }
    }

    @Override
    public MindMapDto generateMindMap(MapGenerationRequestDto request) {
        val includeBranchText = Boolean.TRUE.equals(request.getIncludeBranchText());
        val systemPrompt = String.format(systemPromptTemplate,
                request.getMaxDepth() == null ? 3 : request.getMaxDepth(),
                includeBranchText
                        ? "branchText contiene una breve relazione tra padre e figlio, senza ripetere la description; nella radice è vuota."
                        : "branchText è sempre una stringa vuota per tutti i nodi."
        );
        val userPrompt = objectMapper.valueToTree(Map.of(
                "argomento", request.getTopic(),
                "testoDiRiferimento", StringUtils.hasText(request.getReferenceText()) ? request.getReferenceText() : ""
        )).toString();

        return client.generateMindMap(String.format("%s%n%n%s", systemPrompt,
                org.saidone.mindmaps.i18n.Messages.text("generation.language")), userPrompt);
    }
}
