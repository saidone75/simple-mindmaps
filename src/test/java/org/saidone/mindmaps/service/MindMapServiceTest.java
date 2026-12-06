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

package org.saidone.mindmaps.service;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.saidone.mindmaps.dto.MindMapDto;
import org.saidone.mindmaps.dto.NodeDto;
import org.saidone.mindmaps.model.MindMap;
import org.saidone.mindmaps.model.Node;
import org.saidone.mindmaps.repository.MindMapRepository;
import org.saidone.mindmaps.repository.NodeRepository;
import org.saidone.mindmaps.security.CurrentUserService;
import org.saidone.mindmaps.service.ai.GenerationProgress;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

class MindMapServiceTest {

    @Test
    void savesTranscribedNodesWithoutAddingADescription() {
        val maps = mock(MindMapRepository.class);
        val nodes = mock(NodeRepository.class);
        val transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(maps.save(any(MindMap.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(nodes.save(any(Node.class))).thenAnswer(invocation -> invocation.getArgument(0));
        val service = new MindMapService(maps, nodes, null, mock(CurrentUserService.class), null, transactions);
        val root = new NodeDto();
        root.setText("ACQUA");
        root.setDescription("");
        val transcription = new MindMapDto();
        transcription.setTitle("ACQUA");
        transcription.setNodes(List.of(root));

        val saved = service.createFromTranscribedMap(transcription, GenerationProgress.NONE);

        assertNull(saved.getPrizesJson());
        verify(nodes, atLeastOnce()).save(argThat(node -> "ACQUA".equals(node.getText()) && "".equals(node.getDescription())));
    }
}
