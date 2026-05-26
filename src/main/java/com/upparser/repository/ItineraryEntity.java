package com.upparser.repository;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbSortKey;

/**
 * DynamoDB entity for persisting itineraries.
 *
 * Table: Itineraries
 * PK: userEmail (String)
 * SK: id (String / UUID)
 *
 * tripLegs is serialized as a JSON string to avoid complex DynamoDB type mapping.
 * firstDepartureDate is stored in ISO-8601 format to support lexicographic sorting.
 */
@DynamoDbBean
public class ItineraryEntity {

    private String userEmail;
    private String id;
    private String name;
    private String tripLegsJson;
    private String firstDepartureDate;
    private String createdAt;

    // Required by the DynamoDB Enhanced Client: @DynamoDbBean uses reflection
    // to instantiate the entity, so a public no-arg constructor must be present.
    public ItineraryEntity() {
    }

    @DynamoDbPartitionKey
    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    @DynamoDbSortKey
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getTripLegsJson() {
        return tripLegsJson;
    }

    public void setTripLegsJson(String tripLegsJson) {
        this.tripLegsJson = tripLegsJson;
    }

    public String getFirstDepartureDate() {
        return firstDepartureDate;
    }

    public void setFirstDepartureDate(String firstDepartureDate) {
        this.firstDepartureDate = firstDepartureDate;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
}
