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

package org.saidone.mindmaps.controller;

import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.saidone.mindmaps.security.CurrentUserService;
import org.saidone.mindmaps.service.ai.MapGenerationTaskService;
import org.saidone.mindmaps.service.ai.OpenAiPhotoMapGenerationService;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.util.unit.DataSize;

import java.util.Base64;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MapGenerationControllerTest {

    private static final String PHOTO_URL = "/api/map-generations/photo";
    private final MapGenerationTaskService tasks = mock(MapGenerationTaskService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        val photos = new OpenAiPhotoMapGenerationService(null);
        ReflectionTestUtils.setField(photos, "maxPhotoSize", DataSize.ofBytes(128));
        mvc = MockMvcBuilders.standaloneSetup(new MapGenerationController(tasks, photos, mock(CurrentUserService.class))).build();
    }

    @Test
    void queuesPhotoUsingDetectedType() throws Exception {
        val photo = Base64.getDecoder().decode("""
                iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jR30AAAAASUVORK5CYII=
                """.strip());
        val id = UUID.randomUUID();
        when(tasks.startPhoto(photo, MediaType.IMAGE_PNG, "alice"))
                .thenReturn(new MapGenerationTaskService.Progress(id, MapGenerationTaskService.Status.QUEUED, "", 0, 0, null));

        mvc.perform(post(PHOTO_URL).principal(() -> "alice").contentType(MediaType.APPLICATION_OCTET_STREAM).content(photo))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void rejectsUnsupportedFormatAndFileOverConfiguredLimit() throws Exception {
        mvc.perform(post(PHOTO_URL).principal(() -> "alice").contentType(MediaType.APPLICATION_OCTET_STREAM).content("Not a photo"))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(post(PHOTO_URL).principal(() -> "alice").contentType(MediaType.APPLICATION_OCTET_STREAM).content(new byte[129]))
                .andExpect(status().is(413));
        verifyNoInteractions(tasks);
    }
}
