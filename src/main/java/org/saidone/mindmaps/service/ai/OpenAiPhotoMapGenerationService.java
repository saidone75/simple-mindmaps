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
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.apache.tika.Tika;
import org.saidone.mindmaps.dto.MindMapDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.unit.DataSize;

import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class OpenAiPhotoMapGenerationService {

    private static final Set<String> PHOTO_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private static final String SYSTEM_PROMPT = """
            Trascrivi la mappa mentale o concettuale visibile nella fotografia.
            Usa come fonte le scritte, le frecce e il raggruppamento dei concetti visibili nella foto.

            Parti dal centro e segui ogni ramo e sottoramo fino alla sua estremità. Rappresenta
            ogni voce collegata con un nodo, anche quando la scritta è in fondo a una linea
            senza cerchio o riquadro. Una scritta che termina un ramo è un nodo figlio.
            Usa branchText solo per una scritta lungo una linea che collega due nodi.
            Prima di rispondere, ripercorri tutti i rami confrontandoli con la foto e recupera
            le voci eventualmente saltate, incluse quelle vicine ai bordi.

            Tenta sempre di interpretare ogni scritta, anche se la grafia è incerta, sbiadita,
            inclinata o poco nitida. Confronta le lettere con altre scritte della stessa mano
            e usa le parole vicine e il ramo per ricostruire le lettere poco distinguibili.
            Quando più letture sono compatibili con i segni visibili, trascrivi la più plausibile
            anche se non ne sei certo. Se nessuna lettura completa è plausibile, conserva i
            frammenti che riesci a interpretare. Ometti una scritta solo se non riesci a
            interpretarne nemmeno un frammento.

            Copia il testo nella lingua originale, mantenendo ortografia e punteggiatura.
            Non tradurre, correggere, riassumere o aggiungere parole, nodi, esempi o spiegazioni.
            Metti la radice per prima, con parentId null. Per ogni altro nodo usa come parentId
            l'indice a partire da zero del suo genitore, che deve precederlo. Usa solo collegamenti
            visibili e riconoscibili. Dove il padre è incerto, lascia parentId null.

            Usa come title il titolo visibile o, se manca, copia l'etichetta della radice.
            In text trascrivi l'etichetta del nodo. In description e branchText trascrivi solo
            eventuali note del nodo ed etichette del collegamento con il padre presenti nella foto.
            In emoji copia solo un'emoji esplicitamente presente accanto al nodo.
            Lascia i campi vuoti quando il testo corrispondente manca o è illeggibile.

            Rispondi esclusivamente con il JSON previsto dallo schema. Se non riesci a riconoscere
            alcun concetto nella foto, restituisci title vuoto e nodes come array vuoto.
            """;

    private final OpenAiMindMapClient client;
    private final Tika tika = new Tika();

    @Value("${app.ai.generation.max-photo-size:20MB}")
    private DataSize maxPhotoSize;

    public int maxPhotoBytes() {
        return Math.toIntExact(maxPhotoSize.toBytes());
    }

    public String acceptedPhotoTypes() {
        return String.join(",", PHOTO_TYPES.stream().sorted().toList());
    }

    public MediaType detectPhotoType(byte[] photo) {
        val type = tika.detect(photo);
        if (!PHOTO_TYPES.contains(type)) {
            throw new IllegalArgumentException(Messages.text("backend.la.foto.deve.essere.in.formato.jpeg.png.o.webp"));
        }
        return MediaType.parseMediaType(type);
    }

    public MindMapDto generateMindMap(byte[] photo, MediaType mediaType) {
        if (photo == null || photo.length == 0) {
            throw new IllegalArgumentException(Messages.text("backend.la.foto.e.vuota"));
        }
        if (mediaType == null || !PHOTO_TYPES.contains(mediaType.toString())) {
            throw new IllegalArgumentException(Messages.text("backend.la.foto.deve.essere.in.formato.jpeg.png.o.webp"));
        }

        val dataUrl = String.format("data:%s;base64,%s", mediaType, Base64.getEncoder().encodeToString(photo));
        val map = client.transcribeMindMap(SYSTEM_PROMPT, List.of(
                Map.of("type", "image_url", "image_url", Map.of("url", dataUrl, "detail", "high"))
        ));
        if (map == null || map.getTitle() == null || map.getTitle().isBlank()
                || map.getNodes() == null || map.getNodes().isEmpty()) {
            throw new IllegalStateException(Messages.text("backend.nella.foto.non.e.stata.riconosciuta.una.mappa.leggibile"));
        }
        for (int i = 0; i < map.getNodes().size(); i++) {
            val node = map.getNodes().get(i);
            if (node == null || node.getText() == null || node.getText().isBlank()) {
                throw new IllegalStateException(Messages.text("backend.la.trascrizione.contiene.un.nodo.senza.testo"));
            }
            val parent = node.getParentId();
            if (parent != null && (parent < 0 || parent >= i)) {
                throw new IllegalStateException(Messages.text("backend.la.trascrizione.contiene.un.collegamento.non.valido"));
            }
        }
        return map;
    }
}
