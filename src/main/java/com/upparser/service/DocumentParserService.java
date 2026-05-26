package com.upparser.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.Model;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.upparser.dto.ParsedItineraryDto;
import com.upparser.exception.DocumentParsingException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.rtf.RTFEditorKit;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DocumentParserService {

    private static final Logger log = LoggerFactory.getLogger(DocumentParserService.class);

    private static final Set<String> SUPPORTED_EXTENSIONS =
            Set.of("pdf", "docx", "doc", "txt", "rtf");

    private static final Pattern MARKDOWN_CODE_BLOCK =
            Pattern.compile("```(?:json)?\\s*([\\s\\S]*?)```");

    private final AnthropicClient anthropicClient;
    private final ObjectMapper objectMapper;

    @Value("${anthropic.model:claude-opus-4-6}")
    private String model;

    @Value("${anthropic.max-tokens:4096}")
    private long maxTokens;

    public DocumentParserService(AnthropicClient anthropicClient, ObjectMapper objectMapper) {
        this.anthropicClient = anthropicClient;
        this.objectMapper = objectMapper;
    }

    public ParsedItineraryDto parseDocument(MultipartFile file) throws IOException {
        String text = extractText(file);
        return parseItinerary(text);
    }

    public String extractText(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank()) {
            throw new DocumentParsingException("File must have a valid name");
        }

        String extension = getExtension(filename).toLowerCase();
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new DocumentParsingException(
                    "Unsupported file type: ." + extension +
                    ". Supported types: " + String.join(", ", SUPPORTED_EXTENSIONS));
        }

        try (InputStream inputStream = file.getInputStream()) {
            return switch (extension) {
                case "pdf"  -> extractFromPdf(inputStream);
                case "docx" -> extractFromDocx(inputStream);
                case "doc"  -> extractFromDoc(inputStream);
                case "rtf"  -> extractFromRtf(inputStream);
                case "txt"  -> extractFromTxt(inputStream);
                default     -> throw new DocumentParsingException("Unsupported extension: " + extension);
            };
        } catch (DocumentParsingException e) {
            throw e;
        } catch (Exception e) {
            throw new DocumentParsingException("Failed to extract text from file: " + e.getMessage(), e);
        }
    }

    ParsedItineraryDto parseItinerary(String documentText) {
        String prompt = buildPrompt(documentText);
        String jsonResponse = callAnthropicApi(prompt);
        String cleanedJson = cleanJsonResponse(jsonResponse);

        try {
            return objectMapper.readValue(cleanedJson, ParsedItineraryDto.class);
        } catch (Exception e) {
            throw new DocumentParsingException(
                    "Failed to parse itinerary from Claude response: " + e.getMessage(), e);
        }
    }

    // Package-private to allow spy-based stubbing in unit tests
    String callAnthropicApi(String prompt) {
        log.debug("Calling Anthropic API to parse itinerary document");
        var response = anthropicClient.messages().create(
                MessageCreateParams.builder()
                        .model(Model.CLAUDE_OPUS_4_6)
                        .maxTokens(maxTokens)
                        .addUserMessage(prompt)
                        .build()
        );

        return response.content().stream()
                .flatMap(block -> block.text().stream())
                .map(textBlock -> textBlock.text())
                .reduce("", String::concat);
    }

    private String buildPrompt(String documentText) {
        return """
                You are a travel itinerary parser. Extract travel itinerary information from the \
                provided document text and return a valid JSON object. The JSON must strictly follow \
                this schema:

                {
                  "name": "string - descriptive name for this itinerary",
                  "tripLegs": [
                    {
                      "departureAirport": "string - airport name or IATA code",
                      "arrivalAirport": "string - airport name or IATA code",
                      "departureDate": "string - ISO 8601 format (YYYY-MM-DDTHH:MM:SS), use T00:00:00 if time unknown",
                      "arrivalDate": "string - ISO 8601 format (YYYY-MM-DDTHH:MM:SS), use T00:00:00 if time unknown",
                      "hotelAccommodation": {
                        "hotelName": "string or null if not mentioned",
                        "hotelAddress": "string or null if not mentioned",
                        "hotelPhone": "string or null if not mentioned"
                      }
                    }
                  ]
                }

                Rules:
                - Return ONLY the JSON object, no explanation or markdown formatting
                - Include every trip leg found in the document
                - Use null for any hotel fields not present in the document
                - Parse all dates to ISO 8601 (YYYY-MM-DDTHH:MM:SS)

                Document text:
                """ + documentText;
    }

    private String cleanJsonResponse(String response) {
        if (response == null || response.isBlank()) {
            throw new DocumentParsingException("Empty response from Anthropic API");
        }
        Matcher matcher = MARKDOWN_CODE_BLOCK.matcher(response);
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return response.trim();
    }

    private String extractFromPdf(InputStream is) throws IOException {
        try (PDDocument document = Loader.loadPDF(is.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    private String extractFromDocx(InputStream is) throws IOException {
        try (XWPFDocument document = new XWPFDocument(is);
             XWPFWordExtractor extractor = new XWPFWordExtractor(document)) {
            return extractor.getText();
        }
    }

    private String extractFromDoc(InputStream is) throws IOException {
        try (HWPFDocument document = new HWPFDocument(is);
             WordExtractor extractor = new WordExtractor(document)) {
            return extractor.getText();
        }
    }

    private String extractFromRtf(InputStream is) throws IOException {
        RTFEditorKit kit = new RTFEditorKit();
        Document doc = kit.createDefaultDocument();
        try {
            kit.read(is, doc, 0);
            return doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            throw new IOException("Failed to extract text from RTF document", e);
        }
    }

    private String extractFromTxt(InputStream is) throws IOException {
        return new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }

    private String getExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1);
    }
}
