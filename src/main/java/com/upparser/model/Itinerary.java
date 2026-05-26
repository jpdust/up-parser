package com.upparser.model;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDateTime;
import java.util.List;

public class Itinerary {

    private String id;
    private String name;
    private String userEmail;
    private List<TripLeg> tripLegs;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    public Itinerary() {}

    public Itinerary(String id, String name, String userEmail,
                     List<TripLeg> tripLegs, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.userEmail = userEmail;
        this.tripLegs = tripLegs;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public List<TripLeg> getTripLegs() { return tripLegs; }
    public void setTripLegs(List<TripLeg> tripLegs) { this.tripLegs = tripLegs; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public static Builder builder() { return new Builder(); }

    public static class Builder {
        private String id;
        private String name;
        private String userEmail;
        private List<TripLeg> tripLegs;
        private LocalDateTime createdAt;

        public Builder id(String v) { this.id = v; return this; }
        public Builder name(String v) { this.name = v; return this; }
        public Builder userEmail(String v) { this.userEmail = v; return this; }
        public Builder tripLegs(List<TripLeg> v) { this.tripLegs = v; return this; }
        public Builder createdAt(LocalDateTime v) { this.createdAt = v; return this; }

        public Itinerary build() {
            return new Itinerary(id, name, userEmail, tripLegs, createdAt);
        }
    }
}
