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

import org.saidone.mindmaps.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.saidone.mindmaps.dto.MapGenerationRequestDto;
import org.saidone.mindmaps.security.CurrentUserService;
import org.saidone.mindmaps.service.ai.MapGenerationTaskService;
import org.saidone.mindmaps.service.ai.OpenAiPhotoMapGenerationService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.Principal;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/map-generations")
public class MapGenerationController {
    private final MapGenerationTaskService tasks;
    private final OpenAiPhotoMapGenerationService photos;
    private final CurrentUserService currentUser;

    @PostMapping
    public ResponseEntity<MapGenerationTaskService.Progress> start(@RequestBody MapGenerationRequestDto request, Principal principal) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore())
                .body(tasks.start(request, principal.getName()));
    }

    @PostMapping(value = "/photo", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<MapGenerationTaskService.Progress> startPhoto(HttpServletRequest request, Principal principal) throws IOException {
        currentUser.requireAi();
        val maxBytes = photos.maxPhotoBytes();
        if (request.getContentLengthLong() > maxBytes) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        }
        val input = request.getInputStream();
        val photo = input.readNBytes(maxBytes);
        if (photo.length == maxBytes && input.read() != -1) {
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE);
        }
        if (photo.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, Messages.text("backend.la.foto.e.vuota"));
        }
        try {
            val photoType = photos.detectPhotoType(photo);
            return ResponseEntity.status(HttpStatus.ACCEPTED).cacheControl(CacheControl.noStore())
                    .body(tasks.startPhoto(photo, photoType, principal.getName()));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ex.getMessage(), ex);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<MapGenerationTaskService.Progress> progress(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tasks.get(id, principal.getName()));
    }
}
