package com.upparser.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.upparser.model.Itinerary;
import com.upparser.model.TripLeg;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Repository
public class ItineraryRepository {

    public static final String TABLE_NAME = "Itineraries";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final DynamoDbTable<ItineraryEntity> table;
    private final ObjectMapper objectMapper;

    public ItineraryRepository(DynamoDbEnhancedClient enhancedClient, ObjectMapper objectMapper) {
        this.table = enhancedClient.table(TABLE_NAME, TableSchema.fromBean(ItineraryEntity.class));
        this.objectMapper = objectMapper;
    }

    public Itinerary save(Itinerary itinerary) {
        table.putItem(toEntity(itinerary));
        return itinerary;
    }

    public List<Itinerary> findByUserEmail(String userEmail) {
        QueryConditional queryConditional = QueryConditional.keyEqualTo(
                Key.builder().partitionValue(userEmail).build());

        return table.query(queryConditional)
                .items()
                .stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    private ItineraryEntity toEntity(Itinerary itinerary) {
        ItineraryEntity entity = new ItineraryEntity();
        entity.setUserEmail(itinerary.getUserEmail());
        entity.setId(itinerary.getId());
        entity.setName(itinerary.getName());
        entity.setCreatedAt(itinerary.getCreatedAt() != null
                ? itinerary.getCreatedAt().format(FORMATTER) : null);

        String tripLegsJson = serializeTripLegs(itinerary.getTripLegs());
        entity.setTripLegsJson(tripLegsJson);

        LocalDateTime firstDeparture = resolveFirstDepartureDate(itinerary.getTripLegs());
        if (firstDeparture != null) {
            entity.setFirstDepartureDate(firstDeparture.format(FORMATTER));
        }

        return entity;
    }

    private Itinerary toDomain(ItineraryEntity entity) {
        List<TripLeg> tripLegs = deserializeTripLegs(entity.getTripLegsJson());

        return Itinerary.builder()
                .id(entity.getId())
                .name(entity.getName())
                .userEmail(entity.getUserEmail())
                .tripLegs(tripLegs)
                .createdAt(entity.getCreatedAt() != null
                        ? LocalDateTime.parse(entity.getCreatedAt(), FORMATTER) : null)
                .build();
    }

    private String serializeTripLegs(List<TripLeg> tripLegs) {
        if (tripLegs == null || tripLegs.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(tripLegs);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize trip legs", e);
        }
    }

    private List<TripLeg> deserializeTripLegs(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<TripLeg>>() {});
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize trip legs", e);
        }
    }

    private LocalDateTime resolveFirstDepartureDate(List<TripLeg> tripLegs) {
        if (tripLegs == null || tripLegs.isEmpty()) {
            return null;
        }
        return tripLegs.stream()
                .map(TripLeg::getDepartureDate)
                .filter(Objects::nonNull)
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }
}
