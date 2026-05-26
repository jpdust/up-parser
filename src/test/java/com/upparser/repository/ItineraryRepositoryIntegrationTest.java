package com.upparser.repository;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.upparser.model.HotelAccommodation;
import com.upparser.model.Itinerary;
import com.upparser.model.TripLeg;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for ItineraryRepository against a locally running DynamoDB instance.
 * Requires DynamoDB local running on the endpoint configured by the DYNAMODB_ENDPOINT
 * environment variable (defaults to http://localhost:8000).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItineraryRepositoryIntegrationTest {

    private static final String ENDPOINT =
            System.getenv().getOrDefault("DYNAMODB_ENDPOINT", "http://localhost:8000");

    private DynamoDbClient dynamoDbClient;
    private ItineraryRepository repository;

    @BeforeAll
    void setUpAll() {
        dynamoDbClient = DynamoDbClient.builder()
                .endpointOverride(URI.create(ENDPOINT))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("dummy", "dummy")))
                .region(Region.of("us-east-1"))
                .build();

        createTableIfNotExists();

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        DynamoDbEnhancedClient enhancedClient = DynamoDbEnhancedClient.builder()
                .dynamoDbClient(dynamoDbClient)
                .build();

        repository = new ItineraryRepository(enhancedClient, objectMapper);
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
    // save
    // -----------------------------------------------------------------------

    @Test
    void save_andFindByUserEmail_roundTrip() {
        Itinerary itinerary = buildItinerary("id-1", "user@example.com",
                LocalDateTime.of(2024, 6, 15, 8, 0));

        repository.save(itinerary);

        List<Itinerary> found = repository.findByUserEmail("user@example.com");

        assertThat(found).hasSize(1);
        Itinerary retrieved = found.get(0);
        assertThat(retrieved.getId()).isEqualTo("id-1");
        assertThat(retrieved.getName()).isEqualTo("NYC to London Trip");
        assertThat(retrieved.getUserEmail()).isEqualTo("user@example.com");
        assertThat(retrieved.getTripLegs()).hasSize(1);
        assertThat(retrieved.getTripLegs().get(0).getDepartureAirport()).isEqualTo("JFK");
        assertThat(retrieved.getTripLegs().get(0).getArrivalAirport()).isEqualTo("LHR");
        assertThat(retrieved.getTripLegs().get(0).getDepartureDate())
                .isEqualTo(LocalDateTime.of(2024, 6, 15, 8, 0));
    }

    @Test
    void save_hotelAccommodation_persistedAndRetrieved() {
        Itinerary itinerary = buildItinerary("id-hotel", "hotel@example.com",
                LocalDateTime.of(2024, 7, 1, 10, 0));

        repository.save(itinerary);

        List<Itinerary> found = repository.findByUserEmail("hotel@example.com");

        assertThat(found).hasSize(1);
        HotelAccommodation hotel = found.get(0).getTripLegs().get(0).getHotelAccommodation();
        assertThat(hotel).isNotNull();
        assertThat(hotel.getHotelName()).isEqualTo("The Savoy");
        assertThat(hotel.getHotelAddress()).isEqualTo("Strand, London WC2R 0EU");
        assertThat(hotel.getHotelPhone()).isEqualTo("+44 20 7836 4343");
    }

    @Test
    void save_nullTripLegs_persistedAndRetrievedAsEmptyList() {
        Itinerary itinerary = Itinerary.builder()
                .id("id-nulllegs")
                .name("Empty Trip")
                .userEmail("empty@example.com")
                .tripLegs(null)
                .createdAt(LocalDateTime.now())
                .build();

        repository.save(itinerary);

        List<Itinerary> found = repository.findByUserEmail("empty@example.com");

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getTripLegs()).isEmpty();
    }

    @Test
    void save_createdAtRoundTrip() {
        LocalDateTime createdAt = LocalDateTime.of(2024, 6, 15, 12, 30, 45);
        Itinerary itinerary = Itinerary.builder()
                .id("id-createdat")
                .name("Time Test")
                .userEmail("time@example.com")
                .tripLegs(List.of())
                .createdAt(createdAt)
                .build();

        repository.save(itinerary);

        List<Itinerary> found = repository.findByUserEmail("time@example.com");

        assertThat(found.get(0).getCreatedAt()).isEqualTo(createdAt);
    }

    // -----------------------------------------------------------------------
    // findByUserEmail
    // -----------------------------------------------------------------------

    @Test
    void findByUserEmail_multipleItineraries_returnsAllForUser() {
        repository.save(buildItinerary("id-a", "multi@example.com",
                LocalDateTime.of(2024, 1, 10, 8, 0)));
        repository.save(buildItinerary("id-b", "multi@example.com",
                LocalDateTime.of(2024, 6, 15, 8, 0)));
        repository.save(buildItinerary("id-c", "other@example.com",
                LocalDateTime.of(2024, 3, 20, 8, 0)));

        List<Itinerary> found = repository.findByUserEmail("multi@example.com");

        assertThat(found).hasSize(2);
        assertThat(found).extracting(Itinerary::getId)
                .containsExactlyInAnyOrder("id-a", "id-b");
    }

    @Test
    void findByUserEmail_doesNotReturnOtherUsersData() {
        repository.save(buildItinerary("id-owner", "owner@example.com",
                LocalDateTime.of(2024, 1, 1, 0, 0)));

        List<Itinerary> found = repository.findByUserEmail("stranger@example.com");

        assertThat(found).isEmpty();
    }

    @Test
    void findByUserEmail_noMatches_returnsEmptyList() {
        List<Itinerary> found = repository.findByUserEmail("ghost@example.com");

        assertThat(found).isEmpty();
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private void createTableIfNotExists() {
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

    private Itinerary buildItinerary(String id, String userEmail, LocalDateTime departureDate) {
        TripLeg leg = TripLeg.builder()
                .departureAirport("JFK")
                .arrivalAirport("LHR")
                .departureDate(departureDate)
                .arrivalDate(departureDate.plusHours(8))
                .hotelAccommodation(HotelAccommodation.builder()
                        .hotelName("The Savoy")
                        .hotelAddress("Strand, London WC2R 0EU")
                        .hotelPhone("+44 20 7836 4343")
                        .build())
                .build();

        return Itinerary.builder()
                .id(id)
                .name("NYC to London Trip")
                .userEmail(userEmail)
                .tripLegs(List.of(leg))
                .createdAt(LocalDateTime.now())
                .build();
    }
}
