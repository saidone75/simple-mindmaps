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
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.PNGTranscoder;
import org.apache.batik.bridge.*;
import org.apache.batik.util.ParsedURL;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE;
import java.util.regex.Pattern;

@Slf4j
@Component
public class MindMapExportRenderer {

    private static final String APP_CSS_RESOURCE = "static/css/app.css";
    private static final Set<String> SUPPORTED_PDF_FORMATS = Set.of("a4", "a3", "letter", "legal");
    private static final Pattern CSS_VARIABLE_PATTERN = Pattern.compile("var\\(\\s*+--([A-Za-z0-9_-]++)\\s*+(?:,([^)]*+))?\\)");
    private static final Pattern CSS_VARIABLE_DECLARATION_PATTERN = Pattern.compile("(?<![A-Za-z0-9_-])--([A-Za-z0-9_-]++)\\s*+:([^;]++);");

    private final Map<String, String> exportCssVariables;
    private final ImageDownloadService downloads;
    private final MapImageNormalizer normalizer;
    private static final int MAX_SVG_BYTES = 25 * 1024 * 1024;
    private static final long MAX_EXPORT_PIXELS = 40_000_000;
    private static final int MAX_EXPORT_SIDE = 16_384;

    public MindMapExportRenderer(ImageDownloadService downloads, MapImageNormalizer normalizer) {
        this.downloads = downloads;
        this.normalizer = normalizer;
        this.exportCssVariables = loadCssVariables();
    }

    public byte[] renderSvgPng(String svg) throws TranscoderException, IOException {
        if (!StringUtils.hasText(svg)) {
            throw new IllegalArgumentException("SVG payload is required for PNG export");
        }

        if (svg.length() > MAX_SVG_BYTES) throw new ResponseStatusException(PAYLOAD_TOO_LARGE, Messages.text("backend.lesportazione.svg.supera.il.limite.di.25.mb"));
        val exportSafeSvg = replaceCssVariables(svg);
        val document = parseExportSvg(exportSafeSvg);
        val allowedImages = prepareExportImages(document);

        try (val output = new ByteArrayOutputStream()) {
            val transcoderInput = new TranscoderInput(document);
            val transcoderOutput = new TranscoderOutput(output);
            val transcoder = new PNGTranscoder() {
                @Override
                protected void setImageSize(float docWidth, float docHeight) {
                    super.setImageSize(docWidth, docHeight);
                    if (!Float.isFinite(width) || !Float.isFinite(height) || width <= 0 || height <= 0
                            || width > MAX_EXPORT_SIDE || height > MAX_EXPORT_SIDE
                            || Math.ceil(width) * Math.ceil(height) > MAX_EXPORT_PIXELS) {
                        throw new ResponseStatusException(PAYLOAD_TOO_LARGE, Messages.text("backend.la.mappa.e.troppo.grande.per.lesportazione.massimo.40.milioni.di"));
                    }
                }

                @Override
                protected UserAgent createUserAgent() {
                    return new SVGAbstractTranscoderUserAgent() {
                        @Override
                        public ScriptSecurity getScriptSecurity(String type, ParsedURL script, ParsedURL doc) {
                            return new NoLoadScriptSecurity(type);
                        }

                        @Override
                        public ExternalResourceSecurity getExternalResourceSecurity(ParsedURL resource, ParsedURL doc) {
                            if (resource != null && allowedImages.contains(resource.toString())) {
                                return new EmbededExternalResourceSecurity(resource);
                            }
                            return new NoLoadExternalResourceSecurity();
                        }
                    };
                }
            };
            transcoder.addTranscodingHint(org.apache.batik.transcoder.SVGAbstractTranscoder.KEY_EXECUTE_ONLOAD, false);
            transcoder.transcode(transcoderInput, transcoderOutput);
            return output.toByteArray();
        }
    }

    private Document parseExportSvg(String svg) {
        try {
            val bytes = svg.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_SVG_BYTES) throw new ResponseStatusException(PAYLOAD_TOO_LARGE, Messages.text("backend.lesportazione.svg.supera.il.limite.di.25.mb"));
            val factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            val document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
            val root = document.getDocumentElement();
            if (!"svg".equals(root.getLocalName()) || !"http://www.w3.org/2000/svg".equals(root.getNamespaceURI())
                    || document.getElementsByTagName("*").getLength() > 20000) {
                throw new ResponseStatusException(BAD_REQUEST, Messages.text("backend.documento.svg.non.valido.o.troppo.complesso"));
            }
            return document;
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(BAD_REQUEST, Messages.text("backend.documento.svg.non.valido.o.contenente.definizioni.xml.non.consent"), ex);
        }
    }

    private Set<String> prepareExportImages(Document document) {
        val images = document.getElementsByTagNameNS("http://www.w3.org/2000/svg", "image");
        if (images.getLength() > 1000) throw new ResponseStatusException(BAD_REQUEST, Messages.text("backend.troppe.immagini.nellesportazione"));
        val prepared = new HashMap<String, String>();
        long totalBytes = 0;
        for (int i = 0; i < images.getLength(); i++) {
            val image = (org.w3c.dom.Element) images.item(i);
            val href = image.hasAttribute("href") ? image.getAttribute("href")
                    : image.getAttributeNS("http://www.w3.org/1999/xlink", "href");
            if (href.isBlank()) continue;
            var safe = prepared.get(href);
            if (safe == null) {
                val source = exportImageSource(href);
                val normalized = normalizer.normalize(source);
                totalBytes += normalized.data().length;
                if (totalBytes > MAX_SVG_BYTES) throw new ResponseStatusException(PAYLOAD_TOO_LARGE, Messages.text("backend.le.immagini.esportate.superano.il.limite.di.25.mb"));
                safe = String.format("data:%s;base64,%s", normalized.mediaType(), java.util.Base64.getEncoder().encodeToString(normalized.data()));
                prepared.put(href, safe);
            }
            image.setAttribute("href", safe);
            image.setAttributeNS("http://www.w3.org/1999/xlink", "xlink:href", safe);
        }
        return new java.util.HashSet<>(prepared.values());
    }

    private ImageDownloadService.Download exportImageSource(String href) {
        if (href.startsWith("https://") || href.startsWith("http://")) return downloads.download(href);
        val separator = href.indexOf(',');
        if (separator <= 0 || !href.substring(0, separator).matches("data:image/(png|jpeg|gif|webp|svg\\+xml);base64")) {
            throw new ResponseStatusException(BAD_REQUEST, Messages.text("backend.riferimento.immagine.non.consentito.nellesportazione"));
        }
        try {
            return new ImageDownloadService.Download(java.util.Base64.getDecoder().decode(href.substring(separator + 1)),
                    href.substring(5, separator - 7));
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(BAD_REQUEST, Messages.text("backend.immagine.incorporata.non.valida"), ex);
        }
    }

    public byte[] renderSvgPdf(String svg, String format) throws TranscoderException, IOException {
        val pngBytes = renderSvgPng(svg);
        val image = ImageIO.read(new ByteArrayInputStream(pngBytes));
        if (image == null) {
            throw new IllegalStateException("Unable to decode generated PNG for PDF export");
        }

        val pageSize = resolvePageSize(normalizePdfFormat(format));

        try (val document = new PDDocument(); val pdfOutput = new ByteArrayOutputStream()) {
            val page = new PDPage(pageSize);
            document.addPage(page);

            val pdImage = LosslessFactory.createFromImage(document, image);
            drawCenteredImage(document, page, pdImage, image);

            document.save(pdfOutput);
            return pdfOutput.toByteArray();
        }
    }

    String replaceCssVariables(String svg) {
        return replaceCssVariables(svg, exportCssVariables, 0);
    }

    private static String replaceCssVariables(String value, Map<String, String> cssVariables, int depth) {
        if (!StringUtils.hasText(value) || depth > 10) {
            return value;
        }

        val matcher = CSS_VARIABLE_PATTERN.matcher(value);
        val result = new StringBuilder();
        while (matcher.find()) {
            val variableName = matcher.group(1);
            val fallback = matcher.group(2);
            var replacement = cssVariables.get(variableName);
            if (!StringUtils.hasText(replacement)) {
                replacement = StringUtils.hasText(fallback) ? fallback.trim() : "#000000";
            }
            matcher.appendReplacement(result, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);

        val replaced = result.toString();
        return CSS_VARIABLE_PATTERN.matcher(replaced).find()
                ? replaceCssVariables(replaced, cssVariables, depth + 1)
                : replaced;
    }

    public String normalizePdfFormat(String rawFormat) {
        if (!StringUtils.hasText(rawFormat)) {
            return "a4";
        }
        val normalized = rawFormat.trim().toLowerCase(Locale.ROOT);
        return SUPPORTED_PDF_FORMATS.contains(normalized) ? normalized : "a4";
    }

    private Map<String, String> loadCssVariables() {
        try {
            val css = new ClassPathResource(APP_CSS_RESOURCE).getContentAsString(StandardCharsets.UTF_8);
            return resolveCssVariableDeclarations(css);
        } catch (IOException exception) {
            log.warn("Unable to load CSS variables for SVG export from {}", APP_CSS_RESOURCE, exception);
            return Map.of();
        }
    }

    private static Map<String, String> resolveCssVariableDeclarations(String css) {
        val rawVariables = new HashMap<String, String>();
        val matcher = CSS_VARIABLE_DECLARATION_PATTERN.matcher(css);
        while (matcher.find()) {
            rawVariables.put(matcher.group(1), matcher.group(2).trim());
        }

        val resolvedVariables = new HashMap<String, String>();
        for (val entry : rawVariables.entrySet()) {
            resolvedVariables.put(entry.getKey(), replaceCssVariables(entry.getValue(), rawVariables, 0));
        }
        return Map.copyOf(resolvedVariables);
    }

    private PDRectangle resolvePageSize(String format) {
        return switch (format) {
            case "a3" -> PDRectangle.A3;
            case "letter" -> PDRectangle.LETTER;
            case "legal" -> PDRectangle.LEGAL;
            default -> PDRectangle.A4;
        };
    }

    private void drawCenteredImage(PDDocument document, PDPage page, PDImageXObject pdImage, BufferedImage image) throws IOException {
        val pageWidth = page.getMediaBox().getWidth();
        val pageHeight = page.getMediaBox().getHeight();

        val imageWidth = (float) image.getWidth();
        val imageHeight = (float) image.getHeight();

        val scale = Math.min(pageWidth / imageWidth, pageHeight / imageHeight);
        val drawWidth = imageWidth * scale;
        val drawHeight = imageHeight * scale;

        val offsetX = (pageWidth - drawWidth) / 2;
        val offsetY = (pageHeight - drawHeight) / 2;

        try (val content = new PDPageContentStream(document, page)) {
            content.drawImage(pdImage, offsetX, offsetY, drawWidth, drawHeight);
        }
    }

}
