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

import org.saidone.mindmaps.i18n.Messages;
import com.google.gson.Gson;
import lombok.RequiredArgsConstructor;
import lombok.val;
import org.saidone.mindmaps.dto.MindMapDto;
import org.saidone.mindmaps.dto.NodeDto;
import org.saidone.mindmaps.model.MapImage;
import org.saidone.mindmaps.repository.MapImageRepository;
import org.saidone.mindmaps.security.CurrentUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import java.util.zip.ZipEntry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.function.UnaryOperator;

import static org.springframework.http.HttpStatus.*;

@Service
@RequiredArgsConstructor
public class MapTransferService {
    public static final int MAX_FILE_BYTES = 100 * 1024 * 1024;
    private static final int MAX_IMAGE_BYTES = 25 * 1024 * 1024;
    private static final Gson JSON = new Gson();
    private final MindMapService maps;
    private final MapImageRepository images;
    private final MapImageFiles files;
    private final MapImageNormalizer normalizer;
    private final CurrentUserService users;
    private final PlatformTransactionManager transactions;

    public record Asset(String mediaType, String base64) {}
    public record Document(String format, int version, MindMapDto map, Map<String, Asset> images) {}

    public record ZipAsset(String mediaType, String path) {}
    public record ZipDocument(String format, int version, MindMapDto map, Map<String, ZipAsset> images) {}

    public byte[] exportZip(Long id) throws IOException {
        val map = maps.findMapWithNodes(id);
        val assets = new LinkedHashMap<String, ZipAsset>();
        val sources = new LinkedHashSet<String>();
        transformImages(map, source -> {
            if (source != null && source.startsWith("/images/")) sources.add(source);
            return source;
        });
        val output = new ByteArrayOutputStream();
        long total = 0;
        try (val zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
            for (val source : sources) {
                val image = images.findById(source.substring(8)).orElseThrow(() -> invalid(Messages.text("backend.image.saved.missing")));
                val resource = files.load(image.getFilePath());
                if (resource.contentLength() > MAX_IMAGE_BYTES) throw invalid(Messages.text("backend.image.tooLarge"));
                val data = resource.getInputStream();
                final byte[] bytes;
                try (data) { bytes = data.readNBytes(MAX_IMAGE_BYTES + 1); }
                if (bytes.length > MAX_IMAGE_BYTES) throw invalid(Messages.text("backend.image.tooLarge"));
                total += bytes.length;
                if (total > MAX_FILE_BYTES) throw invalid(Messages.text("backend.import.expanded.tooLarge"));
                val extension = switch (image.getMediaType()) {
                    case "image/jpeg" -> "jpg";
                    case "image/png" -> "png";
                    case "image/gif" -> "gif";
                    case "image/webp" -> "webp";
                    case "image/svg+xml" -> "svg";
                    default -> throw invalid(Messages.text("backend.image.format.unsupported"));
                };
                val path = String.format("images/image-%d.%s", assets.size() + 1, extension);
                assets.put(source, new ZipAsset(image.getMediaType(), path));
                writeEntry(zip, path, bytes);
            }
            val manifest = JSON.toJson(new ZipDocument("alice-mindmap", 2, map, assets)).getBytes(StandardCharsets.UTF_8);
            if (total + manifest.length > MAX_FILE_BYTES) throw invalid(Messages.text("backend.import.expanded.tooLarge"));
            writeEntry(zip, "map.json", manifest);
        }
        if (output.size() > MAX_FILE_BYTES) throw invalid(Messages.text("backend.transfer.tooLarge"));
        return output.toByteArray();
    }

    private static void writeEntry(ZipOutputStream zip, String path, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(bytes);
        zip.closeEntry();
    }

    private Map<String, byte[]> readArchive(byte[] data) {
        val entries = new LinkedHashMap<String, byte[]>();
        int total = 0;
        try (val zip = new ZipInputStream(new ByteArrayInputStream(data), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                val name = entry.getName();
                if (entry.isDirectory() && "images/".equals(name)) continue;
                if (entries.size() >= 10001 || entries.containsKey(name)
                        || !("map.json".equals(name) || name.matches("images/[a-zA-Z0-9_-]+\\.[a-zA-Z0-9]+"))) {
                    throw invalid(Messages.text("backend.import.paths.invalid"));
                }
                val limit = Math.min("map.json".equals(name) ? MAX_FILE_BYTES : MAX_IMAGE_BYTES, MAX_FILE_BYTES - total);
                val bytes = zip.readNBytes(limit + 1);
                if (bytes.length > limit) throw invalid(Messages.text("backend.import.archive.tooLarge"));
                total += bytes.length;
                entries.put(name, bytes);
                zip.closeEntry();
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw invalid(Messages.text("backend.import.zip.invalid"));
        }
        if (!entries.containsKey("map.json")) throw invalid(Messages.text("backend.import.manifest.missing"));
        return entries;
    }

    public byte[] exportMap(Long id) {
        val map = maps.findMapWithNodes(id);
        val assets = new LinkedHashMap<String, Asset>();
        val size = new long[]{0};
        transformImages(map, source -> {
            if (source == null || !source.startsWith("/images/")) return source;
            if (!assets.containsKey(source)) {
                val image = images.findById(source.substring(8)).orElseThrow(() -> invalid(Messages.text("backend.image.saved.missing")));
                try {
                    val resource = files.load(image.getFilePath());
                    if (resource.contentLength() > MAX_IMAGE_BYTES) throw invalid(Messages.text("backend.image.tooLarge"));
                    val data = resource.getContentAsByteArray();
                    size[0] += ((long) data.length + 2) / 3 * 4;
                    if (size[0] > MAX_FILE_BYTES) throw invalid(Messages.text("backend.export.assets.tooLarge"));
                    assets.put(source, new Asset(image.getMediaType(), Base64.getEncoder().encodeToString(data)));
                } catch (IOException ex) {
                    throw new ResponseStatusException(INTERNAL_SERVER_ERROR, Messages.text("backend.image.read.failed"), ex);
                }
            }
            return source;
        });
        val data = JSON.toJson(new Document("alice-mindmap", 1, map, assets)).getBytes(StandardCharsets.UTF_8);
        if (data.length > MAX_FILE_BYTES) throw invalid(Messages.text("backend.transfer.tooLarge"));
        return data;
    }

    public Long importMap(byte[] data) {
        if (data.length > MAX_FILE_BYTES) throw invalid(Messages.text("backend.transfer.tooLarge"));
        val archive = data.length >= 2 && data[0] == 'P' && data[1] == 'K' ? readArchive(data) : Map.<String, byte[]>of();
        val parsed = parseDocument(data, archive);
        val document = parsed.document();
        if (document == null || !"alice-mindmap".equals(document.format()) || document.version() != 1
                || document.map() == null || document.images() == null) throw invalid(Messages.text("backend.import.version.unsupported"));
        val map = document.map();
        validate(map);
        if (document.images().size() > 10000) throw invalid(Messages.text("backend.import.images.tooMany"));
        val prepared = prepareImages(map, document, parsed.zipDocument(), archive);
        return storeImportedMap(map, prepared);
    }

    private record ParsedDocument(Document document, ZipDocument zipDocument) {}

    private static ParsedDocument parseDocument(byte[] data, Map<String, byte[]> archive) {
        final Document document;
        final ZipDocument zipDocument;
        try {
            if (archive.isEmpty()) {
                document = JSON.fromJson(new String(data, StandardCharsets.UTF_8), Document.class);
                zipDocument = null;
            } else {
                zipDocument = JSON.fromJson(new String(archive.get("map.json"), StandardCharsets.UTF_8), ZipDocument.class);
                if (zipDocument == null || zipDocument.version() != 2 || zipDocument.images() == null || zipDocument.images().size() > 10000) throw invalid(Messages.text("backend.import.zip.unsupported"));
                document = new Document(zipDocument.format(), 1, zipDocument.map(), Map.of());
            }
        } catch (RuntimeException ex) {
            throw invalid(Messages.text("backend.import.map.invalid"));
        }
        return new ParsedDocument(document, zipDocument);
    }

    private Map<String, ImageDownloadService.Download> prepareImages(MindMapDto map, Document document,
                                                                    ZipDocument zipDocument, Map<String, byte[]> archive) {
        val prepared = new LinkedHashMap<String, ImageDownloadService.Download>();
        transformImages(map, source -> {
            if (source == null || prepared.containsKey(source)) return source;
            if (source.startsWith("/images/")) {
                prepared.put(source, readImportedImage(source, document, zipDocument, archive));
            } else if (source.startsWith("data:")) {
                val separator = source.indexOf(";base64,");
                if (separator < 0) throw invalid(Messages.text("backend.image.embedded.invalid"));
                prepared.put(source, decode(source.substring(5, separator), source.substring(separator + 8)));
            } else if (!source.matches("https?://[^\\s]+")) {
                throw invalid(Messages.text("backend.image.url.invalid"));
            }
            return source;
        });
        return prepared;
    }

    private ImageDownloadService.Download readImportedImage(String source, Document document,
                                                            ZipDocument zipDocument, Map<String, byte[]> archive) {
        if (zipDocument != null) {
            val asset = zipDocument.images().get(source);
            if (asset == null || asset.path() == null || !asset.path().startsWith("images/")
                    || !archive.containsKey(asset.path())) throw invalid(Messages.text("backend.import.image.missing"));
            return normalize(asset.mediaType(), archive.get(asset.path()));
        }
        val asset = document.images().get(source);
        if (asset == null || asset.mediaType() == null || asset.base64() == null) {
            throw invalid(Messages.text("backend.import.image.missing"));
        }
        return decode(asset.mediaType(), asset.base64());
    }

    private Long storeImportedMap(MindMapDto map, Map<String, ImageDownloadService.Download> prepared) {
        val owner = users.getCurrentUser();
        val written = new ArrayList<String>();
        try {
            val references = new HashMap<String, String>();
            val metadata = new ArrayList<MapImage>();
            for (val entry : prepared.entrySet()) {
                val image = new MapImage();
                image.setId(UUID.randomUUID().toString());
                image.setOwnerId(owner.getId());
                image.setMediaType(entry.getValue().mediaType());
                image.setFilePath(files.write(image.getId(), entry.getValue().data(), image.getMediaType()));
                written.add(image.getFilePath());
                metadata.add(image);
                references.put(entry.getKey(), String.format("/images/%s", image.getId()));
            }
            transformImages(map, source -> references.getOrDefault(source, source));
            return new TransactionTemplate(transactions).execute(status -> {
                images.saveAll(metadata);
                return maps.importMap(map);
            });
        } catch (RuntimeException ex) {
            for (val path : written) {
                try { Files.deleteIfExists(files.resolve(path)); }
                catch (IOException cleanup) { ex.addSuppressed(cleanup); }
            }
            throw ex;
        }
    }

    private ImageDownloadService.Download decode(String mediaType, String encoded) {
        if (encoded.length() > (MAX_IMAGE_BYTES + 2L) / 3 * 4) throw invalid(Messages.text("backend.image.tooLarge"));
        final byte[] data;
        try { data = Base64.getDecoder().decode(encoded); }
        catch (IllegalArgumentException _) { throw invalid(Messages.text("backend.image.embedded.invalid")); }
        return normalize(mediaType, data);
    }

    private ImageDownloadService.Download normalize(String mediaType, byte[] data) {
        if (data.length > MAX_IMAGE_BYTES) throw invalid(Messages.text("backend.image.tooLarge"));
        if (mediaType == null || !Set.of("image/jpeg", "image/png", "image/gif", "image/webp", "image/svg+xml").contains(mediaType)) throw invalid(Messages.text("backend.image.format.unsupported"));
        return normalizer.normalize(new ImageDownloadService.Download(data, mediaType));
    }

    private void validate(MindMapDto map) {
        if (map.getTitle() == null || map.getTitle().isBlank() || map.getTitle().length() > 280
                || map.getNodes() == null || map.getNodes().isEmpty() || map.getNodes().size() > 1000) throw invalid(Messages.text("backend.import.structure.invalid"));
        if (map.getPrizes() != null && (map.getPrizes().size() != 5
                || map.getPrizes().stream().anyMatch(prize -> prize == null || prize.isBlank() || prize.length() > 120))) throw invalid(Messages.text("backend.prizes.invalid"));
        val nodesById = new HashMap<Long, NodeDto>();
        int roots = 0;
        for (val node : map.getNodes()) {
            validateNodeData(node, nodesById);
            validateNodeProperties(node);
            if (node.getParentId() == null) roots++;
        }
        if (roots != 1) throw invalid(Messages.text("backend.map.root.single"));
        for (val node : map.getNodes()) validateNodeAncestry(node, nodesById);
    }

    private static void validateNodeData(NodeDto node, Map<Long, NodeDto> nodesById) {
        if (node == null || node.getId() == null || nodesById.putIfAbsent(node.getId(), node) != null || node.getText() == null || node.getText().length() > 2000
                || node.getX() == null || node.getY() == null || Math.abs((long) node.getX()) > 1000000 || Math.abs((long) node.getY()) > 1000000
                || node.getImageCandidates() != null && node.getImageCandidates().size() > 9) throw invalid(Messages.text("backend.node.data.invalid"));
    }

    private static void validateNodeProperties(NodeDto node) {
        if (node.getFontSize() == null || node.getFontSize() < 8 || node.getFontSize() > 120
                || node.getColor() == null || node.getColor().length() > 100
                || node.getShape() == null || node.getShape().length() > 50
                || node.getBranchColor() == null || node.getBranchColor().length() > 100
                || node.getBranchStyle() == null || node.getBranchStyle().length() > 50
                || tooLong(node.getDescription(), 2000) || tooLong(node.getHint(), 280)
                || tooLong(node.getHint2(), 280) || tooLong(node.getHint3(), 280)
                || tooLong(node.getBranchText(), 2000) || tooLong(node.getEmoji(), 100)
                || tooLong(node.getTextColor(), 100)
                || invalidSize(node.getNodeWidth()) || invalidSize(node.getNodeHeight())
                || invalidSize(node.getImageWidth()) || invalidSize(node.getImageHeight())) throw invalid(Messages.text("backend.node.data.invalid"));
    }

    private static void validateNodeAncestry(NodeDto node, Map<Long, NodeDto> nodesById) {
        val visited = new HashSet<Long>();
        var current = node;
        while (current != null) {
            if (!visited.add(current.getId())) throw invalid(Messages.text("backend.map.cycle"));
            val parent = current.getParentId();
            if (parent != null && !nodesById.containsKey(parent)) throw invalid(Messages.text("backend.node.parent.missing"));
            current = nodesById.get(parent);
        }
    }

    private static boolean tooLong(String value, int limit) {
        return value != null && value.length() > limit;
    }

    private static boolean invalidSize(Integer size) {
        return size != null && (size < 1 || size > 1000);
    }

    private static void transformImages(MindMapDto map, UnaryOperator<String> transform) {
        for (val node : map.getNodes()) {
            node.setImageUri(transform.apply(node.getImageUri()));
            if (node.getImageCandidates() != null) node.setImageCandidates(node.getImageCandidates().stream().map(transform).toList());
        }
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(BAD_REQUEST, message);
    }
}
