package com.upparser.service;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.services.blocking.MessageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.upparser.dto.ParsedItineraryDto;
import com.upparser.exception.DocumentParsingException;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentParserServiceTest {

    @Mock
    private AnthropicClient anthropicClient;

    @Mock
    private MessageService messageService;

    private ObjectMapper objectMapper;
    private DocumentParserService service;
    private DocumentParserService serviceSpy;

    private static final String VALID_JSON_RESPONSE = """
            {
              "name": "NYC to London Business Trip",
              "tripLegs": [
                {
                  "departureAirport": "JFK",
                  "arrivalAirport": "LHR",
                  "departureDate": "2024-06-15T08:00:00",
                  "arrivalDate": "2024-06-15T20:00:00",
                  "hotelAccommodation": {
                    "hotelName": "The Savoy",
                    "hotelAddress": "Strand, London WC2R 0EU",
                    "hotelPhone": "+44 20 7836 4343"
                  }
                }
              ]
            }
            """;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        service = new DocumentParserService(anthropicClient, objectMapper);
        serviceSpy = spy(service);
    }

    // -----------------------------------------------------------------------
    // callAnthropicApi tests
    // -----------------------------------------------------------------------

    @Test
    void callAnthropicApi_returnsTextFromResponse() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper mapper =
                new com.fasterxml.jackson.databind.ObjectMapper();
        String json = """
                {
                  "id": "msg-test",
                  "type": "message",
                  "role": "assistant",
                  "content": [{"type": "text", "text": "hello from claude", "citations": []}],
                  "model": "claude-opus-4-6",
                  "stop_reason": "end_turn",
                  "usage": {
                    "input_tokens": 10,
                    "output_tokens": 5,
                    "cache_creation_input_tokens": 0,
                    "cache_read_input_tokens": 0,
                    "cache_creation": {
                      "ephemeral_1h_input_tokens": 0,
                      "ephemeral_5m_input_tokens": 0
                    }
                  }
                }
                """;
        Message message = mapper.readValue(json, Message.class);

        when(anthropicClient.messages()).thenReturn(messageService);
        when(messageService.create(any(MessageCreateParams.class))).thenReturn(message);

        String result = service.callAnthropicApi("test prompt");

        assertThat(result).isEqualTo("hello from claude");
    }

    @Test
    void callAnthropicApi_emptyContent_returnsEmptyString() throws Exception {
        com.fasterxml.jackson.databind.ObjectMapper mapper =
                new com.fasterxml.jackson.databind.ObjectMapper();
        String json = """
                {
                  "id": "msg-empty",
                  "type": "message",
                  "role": "assistant",
                  "content": [],
                  "model": "claude-opus-4-6",
                  "stop_reason": "end_turn",
                  "usage": {
                    "input_tokens": 10,
                    "output_tokens": 0,
                    "cache_creation_input_tokens": 0,
                    "cache_read_input_tokens": 0,
                    "cache_creation": {
                      "ephemeral_1h_input_tokens": 0,
                      "ephemeral_5m_input_tokens": 0
                    }
                  }
                }
                """;
        Message message = mapper.readValue(json, Message.class);

        when(anthropicClient.messages()).thenReturn(messageService);
        when(messageService.create(any(MessageCreateParams.class))).thenReturn(message);

        String result = service.callAnthropicApi("test prompt");

        assertThat(result).isEmpty();
    }

    // -----------------------------------------------------------------------
    // extractText tests
    // -----------------------------------------------------------------------

    @Test
    void extractText_txtFile_returnsContent() throws IOException {
        String content = "Flight JFK to LHR on June 15, 2024";
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.txt", "text/plain",
                content.getBytes(StandardCharsets.UTF_8));

        String extracted = service.extractText(file);

        assertThat(extracted).contains("Flight JFK to LHR");
    }

    @Test
    void extractText_docxFile_returnsContent() throws IOException {
        byte[] docxBytes = createDocxBytes("Business trip to London departing June 15");
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes);

        String extracted = service.extractText(file);

        assertThat(extracted).contains("Business trip to London");
    }

    @Test
    void extractText_pdfFile_returnsContent() throws IOException {
        byte[] pdfBytes = createPdfBytes("Flight JFK to LHR");
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.pdf", "application/pdf", pdfBytes);

        String extracted = service.extractText(file);

        assertThat(extracted).contains("Flight JFK to LHR");
    }

    @Test
    void extractText_rtfFile_returnsContent() throws IOException {
        byte[] rtfBytes = "{\\rtf1\\ansi Flight JFK to LHR\\par}"
                .getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.rtf", "application/rtf", rtfBytes);

        String extracted = service.extractText(file);

        assertThat(extracted).isNotBlank();
    }

    @Test
    void extractText_docFileWithInvalidContent_throwsDocumentParsingException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.doc", "application/msword",
                "not-a-valid-doc-binary".getBytes());

        assertThatThrownBy(() -> service.extractText(file))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("Failed to extract text from file");
    }

    @Test
    void extractText_unsupportedType_throwsDocumentParsingException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary.xlsx", "application/vnd.ms-excel",
                "data".getBytes());

        assertThatThrownBy(() -> service.extractText(file))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void extractText_noExtension_throwsDocumentParsingException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "itinerary", "text/plain",
                "data".getBytes());

        assertThatThrownBy(() -> service.extractText(file))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("Unsupported file type");
    }

    @Test
    void extractText_nullFilename_throwsDocumentParsingException() {
        MockMultipartFile file = new MockMultipartFile(
                "file", null, "text/plain",
                "data".getBytes());

        assertThatThrownBy(() -> service.extractText(file))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("valid name");
    }

    // -----------------------------------------------------------------------
    // parseItinerary tests (Claude API stubbed via spy)
    // -----------------------------------------------------------------------

    @Test
    void parseItinerary_validJsonResponse_returnsParsedDto() {
        doReturn(VALID_JSON_RESPONSE).when(serviceSpy).callAnthropicApi(anyString());

        ParsedItineraryDto result = serviceSpy.parseItinerary("some document text");

        assertThat(result.getName()).isEqualTo("NYC to London Business Trip");
        assertThat(result.getTripLegs()).hasSize(1);

        ParsedItineraryDto.ParsedTripLegDto leg = result.getTripLegs().get(0);
        assertThat(leg.getDepartureAirport()).isEqualTo("JFK");
        assertThat(leg.getArrivalAirport()).isEqualTo("LHR");
        assertThat(leg.getDepartureDate()).isEqualTo("2024-06-15T08:00:00");
        assertThat(leg.getHotelAccommodation().getHotelName()).isEqualTo("The Savoy");
    }

    @Test
    void parseItinerary_jsonInMarkdownCodeBlock_stripsBlockAndParses() {
        String markdownWrapped = "```json\n" + VALID_JSON_RESPONSE + "\n```";
        doReturn(markdownWrapped).when(serviceSpy).callAnthropicApi(anyString());

        ParsedItineraryDto result = serviceSpy.parseItinerary("some text");

        assertThat(result.getName()).isEqualTo("NYC to London Business Trip");
    }

    @Test
    void parseItinerary_emptyApiResponse_throwsDocumentParsingException() {
        doReturn("").when(serviceSpy).callAnthropicApi(anyString());

        assertThatThrownBy(() -> serviceSpy.parseItinerary("some text"))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("Empty response");
    }

    @Test
    void parseItinerary_invalidJsonResponse_throwsDocumentParsingException() {
        doReturn("not-valid-json").when(serviceSpy).callAnthropicApi(anyString());

        assertThatThrownBy(() -> serviceSpy.parseItinerary("some text"))
                .isInstanceOf(DocumentParsingException.class)
                .hasMessageContaining("Failed to parse itinerary");
    }

    // -----------------------------------------------------------------------
    // parseDocument integration (extract + parse, both stubbed)
    // -----------------------------------------------------------------------

    @Test
    void parseDocument_txtFile_delegatesCorrectly() throws IOException {
        doReturn(VALID_JSON_RESPONSE).when(serviceSpy).callAnthropicApi(anyString());

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain",
                "Flight JFK to LHR on June 15".getBytes(StandardCharsets.UTF_8));

        ParsedItineraryDto result = serviceSpy.parseDocument(file);

        assertThat(result).isNotNull();
        assertThat(result.getTripLegs()).hasSize(1);
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private byte[] createDocxBytes(String text) throws IOException {
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = doc.createParagraph();
            paragraph.createRun().setText(text);
            doc.write(out);
            return out.toByteArray();
        }
    }

    /**
     * Builds a minimal valid PDF without using PDFBox's high-level write API.
     * PDFBox triggers macOS system TrueType font loading (which may raise an
     * EOFException on malformed GSUB tables) when it resolves glyph metrics
     * while writing text.  By hand-crafting the bytes we skip font loading
     * entirely on the write side.  PDFTextStripper can still extract the text
     * on the read side: for a standard Type1/Helvetica font without an explicit
     * Encoding entry, PDFBox falls back to WinAnsiEncoding, which maps all
     * plain ASCII code points correctly.
     *
     * <p>Note: {@code \n} is used deliberately throughout this method instead of
     * {@code %n}.  PDF cross-reference table entries must be exactly 20 bytes
     * (ISO 32000 §7.5.4); a platform-native line separator would make each entry
     * 21 bytes on Windows, corrupting every byte offset in the xref table.  The
     * final {@code getBytes(US_ASCII)} call encodes the complete PDF as a fixed
     * byte stream regardless of the host platform.
     */
    @SuppressWarnings("java:S3457") // \n is intentional — PDF xref entries require an exact 20-byte length
    private byte[] createPdfBytes(String text) {
        String content = "BT /F1 12 Tf 50 700 Td (" + text + ") Tj ET";

        StringBuilder sb = new StringBuilder();
        sb.append("%PDF-1.4\n");
        int off1 = sb.length();
        sb.append("1 0 obj\n<</Type /Catalog /Pages 2 0 R>>\nendobj\n");
        int off2 = sb.length();
        sb.append("2 0 obj\n<</Type /Pages /Kids [3 0 R] /Count 1>>\nendobj\n");
        int off3 = sb.length();
        sb.append("3 0 obj\n<</Type /Page /Parent 2 0 R /MediaBox [0 0 612 792]")
          .append(" /Contents 4 0 R /Resources <</Font <</F1 5 0 R>>>>>>\nendobj\n");
        int off4 = sb.length();
        sb.append("4 0 obj\n<</Length ").append(content.length()).append(">>\n")
          .append("stream\n").append(content).append("\nendstream\nendobj\n");
        int off5 = sb.length();
        sb.append("5 0 obj\n<</Type /Font /Subtype /Type1 /BaseFont /Helvetica>>\nendobj\n");
        int xrefPos = sb.length();
        sb.append("xref\n0 6\n")
          .append("0000000000 65535 f \n")
          .append(String.format("%010d 00000 n \n", off1))
          .append(String.format("%010d 00000 n \n", off2))
          .append(String.format("%010d 00000 n \n", off3))
          .append(String.format("%010d 00000 n \n", off4))
          .append(String.format("%010d 00000 n \n", off5))
          .append("trailer\n<</Size 6 /Root 1 0 R>>\nstartxref\n")
          .append(xrefPos).append("\n%%EOF\n");

        return sb.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
