package com.upparser.controller;

import com.upparser.dto.ParsedItineraryDto;
import com.upparser.repository.ItineraryRepository;
import com.upparser.service.DocumentParserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.ResourceInUseException;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full-stack integration tests. Requires DynamoDB local running on the endpoint
 * configured by the DYNAMODB_ENDPOINT environment variable (defaults to http://localhost:8000).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItineraryControllerIntegrationTest {

    private static final String ENDPOINT =
            System.getenv().getOrDefault("DYNAMODB_ENDPOINT", "http://localhost:8000");

    @DynamicPropertySource
    static void overrideDynamoDbEndpoint(DynamicPropertyRegistry registry) {
        registry.add("aws.dynamodb.endpoint", () -> ENDPOINT);
    }

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DocumentParserService documentParserService;

    private DynamoDbClient dynamoDbClient;

    @BeforeAll
    void createTable() {
        dynamoDbClient = DynamoDbClient.builder()
                .endpointOverride(URI.create(ENDPOINT))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("dummy", "dummy")))
                .region(Region.of("us-east-1"))
                .build();

        try {
            dynamoDbClient.createTable(CreateTableRequest.builder()
                    .tableName(ItineraryRepository.TABLE_NAME)
                    .keySchema(
                            KeySchemaElement.builder().attributeName("userEmail")
                                    .keyType(KeyType.HASH).build(),
                            KeySchemaElement.builder().attributeName("id")
                                    .keyType(KeyType.RANGE).build()
                    )
                    .attributeDefinitions(
                            AttributeDefinition.builder().attributeName("userEmail")
                                    .attributeType(ScalarAttributeType.S).build(),
                            AttributeDefinition.builder().attributeName("id")
                                    .attributeType(ScalarAttributeType.S).build()
                    )
                    .billingMode(BillingMode.PAY_PER_REQUEST)
                    .build());
        } catch (ResourceInUseException ignored) {
            // table already exists — that's fine
        }
    }

    @BeforeEach
    void clearTable() {
        dynamoDbClient.scan(ScanRequest.builder()
                .tableName(ItineraryRepository.TABLE_NAME)
                .build()
        ).items().forEach(item -> {
            Map<String, AttributeValue> key = Map.of(
                    "userEmail", item.get("userEmail"),
                    "id", item.get("id")
            );
            dynamoDbClient.deleteItem(r -> r
                    .tableName(ItineraryRepository.TABLE_NAME)
                    .key(key));
        });
    }

    // -----------------------------------------------------------------------
    // POST /api/itineraries
    // -----------------------------------------------------------------------

    @Test
    void createItinerary_fullStack_persistsAndReturns201() throws Exception {
        when(documentParserService.parseDocument(any())).thenReturn(buildParsedDto(
                "NYC to London Business Trip", "2024-06-15T08:00:00"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "fullstack@example.com"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("NYC to London Business Trip")))
                .andExpect(jsonPath("$.userEmail", is("fullstack@example.com")))
                .andExpect(jsonPath("$.tripLegs", hasSize(1)))
                .andExpect(jsonPath("$.tripLegs[0].departureAirport", is("JFK")))
                .andExpect(jsonPath("$.tripLegs[0].arrivalAirport", is("LHR")))
                .andExpect(jsonPath("$.tripLegs[0].hotelAccommodation.hotelName", is("The Savoy")));
    }

    @Test
    void createItinerary_missingEmailParam_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries").file(file))
                .andExpect(status().isBadRequest());
    }

    // -----------------------------------------------------------------------
    // GET /api/itineraries
    // -----------------------------------------------------------------------

    @Test
    void getItineraries_afterCreating_returnsPersistedItinerary() throws Exception {
        String email = "persist-read@example.com";
        when(documentParserService.parseDocument(any())).thenReturn(buildParsedDto(
                "My Trip", "2024-06-15T08:00:00"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", email))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/itineraries").param("email", email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].userEmail", is(email)))
                .andExpect(jsonPath("$[0].name", is("My Trip")))
                .andExpect(jsonPath("$[0].tripLegs", hasSize(1)));
    }

    @Test
    void getItineraries_multipleSaved_returnedNewestFirst() throws Exception {
        String email = "sorted@example.com";

        when(documentParserService.parseDocument(any()))
                .thenReturn(buildParsedDto("Old Trip", "2023-01-10T08:00:00"))
                .thenReturn(buildParsedDto("New Trip", "2024-06-15T08:00:00"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries").file(file).param("email", email))
                .andExpect(status().isCreated());
        mockMvc.perform(multipart("/api/itineraries").file(file).param("email", email))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/itineraries").param("email", email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].name", is("New Trip")))
                .andExpect(jsonPath("$[1].name", is("Old Trip")));
    }

    @Test
    void getItineraries_unknownEmail_returnsEmptyList() throws Exception {
        mockMvc.perform(get("/api/itineraries").param("email", "ghost@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getItineraries_missingEmailParam_returns400() throws Exception {
        mockMvc.perform(get("/api/itineraries"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getItineraries_isolatedByEmail_doesNotReturnOtherUsersItineraries() throws Exception {
        when(documentParserService.parseDocument(any())).thenReturn(buildParsedDto(
                "Alice Trip", "2024-03-01T09:00:00"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "trip.txt", "text/plain", "content".getBytes());

        mockMvc.perform(multipart("/api/itineraries")
                        .file(file)
                        .param("email", "alice@example.com"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/itineraries").param("email", "bob@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private ParsedItineraryDto buildParsedDto(String name, String departureDate) {
        ParsedItineraryDto.ParsedHotelDto hotel = ParsedItineraryDto.ParsedHotelDto.builder()
                .hotelName("The Savoy")
                .hotelAddress("Strand, London WC2R 0EU")
                .hotelPhone("+44 20 7836 4343")
                .build();

        ParsedItineraryDto.ParsedTripLegDto leg = ParsedItineraryDto.ParsedTripLegDto.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(departureDate)
                .arrivalDate("2024-06-15T20:00:00")
                .hotelAccommodation(hotel)
                .build();

        return ParsedItineraryDto.builder()
                .name(name)
                .tripLegs(List.of(leg))
                .build();
    }
}
