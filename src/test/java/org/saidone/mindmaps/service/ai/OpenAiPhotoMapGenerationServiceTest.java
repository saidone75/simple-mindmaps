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
import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OpenAiPhotoMapGenerationServiceTest {

    @Test
    void sendsPhotoWithSharedModelAndReadsMapDto() throws Exception {
        val mapper = new ObjectMapper();
        val builder = RestClient.builder().baseUrl("https://example.test/v1");
        val server = MockRestServiceServer.bindTo(builder).build();
        val client = new OpenAiMindMapClient(mapper, builder.build());
        ReflectionTestUtils.setField(client, "apiKey", "test-key");
        ReflectionTestUtils.setField(client, "model", "gpt-5.4-mini");
        client.initSchema();

        val response = mapper.createObjectNode();
        response.putArray("choices").addObject().putObject("message").put("content", """
                {"title":"Il ciclo dell'acqua","nodes":[
                  {"text":"Acqua","description":"H₂O","emoji":"","branchText":"","parentId":null},
                  {"text":"EVAPORAZIONE","description":"","emoji":"","branchText":"sale","parentId":0}
                ]}
                """);
        server.expect(requestTo("https://example.test/v1/chat/completions"))
                .andExpect(jsonPath("$.model").value("gpt-5.4-mini"))
                .andExpect(jsonPath("$.response_format.json_schema.strict").value(true))
                .andExpect(jsonPath("$.response_format.json_schema.schema.properties.prizes").doesNotExist())
                .andExpect(jsonPath("$.response_format.json_schema.schema.properties.nodes.maxItems").doesNotExist())
                .andExpect(jsonPath("$.response_format.json_schema.schema.properties.nodes.items.properties.hint").doesNotExist())
                .andExpect(jsonPath("$.response_format.json_schema.schema.properties.nodes.items.properties.description.minLength").doesNotExist())
                .andExpect(jsonPath("$.messages[1].content[0].type").value("image_url"))
                .andExpect(jsonPath("$.messages[1].content[0].image_url.url").value("data:image/jpeg;base64,AQID"))
                .andRespond(withSuccess(mapper.writeValueAsString(response), MediaType.APPLICATION_JSON));

        val map = new OpenAiPhotoMapGenerationService(client)
                .generateMindMap(new byte[]{1, 2, 3}, MediaType.IMAGE_JPEG);

        assertEquals("Il ciclo dell'acqua", map.getTitle());
        assertEquals("H₂O", map.getNodes().getFirst().getDescription());
        assertEquals("EVAPORAZIONE", map.getNodes().get(1).getText());
        assertEquals("", map.getNodes().get(1).getDescription());
        assertEquals("sale", map.getNodes().get(1).getBranchText());
        assertEquals(0L, map.getNodes().get(1).getParentId());
        assertNull(map.getPrizes());
        server.verify();
    }
}
